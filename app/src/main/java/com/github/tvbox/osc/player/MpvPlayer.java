package com.github.tvbox.osc.player;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.os.Handler;
import android.os.Looper;
import android.view.Surface;
import android.view.SurfaceHolder;

import java.util.HashMap;
import java.util.Map;

import com.github.tvbox.osc.util.HawkConfig;
import com.orhanobut.hawk.Hawk;

import is.xyz.mpv.MPVLib;
import xyz.doikki.videoplayer.player.AbstractPlayer;

/**
 * MPV 引擎适配：把 mpv-android 官方桥 MPVLib（单例）包装成 dkplayer 的 AbstractPlayer，
 * 供 PlayerHelper 以 playerType=4 注册。原生库（libmpv/libplayer 及 FFmpeg 分拆库）
 * 由构建时 FetchMpvPayloadTask 从 mpv-android 官方发布包下载校验后放入 jniLibs，不入库。
 * <p>
 * 注意：MPVLib 是进程级单例，同一时刻只能有一个 MpvPlayer 处于已初始化状态，
 * 这与本应用单 VideoView 播放模型一致。字幕策略与 IJK 对齐：禁用 mpv 自带字幕轨
 * （sid=no、sub-auto=no），外挂字幕继续走应用自己的 SubtitleView 叠加层；
 * 内置字幕被选中时改由 mpv 原生渲染（见 PlayFragment 的 MPV 分支）。
 */
public class MpvPlayer extends AbstractPlayer implements MPVLib.EventObserver {

    private final Context mAppContext;
    private final Handler mMainHandler = new Handler(Looper.getMainLooper());

    private String mPath;
    private Map<String, String> mHeaders;
    private Surface mPendingSurface;
    private boolean mCreated;
    private boolean mPreparedFired;
    private int mVideoWidth;
    private int mVideoHeight;

    private final boolean mSoftDecode;
    private String mHwdecMode;
    private boolean mHwdecRetried;
    // 播放意图：prepareAsync 先置 pause 防抢跑，FILE_LOADED 后按此标志自行取消暂停
    // （dkplayer 的 VideoView 对自定义播放器在 prepared 后不会再调 start()，EXO/IJK 靠内部自动播，
    // 本类若不自理就会永远停在 pause=true——日志实证：全程只有 pause=true、没有 pause=false）
    private boolean mWantPlay = true;

    public MpvPlayer(Context context) {
        this(context, false);
    }

    public MpvPlayer(Context context, boolean softDecode) {
        mAppContext = context.getApplicationContext();
        mSoftDecode = softDecode;
    }

