package com.github.tvbox.osc.asr;

import android.content.Context;
import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.os.Handler;
import android.os.Looper;

import com.k2fsa.sherpa.onnx.FeatureConfig;
import com.k2fsa.sherpa.onnx.OfflineModelConfig;
import com.k2fsa.sherpa.onnx.OfflineRecognizer;
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig;
import com.k2fsa.sherpa.onnx.OfflineRecognizerResult;
import com.k2fsa.sherpa.onnx.OfflineSenseVoiceModelConfig;
import com.k2fsa.sherpa.onnx.OfflineStream;
import com.k2fsa.sherpa.onnx.QnnConfig;
import com.k2fsa.sherpa.onnx.SileroVadModelConfig;
import com.k2fsa.sherpa.onnx.SpeechSegment;
import com.k2fsa.sherpa.onnx.Vad;
import com.k2fsa.sherpa.onnx.VadModelConfig;

import java.io.File;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 直播 AI 字幕引擎：与播放并行地再拉一路流，MediaExtractor/MediaCodec 解出 PCM，
 * 重采样到 16k 单声道后过 Silero VAD 切句，SenseVoice 识别，结果回调给界面当字幕显示。
 * 识别天然滞后数秒（切句+解码），与同类实现一致。RTSP 等 MediaExtractor 不支持的源会报错停机。
 */
public class LiveAsrEngine {

    public interface Callback {
        void onCaption(String text, String lang);

        void onError(String message);
    }

    private static final int TARGET_RATE = 16000;
    private static final int VAD_WINDOW = 512;

    private final Context appContext;
    private final Callback callback;
    private final Handler main = new Handler(Looper.getMainLooper());

    private volatile boolean running = false;
    private Thread thread;
    private OfflineRecognizer recognizer;
    private Vad vad;

    public LiveAsrEngine(Context context, Callback callback) {
        appContext = context.getApplicationContext();
        this.callback = callback;
    }

    public boolean isRunning() {
        return running;
    }

    public synchronized void start(final String url, final Map<String, String> headers) {
        stop();
        running = true;
        thread = new Thread(new Runnable() {
            @Override
            public void run() {
                runPipeline(url, headers == null ? new HashMap<String, String>() : headers);
            }
        }, "live-asr");
        thread.start();
    }

    public synchronized void stop() {
        running = false;
        if (thread != null) {
            thread.interrupt();
            thread = null;
        }
    }

    private void runPipeline(String url, Map<String, String> headers) {
        MediaExtractor extractor = null;
        MediaCodec codec = null;
        try {
            initModels();
            extractor = new MediaExtractor();
            if (headers.isEmpty()) {
                extractor.setDataSource(url);
            } else {
                extractor.setDataSource(url, headers);
            }
            int audioTrack = -1;
            MediaFormat audioFormat = null;
            for (int i = 0; i < extractor.getTrackCount(); i++) {
                MediaFormat format = extractor.getTrackFormat(i);
                String mime = format.getString(MediaFormat.KEY_MIME);
                if (mime != null && mime.startsWith("audio/")) {
                    audioTrack = i;
                    audioFormat = format;
                    break;
                }
            }
            if (audioTrack < 0 || audioFormat == null) throw new Exception("没有音轨");
            extractor.selectTrack(audioTrack);
            String mime = audioFormat.getString(MediaFormat.KEY_MIME);
            int sampleRate = audioFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE);
            int channels = audioFormat.containsKey(MediaFormat.KEY_CHANNEL_COUNT)
                    ? audioFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT) : 1;
            codec = MediaCodec.createDecoderByType(mime);
            codec.configure(audioFormat, null, null, 0);
            codec.start();

