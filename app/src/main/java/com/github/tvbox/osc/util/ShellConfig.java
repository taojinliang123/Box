package com.github.tvbox.osc.util;

import android.content.Context;
import android.os.Environment;
import android.widget.ImageView;

import com.bumptech.glide.Glide;
import com.orhanobut.hawk.Hawk;

import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;

/**
 * 壳配置（对标酷9 的 Configuration.json）：模板随包放在 assets，首次运行复制到
 * 存储根目录 Box/Configuration.json，用户/分发方改这个文件即可换启动图、预置源与默认值。
 * 其中 LIVE_URLS/EPG_URLS/PLAY_TYPE 等「默认值」仅在首次安装（或清数据后）应用一次。
 */
public class ShellConfig {

    public static final String CONFIG_DIR = "Box";
    public static final String CONFIG_NAME = "Configuration.json";

    private static JSONObject config;
    private static boolean loaded = false;

    public static synchronized void init(Context context) {
        if (loaded) return;
        try {
            File dir = new File(Environment.getExternalStorageDirectory(), CONFIG_DIR);
            File file = new File(dir, CONFIG_NAME);
            if (!file.isFile()) {
                if (!dir.exists()) dir.mkdirs();
                try {
                    InputStream in = context.getAssets().open(CONFIG_NAME);
                    FileOutputStream out = new FileOutputStream(file);
                    try {
                        byte[] buf = new byte[16 * 1024];
                        int len;
                        while ((len = in.read(buf)) != -1) out.write(buf, 0, len);
                    } finally {
                        in.close();
                        out.close();
                    }
                } catch (Throwable th) {
                    // 无存储权限等情况：本次跳过，下次再试
                    return;
                }
            }
            String text = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
            config = new JSONObject(text);
            loaded = true;
            applyFirstInstallDefaults();
        } catch (Throwable th) {
            th.printStackTrace();
        }
    }

    public static String getString(String key, String def) {
        if (config == null) return def;
        String value = config.optString(key, def);
        return value == null ? def : value;
    }

    public static int getInt(String key, int def) {
        if (config == null) return def;
        return config.optInt(key, def);
    }

    public static boolean has(String key) {
        return config != null && config.has(key);
    }

    public static String loginPng() {
        return getString("loginPng", "").trim();
    }

    public static String exitPng() {
        return getString("exitPng", "").trim();
    }

    public static String loginText() {
        return getString("loginText", "").trim();
    }

    public static boolean hideLoginText() {
        return config != null && config.optBoolean("hideLoginText", false);
    }

    public static long dwellMs() {
        return Math.max(0, getInt("loginPng_Dwell_time", 0));
    }

    public static String updateUrl() {
        return getString("updateUrl", "").trim();
    }

    /** 启动/退出图：http 地址或本地文件路径都能加载。 */
    public static void loadImage(Context context, String path, ImageView view) {
        if (path == null || path.isEmpty()) return;
        if (path.startsWith("http") || path.startsWith("file://")) {
            Glide.with(context).load(path).into(view);
        } else {
            Glide.with(context).load(new File(path)).into(view);
        }
    }

    // ===== 首次安装默认值（只应用一次） =====

