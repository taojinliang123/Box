package com.github.tvbox.osc.asr;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * AI 字幕模型管理：SenseVoice 多语言模型（约 228MB）运行时从 HuggingFace 下载到应用目录，
 * VAD 模型（silero，1.8MB）随包 assets 提供、首次使用时拷出。
 */
public class AsrModelManager {

    private static final String MODEL_URL = "https://huggingface.co/csukuangfj/sherpa-onnx-sense-voice-zh-en-ja-ko-yue-2024-07-17/resolve/main/model.int8.onnx";
    private static final String TOKENS_URL = "https://huggingface.co/csukuangfj/sherpa-onnx-sense-voice-zh-en-ja-ko-yue-2024-07-17/resolve/main/tokens.txt";
    private static final long MODEL_MIN_SIZE = 200_000_000L;

    public interface DownloadListener {
        void onProgress(int percent);

        void onDone();

        void onError(String message);
    }

    public static File asrDir(Context context) {
        File base = context.getExternalFilesDir(null);
        if (base == null) base = context.getFilesDir();
        return new File(base, "asr");
    }

    public static File modelFile(Context context) {
        return new File(new File(asrDir(context), "sensevoice"), "model.int8.onnx");
    }

    public static File tokensFile(Context context) {
        return new File(new File(asrDir(context), "sensevoice"), "tokens.txt");
    }

    public static boolean isReady(Context context) {
        File model = modelFile(context);
        File tokens = tokensFile(context);
        return model.isFile() && model.length() > MODEL_MIN_SIZE && tokens.isFile() && tokens.length() > 0;
    }

    /** VAD 模型：从 assets 拷到可读文件路径（sherpa 需要真实文件路径）。 */
    public static File vadFile(Context context) throws Exception {
        File dir = asrDir(context);
        if (!dir.exists()) dir.mkdirs();
        File target = new File(dir, "silero_vad.onnx");
        if (target.isFile() && target.length() > 1_000_000) return target;
        InputStream in = context.getAssets().open("silero_vad.onnx");
        FileOutputStream out = new FileOutputStream(target);
        try {
            byte[] buf = new byte[64 * 1024];
            int len;
            while ((len = in.read(buf)) != -1) out.write(buf, 0, len);
        } finally {
            in.close();
            out.close();
        }
        return target;
    }

    private static volatile boolean downloading = false;

    public static boolean isDownloading() {
        return downloading;
    }

    public static void downloadAsync(final Context context, final DownloadListener listener) {
        if (downloading) return;
        downloading = true;
        final Handler main = new Handler(Looper.getMainLooper());
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    downloadOne(MODEL_URL, modelFile(context), 0, 95, listener, main);
                    downloadOne(TOKENS_URL, tokensFile(context), 95, 100, listener, main);
                    downloading = false;
                    main.post(new Runnable() {
                        @Override
                        public void run() {
                            listener.onDone();
                        }
                    });
                } catch (final Exception e) {
                    downloading = false;
                    main.post(new Runnable() {
                        @Override
                        public void run() {
                            listener.onError(e.getMessage() == null ? "下载失败" : e.getMessage());
                        }
                    });
                }
            }
        }).start();
    }

    private static void downloadOne(String url, File target, final int fromPercent, final int toPercent,
                                    final DownloadListener listener, final Handler main) throws Exception {
        if (!target.getParentFile().exists()) target.getParentFile().mkdirs();
        File tmp = new File(target.getParentFile(), target.getName() + ".tmp");
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        conn.setConnectTimeout(30000);
        conn.setReadTimeout(60000);
        conn.setInstanceFollowRedirects(true);
        conn.setRequestProperty("User-Agent", "Box-AI-Subtitle");
        long total = conn.getContentLengthLong();
        InputStream in = conn.getInputStream();
        FileOutputStream out = new FileOutputStream(tmp);
        long done = 0;
        int lastPercent = -1;
        try {
            byte[] buf = new byte[256 * 1024];
            int len;
            while ((len = in.read(buf)) != -1) {
                out.write(buf, 0, len);
                done += len;
                if (total > 0) {
                    final int percent = fromPercent + (int) ((toPercent - fromPercent) * done / total);
                    if (percent != lastPercent) {
                        lastPercent = percent;
                        main.post(new Runnable() {
                            @Override
                            public void run() {
                                listener.onProgress(percent);
                            }
                        });
                    }
                }
            }
        } finally {
            in.close();
            out.close();
        }
        if (total > 0 && done != total) {
            //noinspection ResultOfMethodCallIgnored
            tmp.delete();
            throw new Exception("下载不完整：" + target.getName());
        }
        if (target.exists()) {
            //noinspection ResultOfMethodCallIgnored
            target.delete();
        }
        if (!tmp.renameTo(target)) throw new Exception("保存失败：" + target.getName());
    }
}
