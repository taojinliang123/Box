package com.github.tvbox.osc.bean;

import androidx.annotation.NonNull;
import androidx.exifinterface.media.ExifInterface;

import com.github.tvbox.osc.api.ApiConfig;
import com.github.tvbox.osc.util.HawkConfig;
import com.github.tvbox.osc.util.PlayerHelper;
import com.orhanobut.hawk.Hawk;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.HashMap;
import java.util.Objects;

import xyz.doikki.videoplayer.player.VideoView;

public class LivePlayerManager {
    JSONObject defaultPlayerConfig = new JSONObject();
    JSONObject currentPlayerConfig;

    // 解码记忆键：频道名 + 源地址——同台不同源分别记（4K 线路记 MPV、普通线路记 EXO 互不干扰）
    private static String memoryKey(String channelName, String sourceUrl) {
        return "decmem|" + channelName + "|" + (sourceUrl == null ? "" : sourceUrl);
    }

    private static boolean decodeMemoryOn() {
        return Hawk.get(HawkConfig.LIVE_DECODE_MEMORY, true);
    }

    public void init(VideoView videoView) {
        try {
            int playerType = Hawk.get(HawkConfig.LIVE_PLAYER_TYPE, -1);
            if (playerType == -1) playerType = Hawk.get(HawkConfig.PLAY_TYPE, 0);
            defaultPlayerConfig.put("pl", playerType);
            defaultPlayerConfig.put("ijk", Hawk.get(HawkConfig.IJK_CODEC, "软解码"));
            defaultPlayerConfig.put("exo", Hawk.get(HawkConfig.EXO_DECODE, "硬解码"));
            defaultPlayerConfig.put("mpv", Hawk.get(HawkConfig.MPV_DECODE, "硬解码"));
            defaultPlayerConfig.put("auto", 0);
            defaultPlayerConfig.put("pr", Hawk.get(HawkConfig.PLAY_RENDER, 0));
            defaultPlayerConfig.put("sc", Hawk.get(HawkConfig.PLAY_SCALE, 0));
        } catch (JSONException e) {
            e.printStackTrace();
        }
        getDefaultLiveChannelPlayer(videoView);
    }

    public void getDefaultLiveChannelPlayer(VideoView videoView) {
        PlayerHelper.updateCfg(videoView, defaultPlayerConfig);
        try {
            currentPlayerConfig = new JSONObject(defaultPlayerConfig.toString());
        } catch (JSONException e) {
            e.printStackTrace();
        }
    }

    public void getLiveChannelPlayer(VideoView videoView, String channelName, String sourceUrl) {
        JSONObject playerConfig = null;
        if (decodeMemoryOn()) {
            playerConfig = Hawk.get(memoryKey(channelName, sourceUrl), null);
            if (playerConfig == null) playerConfig = Hawk.get(channelName, null); // 兼容旧版只按频道名的记忆
        }
        if (playerConfig == null) {
            if (!currentPlayerConfig.toString().equals(defaultPlayerConfig.toString()))
                getDefaultLiveChannelPlayer(videoView);
            return;
        }
        if (playerConfig.toString().equals(currentPlayerConfig.toString()))
            return;

        try {
            if (playerConfig.getInt("pl") == currentPlayerConfig.getInt("pl")
                    && playerConfig.getInt("pr") == currentPlayerConfig.getInt("pr")
                    && playerConfig.getString("ijk").equals(currentPlayerConfig.getString("ijk"))) {
                videoView.setScreenScaleType(playerConfig.getInt("sc"));
            } else {
                PlayerHelper.updateCfg(videoView, playerConfig);
            }
        } catch (JSONException e) {
            e.printStackTrace();
        }

        currentPlayerConfig = playerConfig;
    }

    public int getLivePlayerType() {
        int playerTypeIndex = 0;
        try {
            if (currentPlayerConfig.optInt("auto", 0) == 1) return 7;
            int playerType = currentPlayerConfig.getInt("pl");
            String ijkCodec = currentPlayerConfig.optString("ijk", "软解码");
            switch (playerType) {
                case 0:
                    playerTypeIndex = 0;
                    break;
                case 1:
                    playerTypeIndex = "硬解码".equals(ijkCodec) ? 1 : 2;
                    break;
                case 2:
                    playerTypeIndex = "软解码".equals(currentPlayerConfig.optString("exo", "硬解码")) ? 4 : 3;
                    break;
                case 4:
                    playerTypeIndex = "软解码".equals(currentPlayerConfig.optString("mpv", "硬解码")) ? 6 : 5;
                    break;
            }
        } catch (JSONException e) {
            e.printStackTrace();
        }
        return playerTypeIndex;
    }

    public int getLivePlayerScale() {
        try {
            return currentPlayerConfig.getInt("sc");
        } catch (JSONException e) {
            e.printStackTrace();
        }
        return 0;
    }

    // 强制按当前配置重建播放器工厂：全局解码参数（构造时读取型）变更后，配合重播立即生效
    public void refreshPlayer(VideoView videoView) {
        if (currentPlayerConfig != null) PlayerHelper.updateCfg(videoView, currentPlayerConfig);
    }