    private static void applyFirstInstallDefaults() {
        if (config == null) return;
        if (Hawk.get(HawkConfig.SHELL_DEFAULTS_APPLIED, false)) return;
        Hawk.put(HawkConfig.SHELL_DEFAULTS_APPLIED, true);

        // 直播地址：地址$名称 || 地址$名称（条目也可以是 xtream 的 JSON 规格串）
        ArrayList<String> liveUrls = splitEntries(config.optString("LIVE_URLS", ""));
        if (!liveUrls.isEmpty()) {
            ArrayList<String> history = Hawk.get(HawkConfig.LIVE_HISTORY, new ArrayList<String>());
            for (String url : liveUrls) {
                if (!history.contains(url)) history.add(url);
            }
            Hawk.put(HawkConfig.LIVE_HISTORY, history);
            String current = Hawk.get(HawkConfig.LIVE_URL, "");
            if (current == null || current.isEmpty()) {
                Hawk.put(HawkConfig.LIVE_URL, liveUrls.get(0));
            }
        }
        // EPG 地址
        ArrayList<String> epgUrls = splitEntries(config.optString("EPG_URLS", ""));
        if (!epgUrls.isEmpty()) {
            ArrayList<String> history = Hawk.get(HawkConfig.EPG_HISTORY, new ArrayList<String>());
            for (String url : epgUrls) {
                if (!history.contains(url)) history.add(url);
            }
            Hawk.put(HawkConfig.EPG_HISTORY, history);
            String current = Hawk.get(HawkConfig.EPG_URL, "");
            if (current == null || current.isEmpty()) {
                Hawk.put(HawkConfig.EPG_URL, epgUrls.get(0));
            }
        }
        // 播放器类型（酷9 编号：0系统 1IJK硬 2IJK软 3EXO硬 4EXO软 5MPV硬 6MPV软 7自动）
        if (config.has("PLAY_TYPE")) {
            int playType = config.optInt("PLAY_TYPE", 3);
            int pl;
            String ijk = null, exo = null, mpv = null;
            switch (playType) {
                case 0:
                    pl = 0;
                    break;
                case 1:
                    pl = 1;
                    ijk = "硬解码";
                    break;
                case 2:
                    pl = 1;
                    ijk = "软解码";
                    break;
                case 4:
                    pl = 2;
                    exo = "软解码";
                    break;
                case 5:
                    pl = 4;
                    mpv = "硬解码";
                    break;
                case 6:
                    pl = 4;
                    mpv = "软解码";
                    break;
                case 7:
                case 3:
                default:
                    pl = 2;
                    exo = "硬解码";
                    break;
            }
            Hawk.put(HawkConfig.LIVE_PLAYER_TYPE, pl);
            if (ijk != null) Hawk.put(HawkConfig.IJK_CODEC, ijk);
            if (exo != null) Hawk.put(HawkConfig.EXO_DECODE, exo);
            if (mpv != null) Hawk.put(HawkConfig.MPV_DECODE, mpv);
        }
        if (config.has("TIME_SHIFT_ON"))
            Hawk.put(HawkConfig.LIVE_TIME_SHIFT, config.optBoolean("TIME_SHIFT_ON", true));
        if (config.has("QUICK_EXIT"))
            Hawk.put(HawkConfig.LIVE_QUICK_EXIT, config.optBoolean("QUICK_EXIT", false));
        if (config.has("BOOT_START"))
            Hawk.put(HawkConfig.LIVE_BOOT_START, config.optBoolean("BOOT_START", false));
        if (config.has("HIDE_NUMBER"))
            Hawk.put(HawkConfig.LIVE_HIDE_NUMBER, config.optBoolean("HIDE_NUMBER", false));
        if (config.has("HIDE_Channel_LOGO"))
            Hawk.put(HawkConfig.LIVE_HIDE_LOGO, config.optBoolean("HIDE_Channel_LOGO", false));
        if (config.has("TEXT_SIZE"))
            Hawk.put(HawkConfig.LIVE_TEXT_SIZE, config.optInt("TEXT_SIZE", 0));
        if (config.has("BACKGROUND_PLAY"))
            Hawk.put(HawkConfig.BACKGROUND_PLAY_TYPE, config.optBoolean("BACKGROUND_PLAY", false) ? 1 : 0);
        if (config.has("RECONNECT_INDEX"))
            Hawk.put(HawkConfig.LIVE_RECONNECT, config.optInt("RECONNECT_INDEX", 0));
    }

    private static ArrayList<String> splitEntries(String raw) {
        ArrayList<String> result = new ArrayList<>();
        if (raw == null) return result;
        for (String part : raw.split("\\|\\|")) {
            String entry = part.trim();
            if (entry.isEmpty()) continue;
            int dollar = entry.lastIndexOf('$');
            // JSON 规格串（xtream）整段保留，其余去掉 $名称 后缀
            if (dollar > 0 && !entry.startsWith("{")) {
                entry = entry.substring(0, dollar).trim();
            }
            if (!entry.isEmpty()) result.add(entry);
        }
        return result;
    }
}