    @Override
    public void initPlayer() {
        if (mCreated) return;
        MPVLib.INSTANCE.create(mAppContext);
        // 与 mpv-android 官方 App 的默认取向一致：快速档 + gpu 输出
        MPVLib.INSTANCE.setOptionString("profile", "fast");
        MPVLib.INSTANCE.setOptionString("gpu-context", "android");
        // 低配置优化（叠在 fast 档之上）：同步以音频为准、不做显示重采样；解码与输出两级丢帧，弱机跟不上时不硬追帧
        MPVLib.INSTANCE.setOptionString("video-sync", "audio");
        MPVLib.INSTANCE.setOptionString("framedrop", "decoder+vo");
        // 缩放双线性、关抖动，省 GPU（fast 档已含大半，写明防 libmpv 版本差异）
        // 注意：不动 hdr-compute-peak——HDR 逐帧峰值检测是 HDR 频道高对比度的关键，保持 mpv 默认开启
        MPVLib.INSTANCE.setOptionString("scale", "bilinear");
        MPVLib.INSTANCE.setOptionString("dscale", "bilinear");
        MPVLib.INSTANCE.setOptionString("cscale", "bilinear");
        MPVLib.INSTANCE.setOptionString("dither-depth", "no");
        MPVLib.INSTANCE.setOptionString("interpolation", "no");
        MPVLib.INSTANCE.setOptionString("deband", "no");
        MPVLib.INSTANCE.setOptionString("correct-downscaling", "no");
        MPVLib.INSTANCE.setOptionString("linear-downscaling", "no");
        MPVLib.INSTANCE.setOptionString("sigmoid-upscaling", "no");
        // 交换链深度 2（默认 3）：少一块全屏帧缓冲，省 GPU 内存与带宽
        MPVLib.INSTANCE.setOptionString("swapchain-depth", "2");
        // 关 youtube-dl 钩子探测：直播地址不需要，省每次起播的无谓探测
        MPVLib.INSTANCE.setOptionString("ytdl", "no");
        // 硬解默认回到拷贝 mediacodec-copy（mpv-android 官方默认，兼容性最好）：
        // 直通 mediacodec 在部分机型上与 vo=gpu 配合会黑屏/假加载且不报 END_FILE，自动回退覆盖不到，已翻车一次；
        // 直通保留为设置项，想省电的用户可手动开，开后加载失败仍有回退兜底
        // 「解码配置」里存了 MPV_HWDEC 时以它为准；解码方式选了软解时以软解为准
        mHwdecMode = mSoftDecode ? "no" : Hawk.get(HawkConfig.MPV_HWDEC, "mediacodec-copy");
        MPVLib.INSTANCE.setOptionString("hwdec", mHwdecMode);
        // 软解极限省力（用户拍板：除 HDR 特性外其余尽量压性能）：环路滤波全跳 + lavc 快速模式
        // （不另设 vd-lavc-skipframe 无条件跳帧——framedrop=decoder+vo 已是自适应丢帧，跟不上才丢）
        if ("no".equals(mHwdecMode)) {
            MPVLib.INSTANCE.setOptionString("vd-lavc-skiploopfilter", "all");
            MPVLib.INSTANCE.setOptionString("vd-lavc-fast", "yes");
        }
        MPVLib.INSTANCE.setOptionString("vo", Hawk.get(HawkConfig.MPV_VO, "gpu"));
        MPVLib.INSTANCE.setOptionString("gpu-api", Hawk.get(HawkConfig.MPV_GPU_API, "opengl"));
        MPVLib.INSTANCE.setOptionString("deinterlace", Hawk.get(HawkConfig.MPV_DEINTERLACE, false) ? "yes" : "no");
        MPVLib.INSTANCE.setOptionString("rtsp-transport", Hawk.get(HawkConfig.LIVE_RTSP_TCP, true) ? "tcp" : "udp");
        MPVLib.INSTANCE.setOptionString("ao", "audiotrack");
        MPVLib.INSTANCE.setOptionString("sid", "no");
        MPVLib.INSTANCE.setOptionString("sub-auto", "no");
        int mpvCacheMb = Hawk.get(HawkConfig.MPV_CACHE_MB, 32);
        if (mpvCacheMb > 0) {
            MPVLib.INSTANCE.setOptionString("cache", "yes");
            MPVLib.INSTANCE.setOptionString("demuxer-max-bytes", mpvCacheMb + "MiB");
            // 注意：不设 demuxer-max-back-bytes——曾压到前向 1/4，直播 HLS 下缓存窗口修剪会波及当前
            // 播放位置附近的数据，paused-for-cache 恢复条件迟迟满足不了，表现为冻帧+无声的假暂停，已撤
        } else {
            MPVLib.INSTANCE.setOptionString("cache", "no");
        }
        // MPV 设置里的附加开关（解码配置-MPV设置网格页）
        if (Hawk.get(HawkConfig.MPV_BEST_PROBE, false)) {
            // 最优探测：缩小探测体积与分析时长，换台/起播更快（个别流探测不足时关掉即可）
            MPVLib.INSTANCE.setOptionString("demuxer-lavf-probesize", "1048576");
            MPVLib.INSTANCE.setOptionString("demuxer-lavf-o", "analyzeduration=1000000");
        }
        if (Hawk.get(HawkConfig.MPV_AUDIO_PASSTHROUGH, false)) {
            MPVLib.INSTANCE.setOptionString("audio-spdif", "ac3,dts,eac3,truehd,dts-hd");
        }
        if (Hawk.get(HawkConfig.MPV_AUDIO_SOFT, false)) {
            MPVLib.INSTANCE.setOptionString("ad", "lavc");
        }
        if (Hawk.get(HawkConfig.MPV_DOLBY, false)) {
            // 杜比音效：dynaudnorm 动态音量均衡（对白更清晰，夜间不炸耳）
            MPVLib.INSTANCE.setOptionString("af", "lavfi=[dynaudnorm=f=150:g=15]");
        }
        // 用户自定义 mpv.conf（每行 key=value）：最后应用，覆盖上面的内置项
        String mpvConf = Hawk.get(HawkConfig.MPV_CONF, "");
        if (mpvConf != null && !mpvConf.trim().isEmpty()) {
            for (String line : mpvConf.split("\\n")) {
                String item = line.trim();
                if (item.isEmpty() || item.startsWith("#")) continue;
                int eq = item.indexOf('=');
                if (eq <= 0) continue;
                try {
                    MPVLib.INSTANCE.setOptionString(item.substring(0, eq).trim(), item.substring(eq + 1).trim());
                } catch (Throwable ignored) {
                }
            }
        }
        MPVLib.INSTANCE.init();
        // idle=yes：播完不退出核心，同一个播放器可反复 loadfile（上下集、换源）
        MPVLib.INSTANCE.setPropertyString("idle", "yes");
        MPVLib.INSTANCE.setPropertyString("force-window", "no");
        MPVLib.addObserver(this);
        MPVLib.INSTANCE.observeProperty("paused-for-cache", MPVLib.MpvFormat.MPV_FORMAT_FLAG);
        MPVLib.INSTANCE.observeProperty("eof-reached", MPVLib.MpvFormat.MPV_FORMAT_FLAG);
        mCreated = true;
        if (mPendingSurface != null) {
            MPVLib.INSTANCE.attachSurface(mPendingSurface);
            mPendingSurface = null;
        }
    }