            BlockResampler resampler = new BlockResampler(sampleRate, TARGET_RATE);
            FloatBuf vadPending = new FloatBuf();
            MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
            boolean inputDone = false;
            while (running) {
                if (!inputDone) {
                    int inIndex = codec.dequeueInputBuffer(10000);
                    if (inIndex >= 0) {
                        ByteBuffer inBuf = codec.getInputBuffer(inIndex);
                        int size = extractor.readSampleData(inBuf, 0);
                        if (size < 0) {
                            codec.queueInputBuffer(inIndex, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM);
                            inputDone = true;
                        } else {
                            codec.queueInputBuffer(inIndex, 0, size, extractor.getSampleTime(), 0);
                            extractor.advance();
                        }
                    }
                }
                int outIndex = codec.dequeueOutputBuffer(info, 10000);
                if (outIndex >= 0) {
                    ByteBuffer outBuf = codec.getOutputBuffer(outIndex);
                    if (info.size > 0 && running) {
                        float[] pcm16k = decodePcm(outBuf, info, channels, resampler);
                        vadPending.add(pcm16k);
                        feedVad(vadPending);
                    }
                    codec.releaseOutputBuffer(outIndex, false);
                    if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break;
                }
            }
            if (vad != null) {
                vad.flush();
                drainSegments();
            }
        } catch (Exception e) {
            if (running) postError("AI 字幕不可用：" + (e.getMessage() == null ? e.toString() : e.getMessage()));
        } finally {
            running = false;
            if (codec != null) {
                try {
                    codec.stop();
                    codec.release();
                } catch (Exception ignored) {
                }
            }
            if (extractor != null) extractor.release();
            releaseModels();
        }
    }

    private void initModels() throws Exception {
        File model = AsrModelManager.modelFile(appContext);
        File tokens = AsrModelManager.tokensFile(appContext);
        if (!model.isFile() || !tokens.isFile()) throw new Exception("模型未下载");
        File vadModel = AsrModelManager.vadFile(appContext);

        OfflineSenseVoiceModelConfig senseVoice = new OfflineSenseVoiceModelConfig(
                model.getAbsolutePath(), "", true, new QnnConfig("", "", "", false));
        OfflineModelConfig modelConfig = new OfflineModelConfig(
                null, null, null, null, null, null, senseVoice, null, null, null,
                null, null, null, null, null, null, null,
                tokens.getAbsolutePath(), 2, false, "cpu", "", "", "", "");
        OfflineRecognizerConfig recConfig = new OfflineRecognizerConfig();
        recConfig.setFeatConfig(new FeatureConfig(TARGET_RATE, 80, 0.0f));
        recConfig.setModelConfig(modelConfig);
        recConfig.setDecodingMethod("greedy_search");
        recognizer = new OfflineRecognizer(appContext.getAssets(), recConfig);

        SileroVadModelConfig silero = new SileroVadModelConfig(
                vadModel.getAbsolutePath(), 0.5f, 0.5f, 0.25f, VAD_WINDOW, 20.0f);
        VadModelConfig vadConfig = new VadModelConfig(silero, null, TARGET_RATE, 1, "cpu", false);
        vad = new Vad(appContext.getAssets(), vadConfig);
    }

    private void releaseModels() {
        if (recognizer != null) {
            try {
                recognizer.release();
            } catch (Exception ignored) {
            }
            recognizer = null;
        }
        if (vad != null) {
            try {
                vad.release();
            } catch (Exception ignored) {
            }
            vad = null;
        }
    }

    private float[] decodePcm(ByteBuffer buffer, MediaCodec.BufferInfo info, int channels, BlockResampler resampler) {
        buffer.position(info.offset);
        buffer.limit(info.offset + info.size);
        buffer.order(ByteOrder.LITTLE_ENDIAN);
        int frames = info.size / (2 * Math.max(1, channels));
        FloatBuf out = new FloatBuf();
        for (int i = 0; i < frames; i++) {
            float sum = 0;
            for (int ch = 0; ch < channels; ch++) {
                sum += buffer.getShort() / 32768f;
            }
            resampler.add(sum / Math.max(1, channels), out);
        }
        return out.toArray();
    }

    private void feedVad(FloatBuf pending) {
        while (pending.size() >= VAD_WINDOW && running) {
            float[] window = pending.take(VAD_WINDOW);
            vad.acceptWaveform(window);
            drainSegments();
        }
    }

    private void drainSegments() {
        if (vad == null || recognizer == null) return;
        while (!vad.empty()) {
            SpeechSegment segment = vad.front();
            vad.pop();
            float[] samples = segment.getSamples();
            if (samples == null || samples.length < TARGET_RATE / 4) continue; // 短于 0.25 秒的碎片丢弃
            recognize(samples);
        }
    }

    private void recognize(float[] samples) {
        OfflineStream stream = recognizer.createStream();
        try {
            stream.acceptWaveform(samples, TARGET_RATE);
            recognizer.decode(stream);
            final OfflineRecognizerResult result = recognizer.getResult(stream);
            final String text = result.getText() == null ? "" : result.getText().trim();
            if (!text.isEmpty()) {
                final String lang = result.getLang() == null ? "" : result.getLang();
                main.post(new Runnable() {
                    @Override
                    public void run() {
                        callback.onCaption(text, lang);
                    }
                });
            }
        } finally {
            stream.release();
        }
    }

    private void postError(final String message) {
        main.post(new Runnable() {
            @Override
            public void run() {
                callback.onError(message);
            }
        });
    }

    /** 分块平均重采样（带分数边界累计），语音识别足够用。 */
    private static class BlockResampler {
        private final double step;
        private double acc = 0;
        private double weight = 0;
        private double nextBoundary;
        private long inCount = 0;

        BlockResampler(int inRate, int outRate) {
            step = (double) inRate / outRate;
            nextBoundary = step;
        }

        void add(float sample, FloatBuf out) {
            acc += sample;
            weight += 1;
            inCount++;
            if (inCount >= nextBoundary) {
                out.add((float) (acc / weight));
                acc = 0;
                weight = 0;
                nextBoundary += step;
            }
        }
    }

    private static class FloatBuf {
        private final List<Float> data = new ArrayList<>();

        void add(float v) {
            data.add(v);
        }

        void add(float[] vs) {
            for (float v : vs) data.add(v);
        }

        int size() {
            return data.size();
        }

        float[] take(int n) {
            float[] out = new float[n];
            for (int i = 0; i < n; i++) out[i] = data.get(i);
            data.subList(0, n).clear();
            return out;
        }

        float[] toArray() {
            float[] out = new float[data.size()];
            for (int i = 0; i < out.length; i++) out[i] = data.get(i);
            return out;
        }
    }
}
