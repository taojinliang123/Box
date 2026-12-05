package com.github.tvbox.osc.util;

import com.orhanobut.hawk.Hawk;

/**
 * @author pj567
 * @date :2020/12/23
 * @description:
 */
public class HawkConfig {
    public static final String PUSH_TO_ADDR = "push_to_addr"; // 推送到地址的IP
    public static final String PUSH_TO_PORT = "push_to_port"; // 推送到地址的端口
    // URL Configurations
    public static final String API_URL = "api_url";
    public static final String API_HISTORY = "api_history";
    public static final String LIVE_URL = "live_url";
    public static final String LIVE_HISTORY = "live_history";
    public static final String EPG_URL = "epg_url";
    public static final String EPG_HISTORY = "epg_history";
    public static final String PROXY_SERVER = "proxy_server";
    // Settings
    public static final String DEBUG_OPEN = "debug_open";
    public static final String HOME_API = "home_api";
    public static final String HOME_REC = "home_rec";                    // 0 豆瓣 1 推荐 2 历史
    public static final String HOME_REC_STYLE = "home_rec_style";        // true=Grid, false=Line
    public static final String HOME_NUM = "home_num";                    // No. of History
    public static final String HOME_SHOW_SOURCE = "show_source";
    public static final String HOME_LOCALE = "language";                 // 0 中文 1 英文
    public static final String HOME_SEARCH_POSITION = "search_position"; // true=Up, false=Down
    public static final String HOME_MENU_POSITION = "menu_position";     // true=Up, false=Down
	public static final String HOME_DEFAULT_SHOW = "home_default_show";  //启动时直接进直播的开关

    // Player Settings
    public static final String SHOW_PREVIEW = "show_preview";
    public static final String IJK_CODEC = "ijk_codec";
    public static final String EXO_DECODE = "exo_decode"; // 硬解码 / 软解码
    public static final String MPV_DECODE = "mpv_decode"; // 硬解码 / 软解码
    public static final String MPV_HWDEC = "mpv_hwdec"; // MPV设置：硬解模式 mediacodec-copy / mediacodec / no
    public static final String MPV_BEST_PROBE = "mpv_best_probe"; // MPV设置：最优探测（缩小探测体积/时长，起播更快）
    public static final String MPV_AUDIO_SOFT = "mpv_audio_soft"; // MPV设置：音频软解（ad=lavc）
    public static final String MPV_AUDIO_PASSTHROUGH = "mpv_audio_passthrough"; // MPV设置：音频直通（audio-spdif）
    public static final String MPV_DOLBY = "mpv_dolby"; // MPV设置：杜比音效（dynaudnorm 动态均衡）
    public static final String MPV_CONF = "mpv_conf"; // MPV设置：自定义 mpv.conf 文本（每行 key=value，建核时最后应用）
    public static final String MPV_VO = "mpv_vo"; // MPV设置：渲染 gpu / gpu-next
    public static final String MPV_GPU_API = "mpv_gpu_api"; // MPV设置：图形API opengl / vulkan
    public static final String MPV_DEINTERLACE = "mpv_deinterlace"; // MPV设置：去隔行
    public static final String MPV_CACHE_MB = "mpv_cache_mb"; // MPV设置：缓存大小 MB，0=关
    public static final String LIVE_PLAYBACK_TYPE = "live_playback_type"; // 回放设置：0=重载时移URL 1=播放器SeekTo
    public static final String LIVE_SHIFT_END_MODE = "live_shift_end_mode"; // 时移设置：0=时移结束续播 1=结束返回直播
    public static final String LIVE_HIDE_EPG = "live_hide_epg"; // 显示设置：关闭EPG（底部节目信息）
    public static final String LIVE_LIST_LOGO = "live_list_logo"; // 显示设置：列表图标（频道列表台标）
    public static final String LIVE_PLAYBACK_BADGE = "live_playback_badge"; // 显示设置：回看/时移标识（播放中角标）
    public static final String LIVE_RECONNECT = "live_reconnect"; // 断线重连档位 0关 1-5=1s/3s/5s/10s/20s
    public static final String LIVE_SPEED_INDEX = "live_speed_index"; // 直播倍速档位下标
    public static final String LIVE_TIME_SHIFT = "live_time_shift"; // 时移回看开关
    public static final String LIVE_RTSP_TCP = "live_rtsp_tcp"; // RTSP 通道 true=TCP false=UDP
    public static final String LIVE_TRACK_MEMORY = "live_track_memory";
    public static final String LIVE_DECODE_MEMORY = "live_decode_memory"; // 解码记忆开关（按 频道名+源地址 记解码配置） // 轨道记忆开关（按频道地址记音轨）
    public static final String LIVE_TRACK_MEMORY_MAP = "live_track_memory_map"; // 频道地址 -> 音轨 trackId
    public static final String LIVE_QUICK_EXIT = "live_quick_exit"; // 快速退出（返回键一次退出，不用连按两次）
    public static final String LIVE_BOOT_START = "live_boot_start"; // 开机自启
    public static final String LIVE_HIDE_LOGO = "live_hide_logo"; // 隐藏台标（底部信息栏）
    public static final String LIVE_HIDE_NUMBER = "live_hide_number"; // 隐藏频道编号
    public static final String LIVE_INFO_STYLE = "live_info_style"; // 信息面板风格 0标准 1简洁 2详细
    public static final String LIVE_TEXT_SIZE = "live_text_size"; // 频道列表文字大小偏移 -6..6
    public static final String LIVE_LOCAL_VIDEO = "live_local_video"; // 本地视频（videoFile 文件夹）
    public static final String LIVE_LOCAL_MUSIC = "live_local_music"; // 本地音乐（musicFile 文件夹）
    public static final String LIVE_AUDIO_WALLPAPER = "live_audio_wallpaper"; // 音频壁纸（纯音频频道显示壁纸代替黑屏）
    public static final String LIVE_SCREENSAVER = "live_screensaver"; // 屏保 0关 1动态 2静态（3 分钟无操作）
    public static final String LIVE_AI_SUBTITLE = "live_ai_subtitle"; // AI 字幕开关
    public static final String LIVE_AI_TRANSLATE = "live_ai_translate"; // AI 字幕翻译成中文
    public static final String SHELL_DEFAULTS_APPLIED = "shell_defaults_applied"; // 壳配置默认值已应用
    public static final String PLAY_TYPE = "play_type";     //0 系统 1 ijk 2 exo 10 MXPlayer
    public static final String PLAY_RENDER = "play_render"; //0 texture 2
    public static final String PLAY_SCALE = "play_scale";   //
    public static final String PLAY_TIME_STEP = "play_time_step";
    public static final String PIC_IN_PIC = "pic_in_pic";   // true = on, false = off
    public static final String VIDEO_PURIFY = "video_purify";
    public static final String IJK_CACHE_PLAY = "ijk_cache_play";