    @Override
    public void setDataSource(String path, Map<String, String> headers) {
        mPath = path;
        mHeaders = headers;
    }

    @Override
    public void setDataSource(AssetFileDescriptor fd) {
        if (mPlayerEventListener != null) mPlayerEventListener.onError(-1, "MPV 不支持文件描述符数据源");
    }

    @Override
    public void prepareAsync() {
        if (!mCreated || mPath == null) return;
        mPreparedFired = false;
        applyHeaders();
        // 先置暂停再装载，避免 prepared 回调前 mpv 自行开播、与 VideoView 的状态机抢跑
        try {
            MPVLib.INSTANCE.setPropertyBoolean("pause", true);
        } catch (Exception ignored) {
        }
        MPVLib.INSTANCE.command(new String[]{"loadfile", mPath});
    }

    private void applyHeaders() {
        if (mHeaders == null || mHeaders.isEmpty()) return;
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, String> entry : mHeaders.entrySet()) {
            if (entry.getKey() == null || entry.getValue() == null) continue;
            if ("User-Agent".equalsIgnoreCase(entry.getKey())) {
                try {
                    MPVLib.INSTANCE.setPropertyString("user-agent", entry.getValue());
                } catch (Exception ignored) {
                }
            }
            if (sb.length() > 0) sb.append(',');
            sb.append(entry.getKey()).append(": ").append(escapeHeaderValue(entry.getValue()));
        }
        if (sb.length() > 0) {
            try {
                MPVLib.INSTANCE.setPropertyString("http-header-fields", sb.toString());
            } catch (Exception ignored) {
            }
        }
    }

    // http-header-fields 是逗号分隔的列表选项，值里的逗号与反斜杠要转义
    private static String escapeHeaderValue(String value) {
        return value.replace("\\", "\\\\").replace(",", "\\,");
    }

    @Override
    public void start() {
        if (!mCreated) return;
        mWantPlay = true;
        try {
            MPVLib.INSTANCE.setPropertyBoolean("pause", false);
        } catch (Exception ignored) {
        }
    }

    @Override
    public void pause() {
        if (!mCreated) return;
        mWantPlay = false;
        try {
            MPVLib.INSTANCE.setPropertyBoolean("pause", true);
        } catch (Exception ignored) {
        }
    }

    @Override
    public void stop() {
        if (!mCreated) return;
        try {
            MPVLib.INSTANCE.command(new String[]{"stop"});
        } catch (Exception ignored) {
        }
        mPreparedFired = false;
    }

    @Override
    public void reset() {
        stop();
    }

    @Override
    public void release() {
        if (!mCreated) return;
        mCreated = false;
        try {
            MPVLib.removeObserver(this);
        } catch (Exception ignored) {
        }
        try {
            MPVLib.INSTANCE.detachSurface();
        } catch (Exception ignored) {
        }
        try {
            MPVLib.INSTANCE.destroy();
        } catch (Exception ignored) {
        }
        mPendingSurface = null;
        mPreparedFired = false;
    }

    @Override
    public boolean isPlaying() {
        if (!mCreated) return false;
        try {
            Boolean pause = MPVLib.INSTANCE.getPropertyBoolean("pause");
            Boolean eof = MPVLib.INSTANCE.getPropertyBoolean("eof-reached");
            return Boolean.FALSE.equals(pause) && !Boolean.TRUE.equals(eof);
        } catch (Exception e) {
            return false;
        }
    }

    @Override
    public void seekTo(long time) {
        if (!mCreated) return;
        try {
            MPVLib.INSTANCE.command(new String[]{"seek", String.valueOf(time / 1000.0), "absolute"});
        } catch (Exception ignored) {
        }
    }

    @Override
    public long getCurrentPosition() {
        if (!mCreated) return 0;
        try {
            Double pos = MPVLib.INSTANCE.getPropertyDouble("time-pos");
            return pos == null ? 0 : (long) (pos * 1000);
        } catch (Exception e) {
            return 0;
        }
    }

    @Override
    public long getDuration() {
        if (!mCreated) return 0;
        try {
            Double duration = MPVLib.INSTANCE.getPropertyDouble("duration");
            return duration == null ? 0 : (long) (duration * 1000);
        } catch (Exception e) {
            return 0;
        }
    }

    @Override
    public int getBufferedPercentage() {
        long duration = getDuration();
        if (duration <= 0) return 0;
        try {
            Double cache = MPVLib.INSTANCE.getPropertyDouble("demuxer-cache-time");
            if (cache == null) return 0;
            int pct = (int) (cache * 1000 * 100 / duration);
            return Math.max(0, Math.min(100, pct));
        } catch (Exception e) {
            return 0;
        }
    }

    @Override
    public void setSurface(Surface surface) {
        if (!mCreated) {
            mPendingSurface = surface;
            return;
        }
        try {
            if (surface == null) MPVLib.INSTANCE.detachSurface();
            else MPVLib.INSTANCE.attachSurface(surface);
        } catch (Exception ignored) {
        }
    }

    @Override
    public void setDisplay(SurfaceHolder holder) {
        setSurface(holder == null ? null : holder.getSurface());
    }

    @Override
    public void setVolume(float leftVolume, float rightVolume) {
        if (!mCreated) return;
        try {
            MPVLib.INSTANCE.setPropertyDouble("volume", leftVolume * 100.0);
        } catch (Exception ignored) {
        }
    }

    @Override
    public void setLooping(boolean isLooping) {
        if (!mCreated) return;
        try {
            MPVLib.INSTANCE.setPropertyString("loop-file", isLooping ? "inf" : "no");
        } catch (Exception ignored) {
        }
    }

    @Override
    public void setOptions() {
        // 选项在 initPlayer 里统一设置
    }

    @Override
    public void setSpeed(float speed) {
        if (!mCreated) return;
        try {
            MPVLib.INSTANCE.setPropertyDouble("speed", (double) speed);
        } catch (Exception ignored) {
        }
    }

    @Override
    public float getSpeed() {
        if (!mCreated) return 1f;
        try {
            Double speed = MPVLib.INSTANCE.getPropertyDouble("speed");
            return speed == null ? 1f : speed.floatValue();
        } catch (Exception e) {
            return 1f;
        }
    }

    @Override
    public long getTcpSpeed() {
        if (!mCreated) return 0;
        try {
            Double speed = MPVLib.INSTANCE.getPropertyDouble("cache-speed");
            return speed == null ? 0 : speed.longValue();
        } catch (Exception e) {
            return 0;
        }
    }

    // ---- 轨道（与 IjkmPlayer 同形：getTrackInfo + setTrack(trackId)） ----

    // 供媒体信息弹窗读取流参数（未就绪/失败返回 null）
    public String getPropString(String name) {
        if (!mCreated) return null;
        try {
            return MPVLib.INSTANCE.getPropertyString(name);
        } catch (Throwable th) {
            return null;
        }
    }

    public Integer getPropInt(String name) {
        if (!mCreated) return null;
        try {
            return MPVLib.INSTANCE.getPropertyInt(name);
        } catch (Throwable th) {
            return null;
        }
    }

    public Double getPropDouble(String name) {
        if (!mCreated) return null;
        try {
            return MPVLib.INSTANCE.getPropertyDouble(name);
        } catch (Throwable th) {
            return null;
        }
    }

    public TrackInfo getTrackInfo() {
        if (!mCreated) return null;
        try {
            Integer count = MPVLib.INSTANCE.getPropertyInt("track-list/count");
            if (count == null || count == 0) return null;
            TrackInfo data = new TrackInfo();
            for (int i = 0; i < count; i++) {
                String base = "track-list/" + i;
                String type = MPVLib.INSTANCE.getPropertyString(base + "/type");
                if (type == null) continue;
                boolean isAudio = "audio".equals(type);
                boolean isSub = "sub".equals(type);
                if (!isAudio && !isSub) continue;
                Integer id = MPVLib.INSTANCE.getPropertyInt(base + "/id");
                if (id == null) continue;
                String title = MPVLib.INSTANCE.getPropertyString(base + "/title");
                String codec = MPVLib.INSTANCE.getPropertyString(base + "/codec");
                String lang = MPVLib.INSTANCE.getPropertyString(base + "/lang");
                Boolean selected = MPVLib.INSTANCE.getPropertyBoolean(base + "/selected");
                TrackInfoBean bean = new TrackInfoBean();
                int ordinal = isAudio ? data.getAudio().size() + 1 : data.getSubtitle().size() + 1;
                StringBuilder name = new StringBuilder().append(ordinal).append("：");
                if (title != null && !title.isEmpty()) name.append(title);
                else if (codec != null && !codec.isEmpty()) name.append(codec);
                else name.append(isAudio ? "Audio" : "Subtitle");
                if (lang != null && !lang.isEmpty()) name.append(" (").append(lang).append(")");
                bean.name = name.toString();
                bean.language = lang;
                bean.trackId = id;
                bean.selected = Boolean.TRUE.equals(selected);
                if (isAudio) data.addAudio(bean);
                else data.addSubtitle(bean);
            }
            return data;
        } catch (Exception e) {
            return null;
        }
    }

    public void setTrack(int trackId) {
        if (!mCreated) return;
        try {
            Integer count = MPVLib.INSTANCE.getPropertyInt("track-list/count");
            if (count == null) return;
            for (int i = 0; i < count; i++) {
                String base = "track-list/" + i;
                Integer id = MPVLib.INSTANCE.getPropertyInt(base + "/id");
                if (id == null || id != trackId) continue;
                String type = MPVLib.INSTANCE.getPropertyString(base + "/type");
                if ("video".equals(type)) MPVLib.INSTANCE.setPropertyInt("vid", trackId);
                else if ("audio".equals(type)) MPVLib.INSTANCE.setPropertyInt("aid", trackId);
                else if ("sub".equals(type)) MPVLib.INSTANCE.setPropertyInt("sid", trackId);
                return;
            }
        } catch (Exception ignored) {
        }
    }

    /** 关掉 mpv 自带字幕轨（切回外挂字幕/无字幕时用）。 */
    public void clearSubtitleTrack() {
        if (!mCreated) return;
        try {
            MPVLib.INSTANCE.setPropertyString("sid", "no");
        } catch (Exception ignored) {
        }
    }

    // ---- MPVLib.EventObserver（回调在 mpv 事件线程，一律切回主线程再通知 VideoView） ----

    @Override
    public void event(int eventId) {
        if (eventId == MPVLib.MpvEvent.MPV_EVENT_FILE_LOADED) {
            updateVideoSize();
            mMainHandler.post(() -> {
                mHwdecRetried = false;
                if (mPlayerEventListener == null) return;
                if (!mPreparedFired) {
                    mPreparedFired = true;
                    mPlayerEventListener.onPrepared();
                }
                if (mVideoWidth > 0 && mVideoHeight > 0) {
                    mPlayerEventListener.onVideoSizeChanged(mVideoWidth, mVideoHeight);
                }
                // prepared 后自行取消暂停（除非用户已明确暂停）：见 mWantPlay 注释
                if (mWantPlay) {
                    try {
                        MPVLib.INSTANCE.setPropertyBoolean("pause", false);
                    } catch (Exception ignored) {
                    }
                }
            });
        } else if (eventId == MPVLib.MpvEvent.MPV_EVENT_VIDEO_RECONFIG) {
            int oldW = mVideoWidth, oldH = mVideoHeight;
            updateVideoSize();
            if (mVideoWidth > 0 && mVideoHeight > 0 && (mVideoWidth != oldW || mVideoHeight != oldH)) {
                mMainHandler.post(() -> {
                    if (mPlayerEventListener != null) {
                        mPlayerEventListener.onVideoSizeChanged(mVideoWidth, mVideoHeight);
                    }
                });
            }
        } else if (eventId == MPVLib.MpvEvent.MPV_EVENT_END_FILE) {
            // MPVLib 的事件桥不带结束原因：没成功加载过就按出错处理，加载后结束按播完处理
            boolean wasPrepared = mPreparedFired;
            mPreparedFired = false;
            mMainHandler.post(() -> {
                if (mPlayerEventListener == null) return;
                if (wasPrepared) mPlayerEventListener.onCompletion();
                else if (!tryHwdecFallback()) mPlayerEventListener.onError(-1, "MPV 播放失败");
            });
        }
    }

    // 直通硬解（mediacodec）在个别机型上建解码器/输出会失败：首次加载失败时自动回退拷贝模式重装载一次，不把错误抛给上层
    private boolean tryHwdecFallback() {
        if (mHwdecRetried || mHwdecMode == null) return false;
        if (!mHwdecMode.contains("mediacodec") || mHwdecMode.contains("copy")) return false;
        mHwdecRetried = true;
        mHwdecMode = "mediacodec-copy";
        try {
            MPVLib.INSTANCE.setPropertyString("hwdec", "mediacodec-copy");
            prepareAsync();
            return true;
        } catch (Throwable th) {
            return false;
        }
    }

    private void updateVideoSize() {
        try {
            Integer w = MPVLib.INSTANCE.getPropertyInt("video-params/w");
            Integer h = MPVLib.INSTANCE.getPropertyInt("video-params/h");
            if (w != null && h != null && w > 0 && h > 0) {
                mVideoWidth = w;
                mVideoHeight = h;
            }
        } catch (Exception ignored) {
        }
    }

    @Override
    public void eventProperty(String property, boolean value) {
        if ("paused-for-cache".equals(property) && mPlayerEventListener != null) {
            int what = value ? MEDIA_INFO_BUFFERING_START : MEDIA_INFO_BUFFERING_END;
            mMainHandler.post(() -> {
                if (mPlayerEventListener != null) mPlayerEventListener.onInfo(what, 0);
            });
        }
    }

    @Override
    public void eventProperty(String property) {
    }

    @Override
    public void eventProperty(String property, long value) {
    }

    @Override
    public void eventProperty(String property, String value) {
    }

    @Override
    public void eventProperty(String property, double value) {
    }
}