    public void changeLivePlayerType(VideoView videoView, int playerType, String channelName, String sourceUrl) {
        JSONObject playerConfig = currentPlayerConfig;
        try {
            switch (playerType) {
                case 0:
                    playerConfig.put("pl", 0);
                    playerConfig.put("auto", 0);
                    break;
                case 1:
                    playerConfig.put("pl", 1);
                    playerConfig.put("ijk", "硬解码");
                    playerConfig.put("auto", 0);
                    break;
                case 2:
                    playerConfig.put("pl", 1);
                    playerConfig.put("ijk", "软解码");
                    playerConfig.put("auto", 0);
                    break;
                case 3:
                    playerConfig.put("pl", 2);
                    playerConfig.put("exo", "硬解码");
                    playerConfig.put("auto", 0);
                    break;
                case 4:
                    playerConfig.put("pl", 2);
                    playerConfig.put("exo", "软解码");
                    playerConfig.put("auto", 0);
                    break;
                case 5:
                    playerConfig.put("pl", 4);
                    playerConfig.put("mpv", "硬解码");
                    playerConfig.put("auto", 0);
                    break;
                case 6:
                    playerConfig.put("pl", 4);
                    playerConfig.put("mpv", "软解码");
                    playerConfig.put("auto", 0);
                    break;
                case 7:
                    playerConfig.put("pl", 2);
                    playerConfig.put("exo", "硬解码");
                    playerConfig.put("auto", 1);
                    break;
            }
        } catch (JSONException e) {
            e.printStackTrace();
        }
        PlayerHelper.updateCfg(videoView, playerConfig);

        if (channelName == null || !decodeMemoryOn()) {
            // 无频道（还没配地址）、或解码记忆关闭时改的是默认：写回全局键（init 的默认值正来自这些键），并同步内存默认
            try {
                Hawk.put(HawkConfig.LIVE_PLAYER_TYPE, playerConfig.getInt("pl"));
                Hawk.put(HawkConfig.IJK_CODEC, playerConfig.optString("ijk", "软解码"));
                Hawk.put(HawkConfig.EXO_DECODE, playerConfig.optString("exo", "硬解码"));
                Hawk.put(HawkConfig.MPV_DECODE, playerConfig.optString("mpv", "硬解码"));
                defaultPlayerConfig.put("pl", playerConfig.getInt("pl"));
                defaultPlayerConfig.put("ijk", playerConfig.optString("ijk", "软解码"));
                defaultPlayerConfig.put("exo", playerConfig.optString("exo", "硬解码"));
                defaultPlayerConfig.put("mpv", playerConfig.optString("mpv", "硬解码"));
                defaultPlayerConfig.put("auto", playerConfig.optInt("auto", 0));
            } catch (JSONException e) {
                e.printStackTrace();
            }
        } else if (playerConfig.toString().equals(defaultPlayerConfig.toString())) {
            Hawk.delete(memoryKey(channelName, sourceUrl));
        } else {
            Hawk.put(memoryKey(channelName, sourceUrl), playerConfig);
        }

        currentPlayerConfig = playerConfig;
    }

    /**
     * 自动解码：当前为 EXO 硬解且播放出错时，切到 EXO 软解重试一次。
     * 切过之后 exo 已是软解码，本方法返回 false，不会循环触发。
     * 只改内存中的当前配置，不落盘——下次进这个频道仍从硬解开始。
     */
    public boolean tryAutoDecodeFallback(VideoView videoView) {
        try {
            if (currentPlayerConfig == null || currentPlayerConfig.optInt("auto", 0) != 1) return false;
            if (currentPlayerConfig.optInt("pl", 0) != 2) return false;
            if (!"硬解码".equals(currentPlayerConfig.optString("exo", "硬解码"))) return false;
            currentPlayerConfig.put("exo", "软解码");
            PlayerHelper.updateCfg(videoView, currentPlayerConfig);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public int getLiveRenderType() {
        return Hawk.get(HawkConfig.PLAY_RENDER, 0);
    }

    public void changeLiveRenderType(VideoView videoView, int renderType) {
        Hawk.put(HawkConfig.PLAY_RENDER, renderType);
        try {
            defaultPlayerConfig.put("pr", renderType);
            if (currentPlayerConfig != null) currentPlayerConfig.put("pr", renderType);
        } catch (JSONException e) {
            e.printStackTrace();
        }
        PlayerHelper.updateCfg(videoView, currentPlayerConfig != null ? currentPlayerConfig : defaultPlayerConfig);
    }

    public void changeLivePlayerScale(@NonNull VideoView videoView, int playerScale, String channelName, String sourceUrl){
        videoView.setScreenScaleType(playerScale);

        JSONObject playerConfig = currentPlayerConfig;
        try {
            playerConfig.put("sc", playerScale);
        } catch (JSONException e) {
            e.printStackTrace();
        }
        if (channelName == null || !decodeMemoryOn()) {
            // 无频道、或解码记忆关闭时改默认比例（init 的默认值来自 PLAY_SCALE）
            Hawk.put(HawkConfig.PLAY_SCALE, playerScale);
            try {
                defaultPlayerConfig.put("sc", playerScale);
            } catch (JSONException e) {
                e.printStackTrace();
            }
        } else if (playerConfig.toString().equals(defaultPlayerConfig.toString())) {
            Hawk.delete(memoryKey(channelName, sourceUrl));
        } else {
            Hawk.put(memoryKey(channelName, sourceUrl), playerConfig);
        }

        currentPlayerConfig = playerConfig;
    }
}