    public static final String EXO_RENDERER = "exo_renderer";
    public static final String EXO_RENDERER_MODE = "exo_renderer_mode";
    public static final String VOD_PLAYER_PREFERRED = "vod_player_preferred";


    // Other Settings
    public static final String DOH_URL = "doh_url";         // DNS
    public static final String DEFAULT_PARSE = "parse_default";
    public static final String PARSE_WEBVIEW = "parse_webview"; // true 系统 false xwalk
    public static final String SEARCH_VIEW = "search_view";     // 0 列表 1 缩略图
    public static final String SOURCES_FOR_SEARCH = "checked_sources_for_search";
    public static final String STORAGE_DRIVE_SORT = "storage_drive_sort";
    public static final String SUBTITLE_TEXT_SIZE = "subtitle_text_size";
    public static final String SUBTITLE_TEXT_STYLE = "subtitle_text_style";
    public static final String SUBTITLE_TIME_DELAY = "subtitle_time_delay";
    public static final String THEME_SELECT = "theme_select";
    public static final String BACKGROUND_PLAY_TYPE = "background_play_type";
    public static final String FAST_SEARCH_MODE = "fast_search_mode";
    public static final String SCREEN_DISPLAY = "screen_display";
    public static final String SEARCH_FILTER_KEY = "search_filter_key";

    // Live Settings
    public static final String LIVE_CHANNEL = "last_live_channel_name";
    public static final String LIVE_CHANNEL_GROUP = "last_live_channel_group_name";
    public static final String LIVE_CHANNEL_REVERSE = "live_channel_reverse";
    public static final String LIVE_CROSS_GROUP = "live_cross_group";
    public static final String LIVE_CONNECT_TIMEOUT = "live_connect_timeout";
    public static final String LIVE_SHOW_NET_SPEED = "live_show_net_speed";
    public static final String LIVE_SHOW_TIME = "live_show_time";
    public static final String LIVE_SKIP_PASSWORD = "live_skip_password";
    public static final String LIVE_PLAYER_TYPE = "live_player_type"; // 0 系统 1 ijk 2 exo

    public static boolean isDebug() {
        return Hawk.get(DEBUG_OPEN, false);
    }
    public static boolean hotVodDelete;
}
