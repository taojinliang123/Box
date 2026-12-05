package com.github.tvbox.osc.ui.activity;

import static xyz.doikki.videoplayer.util.PlayerUtils.stringForTimeVod;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.util.Base64;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.engine.DiskCacheStrategy;
import com.bumptech.glide.request.RequestOptions;
import com.chad.library.adapter.base.BaseQuickAdapter;
import com.github.tvbox.osc.R;
import com.github.tvbox.osc.api.ApiConfig;
import com.github.tvbox.osc.base.App;
import com.github.tvbox.osc.base.BaseActivity;
import com.github.tvbox.osc.bean.Epginfo;
import com.github.tvbox.osc.bean.LiveChannelGroup;
import com.github.tvbox.osc.bean.LiveChannelItem;
import com.github.tvbox.osc.bean.LiveEpgDate;
import com.github.tvbox.osc.bean.LivePlayerManager;
import com.github.tvbox.osc.bean.LiveSettingGroup;
import com.github.tvbox.osc.bean.LiveSettingItem;
import com.github.tvbox.osc.event.RefreshEvent;
import com.github.tvbox.osc.player.EXOmPlayer;
import com.github.tvbox.osc.player.IjkmPlayer;
import com.github.tvbox.osc.player.MpvPlayer;
import com.github.tvbox.osc.player.TrackInfo;
import com.github.tvbox.osc.player.TrackInfoBean;
import androidx.core.app.NotificationCompat;
import androidx.core.content.ContextCompat;

import com.github.tvbox.osc.player.controller.LiveController;
import com.github.tvbox.osc.asr.AsrModelManager;
import com.github.tvbox.osc.asr.LiveAsrEngine;
import com.github.tvbox.osc.record.LiveRecordService;
import com.github.tvbox.osc.util.LiveSniffer;
import com.github.tvbox.osc.ui.dialog.LiveQuickMenuDialog;
import com.github.tvbox.osc.ui.dialog.LiveSearchDialog;
import com.github.tvbox.osc.ui.dialog.LiveInfoDialog;
import com.github.tvbox.osc.ui.dialog.LiveOptionDialog;
import com.github.tvbox.osc.util.OpLog;
import com.github.tvbox.osc.ui.dialog.LiveExitDialog;
import com.github.tvbox.osc.ui.dialog.LiveApiDialog;
import com.github.tvbox.osc.ui.adapter.ApiHistoryDialogAdapter;
import com.github.tvbox.osc.ui.adapter.LiveChannelGroupAdapter;
import com.github.tvbox.osc.ui.adapter.LiveChannelItemAdapter;
import com.github.tvbox.osc.ui.adapter.LiveEpgAdapter;
import com.github.tvbox.osc.ui.adapter.LiveEpgDateAdapter;
import com.github.tvbox.osc.ui.adapter.LiveSettingGroupAdapter;
import com.github.tvbox.osc.ui.adapter.LiveSettingItemAdapter;
import com.github.tvbox.osc.ui.dialog.ApiHistoryDialog;
import com.github.tvbox.osc.ui.dialog.LivePasswordDialog;
import com.github.tvbox.osc.util.EpgText;
import com.github.tvbox.osc.util.EpgUtil;
import com.github.tvbox.osc.util.EpgXmltv;
import com.github.tvbox.osc.util.FastClickCheckUtil;
import com.github.tvbox.osc.util.BackupUtil;
import com.github.tvbox.osc.util.HawkConfig;
import com.github.tvbox.osc.util.HawkUtils;
import com.github.tvbox.osc.util.JavaUtil;
import com.github.tvbox.osc.util.live.TxtSubscribe;
import com.google.gson.JsonArray;
import com.lzy.okgo.OkGo;
import com.lzy.okgo.callback.AbsCallback;
import com.lzy.okgo.callback.StringCallback;
import com.lzy.okgo.model.Response;
import com.orhanobut.hawk.Hawk;
import com.owen.tvrecyclerview.widget.TvRecyclerView;
import com.owen.tvrecyclerview.widget.V7LinearLayoutManager;

import org.apache.commons.lang3.StringUtils;
import org.greenrobot.eventbus.EventBus;
import org.greenrobot.eventbus.Subscribe;
import org.greenrobot.eventbus.ThreadMode;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.net.URLEncoder;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Date;
import java.util.Hashtable;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.HashMap;
import java.util.Iterator;
import java.util.TimeZone;

import kotlin.Pair;
import xyz.doikki.videoplayer.player.AbstractPlayer;
import xyz.doikki.videoplayer.player.AndroidMediaPlayer;
import xyz.doikki.videoplayer.player.VideoView;
import xyz.doikki.videoplayer.util.PlayerUtils;

/**
 * @author pj567
 * @date :2021/1/12
 * @description:
 */
public class LivePlayActivity extends BaseActivity {

    // Main View
    private VideoView mVideoView;
    private LiveController controller;

    // Left Channel View
    private LinearLayout tvLeftChannelListLayout;
    private TvRecyclerView mGroupGridView;
    private LinearLayout mDivLeft;
    private TvRecyclerView mChannelGridView;
    private LinearLayout mDivRight;
    private LinearLayout mGroupEPG;
    private TvRecyclerView mEpgDateGridView;
    private TvRecyclerView mEpgInfoGridView;
    // Left Channel View - Variables
    private LiveChannelGroupAdapter liveChannelGroupAdapter;
    private LiveChannelItemAdapter liveChannelItemAdapter;
    private final List<LiveChannelGroup> liveChannelGroupList = new ArrayList<>();
    private final List<LiveSettingGroup> liveSettingGroupList = new ArrayList<>();
    public static int currentChannelGroupIndex = 0;
    private int currentLiveChannelIndex = -1;
    private LiveChannelItem currentLiveChannelItem = null;

    // 遥控器数字键输入的要切换的频道号码
    private int selectedChannelNumber = 0;
    private TextView tvSelectedChannel;

    // Right Channel View
    private LinearLayout tvRightSettingLayout;
    private TvRecyclerView mSettingGroupView;
    private TvRecyclerView mSettingItemView;
    // Right Channel View - Variables
    private LiveSettingGroupAdapter liveSettingGroupAdapter;
    private LiveSettingItemAdapter liveSettingItemAdapter;
    private final LivePlayerManager livePlayerManager = new LivePlayerManager();
    private final ArrayList<Integer> channelGroupPasswordConfirmed = new ArrayList<>();
    private int currentLiveChangeSourceTimes = 0;

    // Bottom Channel View
    private LinearLayout tvBottomLayout;
    private ImageView tv_logo;
    private android.widget.FrameLayout fl_logo_tile;
    private TextView tv_logo_char;
    private android.widget.LinearLayout ll_line1;
    private View audioWallpaper;
    private View screensaverView;
    private android.widget.ImageView exitImageView;
    private boolean exitImageShown = false;
    private TextView tv_ai_caption;
    private TextView tv_playback_badge;
    private LiveSniffer liveSniffer;
    private String currentPlayUrl = "";
    private java.util.Map<String, String> currentPlayHeaders;
    private String currentIpVer = "";
    private LiveAsrEngine asrEngine;
    private boolean asrOn = false;
    private final Runnable mHideCaptionRun = new Runnable() {
        @Override
        public void run() {
            if (tv_ai_caption != null) tv_ai_caption.setVisibility(View.GONE);
        }
    };
    private View ssCard;
    private TextView tv_ss_clock;
    private TextView tv_ss_name;
    private TextView tv_wallpaper_name;
    private android.widget.LinearLayout ll_line3;
    private TextView tv_sys_time;
    private TextView tv_size;
    private TextView tv_source;
    // Bottom Channel View - Line 1 / 2 / 3
    private TextView tv_channelname;
    private TextView tv_channelnum;
    private TextView tv_curr_name;
    private TextView tv_curr_time;
    private TextView tv_next_name;
    private TextView tv_next_time;
    private TextView tv_remain;
    private android.widget.LinearLayout ll_chips;
    private TextView tv_chip_shift;
    private TextView tv_chip_fps;
    private TextView tv_chip_audio;
    private TextView tv_chip_ip;
    private android.widget.LinearLayout ll_prog;
    private View v_prog_fill;
    private View v_prog_rest;
    private long curProgStartMs = 0;
    private long curProgEndMs = 0;
    // Bottom Channel View - Variables
    private LiveEpgDateAdapter epgDateAdapter;
    private LiveEpgAdapter epgListAdapter;

    // Misc Variables
    public String epgStringAddress = "";
    SimpleDateFormat timeFormat = new SimpleDateFormat("yyyy-MM-dd");
    private final Handler mHandler = new Handler();
    private static LiveChannelItem channel_Name = null;
    private static final Hashtable hsEpg = new Hashtable();
    private TextView tvTime;
    private TextView tvNetSpeed;

    // Seek Bar
    boolean mIsDragging;
    LinearLayout llSeekBar;
    TextView mCurrentTime;
    SeekBar mSeekBar;
    TextView mTotalTime;
    boolean isVOD = false;

    // center BACK button
    LinearLayout mBack;

    private boolean isSHIYI = false;
    private boolean isTvodShift = false; // TVOD 时移模式（PLTV 源换 TVOD+playseek 长窗口，区别于回看 isSHIYI）
    private long tvodStartMs = 0; // TVOD 窗口起点（墙钟毫秒）
    private long pendingTvodSeekMs = -1; // TVOD 窗口顺延重载后要恢复的播放位置
    // TVOD 播完前预备（双播放器无缝续播）：第二个 VideoView 提前在下层备好延长窗口
    private VideoView preView;
    private boolean preReady = false;
    private long preResumePosMs = -1;
    private boolean preBufferDone = false;
    private long lastDurSample = -1;
    private int durSampleCount = 0;
    private boolean tvodLiveType = false;
    private long shiyiStartMs = 0; // 当前时移窗口起止（epoch 毫秒），供 SeekTo 回放与结束续播用
    private long shiyiEndMs = 0;
    private long lastLiveCompleteMs = 0; // 直播定长窗口播完的直接重拉防循环
    private int liveCompleteInRow = 0;
    private int lastShiyiPos = -1; // 时移边缘看门狗：上次采样位置
    private int shiyiStuckCount = 0; // 时移边缘看门狗：贴近结尾且位置不动的连续次数
    private static String shiyi_time;//时移时间
    // 断线重连：档位下标 -> 延迟毫秒（0=关）
    private static final long[] LIVE_RECONNECT_DELAYS = {0, 1000, 3000, 5000, 10000, 20000};
    private int liveReconnectAttempts = 0;
    // 播放倍速档位（与设置面板「播放倍速」名单顺序一致）
    static final float[] LIVE_SPEEDS = {1.0f, 1.25f, 1.5f, 2.0f, 2.5f, 3.0f, 0.5f};
    // 当前频道可用的音轨（打开设置面板时刷新，供「音轨」组点选）
    private List<TrackInfoBean> currentAudioTracks = new ArrayList<>();

    private HashMap<String, String> setPlayHeaders(String url) {
        HashMap<String, String> header = new HashMap();
        try {
            boolean matchTo = false;
            JSONArray livePlayHeaders = new JSONArray(ApiConfig.get().getLivePlayHeaders().toString());
            for (int i = 0; i < livePlayHeaders.length(); i++) {
                JSONObject headerObj = livePlayHeaders.getJSONObject(i);
                JSONArray flags = headerObj.getJSONArray("flag");
                JSONObject headerData = headerObj.getJSONObject("header");
                for (int j = 0; j < flags.length(); j++) {
                    String flag = flags.getString(j);
                    if (url.contains(flag)) {
                        matchTo = true;
                        break;
                    }
                }
                if (matchTo) {
                    Iterator<String> keys = headerData.keys();
                    while (keys.hasNext()) {
                        String key = keys.next();
                        String value = headerData.getString(key);
                        header.put(key, value);
                    }
                    break;
                }
            }
            if (!matchTo) {
                header.put("User-Agent", "Lavf/59.27.100");
            }
        } catch (Exception e) {
            header.put("User-Agent", "Lavf/59.27.100");
        }
        return header;
    }

    @Override
    protected int getLayoutResID() {
        return R.layout.activity_live_play;
    }

    @Override
    protected void init() {

        // takagen99 : Hide only when video playing
        hideSystemUI(false);

        // Getting EPG Address
        epgStringAddress = Hawk.get(HawkConfig.EPG_URL, "");
        if (StringUtils.isBlank(epgStringAddress)) {
            epgStringAddress = "https://epg.112114.xyz/";
//            Hawk.put(HawkConfig.EPG_URL, epgStringAddress);
        }
        // http://epg.aishangtv.top/live_proxy_epg_bc.php
        // http://diyp.112114.xyz/

        EventBus.getDefault().register(this);
        setLoadSir(findViewById(R.id.live_root));
        mVideoView = findViewById(R.id.mVideoView);

        tvSelectedChannel = findViewById(R.id.tv_selected_channel);
        tv_size = findViewById(R.id.tv_size);                 // Resolution
        tv_source = findViewById(R.id.tv_source);             // Source/Total Source
        tv_sys_time = findViewById(R.id.tv_sys_time);         // System Time

        // VOD SeekBar
        llSeekBar = findViewById(R.id.ll_seekbar);
        mCurrentTime = findViewById(R.id.curr_time);
        mSeekBar = findViewById(R.id.seekBar);
        mTotalTime = findViewById(R.id.total_time);

        // Center Back Button
        mBack = findViewById(R.id.tvBackButton);
        mBack.setVisibility(View.INVISIBLE);

        // Bottom Info
        tvBottomLayout = findViewById(R.id.tvBottomLayout);
        tvBottomLayout.setVisibility(View.INVISIBLE);
        tv_channelname = findViewById(R.id.tv_channel_name);  //底部名称
        tv_channelnum = findViewById(R.id.tv_channel_number); //底部数字
        tv_logo = findViewById(R.id.tv_logo);
        fl_logo_tile = findViewById(R.id.fl_logo_tile);
        tv_logo_char = findViewById(R.id.tv_logo_char);
        ll_line1 = findViewById(R.id.ll_line1);
        audioWallpaper = findViewById(R.id.audioWallpaper);
        screensaverView = findViewById(R.id.screensaverView);
        exitImageView = findViewById(R.id.exitImageView);
        tv_ai_caption = findViewById(R.id.tv_ai_caption);
        tv_playback_badge = findViewById(R.id.tv_playback_badge);
        ssCard = findViewById(R.id.ssCard);
        tv_ss_clock = findViewById(R.id.tv_ss_clock);
        tv_ss_name = findViewById(R.id.tv_ss_name);
        tv_wallpaper_name = findViewById(R.id.tv_wallpaper_name);
        ll_line3 = findViewById(R.id.ll_line3);
        tv_curr_time = findViewById(R.id.tv_current_program_time);
        tv_curr_name = findViewById(R.id.tv_current_program_name);
        tv_next_time = findViewById(R.id.tv_next_program_time);
        tv_remain = findViewById(R.id.tv_remain);
        ll_chips = findViewById(R.id.ll_chips);
        tv_chip_shift = findViewById(R.id.tv_chip_shift);
        tv_chip_fps = findViewById(R.id.tv_chip_fps);
        tv_chip_audio = findViewById(R.id.tv_chip_audio);
        tv_chip_ip = findViewById(R.id.tv_chip_ip);
        ll_prog = findViewById(R.id.ll_prog);
        v_prog_fill = findViewById(R.id.v_prog_fill);
        v_prog_rest = findViewById(R.id.v_prog_rest);
        tv_next_name = findViewById(R.id.tv_next_program_name);

        // EPG Info
        mGroupEPG = findViewById(R.id.mGroupEPG);
        mDivRight = findViewById(R.id.mDivRight);
        mDivLeft = findViewById(R.id.mDivLeft);
        mEpgDateGridView = findViewById(R.id.mEpgDateGridView);
        mEpgInfoGridView = findViewById(R.id.mEpgInfoGridView);

        // Left Layout
        tvLeftChannelListLayout = findViewById(R.id.tvLeftChannelListLayout);
        mGroupGridView = findViewById(R.id.mGroupGridView);
        mChannelGridView = findViewById(R.id.mChannelGridView);

        // Right Layout
        tvRightSettingLayout = findViewById(R.id.tvRightSettingLayout);
        mSettingGroupView = findViewById(R.id.mSettingGroupView);
        mSettingItemView = findViewById(R.id.mSettingItemView);

        // Not in Used
        tvTime = findViewById(R.id.tvTime);
        tvNetSpeed = findViewById(R.id.tvNetSpeed);

        // Initialization
        initEpgDateView();
        initEpgListView();
        initVideoView();
        initChannelGroupView();
        initLiveChannelView();
        initSettingGroupView();
        initSettingItemView();
        initLiveChannelList();
        initLiveSettingGroupList();

        // takagen99 : Add SeekBar for VOD
        mSeekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (!fromUser) {
                    return;
                }
                mHandler.removeCallbacks(mHideChannelInfoRun);
                mHandler.postDelayed(mHideChannelInfoRun, 6000);

                if (is24hShiftBar()) {
                    if (mCurrentTime != null)
                        mCurrentTime.setText(hmsText(System.currentTimeMillis() - 86400000L + progress * 1000L));
                    return;
                }
                long duration = mVideoView.getDuration();
                long newPosition = (duration * progress) / seekBar.getMax();
                if (mCurrentTime != null)
                    mCurrentTime.setText(isShiftSeekMode() ? shiftTimeText(newPosition, duration) : stringForTimeVod((int) newPosition));
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
                mIsDragging = true;
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
                mIsDragging = false;
                if (is24hShiftBar()) {
                    commitShiftMoment(System.currentTimeMillis() - 86400000L + seekBar.getProgress() * 1000L);
                    return;
                }
                long duration = mVideoView.getDuration();
                long newPosition = (duration * seekBar.getProgress()) / seekBar.getMax();
                mVideoView.seekTo((int) newPosition);
            }
        });
        mSeekBar.setOnKeyListener(new View.OnKeyListener() {
            @Override
            public boolean onKey(View arg0, int keycode, KeyEvent event) {

                if (event.getAction() == KeyEvent.ACTION_DOWN) {
                    if (keycode == KeyEvent.KEYCODE_DPAD_LEFT || keycode == KeyEvent.KEYCODE_DPAD_RIGHT) {
                        mIsDragging = true;
                    }
                } else if (event.getAction() == KeyEvent.ACTION_UP) {
                    mIsDragging = false;
                    if (is24hShiftBar()) {
                        commitShiftMoment(System.currentTimeMillis() - 86400000L + mSeekBar.getProgress() * 1000L);
                    } else {
                        long duration = mVideoView.getDuration();
                        long newPosition = (duration * mSeekBar.getProgress()) / mSeekBar.getMax();
                        mVideoView.seekTo((int) newPosition);
                    }
                }
                return false;
            }
        });
        // Button: BACK click to go back to previous page -------------------
        mBack.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                finish();
            }
        });
    }

    boolean PiPON = Hawk.get(HawkConfig.BACKGROUND_PLAY_TYPE, 0) == 2;

    // 用户每次操作（遥控光标移动、按键、触摸）都回调到这里：菜单/列表开着时重新计 10 秒
    @Override
    public void onUserInteraction() {
        super.onUserInteraction();
        resetOverlayHideTimers();
    }

    // takagen99 : Enter PIP if supported
    @Override
    public void onUserLeaveHint() {
        if (supportsPiPMode() && PiPON) {
            // Hide controls when entering PIP
            mHandler.post(mHideChannelListRun);
            mHandler.post(mHideChannelInfoRun);
            mHandler.post(mHideSettingLayoutRun);
            enterPictureInPictureMode();
        }
    }

    @Override
    public void onBackPressed() {
        if (tvLeftChannelListLayout.getVisibility() == View.VISIBLE) {
            mHandler.removeCallbacks(mHideChannelListRun);
            mHandler.post(mHideChannelListRun);
        } else if (tvRightSettingLayout.getVisibility() == View.VISIBLE) {
            mHandler.removeCallbacks(mHideSettingLayoutRun);
            mHandler.post(mHideSettingLayoutRun);
        } else if (tvBottomLayout.getVisibility() == View.VISIBLE) {
            mHandler.removeCallbacks(mHideChannelInfoRun);
            mHandler.post(mHideChannelInfoRun);
        } else if (isSHIYI || isTimeshiftBehind()) {
            // 时移/回看状态下按返回：先回直播，不退出（面板打开时仍先关面板）
            mExitTime = 0;
            returnToLive();
        } else if (Hawk.get(HawkConfig.LIVE_QUICK_EXIT, false)) {
            // 快速退出（酷9）：2 秒内连按两次返回才退出，第一次只提示、不提前清理
            if (System.currentTimeMillis() - mExitTime >= 2000) {
                mExitTime = System.currentTimeMillis();
                Toast.makeText(mContext, getString(R.string.hm_exit_live), Toast.LENGTH_SHORT).show();
                return;
            }
            doExit();
        } else {
            // 非快速退出（酷9）：弹退出对话框（休息一会/设置选项），返回键关窗
            showExitDialog();
        }
    }

    private long mExitTime = 0;

    // 真正退出前的清理（摘掉定时刷新）+ 走 exit()（含壳配置退出图）
    private void doExit() {
        mHandler.removeCallbacks(mConnectTimeoutChangeSourceRun);
        mHandler.removeCallbacks(mUpdateNetSpeedRun);
        mHandler.removeCallbacks(mUpdateTimeRun);
        mHandler.removeCallbacks(tv_sys_timeRunnable);
        exit();
    }

    // 非快速退出的退出对话框（酷9 样式）
    private void showExitDialog() {
        new LiveExitDialog(this, new LiveExitDialog.OnExitListener() {
            @Override
            public void onRest() {
                doExit();
            }

            @Override
            public void onSettings() {
                // 改开菜单键的直播设置面板（原为 TVBox 全局设置页，用户要求）
                showSettingGroup();
            }
        }).show();
    }

    private void exit() {
        // 壳配置退出图：先全屏展示约 1.2 秒再走原退出流程
        String exitPng = com.github.tvbox.osc.util.ShellConfig.exitPng();
        if (!exitImageShown && !exitPng.isEmpty() && exitImageView != null) {
            exitImageShown = true;
            com.github.tvbox.osc.util.ShellConfig.loadImage(this, exitPng, exitImageView);
            exitImageView.setVisibility(View.VISIBLE);
            mHandler.postDelayed(new Runnable() {
                @Override
                public void run() {
                    exit();
                }
            }, 1200);
            return;
        }
        if (exitImageView != null) exitImageView.setVisibility(View.GONE);
        super.onBackPressed();
    }

    private final Runnable mPlaySelectedChannel = new Runnable() {
        @Override
        public void run() {
            tvSelectedChannel.setVisibility(View.GONE);
            tvSelectedChannel.setText("");

            int grpIndx = 0;
            int chaIndx = 0;
            int getMin = 1;
            int getMax;
            for (int j = 0; j < 20; j++) {
                getMax = getMin + getLiveChannels(j).size() - 1;

                if (selectedChannelNumber >= getMin && selectedChannelNumber <= getMax) {
                    grpIndx = j;
                    chaIndx = selectedChannelNumber - getMin + 1;
                    break;
                } else {
                    getMin = getMax + 1;
                }
            }

            if (selectedChannelNumber > 0) {
                playChannel(grpIndx, chaIndx - 1, false);
            }
            selectedChannelNumber = 0;
        }
    };

    private void numericKeyDown(int digit) {
        selectedChannelNumber = selectedChannelNumber * 10 + digit;

        tvSelectedChannel.setText(Integer.toString(selectedChannelNumber));
        tvSelectedChannel.setVisibility(View.VISIBLE);

        mHandler.removeCallbacks(mPlaySelectedChannel);
        mHandler.postDelayed(mPlaySelectedChannel, 2000);
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (event.getAction() == KeyEvent.ACTION_DOWN) {
            int keyCode = event.getKeyCode();
            if (screensaverView != null && screensaverView.getVisibility() == View.VISIBLE) {
                hideScreensaver();
                resetScreensaverTimer();
                return true;
            }
            resetScreensaverTimer();
            if (keyCode == KeyEvent.KEYCODE_MENU) {
                // 短按开设置面板（抬起时触发），长按 600ms 开快捷菜单
                if (event.getRepeatCount() == 0) {
                    menuLongPressed = false;
                    mHandler.postDelayed(mShowQuickMenuRun, 600);
                }
            } else if (!isListOrSettingLayoutVisible()) {
                switch (keyCode) {
                    case KeyEvent.KEYCODE_DPAD_UP:
                        if (Hawk.get(HawkConfig.LIVE_CHANNEL_REVERSE, false))
                            playNext();
                        else
                            playPrevious();
                        break;
                    case KeyEvent.KEYCODE_DPAD_DOWN:
                        if (Hawk.get(HawkConfig.LIVE_CHANNEL_REVERSE, false))
                            playPrevious();
                        else
                            playNext();
                        break;
                    case KeyEvent.KEYCODE_DPAD_LEFT:
                        onKeySeek(-1, event.getRepeatCount());
                        break;
                    case KeyEvent.KEYCODE_DPAD_RIGHT:
                        onKeySeek(1, event.getRepeatCount());
                        break;
                    case KeyEvent.KEYCODE_DPAD_CENTER:
                    case KeyEvent.KEYCODE_ENTER:
                    case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE:
                        showChannelList();
                        break;
                    default:
                        if (keyCode >= KeyEvent.KEYCODE_0 && keyCode <= KeyEvent.KEYCODE_9) {
                            keyCode -= KeyEvent.KEYCODE_0;
                        } else if (keyCode >= KeyEvent.KEYCODE_NUMPAD_0 && keyCode <= KeyEvent.KEYCODE_NUMPAD_9) {
                            keyCode -= KeyEvent.KEYCODE_NUMPAD_0;
                        } else {
                            break;
                        }
                        numericKeyDown(keyCode);
                }
            }
        } else if (event.getAction() == KeyEvent.ACTION_UP) {
            if (event.getKeyCode() == KeyEvent.KEYCODE_DPAD_LEFT || event.getKeyCode() == KeyEvent.KEYCODE_DPAD_RIGHT) {
                commitKeyScrub();
            }
            if (event.getKeyCode() == KeyEvent.KEYCODE_MENU) {
                mHandler.removeCallbacks(mShowQuickMenuRun);
                if (!menuLongPressed) showSettingGroup();
                return true;
            }
        }
        return super.dispatchKeyEvent(event);
    }

    // takagen99 : Use onStopCalled to track close activity
    private boolean onStopCalled;

    @Override
    protected void onResume() {
        super.onResume();
        resetScreensaverTimer();
        cancelBackgroundNotification();
        if (mVideoView != null) {
            mVideoView.resume();
        }
    }

    @Override
    protected void onStop() {
        super.onStop();
        onStopCalled = true;
    }

    @Override
    protected void onPause() {
        hideScreensaver();
        super.onPause();
        if (mVideoView != null) {
            boolean backgroundPlay = Hawk.get(HawkConfig.BACKGROUND_PLAY_TYPE, 0) == 1;
            if (backgroundPlay && !isFinishing()) {
                // 后台播放（听电视）：不暂停，挂通知方便切回
                showBackgroundNotification();
            } else if (supportsPiPMode()) {
                if (isInPictureInPictureMode()) {
                    // Continue playback
                    mVideoView.resume();
                } else {
                    // Pause playback
                    mVideoView.pause();
                }
            } else {
                mVideoView.pause();
            }
        }
    }

    private static final int BG_NOTIFY_ID = 9001;
    private static final String BG_CHANNEL_ID = "live_background_play";

    private void showBackgroundNotification() {
        try {
            NotificationManager manager = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (manager == null) return;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                NotificationChannel channel = new NotificationChannel(BG_CHANNEL_ID, "后台播放", NotificationManager.IMPORTANCE_LOW);
                manager.createNotificationChannel(channel);
            }
            Intent intent = new Intent(this, LivePlayActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
            PendingIntent pending = PendingIntent.getActivity(this, 0, intent,
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.M ? PendingIntent.FLAG_IMMUTABLE : 0);
            String title = channel_Name != null ? channel_Name.getChannelName() : getString(R.string.app_name);
            NotificationCompat.Builder builder = new NotificationCompat.Builder(this, BG_CHANNEL_ID)
                    .setSmallIcon(android.R.drawable.ic_media_play)
                    .setContentTitle(title)
                    .setContentText("后台播放中，点击回到直播")
                    .setContentIntent(pending)
                    .setOngoing(true)
                    .setPriority(NotificationCompat.PRIORITY_LOW);
            manager.notify(BG_NOTIFY_ID, builder.build());
        } catch (Exception e) {
        }
    }

    private void cancelBackgroundNotification() {
        try {
            NotificationManager manager = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (manager != null) manager.cancel(BG_NOTIFY_ID);
        } catch (Exception e) {
        }
    }

    // takagen99 : PIP fix to close video when close window
    @Override
    public void onPictureInPictureModeChanged(boolean isInPictureInPictureMode) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode);
        if (supportsPiPMode()) {
            if (!isInPictureInPictureMode()) {
                // Closed playback
                if (onStopCalled) {
                    mVideoView.release();
                }
            }
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (asrEngine != null) asrEngine.stop();
        if (mVideoView != null) {
            mVideoView.release();
            mVideoView = null;
        }
    }

    private void showChannelList() {
        mBack.setVisibility(View.INVISIBLE);
        if (tvBottomLayout.getVisibility() == View.VISIBLE) {
            mHandler.removeCallbacks(mHideChannelInfoRun);
            mHandler.post(mHideChannelInfoRun);
        } else if (tvRightSettingLayout.getVisibility() == View.VISIBLE) {
            mHandler.removeCallbacks(mHideSettingLayoutRun);
            mHandler.post(mHideSettingLayoutRun);
        } else if (tvLeftChannelListLayout.getVisibility() == View.INVISIBLE & tvRightSettingLayout.getVisibility() == View.INVISIBLE) {
            //重新载入上一次状态
            liveChannelItemAdapter.setNewData(getLiveChannels(currentChannelGroupIndex));
            if (currentLiveChannelIndex > -1)
                mChannelGridView.scrollToPosition(currentLiveChannelIndex);
            mChannelGridView.setSelection(currentLiveChannelIndex);
            mGroupGridView.scrollToPosition(currentChannelGroupIndex);
            mGroupGridView.setSelection(currentChannelGroupIndex);
            mHandler.postDelayed(mFocusCurrentChannelAndShowChannelList, 200);
            mHandler.post(tv_sys_timeRunnable);
        } else {
            mBack.setVisibility(View.INVISIBLE);
            mHandler.removeCallbacks(mHideChannelListRun);
            mHandler.post(mHideChannelListRun);
            mHandler.removeCallbacks(tv_sys_timeRunnable);
        }
    }

    //频道列表
    public void divLoadEpgR(View view) {
        mGroupGridView.setVisibility(View.GONE);
        mEpgInfoGridView.setVisibility(View.VISIBLE);
        mGroupEPG.setVisibility(View.VISIBLE);
        mDivLeft.setVisibility(View.VISIBLE);
        mDivRight.setVisibility(View.GONE);
        tvLeftChannelListLayout.setVisibility(View.INVISIBLE);
        showChannelList();
    }

    public void divLoadEpgL(View view) {
        mGroupGridView.setVisibility(View.VISIBLE);
        mEpgInfoGridView.setVisibility(View.GONE);
        mGroupEPG.setVisibility(View.GONE);
        mDivLeft.setVisibility(View.GONE);
        mDivRight.setVisibility(View.VISIBLE);
        tvLeftChannelListLayout.setVisibility(View.INVISIBLE);
        showChannelList();
    }

    private final Runnable mFocusCurrentChannelAndShowChannelList = new Runnable() {
        @Override
        public void run() {
            if (mGroupGridView.isScrolling() || mChannelGridView.isScrolling() || mGroupGridView.isComputingLayout() || mChannelGridView.isComputingLayout()) {
                mHandler.postDelayed(this, 100);
            } else {
                liveChannelGroupAdapter.setSelectedGroupIndex(currentChannelGroupIndex);
                liveChannelItemAdapter.setSelectedChannelIndex(currentLiveChannelIndex);
                RecyclerView.ViewHolder holder = mChannelGridView.findViewHolderForAdapterPosition(currentLiveChannelIndex);
                if (holder != null)
                    holder.itemView.requestFocus();
                tvLeftChannelListLayout.setVisibility(View.VISIBLE);
                tvLeftChannelListLayout.setAlpha(0.0f);
                tvLeftChannelListLayout.setTranslationX(-tvLeftChannelListLayout.getWidth() / 2);
                tvLeftChannelListLayout.animate()
                        .translationX(0)
                        .alpha(1.0f)
                        .setDuration(250)
                        .setInterpolator(new DecelerateInterpolator())
                        .setListener(null);
                mHandler.removeCallbacks(mHideChannelListRun);
                mHandler.postDelayed(mHideChannelListRun, OVERLAY_HIDE_DELAY_MS);
                mHandler.postDelayed(mUpdateLayout, 255);   // Workaround Fix : SurfaceView
            }
        }
    };

    private final Runnable mUpdateLayout = new Runnable() {
        @Override
        public void run() {
            tvLeftChannelListLayout.requestLayout();
            tvRightSettingLayout.requestLayout();
        }
    };

    // 菜单/列表自动退出时间：10 秒无操作才收起；期间任何遥控操作都重新计时（见 onUserInteraction）
    private static final long OVERLAY_HIDE_DELAY_MS = 10000L;

    // 列表/设置面板可见时，把它们的自动隐藏重新排到 10 秒后
    private void resetOverlayHideTimers() {
        if (tvLeftChannelListLayout != null && tvLeftChannelListLayout.getVisibility() == View.VISIBLE) {
            mHandler.removeCallbacks(mHideChannelListRun);
            mHandler.postDelayed(mHideChannelListRun, OVERLAY_HIDE_DELAY_MS);
        }
        if (tvRightSettingLayout != null && tvRightSettingLayout.getVisibility() == View.VISIBLE) {
            mHandler.removeCallbacks(mHideSettingLayoutRun);
            mHandler.postDelayed(mHideSettingLayoutRun, OVERLAY_HIDE_DELAY_MS);
        }
    }

    private final Runnable mHideChannelListRun = new Runnable() {
        @Override
        public void run() {
            ViewGroup.MarginLayoutParams params = (ViewGroup.MarginLayoutParams) tvLeftChannelListLayout.getLayoutParams();
            if (tvLeftChannelListLayout.getVisibility() == View.VISIBLE) {
                tvLeftChannelListLayout.animate()
                        .translationX(-tvLeftChannelListLayout.getWidth() / 2)
                        .alpha(0.0f)
                        .setDuration(250)
                        .setInterpolator(new DecelerateInterpolator())
                        .setListener(new AnimatorListenerAdapter() {
                            @Override
                            public void onAnimationEnd(Animator animation) {
                                super.onAnimationEnd(animation);
                                tvLeftChannelListLayout.setVisibility(View.INVISIBLE);
                                tvLeftChannelListLayout.clearAnimation();
                            }
                        });
            }
        }
    };

    // 显示开关组：台标/频道号/信息面板风格（每次弹信息栏时按当前设置刷新）
    private void applyLiveDisplaySettings() {
        if (fl_logo_tile != null)
            fl_logo_tile.setVisibility(Hawk.get(HawkConfig.LIVE_HIDE_LOGO, false) ? View.GONE : View.VISIBLE);
        if (tv_channelnum != null)
            tv_channelnum.setVisibility(Hawk.get(HawkConfig.LIVE_HIDE_NUMBER, false) ? View.GONE : View.VISIBLE);
        int style = Hawk.get(HawkConfig.LIVE_INFO_STYLE, 0);
        if (ll_line1 != null) ll_line1.setVisibility(style == 1 ? View.GONE : View.VISIBLE);
        if (ll_line3 != null) ll_line3.setVisibility(style == 1 ? View.GONE : View.VISIBLE);
        if (ll_chips != null) ll_chips.setVisibility(style == 1 ? View.GONE : View.VISIBLE);
        refreshProgViews();
    }

    // 剩余播放 + 节目进度条（非简洁风格且有当前节目窗口时显示，默认标准档即显示）
    private void refreshProgViews() {
        int style = Hawk.get(HawkConfig.LIVE_INFO_STYLE, 0);
        boolean has = curProgStartMs > 0 && curProgEndMs > curProgStartMs;
        if (tv_remain != null) {
            if (style != 1 && has) {
                long remainMin = Math.max(0, (curProgEndMs - System.currentTimeMillis()) / 60000);
                tv_remain.setText("剩余播放：" + (remainMin >= 60 ? (remainMin / 60) + "小时" + (remainMin % 60) + "分钟" : remainMin + "分钟"));
                tv_remain.setVisibility(View.VISIBLE);
            } else {
                tv_remain.setVisibility(View.GONE);
            }
        }
        if (ll_prog != null) {
            if (style != 1 && has) {
                long total = curProgEndMs - curProgStartMs;
                int pct = (int) Math.max(0, Math.min(100, (System.currentTimeMillis() - curProgStartMs) * 100 / total));
                if (v_prog_fill != null) {
                    android.widget.LinearLayout.LayoutParams lp = (android.widget.LinearLayout.LayoutParams) v_prog_fill.getLayoutParams();
                    lp.weight = pct;
                    v_prog_fill.setLayoutParams(lp);
                }
                if (v_prog_rest != null) {
                    android.widget.LinearLayout.LayoutParams lp = (android.widget.LinearLayout.LayoutParams) v_prog_rest.getLayoutParams();
                    lp.weight = 100 - pct;
                    v_prog_rest.setLayoutParams(lp);
                }
                ll_prog.setVisibility(View.VISIBLE);
            } else {
                ll_prog.setVisibility(View.GONE);
            }
        }
    }

    // 信息栏标记行：可时移 / 帧率 / 声道 / IP 版本（取不到的自动隐藏）
    private void updateInfoChips() {
        if (tv_chip_fps == null) return;
        float fps = currentFps();
        if (fps > 0) {
            tv_chip_fps.setText(Math.round(fps) + "FPS");
            tv_chip_fps.setVisibility(View.VISIBLE);
        } else {
            tv_chip_fps.setVisibility(View.GONE);
        }
        int ch = currentAudioChannels();
        if (ch > 0) {
            tv_chip_audio.setText(channelsLabel(ch));
            tv_chip_audio.setVisibility(View.VISIBLE);
        } else {
            tv_chip_audio.setVisibility(View.GONE);
        }
        boolean shift = Hawk.get(HawkConfig.LIVE_TIME_SHIFT, true)
                && currentLiveChannelItem != null && currentLiveChannelItem.getinclude_back();
        tv_chip_shift.setText("可时移");
        tv_chip_shift.setVisibility(shift ? View.VISIBLE : View.GONE);
        if (currentIpVer != null && !currentIpVer.isEmpty()) {
            tv_chip_ip.setText(currentIpVer);
            tv_chip_ip.setVisibility(View.VISIBLE);
        } else {
            tv_chip_ip.setVisibility(View.GONE);
        }
    }

    private void showChannelInfo() {
        applyLiveDisplaySettings();
        updateInfoChips();
        // takagen99: Check if Touch Screen, show back button
        if (supportsTouch()) {
            mBack.setVisibility(View.VISIBLE);
        }

        if (tvBottomLayout.getVisibility() == View.GONE || tvBottomLayout.getVisibility() == View.INVISIBLE) {
            tvBottomLayout.setVisibility(View.VISIBLE);
            tvBottomLayout.setTranslationY(tvBottomLayout.getHeight() / 2);
            tvBottomLayout.setAlpha(0.0f);
            tvBottomLayout.animate()
                    .alpha(1.0f)
                    .setDuration(250)
                    .setInterpolator(new DecelerateInterpolator())
                    .translationY(0)
                    .setListener(null);
        }
        mHandler.removeCallbacks(mHideChannelInfoRun);
        mHandler.postDelayed(mHideChannelInfoRun, 6000);
        mHandler.postDelayed(mUpdateLayout, 255);   // Workaround Fix : SurfaceView
    }

    private final Runnable mHideChannelInfoRun = new Runnable() {
        @Override
        public void run() {
            mBack.setVisibility(View.INVISIBLE);
            if (tvBottomLayout.getVisibility() == View.VISIBLE) {
                tvBottomLayout.animate()
                        .alpha(0.0f)
                        .setDuration(250)
                        .setInterpolator(new DecelerateInterpolator())
                        .translationY(tvBottomLayout.getHeight() / 2)
                        .setListener(new AnimatorListenerAdapter() {
                            @Override
                            public void onAnimationEnd(Animator animation) {
                                super.onAnimationEnd(animation);
                                tvBottomLayout.setVisibility(View.INVISIBLE);
                                tvBottomLayout.clearAnimation();
                            }
                        });
            }
        }
    };

    private void toggleChannelInfo() {
        if (tvLeftChannelListLayout.getVisibility() == View.VISIBLE) {
            mHandler.removeCallbacks(mHideChannelListRun);
            mHandler.post(mHideChannelListRun);
        } else if (tvRightSettingLayout.getVisibility() == View.VISIBLE) {
            mHandler.removeCallbacks(mHideSettingLayoutRun);
            mHandler.post(mHideSettingLayoutRun);
        } else if (tvBottomLayout.getVisibility() == View.INVISIBLE) {
            showChannelInfo();
        } else {
            mBack.setVisibility(View.INVISIBLE);
            mHandler.removeCallbacks(mHideChannelInfoRun);
            mHandler.post(mHideChannelInfoRun);
            mHandler.post(mUpdateLayout);   // Workaround Fix : SurfaceView
        }
    }

    // 原始 EPG 为空时的展示表：源可回看且日期非未来 → 按整点造「整点回看」；否则单条「暂无节目信息」。
    // showEpg 与 showBottomEpg 共用：showBottomEpg 会拿 hsEpg 里的原始缓存重刷列表，
    // 若直接拿原始空表 setNewData，就会把造好的整点条目冲掉（节目列变空白）
    private ArrayList<Epginfo> buildEpgDisplayList(Date date, ArrayList<Epginfo> rawList) {
        if (rawList != null && !rawList.isEmpty()) return rawList;
        ArrayList<Epginfo> displayList = new ArrayList<>();
        boolean canBack = currentLiveChannelItem != null && currentLiveChannelItem.getinclude_back();
        SimpleDateFormat dayFmt = new SimpleDateFormat("yyyy-MM-dd");
        dayFmt.setTimeZone(TimeZone.getTimeZone("GMT+8:00"));
        if (canBack && dayFmt.format(date).compareTo(dayFmt.format(new Date())) <= 0) {
            // 无节目单但源支持回看：按整点造条目，点过去的整点即按该小时回看（与真实节目同一条 playseek 路径）；未来的日期不造（全是预约，没意义）
            for (int h = 0; h < 24; h++) {
                String start = String.format(Locale.ENGLISH, "%02d:00", h);
                String end = String.format(Locale.ENGLISH, "%02d:00", h + 1);
                displayList.add(new Epginfo(date, "整点回看", date, start, end, h));
            }
        } else {
            displayList.add(new Epginfo(date, "暂无节目信息", date, "00:00", "23:59", 0));
        }
        return displayList;
    }

    //显示侧边EPG
    private void showEpg(Date date, ArrayList<Epginfo> arrayList) {
        ArrayList<Epginfo> displayList = buildEpgDisplayList(date, arrayList);
        boolean fromRaw = displayList == arrayList;
        epgdata = displayList;
        epgListAdapter.CanBack(currentLiveChannelItem != null && currentLiveChannelItem.getinclude_back());
        epgListAdapter.setNewData(epgdata);
        // 当前节目定位高亮：真实节目单与整点条目都做；单条占位不做（保持原来的素颜展示）
        if (fromRaw || displayList.size() > 1) {
            int i = displayList.size() - 1;
            while (i >= 0) {
                if (new Date().compareTo(displayList.get(i).startdateTime) >= 0) break;
                i--;
            }
            if (i >= 0 && new Date().compareTo(displayList.get(i).enddateTime) <= 0) {
                mEpgInfoGridView.setSelectedPosition(i);
                mEpgInfoGridView.setSelection(i);
                epgListAdapter.setSelectedEpgIndex(i);
                final int finalI = i;
                mEpgInfoGridView.post(new Runnable() {
                    @Override
                    public void run() {
                        mEpgInfoGridView.smoothScrollToPosition(finalI);
                    }
                });
            }
        }
    }

    private final Runnable tv_sys_timeRunnable = new Runnable() {
        @Override
        public void run() {
            Date date = new Date();
            SimpleDateFormat timeFormat = new SimpleDateFormat("HH:mm:ss", Locale.ENGLISH);
            tv_sys_time.setText(timeFormat.format(date));
            mHandler.postDelayed(this, 1000);

            // takagen99 : Update SeekBar
            if (mVideoView != null & !mIsDragging) {
                if (is24hShiftBar()) {
                    // 24 小时时移条：范围固定最近 24 小时，拇指 = 当前观看时刻在其中的位置，右端 = 此刻
                    long nowMs = System.currentTimeMillis();
                    long dur24 = mVideoView.getDuration();
                    long pos24 = mVideoView.getCurrentPosition();
                    long moment = isTvodShift ? tvodStartMs + pos24 : (dur24 > 0 ? nowMs - Math.max(0, dur24 - pos24) : nowMs);
                    if (mSeekBar.getMax() != 86400) {
                        mSeekBar.setMax(86400);
                        applySeekKeyIncrement();
                    }
                    mSeekBar.setProgress((int) Math.max(0, Math.min(86400, (moment - (nowMs - 86400000L)) / 1000)));
                    mCurrentTime.setText(hmsText(moment));
                    mTotalTime.setText(hmsText(nowMs));
                } else {
                    int currentPosition = (int) mVideoView.getCurrentPosition();
                    if (isShiftSeekMode()) {
                        mCurrentTime.setText(shiftTimeText(currentPosition, mVideoView.getDuration()));
                    } else {
                        mCurrentTime.setText(stringForTimeVod(currentPosition));
                    }
                    // 时移（直播拖动回看）时窗口随真实时间增长/滑动：max 只在 PREPARED 定过一次会冻住，
                    // 每秒同步一次，进度条 100% 点始终对应当前直播边缘（回看定长窗口 duration 不变，无副作用）
                    if (isVOD) {
                        int durationNow = (int) mVideoView.getDuration();
                        if (durationNow > 0 && durationNow != mSeekBar.getMax()) {
                            mSeekBar.setMax(durationNow);
                            applySeekKeyIncrement();
                            if (!isShiftSeekMode()) mTotalTime.setText(stringForTimeVod(durationNow));
                        }
                        // 时移时右端是直播边缘时刻：窗口滑动时总长不变也要每秒跟着走
                        if (isShiftSeekMode() && durationNow > 0) mTotalTime.setText(shiftEdgeText(durationNow));
                    }
                    mSeekBar.setProgress(currentPosition);
                }
            }
            updatePlaybackBadge();
        }
    };

    // 时移进度条的时间语义（对齐酷9）：左端=当前播放位置对应的时刻、右端=直播边缘时刻，都是 HH:mm:ss 墙钟时间；
    // 回看（isSHIYI）是按节目长度的定长窗口，不算时移，仍显示已播/总长。进度条本身的样式与拖动机制不动
    private boolean isShiftSeekMode() {
        return !isSHIYI && (isTvodShift || isVOD);
    }

    // 播放位置 → 对应的墙钟时刻（毫秒）：TVOD 起点是已知的内容时刻；引擎 DVR 窗口的起点 = 此刻 − 窗口总长
    private long shiftWallTime(long positionMs, long durationMs) {
        if (isTvodShift) return tvodStartMs + positionMs;
        return System.currentTimeMillis() - Math.max(0, durationMs - positionMs);
    }

    private String hmsText(long epochMs) {
        SimpleDateFormat f = new SimpleDateFormat("HH:mm:ss", Locale.ENGLISH);
        f.setTimeZone(TimeZone.getTimeZone("GMT+8:00"));
        return f.format(new Date(epochMs));
    }

    private String shiftTimeText(long positionMs, long durationMs) {
        return hmsText(shiftWallTime(positionMs, durationMs));
    }

    // 直播边缘（窗口最新处）的墙钟时刻：TVOD 是窗口结束点，引擎窗口的边缘就是此刻
    private String shiftEdgeText(long durationMs) {
        long edge = isTvodShift ? tvodStartMs + durationMs : System.currentTimeMillis();
        return hmsText(edge);
    }

    // 24 小时时移条模式：源支持 playseek（PLTV）且时移开着、又不在回看定长窗口里。
    // 这类源服务端留有最长 24 小时的窗口，进度条按最近 24 小时出，不依赖引擎报的 duration
    // （IJK/系统播放器放直播时 duration 常报 0，条永远出不来——这就是「时移没有进度条」的原因）
    private boolean is24hShiftBar() {
        return !isSHIYI && Hawk.get(HawkConfig.LIVE_TIME_SHIFT, true) && playseekCapable();
    }

    // 24 小时条的提交：目标时刻在已加载窗口内就内部 seek，早于窗口起点就换 TVOD 长窗口，拖到最右回直播
    // 进度条按键步进：24 小时条 5 分钟一跳（进度单位是秒）；其余条恢复系统默认的整程 1/20（单位毫秒）
    private void applySeekKeyIncrement() {
        if (mSeekBar == null) return;
        if (is24hShiftBar()) mSeekBar.setKeyProgressIncrement(300);
        else mSeekBar.setKeyProgressIncrement(Math.max(1, mSeekBar.getMax() / 20));
    }

    private void commitShiftMoment(long targetMoment) {
        long nowMs = System.currentTimeMillis();
        if (targetMoment >= nowMs - 5000) {
            if (isTvodShift) returnToLive();
            return;
        }
        if (isTvodShift) {
            if (targetMoment >= tvodStartMs) {
                mVideoView.seekTo((int) (targetMoment - tvodStartMs));
            } else {
                playTvodShift(targetMoment);
            }
            return;
        }
        long dur = mVideoView.getDuration();
        if (dur > 0 && targetMoment >= nowMs - dur) {
            mVideoView.seekTo((int) (targetMoment - (nowMs - dur)));
        } else {
            playTvodShift(targetMoment);
        }
    }

    // 是否处于时移状态（可拖窗口的直播流且离直播边缘超过 30 秒，与角标显示条件一致）
    private boolean isTimeshiftBehind() {
        try {
            if (!isVOD || mVideoView == null) return false;
            int duration = (int) mVideoView.getDuration();
            int position = (int) mVideoView.getCurrentPosition();
            return duration > 0 && duration - position > 30_000;
        } catch (Throwable th) {
            return false;
        }
    }

    // 从时移/回看返回直播：回看重拉本频道直播地址，时移直接 seek 到直播边缘
    private void returnToLive() {
        if (isSHIYI || isTvodShift) {
            isSHIYI = false;
            isTvodShift = false;
            shiyiStartMs = 0;
            shiyiEndMs = 0;
            tvodStartMs = 0;
            pendingTvodSeekMs = -1;
            mHandler.removeCallbacks(mShiyiEdgeWatchdog);
            replayChannel();
        } else {
            try {
                int duration = (int) mVideoView.getDuration();
                if (duration > 0) mVideoView.seekTo(duration);
            } catch (Throwable th) {
                th.printStackTrace();
            }
        }
        updatePlaybackBadge();
        Toast.makeText(mContext, "已返回直播", Toast.LENGTH_SHORT).show();
    }

    // 回看/时移标识（显示设置「回放标识」控制）：回看中显示「回看」，直播拖后离边缘超过 30 秒显示「时移」，回到直播边缘隐藏
    private void updatePlaybackBadge() {
        if (tv_playback_badge == null) return;
        if (!Hawk.get(HawkConfig.LIVE_PLAYBACK_BADGE, true)) {
            tv_playback_badge.setVisibility(View.GONE);
            return;
        }
        if (isSHIYI) {
            tv_playback_badge.setText("回看");
            tv_playback_badge.setVisibility(View.VISIBLE);
            return;
        }
        if (isTimeshiftBehind()) {
            tv_playback_badge.setText("时移");
            tv_playback_badge.setVisibility(View.VISIBLE);
            return;
        }
        tv_playback_badge.setVisibility(View.GONE);
    }

    // playseek 时间戳（yyyyMMddHHmmss，GMT+8）转 epoch 毫秒，失败返回 0
    private long parseShiyiTime(String text) {
        try {
            SimpleDateFormat format = new SimpleDateFormat("yyyyMMddHHmmss");
            format.setTimeZone(TimeZone.getTimeZone("GMT+8:00"));
            Date parsed = format.parse(text);
            return parsed == null ? 0 : parsed.getTime();
        } catch (Throwable th) {
            return 0;
        }
    }

    // 该源能否走 TVOD 时移：源带回看标记且是 PLTV 地址（换 TVOD 通道拼 playseek）
    private boolean playseekCapable() {
        try {
            return currentLiveChannelItem != null
                    && currentLiveChannelItem.getinclude_back()
                    && currentLiveChannelItem.getUrl() != null
                    && currentLiveChannelItem.getUrl().contains("/PLTV/");
        } catch (Throwable th) {
            return false;
        }
    }

    // 窗口内位置（可为负，负数表示窗口起点之前）换算墙钟时刻：窗口右缘视为当前时刻
    private long wallTimeOfPosition(long positionMs, long durationMs) {
        return System.currentTimeMillis() - (durationMs - positionMs);
    }

    // TVOD 时移（仿酷9）：PLTV 换 TVOD 通道，playseek=起点-现在，整段变成可任意拖的长窗口，
    // 不受打开频道时刻限制（解决 IJK/系统引擎只能时移已播部分）；终点取加载时刻的现在，
    // 固定列表播到尾时再顺延到新现在（COMPLETED 分支），即终点随真实时间推进
    private void playTvodShift(long startMs) {
        playTvodShiftResume(startMs, -1);
    }

    private String buildTvodUrl(String raw, long startMs, long endMs) {
        if (raw == null) return null;
        String tvod = raw.replace("/PLTV/", "/TVOD/");
        SimpleDateFormat format = new SimpleDateFormat("yyyyMMddHHmmss");
        format.setTimeZone(TimeZone.getTimeZone("GMT+8:00"));
        return tvod + (tvod.contains("?") ? "&" : "?") + "playseek="
                + format.format(new Date(startMs)) + "-" + format.format(new Date(endMs));
    }

    private void playTvodShiftResume(long startMs, long resumePosMs) {
        try {
            if (currentLiveChannelItem == null) return;
            String raw = currentLiveChannelItem.getUrl();
            long nowMs = System.currentTimeMillis();
            if (raw == null || startMs >= nowMs - 3000) return;
            String url = buildTvodUrl(raw, startMs, nowMs);
            if (url == null) return;
            cancelPreBuffer();
            isSHIYI = false;
            isTvodShift = true;
            tvodStartMs = startMs;
            pendingTvodSeekMs = resumePosMs;
            currentPlayUrl = url;
            mVideoView.release();
            currentPlayHeaders = setPlayHeaders(raw);
            mVideoView.setUrl(url, currentPlayHeaders);
            mVideoView.start();
            updatePlaybackBadge();
            startTvodEndWatch();
        } catch (Throwable th) {
            th.printStackTrace();
        }
    }

    // ===== TVOD 固定列表播完前的无缝预备 =====
    // 每 2 秒采样：窗口时长还在长的是直播型列表（终点自己动，永不预备）；
    // 时长不动且离尾 <=20 秒 → 提前备好「同起点、终点=现在」的延长窗口，到点无缝换上
    private final Runnable mTvodEndWatch = new Runnable() {
        @Override
        public void run() {
            if (!isTvodShift || mVideoView == null) return;
            try {
                long duration = mVideoView.getDuration();
                long position = mVideoView.getCurrentPosition();
                if (duration > 0) {
                    if (lastDurSample >= 0 && duration > lastDurSample + 1500) tvodLiveType = true;
                    lastDurSample = duration;
                    durSampleCount++;
                    long remain = duration - position;
                    if (!tvodLiveType && durSampleCount >= 2 && remain > 0 && remain <= 20000 && !preBufferDone && preView == null) {
                        preBufferDone = true;
                        startPreBuffer();
                    }
                }
            } catch (Throwable ignored) {
            }
            mHandler.postDelayed(this, 2000);
        }
    };

    private void startTvodEndWatch() {
        lastDurSample = -1;
        durSampleCount = 0;
        tvodLiveType = false;
        preBufferDone = false;
        mHandler.removeCallbacks(mTvodEndWatch);
        mHandler.postDelayed(mTvodEndWatch, 2000);
    }

    private void startPreBuffer() {
        if (currentLiveChannelItem == null || preView != null) return;
        String raw = currentLiveChannelItem.getUrl();
        final String url = buildTvodUrl(raw, tvodStartMs, System.currentTimeMillis());
        if (url == null) return;
        try {
            preResumePosMs = mVideoView.getDuration();
        } catch (Throwable th) {
            preResumePosMs = -1;
        }
        if (preResumePosMs <= 0) return;
        int typeIdx = livePlayerManager.getLivePlayerType();
        if (typeIdx == 5 || typeIdx == 6) {
            // MPV 是全局单例，开不了第二个实例：降级为数据预拉（暖列表与头部分片），到点仍走普通重载但明显更快
            prefetchTvodData(url, raw);
            return;
        }
        try {
            final VideoView pv = new VideoView(this);
            livePlayerManager.refreshPlayer(pv);
            pv.setScreenScaleType(livePlayerManager.getLivePlayerScale());
            pv.setMute(true);
            pv.setProgressManager(null);
            android.view.ViewGroup parent = (android.view.ViewGroup) mVideoView.getParent();
            int idx = parent.indexOfChild(mVideoView);
            parent.addView(pv, idx, new android.view.ViewGroup.MarginLayoutParams(mVideoView.getLayoutParams()));
            pv.addOnStateChangeListener(new xyz.doikki.videoplayer.player.BaseVideoView.SimpleOnStateChangeListener() {
                @Override
                public void onPlayStateChanged(int playState) {
                    if (pv != preView) return;
                    if (playState == VideoView.STATE_PREPARED) {
                        try {
                            pv.pause();
                            if (preResumePosMs > 0) pv.seekTo((int) preResumePosMs);
                        } catch (Throwable ignored) {
                        }
                        preReady = true;
                    } else if (playState == VideoView.STATE_ERROR) {
                        // 双播放器备不上（如单解码器实例被占）：兜底改数据预拉，先把延长窗口数据暖好，到点重载明显更快
                        cancelPreBuffer();
                        prefetchTvodData(url, raw);
                    }
                }
            });
            preView = pv;
            pv.setUrl(url, setPlayHeaders(raw));
            pv.start();
        } catch (Throwable th) {
            th.printStackTrace();
            cancelPreBuffer();
            prefetchTvodData(url, raw); // 搭建预备播放器异常同样降级数据预拉
        }
    }

    // 主列表播完：把预备好的第二个播放器换上来（控制器随迁、旧的释放），无缝续播
    private void swapToPrePlayer() {
        VideoView old = mVideoView;
        VideoView pv = preView;
        if (pv == null) return;
        preView = null;
        preReady = false;
        try {
            old.setVideoController(null);
            pv.setVideoController(controller);
            pv.setMute(false);
            if (preResumePosMs > 0 && Math.abs(pv.getCurrentPosition() - preResumePosMs) > 1500)
                pv.seekTo((int) preResumePosMs);
            int speedIndex = Hawk.get(HawkConfig.LIVE_SPEED_INDEX, 0);
            if (speedIndex > 0 && speedIndex < LIVE_SPEEDS.length) pv.setSpeed(LIVE_SPEEDS[speedIndex]);
            pv.resume();
        } catch (Throwable th) {
            th.printStackTrace();
        }
        mVideoView = pv;
        try {
            old.release();
            android.view.ViewGroup parent = (android.view.ViewGroup) old.getParent();
            if (parent != null) parent.removeView(old);
        } catch (Throwable ignored) {
        }
        startTvodEndWatch();
        updatePlaybackBadge();
    }

    private void cancelPreBuffer() {
        VideoView pv = preView;
        preView = null; // 先摘引用，防 release 过程中的回调重入
        preReady = false;
        preResumePosMs = -1;
        if (pv != null) {
            try {
                pv.release();
                android.view.ViewGroup parent = (android.view.ViewGroup) pv.getParent();
                if (parent != null) parent.removeView(pv);
            } catch (Throwable ignored) {
            }
        }
    }

    // MPV 降级数据预拉：列表全文 + 头部 6 个分片各拉前段，暖 DNS/连接/CDN 边缘
    private void prefetchTvodData(final String url, final String raw) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    java.util.Map<String, String> headers = setPlayHeaders(raw);
                    String list = httpWarmGet(url, headers, 1024 * 1024);
                    if (list == null) return;
                    java.util.List<String> media = new java.util.ArrayList<>();
                    for (String line : list.split("\n")) {
                        String t = line.trim();
                        if (!t.isEmpty() && !t.startsWith("#")) media.add(resolveUrl(url, t));
                    }
                    if (media.isEmpty()) return;
                    if (media.get(0).contains(".m3u8")) {
                        String child = httpWarmGet(media.get(0), headers, 1024 * 1024);
                        if (child == null) return;
                        int n = 0;
                        for (String line : child.split("\n")) {
                            if (n >= 6) break;
                            String t = line.trim();
                            if (t.isEmpty() || t.startsWith("#")) continue;
                            httpWarmGet(resolveUrl(media.get(0), t), headers, 512 * 1024);
                            n++;
                        }
                    } else {
                        int n = 0;
                        for (String seg : media) {
                            if (n >= 6) break;
                            httpWarmGet(seg, headers, 512 * 1024);
                            n++;
                        }
                    }
                } catch (Throwable ignored) {
                }
            }
        }).start();
    }

    private static String resolveUrl(String base, String rel) {
        try {
            return new java.net.URL(new java.net.URL(base), rel).toString();
        } catch (Throwable th) {
            return rel;
        }
    }

    private static String httpWarmGet(String url, java.util.Map<String, String> headers, int maxBytes) {
        java.net.HttpURLConnection conn = null;
        try {
            conn = (java.net.HttpURLConnection) new java.net.URL(url).openConnection();
            conn.setConnectTimeout(8000);
            conn.setReadTimeout(8000);
            if (headers != null) {
                for (java.util.Map.Entry<String, String> e : headers.entrySet()) {
                    conn.setRequestProperty(e.getKey(), e.getValue());
                }
            }
            java.io.InputStream in = conn.getInputStream();
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int r;
            int total = 0;
            while ((r = in.read(buf)) > 0) {
                out.write(buf, 0, r);
                total += r;
                if (total >= maxBytes) break;
            }
            in.close();
            return out.toString("UTF-8");
        } catch (Throwable th) {
            return null;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    // 时移结束续播：把时移窗口顺延到当前时刻继续放（仍留在时移模式，可继续回看）
    private void continueTimeshift() {
        try {
            if (currentLiveChannelItem == null || shiyiEndMs <= 0) {
                replayChannel();
                return;
            }
            long nowMs = System.currentTimeMillis();
            long startMs = shiyiEndMs;
            if (nowMs - startMs < 60_000L) startMs = nowMs - 30 * 60_000L;
            SimpleDateFormat format = new SimpleDateFormat("yyyyMMddHHmmss");
            format.setTimeZone(TimeZone.getTimeZone("GMT+8:00"));
            shiyi_time = format.format(new Date(startMs)) + "-" + format.format(new Date(nowMs));
            shiyiStartMs = startMs;
            shiyiEndMs = nowMs;
            isSHIYI = true;
            mVideoView.release();
            mVideoView.setUrl(currentLiveChannelItem.getUrl() + "?playseek=" + shiyi_time, setPlayHeaders(currentLiveChannelItem.getUrl()));
            mVideoView.start();
        } catch (Throwable th) {
            th.printStackTrace();
            replayChannel();
        }
    }

    // 时移播完的统一处理（COMPLETED 与边缘看门狗共用）：按「时移设置」播下一个节目或返回直播
    private void handleTimeshiftEnded() {
        if (Hawk.get(HawkConfig.LIVE_SHIFT_END_MODE, 0) == 1) {
            isSHIYI = false;
            shiyiStartMs = 0;
            shiyiEndMs = 0;
            replayChannel();
        } else {
            playNextTimeshiftProgram();
        }
    }

    // 播下一个节目：从已缓存的 EPG 里找本频道当前窗口结束后的第一个节目，拼它的 playseek 窗口续播；找不到则顺延窗口到当前时刻
    private void playNextTimeshiftProgram() {
        try {
            if (currentLiveChannelItem != null && shiyiEndMs > 0) {
                String channelName = currentLiveChannelItem.getChannelName();
                Epginfo next = null;
                for (Object keyObj : hsEpg.keySet()) {
                    if (!String.valueOf(keyObj).startsWith(channelName + "_")) continue;
                    Object value = hsEpg.get(keyObj);
                    if (!(value instanceof ArrayList)) continue;
                    for (Object itemObj : (ArrayList) value) {
                        if (!(itemObj instanceof Epginfo)) continue;
                        Epginfo epg = (Epginfo) itemObj;
                        if (epg.startdateTime == null || epg.enddateTime == null || epg.originStart == null || epg.originEnd == null)
                            continue;
                        if (epg.startdateTime.getTime() >= shiyiEndMs - 1000
                                && (next == null || epg.startdateTime.getTime() < next.startdateTime.getTime())) {
                            next = epg;
                        }
                    }
                }
                if (next != null) {
                    SimpleDateFormat dayFormat = new SimpleDateFormat("yyyyMMdd");
                    dayFormat.setTimeZone(TimeZone.getTimeZone("GMT+8:00"));
                    String startText = dayFormat.format(next.startdateTime) + next.originStart.replace(":", "") + "30";
                    String endText = dayFormat.format(next.enddateTime) + next.originEnd.replace(":", "") + "30";
                    shiyi_time = startText + "-" + endText;
                    shiyiStartMs = parseShiyiTime(startText);
                    shiyiEndMs = parseShiyiTime(endText);
                    isSHIYI = true;
                    mVideoView.release();
                    mVideoView.setUrl(currentLiveChannelItem.getUrl() + "?playseek=" + shiyi_time, setPlayHeaders(currentLiveChannelItem.getUrl()));
                    mVideoView.start();
                    return;
                }
            }
        } catch (Throwable th) {
            th.printStackTrace();
        }
        continueTimeshift();
    }

    // 时移边缘看门狗：每 3 秒采样，贴近窗口结尾（10 秒内）且位置连续 3 次不动（约 9 秒），视同播完走结束行为
    private final Runnable mShiyiEdgeWatchdog = new Runnable() {
        @Override
        public void run() {
            if (!isSHIYI || mVideoView == null) return;
            try {
                int duration = (int) mVideoView.getDuration();
                int position = (int) mVideoView.getCurrentPosition();
                if (duration > 0 && position > 0 && duration - position <= 10_000) {
                    if (position == lastShiyiPos) {
                        shiyiStuckCount++;
                        if (shiyiStuckCount >= 3) {
                            shiyiStuckCount = 0;
                            lastShiyiPos = -1;
                            handleTimeshiftEnded();
                            if (isSHIYI) mHandler.postDelayed(this, 3000);
                            return;
                        }
                    } else {
                        shiyiStuckCount = 0;
                    }
                } else {
                    shiyiStuckCount = 0;
                }
                lastShiyiPos = position;
            } catch (Throwable th) {
                th.printStackTrace();
            }
            mHandler.postDelayed(this, 3000);
        }
    };

    //显示底部EPG
    private void showBottomEpg() {
        if (isSHIYI)
            return;
        if (Hawk.get(HawkConfig.LIVE_HIDE_EPG, false))
            return;
        if (channel_Name.getChannelName() != null) {
            curProgStartMs = 0;
            curProgEndMs = 0;
            showChannelInfo();
            String savedEpgKey = channel_Name.getChannelName() + "_" + epgDateAdapter.getItem(epgDateAdapter.getSelectedIndex()).getDatePresented();
            if (hsEpg.containsKey(savedEpgKey)) {
                String[] epgInfo = EpgUtil.getEpgInfo(channel_Name.getChannelName());
                getTvLogo(channel_Name.getChannelName(), epgInfo);
                ArrayList arrayList = (ArrayList) hsEpg.get(savedEpgKey);
                if (arrayList != null && arrayList.size() > 0) {
                    Date date = new Date();
                    int size = arrayList.size() - 1;
                    while (size >= 0) {
                        if (date.after(((Epginfo) arrayList.get(size)).startdateTime) & date.before(((Epginfo) arrayList.get(size)).enddateTime)) {
//                            if (new Date().compareTo(((Epginfo) arrayList.get(size)).startdateTime) >= 0) {
                            tv_curr_time.setText(((Epginfo) arrayList.get(size)).start + " - " + ((Epginfo) arrayList.get(size)).end);
                            Epginfo currInfo = (Epginfo) arrayList.get(size);
                            String currTitle = currInfo.title;
                            if (Hawk.get(HawkConfig.LIVE_INFO_STYLE, 0) == 2 && currInfo.desc != null && !currInfo.desc.isEmpty())
                                currTitle = currTitle + " - " + currInfo.desc;
                            tv_curr_name.setText(currTitle);
                            curProgStartMs = currInfo.startdateTime.getTime();
                            curProgEndMs = currInfo.enddateTime.getTime();
                            refreshProgViews();
                            if (size != arrayList.size() - 1) {
                                tv_next_time.setText(((Epginfo) arrayList.get(size + 1)).start + " - " + ((Epginfo) arrayList.get(size + 1)).end);
                                tv_next_name.setText(((Epginfo) arrayList.get(size + 1)).title);
                            } else {
                                tv_next_time.setText("00:00 - 23:59");
                                tv_next_name.setText("暂无节目信息");
                            }
                            break;
                        } else {
                            size--;
                        }
                    }
                }
                epgListAdapter.CanBack(currentLiveChannelItem.getinclude_back());
                // 与 showEpg 共用展示表构建：原始为空时是整点回看/占位条目，别拿原始空表把它们冲掉
                int selIdx = epgDateAdapter.getSelectedIndex();
                Date selDate = selIdx < 0 ? new Date() : epgDateAdapter.getData().get(selIdx).getDateParamVal();
                epgListAdapter.setNewData(buildEpgDisplayList(selDate, arrayList));
            } else {
                int selectedIndex = epgDateAdapter.getSelectedIndex();
                if (selectedIndex < 0)
                    getEpg(new Date());
                else
                    getEpg(epgDateAdapter.getData().get(selectedIndex).getDateParamVal());
            }
        }
    }

    // 获取EPG并存储 // 百川epg
    private List<Epginfo> epgdata = new ArrayList<>();

    // Get Channel Logo：台标来源优先级 m3u 源自带 tvg-logo → EPG(XMLTV) 频道 icon → 内置对照表；都没有就显示频道名首字（酷9 式字标块）
    private void getTvLogo(String channelName, String[] epgInfo) {
        String logoUrl = channelName == null ? null : TxtSubscribe.channelLogos.get(channelName);
        if ((logoUrl == null || logoUrl.isEmpty()) && epgInfo != null && epgInfo.length > 1)
            logoUrl = EpgXmltv.iconFor(channelName, epgInfo[1]);
        if ((logoUrl == null || logoUrl.isEmpty()) && epgInfo != null && epgInfo.length > 0)
            logoUrl = epgInfo[0];
        boolean hasLogo = logoUrl != null && !logoUrl.isEmpty();
        if (tv_logo_char != null) {
            tv_logo_char.setText(channelName == null || channelName.isEmpty() ? "" : channelName.substring(0, 1));
            tv_logo_char.setVisibility(hasLogo ? View.GONE : View.VISIBLE);
        }
        if (tv_logo != null) tv_logo.setVisibility(hasLogo ? View.VISIBLE : View.GONE);
        if (!hasLogo) return;
        // takagen99 : Use Glide instead
        RequestOptions options = new RequestOptions();
        options.diskCacheStrategy(DiskCacheStrategy.AUTOMATIC)
                .placeholder(R.drawable.img_logo_placeholder);
        Glide.with(App.getInstance())
                .load(logoUrl)
                .apply(options)
                .into(tv_logo);
    }

    public void getEpg(Date date) {

        String channelName = channel_Name.getChannelName();
        SimpleDateFormat timeFormat = new SimpleDateFormat("yyyy-MM-dd");
        timeFormat.setTimeZone(TimeZone.getTimeZone("GMT+8:00"));
        String[] epgInfo = EpgUtil.getEpgInfo(channelName);
        String epgTagName = channelName;
        getTvLogo(channelName, epgInfo);
        if (epgInfo != null && !epgInfo[1].isEmpty()) {
            epgTagName = epgInfo[1];
        }
        epgListAdapter.CanBack(currentLiveChannelItem.getinclude_back());

        // XMLTV 格式（.xml/.xml.gz）：整表下载解析后本地查询，不走 DIYP 服务请求
        if (EpgXmltv.isXmltv(epgStringAddress)) {
            final Date epgDate = date;
            final String epgChannelName = channelName;
            final String epgId = epgTagName;
            EpgXmltv.loadAsync(epgStringAddress, new Runnable() {
                @Override
                public void run() {
                    final ArrayList list = EpgXmltv.query(epgChannelName, epgId, epgDate);
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            showEpg(epgDate, list);
                            String savedEpgKey = epgChannelName + "_" + epgDateAdapter.getItem(epgDateAdapter.getSelectedIndex()).getDatePresented();
                            if (!hsEpg.contains(savedEpgKey))
                                hsEpg.put(savedEpgKey, list);
                            showBottomEpg();
                        }
                    });
                }
            });
            return;
        }

        String epgUrl;
        if (epgStringAddress.contains("{name}") && epgStringAddress.contains("{date}")) {
            epgUrl = epgStringAddress.replace("{name}", URLEncoder.encode(epgTagName)).replace("{date}", timeFormat.format(date));
        } else {
            epgUrl = epgStringAddress + "?ch=" + URLEncoder.encode(epgTagName) + "&date=" + timeFormat.format(date);
        }
        final String epgIdFinal = epgTagName;
        OkGo.<String>get(epgUrl).execute(new StringCallback() {
            public void onSuccess(Response<String> response) {
                String paramString = response.body();
                ArrayList arrayList;
                String trimmed = paramString == null ? "" : paramString.trim();
                if (trimmed.startsWith("<") && trimmed.contains("<programme")) {
                    // 地址不以 .xml 结尾、但接口直接返回 XMLTV 文档：按内容走 XMLTV 解析
                    arrayList = EpgXmltv.parseText(paramString, channelName, epgIdFinal, date);
                } else {
                    // JSON（DIYP 的 epg_data 及其他常见结构）/ 纯文本行：EpgText 按内容宽容解析
                    arrayList = EpgText.parse(paramString, date);
                }
                showEpg(date, arrayList);

                String savedEpgKey = channelName + "_" + epgDateAdapter.getItem(epgDateAdapter.getSelectedIndex()).getDatePresented();
                if (!hsEpg.contains(savedEpgKey))
                    hsEpg.put(savedEpgKey, arrayList);
                showBottomEpg();
            }

            public void onFailure(int i, String str) {
                showEpg(date, new ArrayList());
                showBottomEpg();
            }
        });
    }

    private boolean replayChannel() {
        if (mVideoView == null) return true;
        cancelPreBuffer();
        if (audioWallpaper != null) audioWallpaper.setVisibility(View.GONE);
        mVideoView.release();
        currentLiveChannelItem = getLiveChannels(currentChannelGroupIndex).get(currentLiveChannelIndex);
        Hawk.put(HawkConfig.LIVE_CHANNEL, currentLiveChannelItem.getChannelName());
        HawkUtils.setLastLiveChannelGroup(liveChannelGroupList.get(currentChannelGroupIndex).getGroupName());
        livePlayerManager.getLiveChannelPlayer(mVideoView, currentLiveChannelItem.getChannelName(), currentLiveChannelItem.getUrl());
        channel_Name = currentLiveChannelItem;
        currentLiveChannelItem.setinclude_back(currentLiveChannelItem.getUrl().indexOf("PLTV/8888") != -1);
        mHandler.post(tv_sys_timeRunnable);
        tv_channelname.setText(channel_Name.getChannelName());
        tv_channelnum.setText("" + channel_Name.getChannelNum());
        if (channel_Name == null || channel_Name.getSourceNum() <= 0) {
            tv_source.setText("1/1");
        } else {
            tv_source.setText("线路" + (channel_Name.getSourceIndex() + 1) + "/" + channel_Name.getSourceNum());
        }

        getEpg(new Date());
        showChannelInfo();
        playChannelUrl(currentLiveChannelItem.getUrl());
        return true;
    }

    //节目播放
    private boolean playChannel(int channelGroupIndex, int liveChannelIndex, boolean changeSource) {
        keyScrubbing = false;
        keyScrubTargetMs = -1;
        mIsDragging = false;
        isTvodShift = false;
        tvodStartMs = 0;
        pendingTvodSeekMs = -1;
        cancelPreBuffer();
        if ((channelGroupIndex == currentChannelGroupIndex && liveChannelIndex == currentLiveChannelIndex && !changeSource)
                || (changeSource && currentLiveChannelItem.getSourceNum() == 1)) {
            showChannelInfo();
            return true;
        }
        if (mVideoView == null) return true;
        if (audioWallpaper != null) audioWallpaper.setVisibility(View.GONE);
        mVideoView.release();
        if (!changeSource) {
            currentChannelGroupIndex = channelGroupIndex;
            currentLiveChannelIndex = liveChannelIndex;
            currentLiveChannelItem = getLiveChannels(currentChannelGroupIndex).get(currentLiveChannelIndex);
            Hawk.put(HawkConfig.LIVE_CHANNEL, currentLiveChannelItem.getChannelName());
            HawkUtils.setLastLiveChannelGroup(liveChannelGroupList.get(currentChannelGroupIndex).getGroupName());
            livePlayerManager.getLiveChannelPlayer(mVideoView, currentLiveChannelItem.getChannelName(), currentLiveChannelItem.getUrl());
        }
        channel_Name = currentLiveChannelItem;
        currentLiveChannelItem.setinclude_back(currentLiveChannelItem.getUrl().indexOf("PLTV/8888") != -1);

        // takagen99 : Moved update of Channel Info here before getting EPG (no dependency on EPG)
        mHandler.post(tv_sys_timeRunnable);

        // Channel Name & No. + Source No.
        tv_channelname.setText(channel_Name.getChannelName());
        tv_channelnum.setText("" + channel_Name.getChannelNum());
        if (channel_Name == null || channel_Name.getSourceNum() <= 0) {
            tv_source.setText("1/1");
        } else {
            tv_source.setText("线路" + (channel_Name.getSourceIndex() + 1) + "/" + channel_Name.getSourceNum());
        }

        getEpg(new Date());
        showChannelInfo();
        playChannelUrl(currentLiveChannelItem.getUrl());
        return true;
    }

    private void playNext() {
        if (!isCurrentLiveChannelValid()) return;
        Integer[] groupChannelIndex = getNextChannel(1);
        playChannel(groupChannelIndex[0], groupChannelIndex[1], false);
    }

    private void playPrevious() {
        if (!isCurrentLiveChannelValid()) return;
        Integer[] groupChannelIndex = getNextChannel(-1);
        playChannel(groupChannelIndex[0], groupChannelIndex[1], false);
    }

    // 左右方向动作分发（遥控器左右键与触屏左右滑共用，direction<0 左/后退，>0 右/前进）：
    // 时移开启且当前流支持时移（已备好的 DVR 窗口，isVOD）→ 按 stepMs 时移快退/快进；
    // 时移关闭、或源不支持时移 → 换源（左=上一源，右=下一源）。仿酷9 偏好说明。
    private void onLeftRightAction(int direction, long stepMs) {
        if (Hawk.get(HawkConfig.LIVE_TIME_SHIFT, true) && mVideoView != null) {
            long duration = mVideoView.getDuration();
            long pos = mVideoView.getCurrentPosition();
            if (duration > 0 && pos >= 0) {
                long target = pos + direction * stepMs;
                if (target < 0) {
                    // 拖过窗口左界：已在 TVOD 里就把起点再往前推，PLTV 源则换 TVOD 长窗口，都不支持则钳到 0
                    if (isTvodShift) {
                        playTvodShift(tvodStartMs + target);
                    } else if (playseekCapable()) {
                        playTvodShift(wallTimeOfPosition(target, duration));
                    } else {
                        mVideoView.seekTo(0);
                    }
                } else {
                    if (target > duration) target = duration;
                    mVideoView.seekTo((int) target);
                }
                showChannelInfo();
                return;
            }
            // 引擎没给窗口（如系统/IJK 直播 duration<=0）但源支持 playseek：后退直接进 TVOD 时移
            if (direction < 0 && !isTvodShift && playseekCapable()) {
                playTvodShift(System.currentTimeMillis() - stepMs);
                showChannelInfo();
                return;
            }
        }
        if (direction > 0)
            playNextSource();
        else
            playPreSource();
    }

    private long lastKeySeekMs = 0;
    private boolean keyScrubbing = false;
    private long keyScrubTargetMs = -1;

    // 当前流可时移：时移开，且（已在 TVOD 长窗口 / 引擎给了窗口 / 源支持 playseek 可进 TVOD）
    private boolean timeshiftSeekable() {
        if (!Hawk.get(HawkConfig.LIVE_TIME_SHIFT, true) || mVideoView == null) return false;
        return isTvodShift || mVideoView.getDuration() > 0 || playseekCapable();
    }

    // 遥控器左右键时移：按一次 15 秒；长按连发时只挪预览（进度条/时间跟着走），不真正 seek、不请求服务器，
    // 松开按键才提交一次 seek（commitKeyScrub）——长按全程只发一次请求（用户要求，不给服务器加压）。
    // 步长随连发递增 15→30→60 秒，越按越快（仿酷9 长按快速）。换源模式不走预览，保持即时切换 + 200ms 节流。
    private void onKeySeek(int direction, int repeatCount) {
        long now = System.currentTimeMillis();
        if (repeatCount > 0 && now - lastKeySeekMs < 200) return;
        lastKeySeekMs = now;
        if (!timeshiftSeekable()) {
            onLeftRightAction(direction, 15000L);
            return;
        }
        long step = 15000L * (1 << Math.min(repeatCount / 10, 2));
        long duration = Math.max(0, mVideoView.getDuration());
        if (!keyScrubbing || repeatCount == 0) {
            keyScrubbing = true;
            keyScrubTargetMs = duration > 0 ? mVideoView.getCurrentPosition() : 0;
            mIsDragging = true; // 冻结每秒进度刷新，进度条停在预览位置
            showChannelInfo();
        }
        long target = keyScrubTargetMs + direction * step;
        // 可进 TVOD 的源允许预览拖过窗口左界（负目标），最远到 24 小时前；普通源钳到 0
        long minTarget = (isTvodShift || playseekCapable()) ? duration - 24 * 3600_000L : 0;
        if (target < minTarget) target = minTarget;
        if (target > duration) target = duration;
        keyScrubTargetMs = target;
        if (mSeekBar != null && is24hShiftBar()) {
            if (mSeekBar.getMax() != 86400) {
                mSeekBar.setMax(86400);
                applySeekKeyIncrement();
            }
            long moment = shiftWallTime(target, duration);
            mSeekBar.setProgress((int) Math.max(0, Math.min(86400, (moment - (System.currentTimeMillis() - 86400000L)) / 1000)));
        } else if (mSeekBar != null && duration > 0) {
            if (mSeekBar.getMax() != (int) duration) {
                mSeekBar.setMax((int) duration);
                applySeekKeyIncrement();
            }
            mSeekBar.setProgress((int) Math.max(0, target));
        }
        if (mCurrentTime != null) {
            if (target >= 0 && !isShiftSeekMode()) {
                mCurrentTime.setText(stringForTimeVod((int) target));
            } else {
                // 时移预览显示目标位置对应的时刻（拖过窗口左界的负目标同理）
                mCurrentTime.setText(shiftTimeText(target, duration));
            }
        }
    }

    // 松开左右键：把长按预览的位置真正 seek 过去（全程只发这一次请求）；面板开着则取消不 seek
    private void commitKeyScrub() {
        if (!keyScrubbing) return;
        keyScrubbing = false;
        mIsDragging = false;
        long target = keyScrubTargetMs;
        keyScrubTargetMs = -1;
        if (target < 0 || mVideoView == null || isListOrSettingLayoutVisible()) {
            if (target < 0 && mVideoView != null && !isListOrSettingLayoutVisible()) {
                // 预览拖过了窗口左界：已在 TVOD 里把起点前推，PLTV 源换 TVOD 长窗口，都不支持钳到 0
                long duration = Math.max(0, mVideoView.getDuration());
                if (isTvodShift) {
                    playTvodShift(tvodStartMs + target);
                } else if (playseekCapable()) {
                    playTvodShift(wallTimeOfPosition(target, duration));
                } else {
                    mVideoView.seekTo(0);
                }
            }
            return;
        }
        // 无窗口的直播流（duration<=0）不在此 seek：target 恒为 0，seekTo(0) 会把部分引擎拽回缓冲起点
        if (mVideoView.getDuration() > 0 || isTvodShift) mVideoView.seekTo((int) target);
    }

    public void playPreSource() {
        if (!isCurrentLiveChannelValid()) return;
        currentLiveChannelItem.preSource();
        playChannel(currentChannelGroupIndex, currentLiveChannelIndex, true);
    }

    public void playNextSource() {
        if (mVideoView == null) {
            return;
        }
        if (!isCurrentLiveChannelValid()) return;
        currentLiveChannelItem.nextSource();
        playChannel(currentChannelGroupIndex, currentLiveChannelIndex, true);
    }

    //显示设置列表
    private void showSettingGroup() {
        mBack.setVisibility(View.INVISIBLE);
        if (tvLeftChannelListLayout.getVisibility() == View.VISIBLE) {
            mHandler.removeCallbacks(mHideChannelListRun);
            mHandler.post(mHideChannelListRun);
        } else if (tvBottomLayout.getVisibility() == View.VISIBLE) {
            mHandler.removeCallbacks(mHideChannelInfoRun);
            mHandler.post(mHideChannelInfoRun);
        } else if (tvRightSettingLayout.getVisibility() == View.INVISIBLE) {
            // 纯直播：没有频道时也要能打开设置面板——「直播地址/应用设置」是添加地址的唯一入口，
            // 原逻辑要求先有频道（isCurrentLiveChannelValid 拦截+提示），无地址时永远进不去、成死循环。
            // 无频道时跳过线路/音轨的载入（这两组保持空），其余组照常可用
            boolean hasChannel = currentLiveChannelItem != null;
            if (hasChannel) {
                //重新载入默认状态
                loadCurrentSourceList();
                loadCurrentTrackList();
            } else {
                // 无频道时 initLiveState 没跑过，播放器管理器的当前配置还是空的，
                // 先初始化一遍（只建默认配置、不播任何东西），否则切到比例/解码组读配置会空指针
                livePlayerManager.init(mVideoView);
            }
            liveSettingGroupAdapter.setNewData(liveSettingGroupList);
            selectSettingGroup(0, false);
            mSettingGroupView.scrollToPosition(0);
            if (hasChannel) {
                mSettingItemView.scrollToPosition(currentLiveChannelItem.getSourceIndex());
            }
            mHandler.postDelayed(mFocusAndShowSettingGroup, 200);
        } else {
            mBack.setVisibility(View.INVISIBLE);
            mHandler.removeCallbacks(mHideSettingLayoutRun);
            mHandler.post(mHideSettingLayoutRun);
        }
    }

    private final Runnable mFocusAndShowSettingGroup = new Runnable() {
        @Override
        public void run() {
            if (mSettingGroupView.isScrolling() || mSettingItemView.isScrolling() || mSettingGroupView.isComputingLayout() || mSettingItemView.isComputingLayout()) {
                mHandler.postDelayed(this, 100);
            } else {
                RecyclerView.ViewHolder holder = mSettingGroupView.findViewHolderForAdapterPosition(0);
                if (holder != null)
                    holder.itemView.requestFocus();
                tvRightSettingLayout.setVisibility(View.VISIBLE);
                tvRightSettingLayout.setAlpha(0.0f);
                tvRightSettingLayout.setTranslationX(tvRightSettingLayout.getWidth() / 2);
                tvRightSettingLayout.animate()
                        .translationX(0)
                        .alpha(1.0f)
                        .setDuration(250)
                        .setInterpolator(new DecelerateInterpolator())
                        .setListener(null);
                mHandler.removeCallbacks(mHideSettingLayoutRun);
                mHandler.postDelayed(mHideSettingLayoutRun, OVERLAY_HIDE_DELAY_MS);
                mHandler.postDelayed(mUpdateLayout, 255);   // Workaround Fix : SurfaceView
            }
        }
    };

    private final Runnable mHideSettingLayoutRun = new Runnable() {
        @Override
        public void run() {
            if (tvRightSettingLayout.getVisibility() == View.VISIBLE) {
                tvRightSettingLayout.animate()
                        .translationX(tvRightSettingLayout.getWidth() / 2)
                        .alpha(0.0f)
                        .setDuration(250)
                        .setInterpolator(new DecelerateInterpolator())
                        .setListener(new AnimatorListenerAdapter() {
                            @Override
                            public void onAnimationEnd(Animator animation) {
                                super.onAnimationEnd(animation);
                                tvRightSettingLayout.setVisibility(View.INVISIBLE);
                                tvRightSettingLayout.clearAnimation();
                                liveSettingGroupAdapter.setSelectedGroupIndex(-1);
                            }
                        });
            }
        }
    };

    private void initVideoView() {
        controller = new LiveController(this);
        controller.setListener(new LiveController.LiveControlListener() {
            @Override
            public boolean singleTap(MotionEvent e) {
                int fiveScreen = PlayerUtils.getScreenWidth(mContext, true) / 5;

                if (e.getX() > 0 && e.getX() < (fiveScreen * 2)) {
                    // left side <<<<<
                    showChannelList();
                } else if ((e.getX() > (fiveScreen * 2)) && (e.getX() < (fiveScreen * 3))) {
                    // middle screen
                    toggleChannelInfo();
                } else if (e.getX() > (fiveScreen * 3)) {
                    // right side >>>>>
                    showSettingGroup();
                }
                return true;
            }

            @Override
            public void longPress() {
                showSettingGroup();
            }

            @Override
            public void playStateChanged(int playState) {
                switch (playState) {
                    case VideoView.STATE_IDLE:
                    case VideoView.STATE_PAUSED:
                        break;
                    case VideoView.STATE_PREPARED:
                        // 恢复记忆的倍速（1.0 档即下标 0，无需处理）
                        int speedIndex = Hawk.get(HawkConfig.LIVE_SPEED_INDEX, 0);
                        if (speedIndex > 0 && speedIndex < LIVE_SPEEDS.length) {
                            mVideoView.setSpeed(LIVE_SPEEDS[speedIndex]);
                        }
                        // 轨道记忆：恢复这个频道上次选的音轨
                        restoreAudioTrackMemory();
                        // TVOD 窗口顺延重载后恢复到原来的播放位置
                        if (isTvodShift && pendingTvodSeekMs > 0) {
                            mVideoView.seekTo((int) pendingTvodSeekMs);
                            pendingTvodSeekMs = -1;
                        }
                        // 时移边缘看门狗武装：窗口播到头若没等到 COMPLETED（无 ENDLIST 的回看列表会被当直播卡在边缘），由它接管结束行为
                        mHandler.removeCallbacks(mShiyiEdgeWatchdog);
                        lastShiyiPos = -1;
                        shiyiStuckCount = 0;
                        if (isSHIYI) mHandler.postDelayed(mShiyiEdgeWatchdog, 3000);
                        // 音频壁纸：起播后仍无画面尺寸（纯音频流）则显示壁纸代替黑屏
                        mHandler.postDelayed(new Runnable() {
                            @Override
                            public void run() {
                                if (!Hawk.get(HawkConfig.LIVE_AUDIO_WALLPAPER, true) || audioWallpaper == null) return;
                                try {
                                    int[] size = mVideoView.getVideoSize();
                                    if ((size == null || size.length < 2 || size[0] <= 0 || size[1] <= 0) && mVideoView.isPlaying()) {
                                        if (tv_wallpaper_name != null && currentLiveChannelItem != null)
                                            tv_wallpaper_name.setText(currentLiveChannelItem.getChannelName());
                                        audioWallpaper.setVisibility(View.VISIBLE);
                                    }
                                } catch (Throwable th) {
                                }
                            }
                        }, 2000);
                        // takagen99 : Retrieve Video Resolution & Retrieve Video Duration
                        if (mVideoView.getVideoSize().length >= 2) {
                            tv_size.setText(qualityLabel(mVideoView.getVideoSize()[0], mVideoView.getVideoSize()[1]));
                        }
                        updateInfoChips();
                        mHandler.postDelayed(new Runnable() {
                            @Override
                            public void run() {
                                updateInfoChips();
                            }
                        }, 1500);
                        // Show SeekBar if it's a VOD (with duration)
                        int duration = (int) mVideoView.getDuration();
                        if (duration > 0) {
                            isVOD = true;
                            llSeekBar.setVisibility(View.VISIBLE);
                            if (is24hShiftBar()) {
                                mSeekBar.setMax(86400);
                                applySeekKeyIncrement();
                                mTotalTime.setText(hmsText(System.currentTimeMillis()));
                            } else {
                                mSeekBar.setProgress(10);
                                mSeekBar.setMax(duration);
                                applySeekKeyIncrement();
                                mSeekBar.setProgress(0);
                                mTotalTime.setText(isShiftSeekMode() ? shiftEdgeText(duration) : stringForTimeVod(duration));
                            }
                        } else if (is24hShiftBar()) {
                            // 引擎不报 duration（IJK/系统播直播常见）：24 小时时移条照样出，靠 TVOD 落点
                            isVOD = false;
                            llSeekBar.setVisibility(View.VISIBLE);
                            mSeekBar.setMax(86400);
                            applySeekKeyIncrement();
                            mTotalTime.setText(hmsText(System.currentTimeMillis()));
                        } else {
                            isVOD = false;
                            llSeekBar.setVisibility(View.GONE);
                        }
                        break;
                    case VideoView.STATE_BUFFERED:
                    case VideoView.STATE_PLAYING:
                        currentLiveChangeSourceTimes = 0;
                        liveReconnectAttempts = 0;
                        mHandler.removeCallbacks(mConnectTimeoutChangeSourceRun);
                        mHandler.removeCallbacks(mConnectTimeoutReplayRun);
                        break;
                    case VideoView.STATE_ERROR:
                    case VideoView.STATE_PLAYBACK_COMPLETED:
                        if (playState == VideoView.STATE_ERROR && currentLiveChannelItem != null)
                            OpLog.log(mContext, "播放出错 " + currentLiveChannelItem.getChannelName());
                        mHandler.removeCallbacks(mConnectTimeoutChangeSourceRun);
                        mHandler.removeCallbacks(mConnectTimeoutReplayRun);
                        // 时移放完（仅 COMPLETED，错误仍走下面的自愈链）：按「时移设置」播下一个节目或返回直播
                        if (playState == VideoView.STATE_PLAYBACK_COMPLETED && isSHIYI) {
                            handleTimeshiftEnded();
                            break;
                        }
                        // TVOD 时移的固定列表播到尾：起点不变、终点顺延到现在重载续播（终点随时间更新），位置接回原处
                        if (playState == VideoView.STATE_PLAYBACK_COMPLETED && isTvodShift) {
                            if (preReady && preView != null) {
                                swapToPrePlayer();
                                break;
                            }
                            long donePos = 0;
                            try {
                                donePos = mVideoView.getCurrentPosition();
                            } catch (Throwable ignored) {
                            }
                            playTvodShiftResume(tvodStartMs, donePos);
                            break;
                        }
                        // 直播（含进度条拖动时移）遇到定长窗口播到头：不是错误，直接重拉本频道回直播边缘，不走重连/换源；连续秒完才交回自愈链防死循环
                        if (playState == VideoView.STATE_PLAYBACK_COMPLETED && !isSHIYI && !isTvodShift) {
                            long nowMs = System.currentTimeMillis();
                            liveCompleteInRow = (nowMs - lastLiveCompleteMs < 5000) ? liveCompleteInRow + 1 : 0;
                            lastLiveCompleteMs = nowMs;
                            if (liveCompleteInRow < 2) {
                                replayChannel();
                                break;
                            }
                        }
                        // 自动解码：硬解出错先切软解原频道重试，不直接换源
                        if (livePlayerManager.tryAutoDecodeFallback(mVideoView)) {
                            replayChannel();
                            break;
                        }
                        // 断线重连：先按档位延迟原频道重播，最多 3 次，之后才走超时换源
                        int reconnectIndex = Hawk.get(HawkConfig.LIVE_RECONNECT, 0);
                        if (reconnectIndex > 0 && reconnectIndex < LIVE_RECONNECT_DELAYS.length && liveReconnectAttempts < 3) {
                            liveReconnectAttempts++;
                            mHandler.postDelayed(mConnectTimeoutReplayRun, LIVE_RECONNECT_DELAYS[reconnectIndex]);
                            break;
                        }
                        if (Hawk.get(HawkConfig.LIVE_CONNECT_TIMEOUT, 2) == 0) {
                            //缓冲30s重新播放
                            mHandler.postDelayed(mConnectTimeoutReplayRun, 30 * 1000L);
                        } else {
                            mHandler.post(mConnectTimeoutChangeSourceRun);
                        }
                        break;
                    case VideoView.STATE_PREPARING:
                    case VideoView.STATE_BUFFERING:
                        mHandler.removeCallbacks(mConnectTimeoutChangeSourceRun);
                        mHandler.removeCallbacks(mConnectTimeoutReplayRun);
                        if (Hawk.get(HawkConfig.LIVE_CONNECT_TIMEOUT, 2) == 0) {
                            //缓冲30s重新播放
                            mHandler.postDelayed(mConnectTimeoutReplayRun, 30 * 1000L);
                        } else {
                            mHandler.postDelayed(mConnectTimeoutChangeSourceRun, (Hawk.get(HawkConfig.LIVE_CONNECT_TIMEOUT, 2)) * 5000L);
                        }
                        break;
                }
            }

            @Override
            public void changeSource(int direction) {
                onLeftRightAction(direction, 15000L);
            }

            @Override
            public void changeChannel(int direction) {
                // 触屏中间区上下滑：默认上滑=上一个频道、下滑=下一个频道；与「换台反转」绑定，开启后对调
                boolean next = (direction < 0) != Hawk.get(HawkConfig.LIVE_CHANNEL_REVERSE, false);
                if (next) playNext();
                else playPrevious();
            }
        });
        controller.setCanChangePosition(false);
        controller.setEnableInNormal(true);
        controller.setGestureEnabled(true);
        controller.setDoubleTapTogglePlayEnabled(false);
        mVideoView.setVideoController(controller);
        mVideoView.setProgressManager(null);
    }

    private final Runnable mConnectTimeoutChangeSourceRun = new Runnable() {
        @Override
        public void run() {
            currentLiveChangeSourceTimes++;
            if (currentLiveChannelItem.getSourceNum() == currentLiveChangeSourceTimes) {
                currentLiveChangeSourceTimes = 0;
                Integer[] groupChannelIndex = getNextChannel(Hawk.get(HawkConfig.LIVE_CHANNEL_REVERSE, false) ? -1 : 1);
                playChannel(groupChannelIndex[0], groupChannelIndex[1], false);
            } else {
                playNextSource();
            }
        }
    };

    private final Runnable mConnectTimeoutReplayRun = new Runnable() {
        @Override
        public void run() {
            replayChannel();
        }
    };

    private void initEpgListView() {
        mEpgInfoGridView.setHasFixedSize(true);
        mEpgInfoGridView.setLayoutManager(new V7LinearLayoutManager(this.mContext, 1, false));
        epgListAdapter = new LiveEpgAdapter();
        mEpgInfoGridView.setAdapter(epgListAdapter);

        mEpgInfoGridView.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrollStateChanged(@NonNull RecyclerView recyclerView, int newState) {
                super.onScrollStateChanged(recyclerView, newState);
                mHandler.removeCallbacks(mHideChannelListRun);
                mHandler.postDelayed(mHideChannelListRun, OVERLAY_HIDE_DELAY_MS);
            }
        });
        //电视
        mEpgInfoGridView.setOnItemListener(new TvRecyclerView.OnItemListener() {
            @Override
            public void onItemPreSelected(TvRecyclerView parent, View itemView, int position) {
                epgListAdapter.setFocusedEpgIndex(-1);
            }

            @Override
            public void onItemSelected(TvRecyclerView parent, View itemView, int position) {
                mHandler.removeCallbacks(mHideChannelListRun);
                mHandler.postDelayed(mHideChannelListRun, OVERLAY_HIDE_DELAY_MS);
                epgListAdapter.setFocusedEpgIndex(position);
            }

            @Override
            public void onItemClick(TvRecyclerView parent, View itemView, int position) {

                Date date = epgDateAdapter.getSelectedIndex() < 0 ? new Date() :
                        epgDateAdapter.getData().get(epgDateAdapter.getSelectedIndex()).getDateParamVal();
                SimpleDateFormat dateFormat = new SimpleDateFormat("yyyyMMdd");
                dateFormat.setTimeZone(TimeZone.getTimeZone("GMT+8:00"));
                Epginfo selectedData = epgListAdapter.getItem(position);
                String targetDate = dateFormat.format(date);
                String shiyiStartdate = targetDate + selectedData.originStart.replace(":", "") + "30";
                String shiyiEnddate = targetDate + selectedData.originEnd.replace(":", "") + "30";
                Date now = new Date();
                if (now.compareTo(selectedData.startdateTime) < 0) {
                    return;
                }
                epgListAdapter.setSelectedEpgIndex(position);
                if (now.compareTo(selectedData.startdateTime) >= 0 && now.compareTo(selectedData.enddateTime) <= 0) {
                    mVideoView.release();
                    isSHIYI = false;
                    shiyiStartMs = 0;
                    shiyiEndMs = 0;
                    mVideoView.setUrl(currentLiveChannelItem.getUrl(), setPlayHeaders(currentLiveChannelItem.getUrl()));
                    mVideoView.start();
                    epgListAdapter.setShiyiSelection(-1, false, timeFormat.format(date));
                }
                if (now.compareTo(selectedData.startdateTime) < 0) {

                } else {
                    if (!Hawk.get(HawkConfig.LIVE_TIME_SHIFT, true)) {
                        Toast.makeText(LivePlayActivity.this, "时移回看已在偏好设置中关闭", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    // 回放设置=播放器SeekTo 且已在本频道时移窗口内：直接定位，不重载地址
                    if (Hawk.get(HawkConfig.LIVE_PLAYBACK_TYPE, 0) == 1 && isSHIYI && shiyiStartMs > 0) {
                        long progStartMs = parseShiyiTime(shiyiStartdate);
                        long seekOffset = progStartMs - shiyiStartMs;
                        if (progStartMs > 0 && seekOffset >= 0 && seekOffset < shiyiEndMs - shiyiStartMs) {
                            mVideoView.seekTo((int) seekOffset);
                            epgListAdapter.setShiyiSelection(position, true, timeFormat.format(date));
                            epgListAdapter.notifyDataSetChanged();
                            mEpgInfoGridView.setSelectedPosition(position);
                            return;
                        }
                    }
                    mVideoView.release();
                    shiyi_time = shiyiStartdate + "-" + shiyiEnddate;
                    isSHIYI = true;
                    shiyiStartMs = parseShiyiTime(shiyiStartdate);
                    shiyiEndMs = parseShiyiTime(shiyiEnddate);
                    mVideoView.setUrl(currentLiveChannelItem.getUrl() + "?playseek=" + shiyi_time, setPlayHeaders(currentLiveChannelItem.getUrl()));
                    mVideoView.start();
                    epgListAdapter.setShiyiSelection(position, true, timeFormat.format(date));
                    epgListAdapter.notifyDataSetChanged();
                    mEpgInfoGridView.setSelectedPosition(position);
                }
            }
        });

        //手机/模拟器
        epgListAdapter.setOnItemClickListener(new BaseQuickAdapter.OnItemClickListener() {
            @Override
            public void onItemClick(BaseQuickAdapter adapter, View view, int position) {
                Date date = epgDateAdapter.getSelectedIndex() < 0 ? new Date() :
                        epgDateAdapter.getData().get(epgDateAdapter.getSelectedIndex()).getDateParamVal();
                SimpleDateFormat dateFormat = new SimpleDateFormat("yyyyMMdd");
                dateFormat.setTimeZone(TimeZone.getTimeZone("GMT+8:00"));
                Epginfo selectedData = epgListAdapter.getItem(position);
                String targetDate = dateFormat.format(date);
                String shiyiStartdate = targetDate + selectedData.originStart.replace(":", "") + "30";
                String shiyiEnddate = targetDate + selectedData.originEnd.replace(":", "") + "30";
                Date now = new Date();
                if (now.compareTo(selectedData.startdateTime) < 0) {
                    return;
                }
                epgListAdapter.setSelectedEpgIndex(position);
                if (now.compareTo(selectedData.startdateTime) >= 0 && now.compareTo(selectedData.enddateTime) <= 0) {
                    mVideoView.release();
                    isSHIYI = false;
                    shiyiStartMs = 0;
                    shiyiEndMs = 0;
                    mVideoView.setUrl(currentLiveChannelItem.getUrl(), setPlayHeaders(currentLiveChannelItem.getUrl()));
                    mVideoView.start();
                    epgListAdapter.setShiyiSelection(-1, false, timeFormat.format(date));
                }
                if (now.compareTo(selectedData.startdateTime) < 0) {

                } else {
                    if (!Hawk.get(HawkConfig.LIVE_TIME_SHIFT, true)) {
                        Toast.makeText(LivePlayActivity.this, "时移回看已在偏好设置中关闭", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    // 回放设置=播放器SeekTo 且已在本频道时移窗口内：直接定位，不重载地址
                    if (Hawk.get(HawkConfig.LIVE_PLAYBACK_TYPE, 0) == 1 && isSHIYI && shiyiStartMs > 0) {
                        long progStartMs = parseShiyiTime(shiyiStartdate);
                        long seekOffset = progStartMs - shiyiStartMs;
                        if (progStartMs > 0 && seekOffset >= 0 && seekOffset < shiyiEndMs - shiyiStartMs) {
                            mVideoView.seekTo((int) seekOffset);
                            epgListAdapter.setShiyiSelection(position, true, timeFormat.format(date));
                            epgListAdapter.notifyDataSetChanged();
                            mEpgInfoGridView.setSelectedPosition(position);
                            return;
                        }
                    }
                    mVideoView.release();
                    shiyi_time = shiyiStartdate + "-" + shiyiEnddate;
                    isSHIYI = true;
                    shiyiStartMs = parseShiyiTime(shiyiStartdate);
                    shiyiEndMs = parseShiyiTime(shiyiEnddate);
                    mVideoView.setUrl(currentLiveChannelItem.getUrl() + "?playseek=" + shiyi_time, setPlayHeaders(currentLiveChannelItem.getUrl()));
                    mVideoView.start();
                    epgListAdapter.setShiyiSelection(position, true, timeFormat.format(date));
                    epgListAdapter.notifyDataSetChanged();
                    mEpgInfoGridView.setSelectedPosition(position);
                }
            }
        });
    }

    private void initEpgDateView() {
        mEpgDateGridView.setHasFixedSize(true);
        mEpgDateGridView.setLayoutManager(new V7LinearLayoutManager(this.mContext, 1, false));

        epgDateAdapter = new LiveEpgDateAdapter();
        Calendar calendar = Calendar.getInstance();
        calendar.setTime(new Date());
//        SimpleDateFormat datePresentFormat = new SimpleDateFormat("dd-MMM", Locale.ENGLISH);
        SimpleDateFormat datePresentFormat = new SimpleDateFormat("EEEE", Locale.SIMPLIFIED_CHINESE);
        calendar.add(Calendar.DAY_OF_MONTH, -6);
        for (int i = 0; i < 9; i++) {
            Date dateIns = calendar.getTime();
            LiveEpgDate epgDate = new LiveEpgDate();
            epgDate.setIndex(i);

            // takagen99: Yesterday / Today / Tomorrow
            if (i == 5) {
                epgDate.setDatePresented("昨天");
            } else if (i == 6) {
                epgDate.setDatePresented("今天");
            } else if (i == 7) {
                epgDate.setDatePresented("明天");
            } else if (i == 8) {
                epgDate.setDatePresented("后天");
            } else {
                epgDate.setDatePresented(datePresentFormat.format(dateIns));
            }

            epgDate.setDateParamVal(dateIns);
            epgDateAdapter.addData(epgDate);
            calendar.add(Calendar.DAY_OF_MONTH, 1);
        }
        mEpgDateGridView.setAdapter(epgDateAdapter);
        mEpgDateGridView.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrollStateChanged(@NonNull RecyclerView recyclerView, int newState) {
                super.onScrollStateChanged(recyclerView, newState);
                mHandler.removeCallbacks(mHideChannelListRun);
                mHandler.postDelayed(mHideChannelListRun, OVERLAY_HIDE_DELAY_MS);
            }
        });

        //电视
        mEpgDateGridView.setOnItemListener(new TvRecyclerView.OnItemListener() {
            @Override
            public void onItemPreSelected(TvRecyclerView parent, View itemView, int position) {
                epgDateAdapter.setFocusedIndex(-1);
            }

            @Override
            public void onItemSelected(TvRecyclerView parent, View itemView, int position) {
                mHandler.removeCallbacks(mHideChannelListRun);
                mHandler.postDelayed(mHideChannelListRun, OVERLAY_HIDE_DELAY_MS);
                epgDateAdapter.setFocusedIndex(position);
            }

            @Override
            public void onItemClick(TvRecyclerView parent, View itemView, int position) {
                mHandler.removeCallbacks(mHideChannelListRun);
                mHandler.postDelayed(mHideChannelListRun, OVERLAY_HIDE_DELAY_MS);
                epgDateAdapter.setSelectedIndex(position);
                getEpg(epgDateAdapter.getData().get(position).getDateParamVal());
            }
        });

        //手机/模拟器
        epgDateAdapter.setOnItemClickListener(new BaseQuickAdapter.OnItemClickListener() {
            @Override
            public void onItemClick(BaseQuickAdapter adapter, View view, int position) {
                FastClickCheckUtil.check(view);
                mHandler.removeCallbacks(mHideChannelListRun);
                mHandler.postDelayed(mHideChannelListRun, OVERLAY_HIDE_DELAY_MS);
                epgDateAdapter.setSelectedIndex(position);
                getEpg(epgDateAdapter.getData().get(position).getDateParamVal());
            }
        });
        epgDateAdapter.setSelectedIndex(1);
    }

    private void initChannelGroupView() {
        mGroupGridView.setHasFixedSize(true);
        mGroupGridView.setLayoutManager(new V7LinearLayoutManager(this.mContext, 1, false));

        liveChannelGroupAdapter = new LiveChannelGroupAdapter();
        mGroupGridView.setAdapter(liveChannelGroupAdapter);
        mGroupGridView.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrollStateChanged(@NonNull RecyclerView recyclerView, int newState) {
                super.onScrollStateChanged(recyclerView, newState);
                mHandler.removeCallbacks(mHideChannelListRun);
                mHandler.postDelayed(mHideChannelListRun, OVERLAY_HIDE_DELAY_MS);
            }
        });

        //电视
        mGroupGridView.setOnItemListener(new TvRecyclerView.OnItemListener() {
            @Override
            public void onItemPreSelected(TvRecyclerView parent, View itemView, int position) {
            }

            @Override
            public void onItemSelected(TvRecyclerView parent, View itemView, int position) {
                selectChannelGroup(position, true, -1);
            }

            @Override
            public void onItemClick(TvRecyclerView parent, View itemView, int position) {
                if (isNeedInputPassword(position)) {
                    showPasswordDialog(position, -1);
                }
            }
        });

        //手机/模拟器
        liveChannelGroupAdapter.setOnItemClickListener(new BaseQuickAdapter.OnItemClickListener() {
            @Override
            public void onItemClick(BaseQuickAdapter adapter, View view, int position) {
                FastClickCheckUtil.check(view);
                selectChannelGroup(position, false, -1);
            }
        });
    }

    private void selectChannelGroup(int groupIndex, boolean focus, int liveChannelIndex) {
        if (focus) {
            liveChannelGroupAdapter.setFocusedGroupIndex(groupIndex);
            liveChannelItemAdapter.setFocusedChannelIndex(-1);
        }
        if ((groupIndex > -1 && groupIndex != liveChannelGroupAdapter.getSelectedGroupIndex()) || isNeedInputPassword(groupIndex)) {
            liveChannelGroupAdapter.setSelectedGroupIndex(groupIndex);
            if (isNeedInputPassword(groupIndex)) {
                showPasswordDialog(groupIndex, liveChannelIndex);
                return;
            }
            loadChannelGroupDataAndPlay(groupIndex, liveChannelIndex);
        }
        if (tvLeftChannelListLayout.getVisibility() == View.VISIBLE) {
            mHandler.removeCallbacks(mHideChannelListRun);
            mHandler.postDelayed(mHideChannelListRun, OVERLAY_HIDE_DELAY_MS);
        }
    }

    private void initLiveChannelView() {
        mChannelGridView.setHasFixedSize(true);
        mChannelGridView.setLayoutManager(new V7LinearLayoutManager(this.mContext, 1, false));

        liveChannelItemAdapter = new LiveChannelItemAdapter();
        mChannelGridView.setAdapter(liveChannelItemAdapter);
        mChannelGridView.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrollStateChanged(@NonNull RecyclerView recyclerView, int newState) {
                super.onScrollStateChanged(recyclerView, newState);
                mHandler.removeCallbacks(mHideChannelListRun);
                mHandler.postDelayed(mHideChannelListRun, OVERLAY_HIDE_DELAY_MS);
            }
        });

        //电视
        mChannelGridView.setOnItemListener(new TvRecyclerView.OnItemListener() {
            @Override
            public void onItemPreSelected(TvRecyclerView parent, View itemView, int position) {
            }

            @Override
            public void onItemSelected(TvRecyclerView parent, View itemView, int position) {
                if (position < 0) return;
                liveChannelGroupAdapter.setFocusedGroupIndex(-1);
                liveChannelItemAdapter.setFocusedChannelIndex(position);
                mHandler.removeCallbacks(mHideChannelListRun);
                mHandler.postDelayed(mHideChannelListRun, OVERLAY_HIDE_DELAY_MS);
            }

            @Override
            public void onItemClick(TvRecyclerView parent, View itemView, int position) {
                clickLiveChannel(position);
            }
        });

        //手机/模拟器
        liveChannelItemAdapter.setOnItemClickListener(new BaseQuickAdapter.OnItemClickListener() {
            @Override
            public void onItemClick(BaseQuickAdapter adapter, View view, int position) {
                FastClickCheckUtil.check(view);
                clickLiveChannel(position);
            }
        });
    }

    private void clickLiveChannel(int position) {
        liveChannelItemAdapter.setSelectedChannelIndex(position);

        // Set default as Today
        epgDateAdapter.setSelectedIndex(6);

        if (tvLeftChannelListLayout.getVisibility() == View.VISIBLE) {
            mHandler.removeCallbacks(mHideChannelListRun);
            mHandler.post(mHideChannelListRun);
//            mHandler.postDelayed(mHideChannelListRun, 500);
        }
        playChannel(liveChannelGroupAdapter.getSelectedGroupIndex(), position, false);
    }

    private void initSettingGroupView() {
        mSettingGroupView.setHasFixedSize(true);
        mSettingGroupView.setLayoutManager(new V7LinearLayoutManager(this.mContext, 1, false));

        liveSettingGroupAdapter = new LiveSettingGroupAdapter();
        mSettingGroupView.setAdapter(liveSettingGroupAdapter);
        mSettingGroupView.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrollStateChanged(@NonNull RecyclerView recyclerView, int newState) {
                super.onScrollStateChanged(recyclerView, newState);
                mHandler.removeCallbacks(mHideSettingLayoutRun);
                mHandler.postDelayed(mHideSettingLayoutRun, OVERLAY_HIDE_DELAY_MS);
            }
        });

        //电视
        mSettingGroupView.setOnItemListener(new TvRecyclerView.OnItemListener() {
            @Override
            public void onItemPreSelected(TvRecyclerView parent, View itemView, int position) {
            }

            @Override
            public void onItemSelected(TvRecyclerView parent, View itemView, int position) {
                selectSettingGroup(position, true);
            }

            @Override
            public void onItemClick(TvRecyclerView parent, View itemView, int position) {
            }
        });

        //手机/模拟器
        liveSettingGroupAdapter.setOnItemClickListener(new BaseQuickAdapter.OnItemClickListener() {
            @Override
            public void onItemClick(BaseQuickAdapter adapter, View view, int position) {
                FastClickCheckUtil.check(view);
                selectSettingGroup(position, false);
            }
        });
    }

    private void selectSettingGroup(int position, boolean focus) {
        // 不再要求先有频道：无频道时也要能在各组之间切换（理由同 showSettingGroup）
        if (focus) {
            liveSettingGroupAdapter.setFocusedGroupIndex(position);
            liveSettingItemAdapter.setFocusedItemIndex(-1);
        }
        if (position == liveSettingGroupAdapter.getSelectedGroupIndex() || position < -1)
            return;

        liveSettingGroupAdapter.setSelectedGroupIndex(position);
        liveSettingItemAdapter.setNewData(liveSettingGroupList.get(position).getLiveSettingItems());

        switch (position) {
            case 0:
                if (currentLiveChannelItem != null)
                    liveSettingItemAdapter.selectItem(currentLiveChannelItem.getSourceIndex(), true, false);
                break;
            case 1:
                syncPlaySettingLabels();
                break;
        }
        int scrollToPosition = liveSettingItemAdapter.getSelectedItemIndex();
        if (scrollToPosition < 0) scrollToPosition = 0;
        mSettingItemView.scrollToPosition(scrollToPosition);
        mHandler.removeCallbacks(mHideSettingLayoutRun);
        mHandler.postDelayed(mHideSettingLayoutRun, OVERLAY_HIDE_DELAY_MS);
    }

    private void initSettingItemView() {
        mSettingItemView.setHasFixedSize(true);
        mSettingItemView.setLayoutManager(new V7LinearLayoutManager(this.mContext, 1, false));

        liveSettingItemAdapter = new LiveSettingItemAdapter();
        mSettingItemView.setAdapter(liveSettingItemAdapter);
        mSettingItemView.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrollStateChanged(@NonNull RecyclerView recyclerView, int newState) {
                super.onScrollStateChanged(recyclerView, newState);
                mHandler.removeCallbacks(mHideSettingLayoutRun);
                mHandler.postDelayed(mHideSettingLayoutRun, OVERLAY_HIDE_DELAY_MS);
            }
        });

        //电视
        mSettingItemView.setOnItemListener(new TvRecyclerView.OnItemListener() {
            @Override
            public void onItemPreSelected(TvRecyclerView parent, View itemView, int position) {
            }

            @Override
            public void onItemSelected(TvRecyclerView parent, View itemView, int position) {
                if (position < 0) return;
                liveSettingGroupAdapter.setFocusedGroupIndex(-1);
                liveSettingItemAdapter.setFocusedItemIndex(position);
                mHandler.removeCallbacks(mHideSettingLayoutRun);
                mHandler.postDelayed(mHideSettingLayoutRun, OVERLAY_HIDE_DELAY_MS);
            }

            @Override
            public void onItemClick(TvRecyclerView parent, View itemView, int position) {
                clickSettingItem(position);
            }
        });

        //手机/模拟器
        liveSettingItemAdapter.setOnItemClickListener(new BaseQuickAdapter.OnItemClickListener() {
            @Override
            public void onItemClick(BaseQuickAdapter adapter, View view, int position) {
                FastClickCheckUtil.check(view);
                clickSettingItem(position);
            }
        });
    }

    private void clickSettingItem(int position) {
        int settingGroupIndex = liveSettingGroupAdapter.getSelectedGroupIndex();
        if (settingGroupIndex == 0 || settingGroupIndex == 2) {
            if (position == liveSettingItemAdapter.getSelectedItemIndex())
                return;
            liveSettingItemAdapter.selectItem(position, true, true);
        }
        switch (settingGroupIndex) {
            case 0://线路切换
                currentLiveChannelItem.setSourceIndex(position);
                playChannel(currentChannelGroupIndex, currentLiveChannelIndex, true);
                break;
            case 1://播放设置（分类式：点开弹窗选值）
                showPlayOptionDialog(position);
                break;
            case 2://音轨
                if (position >= 0 && position < currentAudioTracks.size()) {
                    TrackInfoBean bean = currentAudioTracks.get(position);
                    applyAudioTrack(bean);
                    saveAudioTrackMemory(bean);
                }
                break;
            case 3://分类管理
                boolean catSelect = false;
                switch (position) {
                    case 0:
                        catSelect = !Hawk.get(HawkConfig.LIVE_CROSS_GROUP, false);
                        Hawk.put(HawkConfig.LIVE_CROSS_GROUP, catSelect);
                        break;
                    case 1:
                        // takagen99 : Added Skip Password Option
                        catSelect = !Hawk.get(HawkConfig.LIVE_SKIP_PASSWORD, false);
                        Hawk.put(HawkConfig.LIVE_SKIP_PASSWORD, catSelect);
                        break;
                }
                liveSettingItemAdapter.selectItem(position, catSelect, false);
                break;
            case 4://订阅管理
                switch (position) {
                    case 0:
                        showChannelSearchDialog();
                        break;
                    case 1:
                        showLiveSubscribeDialog();
                        break;
                    case 2:
                        showEpgSubscribeDialog();
                        break;
                    case 3:
                        showPushAddressDialog();
                        break;
                }
                break;
            case 5://显示设置
                boolean dispSelect = false;
                switch (position) {
                    case 0:
                        dispSelect = !Hawk.get(HawkConfig.LIVE_SHOW_TIME, false);
                        Hawk.put(HawkConfig.LIVE_SHOW_TIME, dispSelect);
                        showTime();
                        break;
                    case 1:
                        dispSelect = !Hawk.get(HawkConfig.LIVE_SHOW_NET_SPEED, false);
                        Hawk.put(HawkConfig.LIVE_SHOW_NET_SPEED, dispSelect);
                        showNetSpeed();
                        break;
                    case 2:
                        dispSelect = !Hawk.get(HawkConfig.LIVE_LIST_LOGO, true);
                        Hawk.put(HawkConfig.LIVE_LIST_LOGO, dispSelect);
                        if (liveChannelItemAdapter != null) liveChannelItemAdapter.notifyDataSetChanged();
                        break;
                    case 3:
                        dispSelect = !Hawk.get(HawkConfig.LIVE_HIDE_LOGO, false);
                        Hawk.put(HawkConfig.LIVE_HIDE_LOGO, dispSelect);
                        applyLiveDisplaySettings();
                        break;
                    case 4:
                        dispSelect = !Hawk.get(HawkConfig.LIVE_HIDE_EPG, false);
                        Hawk.put(HawkConfig.LIVE_HIDE_EPG, dispSelect);
                        break;
                    case 5:
                        dispSelect = !Hawk.get(HawkConfig.LIVE_HIDE_NUMBER, false);
                        Hawk.put(HawkConfig.LIVE_HIDE_NUMBER, dispSelect);
                        applyLiveDisplaySettings();
                        if (liveChannelItemAdapter != null) liveChannelItemAdapter.notifyDataSetChanged();
                        break;
                    case 6: {
                        // 改弹窗选值：原来点一次循环 +1，但行名后缀被列宽截断（marquee 省略），点了看不见变化、像点不动
                        String[] sizeOptions = new String[13];
                        for (int i = 0; i < 13; i++) {
                            int v = i - 6;
                            sizeOptions[i] = v > 0 ? "+" + v : "" + v;
                        }
                        int curSize = Hawk.get(HawkConfig.LIVE_TEXT_SIZE, 0);
                        new LiveOptionDialog(LivePlayActivity.this, "文字大小", sizeOptions, clampIdx(curSize + 6, sizeOptions.length), new LiveOptionDialog.OnSelectListener() {
                            @Override
                            public void onSelect(int index) {
                                int size = index - 6;
                                Hawk.put(HawkConfig.LIVE_TEXT_SIZE, size);
                                liveSettingGroupList.get(5).getLiveSettingItems().get(6).setItemName("文字大小（" + (size > 0 ? "+" + size : "" + size) + "）");
                                liveSettingItemAdapter.notifyDataSetChanged();
                                if (liveChannelItemAdapter != null) liveChannelItemAdapter.notifyDataSetChanged();
                            }
                        }).show();
                        break;
                    }
                    case 8:
                        dispSelect = !Hawk.get(HawkConfig.LIVE_PLAYBACK_BADGE, true);
                        Hawk.put(HawkConfig.LIVE_PLAYBACK_BADGE, dispSelect);
                        updatePlaybackBadge();
                        break;
                    case 7: {
                        // 同文字大小：改弹窗选值（原循环切换无可见反馈）
                        String[] styleNames = {"标准", "简洁", "详细"};
                        new LiveOptionDialog(LivePlayActivity.this, "信息面板", styleNames, clampIdx(Hawk.get(HawkConfig.LIVE_INFO_STYLE, 0), styleNames.length), new LiveOptionDialog.OnSelectListener() {
                            @Override
                            public void onSelect(int index) {
                                Hawk.put(HawkConfig.LIVE_INFO_STYLE, index);
                                liveSettingGroupList.get(5).getLiveSettingItems().get(7).setItemName("信息面板（" + styleNames[index] + "）");
                                liveSettingItemAdapter.notifyDataSetChanged();
                                applyLiveDisplaySettings();
                            }
                        }).show();
                        break;
                    }
                }
                liveSettingItemAdapter.selectItem(position, dispSelect, false);
                break;
            case 6://偏好设置
                boolean prefSelect = false;
                switch (position) {
                    case 0:
                        prefSelect = !Hawk.get(HawkConfig.LIVE_DECODE_MEMORY, true);
                        Hawk.put(HawkConfig.LIVE_DECODE_MEMORY, prefSelect);
                        break;
                    case 1:
                        prefSelect = !Hawk.get(HawkConfig.LIVE_CHANNEL_REVERSE, false);
                        Hawk.put(HawkConfig.LIVE_CHANNEL_REVERSE, prefSelect);
                        break;
                    case 2:
                        prefSelect = !Hawk.get(HawkConfig.LIVE_TIME_SHIFT, true);
                        Hawk.put(HawkConfig.LIVE_TIME_SHIFT, prefSelect);
                        break;
                    case 3:
                        prefSelect = !Hawk.get(HawkConfig.LIVE_TRACK_MEMORY, false);
                        Hawk.put(HawkConfig.LIVE_TRACK_MEMORY, prefSelect);
                        break;
                    case 4:
                        prefSelect = !Hawk.get(HawkConfig.LIVE_QUICK_EXIT, false);
                        Hawk.put(HawkConfig.LIVE_QUICK_EXIT, prefSelect);
                        break;
                    case 5:
                        prefSelect = !Hawk.get(HawkConfig.LIVE_BOOT_START, false);
                        Hawk.put(HawkConfig.LIVE_BOOT_START, prefSelect);
                        break;
                }
                liveSettingItemAdapter.selectItem(position, prefSelect, false);
                break;
            case 7://界面设置
                boolean uiSelect = false;
                switch (position) {
                    case 0:
                        uiSelect = !Hawk.get(HawkConfig.LIVE_LOCAL_VIDEO, true);
                        Hawk.put(HawkConfig.LIVE_LOCAL_VIDEO, uiSelect);
                        break;
                    case 1:
                        uiSelect = !Hawk.get(HawkConfig.LIVE_LOCAL_MUSIC, true);
                        Hawk.put(HawkConfig.LIVE_LOCAL_MUSIC, uiSelect);
                        break;
                    case 2:
                        uiSelect = !Hawk.get(HawkConfig.LIVE_AUDIO_WALLPAPER, true);
                        Hawk.put(HawkConfig.LIVE_AUDIO_WALLPAPER, uiSelect);
                        if (!uiSelect && audioWallpaper != null) audioWallpaper.setVisibility(View.GONE);
                        break;
                    case 3: {
                        int ss = (Hawk.get(HawkConfig.LIVE_SCREENSAVER, 0) + 1) % 3;
                        Hawk.put(HawkConfig.LIVE_SCREENSAVER, ss);
                        String[] ssNames = {"关", "动态", "静态"};
                        liveSettingGroupList.get(7).getLiveSettingItems().get(3).setItemName("屏保（" + ssNames[ss] + "）");
                        liveSettingItemAdapter.notifyDataSetChanged();
                        if (ss == 0) hideScreensaver();
                        resetScreensaverTimer();
                        break;
                    }
                }
                liveSettingItemAdapter.selectItem(position, uiSelect, false);
                break;
            case 8://其他设置
                switch (position) {
                    case 0:
                        toggleAiSubtitle();
                        liveSettingItemAdapter.selectItem(position, asrOn, false);
                        break;
                    case 1: {
                        boolean trSelect = !Hawk.get(HawkConfig.LIVE_AI_TRANSLATE, false);
                        Hawk.put(HawkConfig.LIVE_AI_TRANSLATE, trSelect);
                        liveSettingItemAdapter.selectItem(position, trSelect, false);
                        break;
                    }
                    case 2:
                        startLiveRecord();
                        break;
                    case 3:
                        stopLiveRecord();
                        break;
                }
                break;
            case 9://更多管理
                switch (position) {
                    case 0:
                        showDecodeConfigDialog();
                        break;
                    case 1:
                        doBackupConfig();
                        break;
                    case 2:
                        doRestoreConfig();
                        break;
                    case 3:
                        startActivity(new Intent(LivePlayActivity.this, SettingActivity.class));
                        break;
                    case 4:
                        finish();
                        break;
                }
                break;
            case 10://相关信息
                switch (position) {
                    case 0:
                        showMediaInfo();
                        break;
                    case 1:
                        showDeviceInfo();
                        break;
                    case 2:
                        showAppInfo();
                        break;
                    case 3:
                        showOpLog();
                        break;
                }
                break;
        }
        mHandler.removeCallbacks(mHideSettingLayoutRun);
        mHandler.postDelayed(mHideSettingLayoutRun, OVERLAY_HIDE_DELAY_MS);
    }

    private void initLiveChannelList() {
        OpLog.log(mContext, "进入直播页");
        List<LiveChannelGroup> list = ApiConfig.get().getChannelGroupList();
        if (list.isEmpty()) {
            // 独立直播地址冷启动加载：没有点播接口时 ApiConfig 的频道列表永远为空，
            // 而 Hawk 里的 LIVE_URL 原本只在接口解析时才被消费——纯直播用户在设置里填了地址、
            // 重启应用后列表仍为空。这里用与历史切换同款的 proxy 包装直接加载它（含 Xtream JSON 规格，
            // loadProxyLives 解码后会自行分流）
            String savedLiveUrl = Hawk.get(HawkConfig.LIVE_URL, "");
            if (!savedLiveUrl.isEmpty()) {
                try {
                    String encoded = Base64.encodeToString(savedLiveUrl.getBytes("UTF-8"), Base64.DEFAULT | Base64.URL_SAFE | Base64.NO_WRAP);
                    loadProxyLives("http://127.0.0.1:9978/proxy?do=live&type=txt&ext=" + encoded);
                    return;
                } catch (Throwable th) {
                    th.printStackTrace();
                }
            }
            // 纯直播：没有频道时不能 finish——首页已关闭，finish 等于退出应用（看起来像闪退）。
            // 留在直播页，用户按菜单键进「应用设置」添加直播地址即可；本地媒体组照常追加展示
            appendLocalMediaGroups();
            showSuccess();
            if (liveChannelGroupList.isEmpty()) {
                Toast.makeText(App.getInstance(), getString(R.string.act_live_play_empty_live_url), Toast.LENGTH_LONG).show();
            } else {
                initLiveState();
            }
            return;
        }

        if (list.size() == 1 && list.get(0).getGroupName().startsWith("http://127.0.0.1")) {
            loadProxyLives(list.get(0).getGroupName());
        } else {
            liveChannelGroupList.clear();
            liveChannelGroupList.addAll(list);
            appendLocalMediaGroups();
            showSuccess();
            initLiveState();
        }
    }

    //加载列表
    public void loadProxyLives(String url) {
        try {
            Uri parsedUrl = Uri.parse(url);
            url = new String(Base64.decode(parsedUrl.getQueryParameter("ext"), Base64.DEFAULT | Base64.URL_SAFE | Base64.NO_WRAP), "UTF-8");
            if (url.equals("")) {
                Toast.makeText(App.getInstance(), getString(R.string.act_live_play_empty_live_url), Toast.LENGTH_LONG).show();
                showSuccess();
                return;
            }
        } catch (Throwable th) {
            Toast.makeText(App.getInstance(), getString(R.string.act_live_play_empty_channel), Toast.LENGTH_SHORT).show();
            showSuccess();
            return;
        }
        // Xtream 规格（JSON 地址）：后台拉分类与频道拼 m3u，再走同一套解析
        final org.json.JSONObject xtreamSpec = com.github.tvbox.osc.util.live.Xtream.parseSpec(url);
        if (xtreamSpec != null) {
            showLoading();
            new Thread(new Runnable() {
                @Override
                public void run() {
                    try {
                        final String m3u = com.github.tvbox.osc.util.live.Xtream.fetchM3u(xtreamSpec);
                        runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                onLivesLoaded(m3u);
                            }
                        });
                    } catch (Exception e) {
                        runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                Toast.makeText(App.getInstance(), getString(R.string.act_live_play_network_error), Toast.LENGTH_LONG).show();
                                showSuccess();
                            }
                        });
                    }
                }
            }).start();
            return;
        }
        // 本地文件订阅（file://、绝对路径、clan://localhost/）：直接读文件内容，走同一套解析
        if (url.startsWith("file://") || url.startsWith("/") || url.startsWith("clan://localhost/")) {
            showLoading();
            final String localAddress = url;
            new Thread(new Runnable() {
                @Override
                public void run() {
                    try {
                        String path = localAddress;
                        if (path.startsWith("clan://localhost/")) {
                            path = android.os.Environment.getExternalStorageDirectory().getAbsolutePath() + "/" + path.substring("clan://localhost/".length());
                        } else if (path.startsWith("file://")) {
                            path = path.substring("file://".length());
                        }
                        java.io.File file = new java.io.File(path);
                        java.io.FileInputStream input = new java.io.FileInputStream(file);
                        java.io.ByteArrayOutputStream buffer = new java.io.ByteArrayOutputStream();
                        byte[] chunk = new byte[8192];
                        int read;
                        while ((read = input.read(chunk)) != -1) {
                            buffer.write(chunk, 0, read);
                        }
                        input.close();
                        byte[] bytes = buffer.toByteArray();
                        String content = new String(bytes, "UTF-8");
                        if (content.contains("�")) {
                            try {
                                content = new String(bytes, "GBK");
                            } catch (Throwable ignored) {
                            }
                        }
                        final String text = content;
                        runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                onLivesLoaded(text);
                            }
                        });
                    } catch (Throwable th) {
                        runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                Toast.makeText(App.getInstance(), getString(R.string.act_live_play_network_error), Toast.LENGTH_LONG).show();
                                showSuccess();
                            }
                        });
                    }
                }
            }).start();
            return;
        }
        showLoading();
        OkGo.<String>get(url).execute(new AbsCallback<String>() {

            @Override
            public String convertResponse(okhttp3.Response response) throws Throwable {
                return response.body().string();
            }

            @Override
            public void onSuccess(Response<String> response) {
                onLivesLoaded(response.body());
            }

            @Override
            public void onError(Response<String> response) {
                super.onError(response);
                Toast.makeText(App.getInstance(), getString(R.string.act_live_play_network_error), Toast.LENGTH_LONG).show();
                showSuccess();
            }
        });
    }

    // 本地媒体：扫描存储根目录 videoFile/musicFile 文件夹，追加为本地分组（酷9 同款约定）
    private void appendLocalMediaGroups() {
        try {
            int total = 0;
            for (LiveChannelGroup g : liveChannelGroupList) {
                if (g.getLiveChannels() != null) total += g.getLiveChannels().size();
            }
            if (Hawk.get(HawkConfig.LIVE_LOCAL_VIDEO, true)) {
                LiveChannelGroup group = buildLocalGroup("本地视频", "videoFile",
                        new String[]{".mp4", ".mkv", ".ts", ".flv", ".avi", ".mov", ".webm", ".m3u8"}, total);
                if (group != null) {
                    total += group.getLiveChannels().size();
                    liveChannelGroupList.add(group);
                }
            }
            if (Hawk.get(HawkConfig.LIVE_LOCAL_MUSIC, true)) {
                LiveChannelGroup group = buildLocalGroup("本地音乐", "musicFile",
                        new String[]{".mp3", ".flac", ".aac", ".m4a", ".wav", ".ogg"}, total);
                if (group != null) liveChannelGroupList.add(group);
            }
        } catch (Throwable th) {
            th.printStackTrace();
        }
    }

    private LiveChannelGroup buildLocalGroup(String groupName, String folderName, String[] extensions, int numStart) {
        File dir = new File(android.os.Environment.getExternalStorageDirectory(), folderName);
        File[] files = dir.listFiles();
        if (files == null || files.length == 0) return null;
        java.util.Arrays.sort(files, new java.util.Comparator<File>() {
            @Override
            public int compare(File a, File b) {
                return a.getName().compareToIgnoreCase(b.getName());
            }
        });
        ArrayList<LiveChannelItem> items = new ArrayList<>();
        int num = numStart;
        for (File file : files) {
            if (!file.isFile()) continue;
            String lower = file.getName().toLowerCase(java.util.Locale.ROOT);
            boolean match = false;
            for (String ext : extensions) {
                if (lower.endsWith(ext)) {
                    match = true;
                    break;
                }
            }
            if (!match) continue;
            LiveChannelItem item = new LiveChannelItem();
            String name = file.getName();
            int dot = name.lastIndexOf('.');
            item.setChannelName(dot > 0 ? name.substring(0, dot) : name);
            item.setChannelIndex(items.size());
            item.setChannelNum(++num);
            ArrayList<String> urls = new ArrayList<>();
            urls.add(android.net.Uri.fromFile(file).toString());
            item.setChannelUrls(urls);
            ArrayList<String> names = new ArrayList<>();
            names.add("本地");
            item.setChannelSourceNames(names);
            items.add(item);
        }
        if (items.isEmpty()) return null;
        LiveChannelGroup group = new LiveChannelGroup();
        group.setGroupName(groupName);
        group.setGroupPassword("");
        group.setGroupIndex(liveChannelGroupList.size());
        group.setLiveChannels(items);
        return group;
    }

    // 列表文本（txt/m3u 或 Xtream 拼出的 m3u）统一入口：解析、建组、进入直播
    private void onLivesLoaded(String content) {
        JsonArray livesArray;
        LinkedHashMap<String, LinkedHashMap<String, ArrayList<String>>> linkedHashMap = new LinkedHashMap<>();
        TxtSubscribe.parse(linkedHashMap, content);
        livesArray = TxtSubscribe.live2JsonArray(linkedHashMap);

        ApiConfig.get().loadLives(livesArray);
        List<LiveChannelGroup> list = ApiConfig.get().getChannelGroupList();
        if (list.isEmpty()) {
            // 同 initLiveChannelList：解析不到频道也不退出，留在直播页（理由同上）
            appendLocalMediaGroups();
            showSuccess();
            if (liveChannelGroupList.isEmpty()) {
                Toast.makeText(App.getInstance(), getString(R.string.act_live_play_empty_live_url), Toast.LENGTH_LONG).show();
            } else {
                initLiveState();
            }
            return;
        }
        liveChannelGroupList.clear();
        liveChannelGroupList.addAll(list);
        appendLocalMediaGroups();

        mHandler.post(new Runnable() {
            @Override
            public void run() {
                LivePlayActivity.this.showSuccess();
                initLiveState();
            }
        });
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    public void refresh(RefreshEvent event) {
        if (event.type == RefreshEvent.TYPE_PUSH_URL) {
            // 遥控/网页推送的地址直接在直播页播放（纯直播下不再经 HomeActivity）
            String pushUrl = event.obj == null ? "" : event.obj.toString();
            if (!pushUrl.isEmpty() && mVideoView != null) {
                mVideoView.release();
                mVideoView.setUrl(pushUrl, setPlayHeaders(pushUrl));
                mVideoView.start();
                Toast.makeText(mContext, "正在播放推送地址", Toast.LENGTH_SHORT).show();
            }
            return;
        }
        if (event.type == RefreshEvent.TYPE_LIVE_URL_CHANGE) {
            // 网页扫码输入提交的直播地址（9978 服务页）：纯直播下由直播页消费（原先只有首页处理，纯直播后无人消费）
            String liveUrl = event.obj == null ? "" : event.obj.toString();
            if (!liveUrl.isEmpty()) {
                activateLiveUrl(liveUrl);
                Toast.makeText(mContext, "已切换直播地址", Toast.LENGTH_SHORT).show();
            }
            return;
        }
        if (event.type == RefreshEvent.TYPE_EPG_URL_CHANGE) {
            String epgUrl = event.obj == null ? "" : event.obj.toString();
            if (!epgUrl.isEmpty()) activateEpgUrl(epgUrl);
            return;
        }
        if (event.type == RefreshEvent.TYPE_LIVEPLAY_UPDATE) {
            Bundle bundle = (Bundle) event.obj;
            int channelGroupIndex = bundle.getInt("groupIndex", 0);
            int liveChannelIndex = bundle.getInt("channelIndex", 0);
            if (channelGroupIndex != liveChannelGroupAdapter.getSelectedGroupIndex())
                selectChannelGroup(channelGroupIndex, true, liveChannelIndex);
            else {
                clickLiveChannel(liveChannelIndex);
                mGroupGridView.scrollToPosition(channelGroupIndex);
                mChannelGridView.scrollToPosition(liveChannelIndex);
                playChannel(channelGroupIndex, liveChannelIndex, false);
            }
        }
    }

    private void initLiveState() {
        int lastChannelGroupIndex = -1;
        int lastLiveChannelIndex = -1;
        Intent intent = getIntent();
        if (intent != null && intent.getExtras() != null) {
            Bundle bundle = intent.getExtras();
            lastChannelGroupIndex = bundle.getInt("groupIndex", 0);
            lastLiveChannelIndex = bundle.getInt("channelIndex", 0);
        } else {
            Pair<Integer, Integer> lastChannel = JavaUtil.findLiveLastChannel(liveChannelGroupList);
            lastChannelGroupIndex = lastChannel.getFirst();
            lastLiveChannelIndex = lastChannel.getSecond();
        }

        livePlayerManager.init(mVideoView);
        showTime();
        showNetSpeed();
        tvLeftChannelListLayout.setVisibility(View.INVISIBLE);
        tvRightSettingLayout.setVisibility(View.INVISIBLE);

        liveChannelGroupAdapter.setNewData(liveChannelGroupList);
        selectChannelGroup(lastChannelGroupIndex, false, lastLiveChannelIndex);
    }

    private boolean isListOrSettingLayoutVisible() {
        return tvLeftChannelListLayout.getVisibility() == View.VISIBLE || tvRightSettingLayout.getVisibility() == View.VISIBLE;
    }

    private void initLiveSettingGroupList() {
        // 按酷9的两级结构重组：线路选择 / 播放设置（比例+解码+超时+重连+倍速五段合一）/ 音轨选择 /
        // 分类管理 / 订阅管理 / 显示设置 / 偏好设置 / 界面设置 / 其他设置 / 更多管理
        ArrayList<String> groupNames = new ArrayList<>(Arrays.asList("线路选择", "播放设置", "音轨选择", "分类管理", "订阅管理", "显示设置", "偏好设置", "界面设置", "其他设置", "更多管理", "相关信息"));
        ArrayList<ArrayList<String>> itemsArrayList = new ArrayList<>();
        ArrayList<String> sourceItems = new ArrayList<>();
        ArrayList<String> playItems = new ArrayList<>(Arrays.asList("解码方式", "画面比例", "超时换源", "断线重连", "播放倍速", "渲染类型", "RTSP通道", "时移设置", "回放设置"));
        ArrayList<String> categoryItems = new ArrayList<>(Arrays.asList("跨选分类", "关闭密码"));
        ArrayList<String> subscribeItems = new ArrayList<>(Arrays.asList("频道搜索", "列表订阅", "EPG订阅", "推送频道"));
        ArrayList<String> displayItems = new ArrayList<>(Arrays.asList("显示时间", "显示网速", "列表图标", "隐藏台标", "关闭EPG", "隐藏频道号", "文字大小", "信息面板", "回放标识"));
        ArrayList<String> personalItems = new ArrayList<>(Arrays.asList("解码记忆", "换台反转", "时移回看", "轨道记忆", "快速退出", "开机自启"));
        ArrayList<String> uiItems = new ArrayList<>(Arrays.asList("本地视频", "本地音乐", "音频壁纸", "屏保"));
        ArrayList<String> otherItems = new ArrayList<>(Arrays.asList("AI字幕", "字幕翻译", "开始录制", "停止录制"));
        ArrayList<String> manageItems = new ArrayList<>(Arrays.asList("解码配置", "备份配置", "恢复配置", "应用设置", "退出直播"));
        ArrayList<String> infoItems = new ArrayList<>(Arrays.asList("媒体信息", "设备信息", "APP信息", "操作日志"));
        itemsArrayList.add(sourceItems);
        itemsArrayList.add(playItems);
        itemsArrayList.add(new ArrayList<String>());
        itemsArrayList.add(categoryItems);
        itemsArrayList.add(subscribeItems);
        itemsArrayList.add(displayItems);
        itemsArrayList.add(personalItems);
        itemsArrayList.add(uiItems);
        itemsArrayList.add(otherItems);
        itemsArrayList.add(manageItems);
        itemsArrayList.add(infoItems);

        liveSettingGroupList.clear();
        for (int i = 0; i < groupNames.size(); i++) {
            LiveSettingGroup liveSettingGroup = new LiveSettingGroup();
            ArrayList<LiveSettingItem> liveSettingItemList = new ArrayList<>();
            liveSettingGroup.setGroupIndex(i);
            liveSettingGroup.setGroupName(groupNames.get(i));
            for (int j = 0; j < itemsArrayList.get(i).size(); j++) {
                LiveSettingItem liveSettingItem = new LiveSettingItem();
                liveSettingItem.setItemIndex(j);
                liveSettingItem.setItemName(itemsArrayList.get(i).get(j));
                liveSettingItemList.add(liveSettingItem);
            }
            liveSettingGroup.setLiveSettingItems(liveSettingItemList);
            liveSettingGroupList.add(liveSettingGroup);
        }
        // 分类管理
        liveSettingGroupList.get(3).getLiveSettingItems().get(0).setItemSelected(Hawk.get(HawkConfig.LIVE_CROSS_GROUP, false));
        liveSettingGroupList.get(3).getLiveSettingItems().get(1).setItemSelected(Hawk.get(HawkConfig.LIVE_SKIP_PASSWORD, false));
        // 显示设置
        liveSettingGroupList.get(5).getLiveSettingItems().get(0).setItemSelected(Hawk.get(HawkConfig.LIVE_SHOW_TIME, false));
        liveSettingGroupList.get(5).getLiveSettingItems().get(1).setItemSelected(Hawk.get(HawkConfig.LIVE_SHOW_NET_SPEED, false));
        liveSettingGroupList.get(5).getLiveSettingItems().get(2).setItemSelected(Hawk.get(HawkConfig.LIVE_LIST_LOGO, true));
        liveSettingGroupList.get(5).getLiveSettingItems().get(3).setItemSelected(Hawk.get(HawkConfig.LIVE_HIDE_LOGO, false));
        liveSettingGroupList.get(5).getLiveSettingItems().get(4).setItemSelected(Hawk.get(HawkConfig.LIVE_HIDE_EPG, false));
        liveSettingGroupList.get(5).getLiveSettingItems().get(5).setItemSelected(Hawk.get(HawkConfig.LIVE_HIDE_NUMBER, false));
        int initTextSize = Hawk.get(HawkConfig.LIVE_TEXT_SIZE, 0);
        liveSettingGroupList.get(5).getLiveSettingItems().get(6).setItemName("文字大小（" + (initTextSize > 0 ? "+" + initTextSize : "" + initTextSize) + "）");
        String[] initStyleNames = {"标准", "简洁", "详细"};
        liveSettingGroupList.get(5).getLiveSettingItems().get(7).setItemName("信息面板（" + initStyleNames[Hawk.get(HawkConfig.LIVE_INFO_STYLE, 0)] + "）");
        liveSettingGroupList.get(5).getLiveSettingItems().get(8).setItemSelected(Hawk.get(HawkConfig.LIVE_PLAYBACK_BADGE, true));
        // 偏好设置（RTSP走TCP 已移入播放设置；时移总开关在此，播放设置里是时移结束行为）
        liveSettingGroupList.get(6).getLiveSettingItems().get(0).setItemSelected(Hawk.get(HawkConfig.LIVE_DECODE_MEMORY, true));
        liveSettingGroupList.get(6).getLiveSettingItems().get(1).setItemSelected(Hawk.get(HawkConfig.LIVE_CHANNEL_REVERSE, false));
        liveSettingGroupList.get(6).getLiveSettingItems().get(2).setItemSelected(Hawk.get(HawkConfig.LIVE_TIME_SHIFT, true));
        liveSettingGroupList.get(6).getLiveSettingItems().get(3).setItemSelected(Hawk.get(HawkConfig.LIVE_TRACK_MEMORY, false));
        liveSettingGroupList.get(6).getLiveSettingItems().get(4).setItemSelected(Hawk.get(HawkConfig.LIVE_QUICK_EXIT, false));
        liveSettingGroupList.get(6).getLiveSettingItems().get(5).setItemSelected(Hawk.get(HawkConfig.LIVE_BOOT_START, false));
        // 界面设置
        liveSettingGroupList.get(7).getLiveSettingItems().get(0).setItemSelected(Hawk.get(HawkConfig.LIVE_LOCAL_VIDEO, true));
        liveSettingGroupList.get(7).getLiveSettingItems().get(1).setItemSelected(Hawk.get(HawkConfig.LIVE_LOCAL_MUSIC, true));
        liveSettingGroupList.get(7).getLiveSettingItems().get(2).setItemSelected(Hawk.get(HawkConfig.LIVE_AUDIO_WALLPAPER, true));
        String[] initSsNames = {"关", "动态", "静态"};
        liveSettingGroupList.get(7).getLiveSettingItems().get(3).setItemName("屏保（" + initSsNames[Hawk.get(HawkConfig.LIVE_SCREENSAVER, 0)] + "）");
        // 其他设置
        liveSettingGroupList.get(8).getLiveSettingItems().get(0).setItemSelected(Hawk.get(HawkConfig.LIVE_AI_SUBTITLE, false));
        liveSettingGroupList.get(8).getLiveSettingItems().get(1).setItemSelected(Hawk.get(HawkConfig.LIVE_AI_TRANSLATE, false));
    }

    // 播放设置是分类式（酷9 风格）：每行一个分类，行尾括注当前值，点开弹窗选值
    private void syncPlaySettingLabels() {
        try {
            String[] decodeNames = {"系统", "ijk硬解", "ijk软解", "exo硬解", "exo软解", "mpv硬解", "mpv软解", "自动"};
            String[] scaleNames = {"默认", "16:9", "4:3", "填充", "原始", "裁剪", "电影"};
            String[] timeoutNames = {"关", "5s", "10s", "15s", "20s", "25s", "30s"};
            String[] reconnectNames = {"关", "1s", "3s", "5s", "10s", "20s"};
            String[] speedNames = {"1.0", "1.25", "1.5", "2.0", "2.5", "3.0", "0.5"};
            java.util.List<LiveSettingItem> items = liveSettingGroupList.get(1).getLiveSettingItems();
            items.get(0).setItemName("解码方式（" + decodeNames[clampIdx(livePlayerManager.getLivePlayerType(), 8)] + "）");
            items.get(1).setItemName("画面比例（" + scaleNames[clampIdx(livePlayerManager.getLivePlayerScale(), 7)] + "）");
            items.get(2).setItemName("超时换源（" + timeoutNames[clampIdx(Hawk.get(HawkConfig.LIVE_CONNECT_TIMEOUT, 2), 7)] + "）");
            items.get(3).setItemName("断线重连（" + reconnectNames[clampIdx(Hawk.get(HawkConfig.LIVE_RECONNECT, 0), 6)] + "）");
            items.get(4).setItemName("播放倍速（" + speedNames[clampIdx(Hawk.get(HawkConfig.LIVE_SPEED_INDEX, 0), 7)] + "）");
            items.get(5).setItemName("渲染类型（" + (livePlayerManager.getLiveRenderType() == 1 ? "SurfaceView" : "TextureView") + "）");
            items.get(6).setItemName("RTSP通道（" + (Hawk.get(HawkConfig.LIVE_RTSP_TCP, true) ? "TCP" : "UDP") + "）");
            items.get(7).setItemName("时移设置（" + (Hawk.get(HawkConfig.LIVE_SHIFT_END_MODE, 0) == 1 ? "返回直播" : "下一个节目") + "）");
            items.get(8).setItemName("回放设置（" + (Hawk.get(HawkConfig.LIVE_PLAYBACK_TYPE, 0) == 1 ? "SeekTo" : "重载") + "）");
            liveSettingItemAdapter.notifyDataSetChanged();
        } catch (Throwable th) {
            th.printStackTrace();
        }
    }

    private int clampIdx(int value, int size) {
        return value < 0 ? 0 : (value >= size ? size - 1 : value);
    }

    private void showPlayOptionDialog(final int category) {
        String title;
        String[] options;
        int current;
        switch (category) {
            case 0:
                title = "解码方式";
                options = new String[]{"系统", "ijk硬解", "ijk软解", "exo硬解", "exo软解", "mpv硬解", "mpv软解", "自动"};
                current = livePlayerManager.getLivePlayerType();
                break;
            case 1:
                title = "画面比例";
                options = new String[]{"默认", "16:9", "4:3", "填充", "原始", "裁剪", "电影"};
                current = livePlayerManager.getLivePlayerScale();
                break;
            case 2:
                title = "超时换源";
                options = new String[]{"关", "5s", "10s", "15s", "20s", "25s", "30s"};
                current = Hawk.get(HawkConfig.LIVE_CONNECT_TIMEOUT, 2);
                break;
            case 3:
                title = "断线重连";
                options = new String[]{"关", "1s", "3s", "5s", "10s", "20s"};
                current = Hawk.get(HawkConfig.LIVE_RECONNECT, 0);
                break;
            case 4:
                title = "播放倍速";
                options = new String[]{"1.0", "1.25", "1.5", "2.0", "2.5", "3.0", "0.5"};
                current = Hawk.get(HawkConfig.LIVE_SPEED_INDEX, 0);
                break;
            case 5:
                title = "渲染类型";
                options = new String[]{"TextureView", "SurfaceView"};
                current = livePlayerManager.getLiveRenderType();
                break;
            case 6:
                title = "RTSP通道";
                options = new String[]{"TCP", "UDP"};
                current = Hawk.get(HawkConfig.LIVE_RTSP_TCP, true) ? 0 : 1;
                break;
            case 7:
                title = "时移设置";
                options = new String[]{"播放下一个节目", "结束返回直播"};
                current = Hawk.get(HawkConfig.LIVE_SHIFT_END_MODE, 0);
                break;
            default:
                title = "回放设置";
                options = new String[]{"重载时移URL", "播放器SeekTo"};
                current = Hawk.get(HawkConfig.LIVE_PLAYBACK_TYPE, 0);
                break;
        }
        new LiveOptionDialog(this, title, options, clampIdx(current, options.length), new LiveOptionDialog.OnSelectListener() {
            @Override
            public void onSelect(int index) {
                applyPlayOption(category, index);
                syncPlaySettingLabels();
            }
        }).show();
    }

    private void applyPlayOption(int category, int index) {
        switch (category) {
            case 0: // 解码方式
                if (currentLiveChannelItem == null) {
                    livePlayerManager.changeLivePlayerType(mVideoView, index, null, null);
                } else {
                    mVideoView.release();
                    livePlayerManager.changeLivePlayerType(mVideoView, index, currentLiveChannelItem.getChannelName(), currentLiveChannelItem.getUrl());
                    mVideoView.setUrl(currentLiveChannelItem.getUrl(), setPlayHeaders(currentLiveChannelItem.getUrl()));
                    mVideoView.start();
                }
                break;
            case 1: // 画面比例
                livePlayerManager.changeLivePlayerScale(mVideoView, index, currentLiveChannelItem == null ? null : currentLiveChannelItem.getChannelName(), currentLiveChannelItem == null ? null : currentLiveChannelItem.getUrl());
                break;
            case 2: // 超时换源
                Hawk.put(HawkConfig.LIVE_CONNECT_TIMEOUT, index);
                break;
            case 3: // 断线重连
                Hawk.put(HawkConfig.LIVE_RECONNECT, index);
                liveReconnectAttempts = 0;
                break;
            case 4: // 播放倍速
                Hawk.put(HawkConfig.LIVE_SPEED_INDEX, index);
                mVideoView.setSpeed(LIVE_SPEEDS[index]);
                break;
            case 5: // 渲染类型（全局 Hawk 值，updateCfg 直接读；有频道时重播生效）
                if (currentLiveChannelItem == null) {
                    livePlayerManager.changeLiveRenderType(mVideoView, index);
                } else {
                    mVideoView.release();
                    livePlayerManager.changeLiveRenderType(mVideoView, index);
                    mVideoView.setUrl(currentLiveChannelItem.getUrl(), setPlayHeaders(currentLiveChannelItem.getUrl()));
                    mVideoView.start();
                }
                break;
            case 6: // RTSP通道（各引擎建源时读，下次建源生效；有频道则重播当前频道）
                Hawk.put(HawkConfig.LIVE_RTSP_TCP, index == 0);
                if (currentLiveChannelItem != null) replayChannel();
                break;
            case 7: // 时移设置（放完后的行为）
                Hawk.put(HawkConfig.LIVE_SHIFT_END_MODE, index);
                break;
            case 8: // 回放设置（切节目时重载地址或在窗口内 SeekTo）
                Hawk.put(HawkConfig.LIVE_PLAYBACK_TYPE, index);
                break;
        }
    }

    // 订阅管理：列表订阅/EPG订阅共用一个弹窗——沿用应用自带 ApiDialog 版式（扫码 + 直播/EPG/代理字段），
    // 去掉数据源地址一行；直播源地址旁可「选择」本地文件订阅
    private void showLiveSubscribeDialog() {
        showLiveApiDialog();
    }

    private void showLiveApiDialog() {
        LiveApiDialog dialog = new LiveApiDialog(this);
        dialog.setOnSubmitListener(new LiveApiDialog.OnSubmitListener() {
            @Override
            public void onSubmit(String liveUrl, String epgUrl) {
                if (!liveUrl.isEmpty()) activateLiveUrl(liveUrl);
                if (!epgUrl.isEmpty()) activateEpgUrl(epgUrl);
            }
        });
        dialog.show();
    }

    // 启用一个直播订阅地址：存当前值、补进历史、走 proxy 包装加载（Xtream JSON 由 loadProxyLives 内部分流）
    private void activateLiveUrl(String liveURL) {
        Hawk.put(HawkConfig.LIVE_URL, liveURL);
        ArrayList<String> history = Hawk.get(HawkConfig.LIVE_HISTORY, new ArrayList<String>());
        if (!history.contains(liveURL)) {
            history.add(liveURL);
            Hawk.put(HawkConfig.LIVE_HISTORY, history);
        }
        liveChannelGroupList.clear();
        try {
            String encoded = Base64.encodeToString(liveURL.getBytes("UTF-8"), Base64.DEFAULT | Base64.URL_SAFE | Base64.NO_WRAP);
            loadProxyLives("http://127.0.0.1:9978/proxy?do=live&type=txt&ext=" + encoded);
        } catch (Throwable th) {
            th.printStackTrace();
        }
    }

    // 启用一个 EPG 订阅地址：存当前值、补进历史、清缓存重新拉取
    private void activateEpgUrl(String epgURL) {
        Hawk.put(HawkConfig.EPG_URL, epgURL);
        ArrayList<String> history = Hawk.get(HawkConfig.EPG_HISTORY, new ArrayList<String>());
        if (!history.contains(epgURL)) {
            history.add(epgURL);
            Hawk.put(HawkConfig.EPG_HISTORY, history);
        }
        epgStringAddress = epgURL;
        hsEpg.clear();
        getEpg(new Date());
        Toast.makeText(LivePlayActivity.this, "EPG 已切换", Toast.LENGTH_SHORT).show();
    }

    // 备份配置：全部设置（订阅/偏好/各种记忆）打成 JSON 放 /sdcard/Box/backup/，换包名/换设备靠它搬家
    private void doBackupConfig() {
        new Thread(new Runnable() {
            @Override
            public void run() {
                final String path = BackupUtil.backup(mContext);
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        Toast.makeText(mContext, path != null ? "已备份到 " + path : "备份失败：请先在订阅管理里授予存储权限", Toast.LENGTH_LONG).show();
                    }
                });
            }
        }).start();
    }

    // 恢复配置：列出已有备份（新到旧），选一个写回全部设置，完成后自动重启生效
    private void doRestoreConfig() {
        final java.util.List<java.io.File> files = BackupUtil.listBackups();
        if (files.isEmpty()) {
            Toast.makeText(mContext, "未找到备份文件（/sdcard/Box/backup/）", Toast.LENGTH_SHORT).show();
            return;
        }
        String[] names = new String[files.size()];
        for (int i = 0; i < files.size(); i++) {
            names[i] = files.get(i).getName().replace("backup_", "备份 ").replace(".json", "").replace("_", " ");
        }
        new LiveOptionDialog(this, "选择备份恢复", names, 0, new LiveOptionDialog.OnSelectListener() {
            @Override
            public void onSelect(final int index) {
                new Thread(new Runnable() {
                    @Override
                    public void run() {
                        final boolean ok = BackupUtil.restore(mContext, files.get(index));
                        runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                if (ok) {
                                    restartAfterRestore();
                                } else {
                                    Toast.makeText(mContext, "恢复失败：备份文件损坏或无存储权限", Toast.LENGTH_LONG).show();
                                }
                            }
                        });
                    }
                }).start();
            }
        }).show();
    }

    // 恢复后重启应用让全部设置重新加载（定时拉起新进程后自杀）
    private void restartAfterRestore() {
        Toast.makeText(mContext, "恢复完成，正在重启", Toast.LENGTH_SHORT).show();
        mHandler.postDelayed(new Runnable() {
            @Override
            public void run() {
                try {
                    Intent launch = getPackageManager().getLaunchIntentForPackage(getPackageName());
                    if (launch != null) {
                        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                        int flags = android.os.Build.VERSION.SDK_INT >= 23 ? android.app.PendingIntent.FLAG_IMMUTABLE : 0;
                        android.app.PendingIntent pi = android.app.PendingIntent.getActivity(LivePlayActivity.this, 0, launch, flags);
                        android.app.AlarmManager am = (android.app.AlarmManager) getSystemService(Context.ALARM_SERVICE);
                        if (am != null) am.set(android.app.AlarmManager.RTC, System.currentTimeMillis() + 400, pi);
                    }
                } catch (Throwable ignored) {
                }
                android.os.Process.killProcess(android.os.Process.myPid());
            }
        }, 600);
    }

    // 更多管理：解码配置（仿酷9：IJK / EXO / MPV 各一份详细参数，改完下次播放生效）
    private void showDecodeConfigDialog() {
        new LiveOptionDialog(this, "解码配置", new String[]{"IJK设置", "EXO设置", "MPV设置"}, -1, new LiveOptionDialog.OnSelectListener() {
            @Override
            public void onSelect(int index) {
                if (index == 0) showIjkSettings();
                else if (index == 1) showExoSettings();
                else showMpvSettings();
            }
        }).show();
    }

    private void showIjkSettings() {
        int codecIdx = "硬解码".equals(Hawk.get(HawkConfig.IJK_CODEC, "软解码")) ? 0 : 1;
        int cacheIdx = Hawk.get(HawkConfig.IJK_CACHE_PLAY, false) ? 1 : 0;
        java.util.List<com.github.tvbox.osc.ui.dialog.LiveGridSettingsDialog.Field> fields = new java.util.ArrayList<>();
        fields.add(new com.github.tvbox.osc.ui.dialog.LiveGridSettingsDialog.Field("解码方式", new String[]{"硬解码", "软解码"}, codecIdx, 1));
        fields.add(new com.github.tvbox.osc.ui.dialog.LiveGridSettingsDialog.Field("磁盘缓存", new String[]{"关", "开"}, cacheIdx, 0));
        new com.github.tvbox.osc.ui.dialog.LiveGridSettingsDialog(this, "IJK设置", fields, new com.github.tvbox.osc.ui.dialog.LiveGridSettingsDialog.OnSaveListener() {
            @Override
            public void onSaved(int[] indices) {
                Hawk.put(HawkConfig.IJK_CODEC, indices[0] == 0 ? "硬解码" : "软解码");
                Hawk.put(HawkConfig.IJK_CACHE_PLAY, indices[1] == 1);
                applyIjkSettingsNow(indices[0] == 0);
            }
        }).show();
    }

    // IJK 设置保存后立即生效：当前引擎是 IJK 且有频道时，同步本频道解码方式并重播（磁盘缓存等构造参数随重建生效）
    private void applyIjkSettingsNow(boolean hard) {
        if (currentLiveChannelItem == null) {
            Toast.makeText(mContext, "IJK 设置已保存", Toast.LENGTH_SHORT).show();
            return;
        }
        int typeIdx = livePlayerManager.getLivePlayerType();
        if (typeIdx != 1 && typeIdx != 2) {
            Toast.makeText(mContext, "IJK 设置已保存，下次使用 IJK 时生效", Toast.LENGTH_SHORT).show();
            return;
        }
        livePlayerManager.changeLivePlayerType(mVideoView, hard ? 1 : 2, currentLiveChannelItem.getChannelName(), currentLiveChannelItem.getUrl());
        replayChannel();
        Toast.makeText(mContext, "IJK 设置已生效", Toast.LENGTH_SHORT).show();
    }

    private void showExoSettings() {
        final String[] renderers = getResources().getStringArray(R.array.media_content_ExoPlayer_renderer);
        final String[] rendererModes = getResources().getStringArray(R.array.media_content_ExoPlayer_renderer_mode);
        int decodeIdx = "软解码".equals(Hawk.get(HawkConfig.EXO_DECODE, "硬解码")) ? 1 : 0;
        java.util.List<com.github.tvbox.osc.ui.dialog.LiveGridSettingsDialog.Field> fields = new java.util.ArrayList<>();
        fields.add(new com.github.tvbox.osc.ui.dialog.LiveGridSettingsDialog.Field("解码方式", new String[]{"硬解码", "软解码"}, decodeIdx, 0));
        fields.add(new com.github.tvbox.osc.ui.dialog.LiveGridSettingsDialog.Field("渲染器", renderers, clampIdx(HawkUtils.getExoRenderer(), renderers.length), 0));
        fields.add(new com.github.tvbox.osc.ui.dialog.LiveGridSettingsDialog.Field("扩展模式", rendererModes, clampIdx(HawkUtils.getExoRendererMode(), rendererModes.length), 0));
        new com.github.tvbox.osc.ui.dialog.LiveGridSettingsDialog(this, "EXO设置", fields, new com.github.tvbox.osc.ui.dialog.LiveGridSettingsDialog.OnSaveListener() {
            @Override
            public void onSaved(int[] indices) {
                Hawk.put(HawkConfig.EXO_DECODE, indices[0] == 0 ? "硬解码" : "软解码");
                Hawk.put(HawkConfig.EXO_RENDERER, indices[1]);
                Hawk.put(HawkConfig.EXO_RENDERER_MODE, indices[2]);
                applyExoSettingsNow(indices[0] == 0);
            }
        }).show();
    }

    // EXO 设置保存后立即生效：当前引擎是 EXO 时同步本频道解码方式并重播；自动档保留自动、只重建工厂后重播
    private void applyExoSettingsNow(boolean hard) {
        if (currentLiveChannelItem == null) {
            Toast.makeText(mContext, "EXO 设置已保存", Toast.LENGTH_SHORT).show();
            return;
        }
        int typeIdx = livePlayerManager.getLivePlayerType();
        if (typeIdx == 3 || typeIdx == 4) {
            livePlayerManager.changeLivePlayerType(mVideoView, hard ? 3 : 4, currentLiveChannelItem.getChannelName(), currentLiveChannelItem.getUrl());
            replayChannel();
            Toast.makeText(mContext, "EXO 设置已生效", Toast.LENGTH_SHORT).show();
        } else if (typeIdx == 7) {
            livePlayerManager.refreshPlayer(mVideoView);
            replayChannel();
            Toast.makeText(mContext, "EXO 设置已生效", Toast.LENGTH_SHORT).show();
        } else {
            Toast.makeText(mContext, "EXO 设置已保存，下次使用 EXO 时生效", Toast.LENGTH_SHORT).show();
        }
    }

    private void showMpvSettings() {
        new com.github.tvbox.osc.ui.dialog.LiveMpvSettingsDialog(this, new com.github.tvbox.osc.ui.dialog.LiveMpvSettingsDialog.OnSaveListener() {
            @Override
            public void onSaved() {
                applyMpvSettingsNow();
            }
        }).show();
    }

    // MPV 设置保存后立即生效：当前引擎是 MPV 且有频道时，强制重建播放器工厂并重播当前频道，
    // 让新参数走 initPlayer 全量应用（含 conf 与探测/音频开关）；不是 MPV 或没频道时仅保存
    private void applyMpvSettingsNow() {
        if (currentLiveChannelItem == null) {
            Toast.makeText(mContext, "MPV 设置已保存", Toast.LENGTH_SHORT).show();
            return;
        }
        int typeIdx = livePlayerManager.getLivePlayerType();
        if (typeIdx != 5 && typeIdx != 6) {
            Toast.makeText(mContext, "MPV 设置已保存，下次使用 MPV 时生效", Toast.LENGTH_SHORT).show();
            return;
        }
        livePlayerManager.changeLivePlayerType(mVideoView, typeIdx, currentLiveChannelItem.getChannelName(), currentLiveChannelItem.getUrl());
        replayChannel();
        Toast.makeText(mContext, "MPV 设置已生效", Toast.LENGTH_SHORT).show();
    }

    // 订阅管理：推送频道（显示本机推送地址，同一局域网浏览器打开后可推送播放地址）
    private void showPushAddressDialog() {
        String ip = "";
        try {
            java.util.Enumeration<java.net.NetworkInterface> nis = java.net.NetworkInterface.getNetworkInterfaces();
            while (nis.hasMoreElements() && ip.isEmpty()) {
                java.util.Enumeration<java.net.InetAddress> addrs = nis.nextElement().getInetAddresses();
                while (addrs.hasMoreElements()) {
                    java.net.InetAddress addr = addrs.nextElement();
                    if (!addr.isLoopbackAddress() && addr instanceof java.net.Inet4Address) {
                        ip = addr.getHostAddress();
                        break;
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        String text = ip.isEmpty()
                ? "未取得局域网 IP，请确认设备已连接网络"
                : "在同一局域网的浏览器打开：\nhttp://" + ip + ":9978\n即可推送播放地址到本机";
        new com.github.tvbox.osc.ui.dialog.LiveMessageDialog(this, "推送频道", text).show();
    }

    private void showEpgSubscribeDialog() {
        showLiveApiDialog();
    }

    private void showChannelSearchDialog() {
        new LiveSearchDialog(LivePlayActivity.this, liveChannelGroupList, new LiveSearchDialog.OnSelectListener() {
            @Override
            public void onSelect(int groupIndex, int channelIndex) {
                // 与列表内点选保持一致：跨组先切组（selectChannelGroup 内含密码组拦截与列表数据加载），
                // 同组走 clickLiveChannel；两种路径都会播放并把分组/频道选中态同步到列表
                if (groupIndex != liveChannelGroupAdapter.getSelectedGroupIndex()) {
                    selectChannelGroup(groupIndex, true, channelIndex);
                } else {
                    clickLiveChannel(channelIndex);
                    mGroupGridView.scrollToPosition(groupIndex);
                    mChannelGridView.scrollToPosition(channelIndex);
                }
            }
        }).show();
    }

    // 快捷菜单（长按菜单键）
    private boolean menuLongPressed = false;
    private final Runnable mShowQuickMenuRun = new Runnable() {
        @Override
        public void run() {
            menuLongPressed = true;
            showQuickMenu();
        }
    };

    private void showQuickMenu() {
        ArrayList<String> labels = new ArrayList<>(Arrays.asList(
                "频道搜索",
                LiveRecordService.isRecording() ? "停止录制" : "开始录制",
                "EPG订阅",
                "媒体信息",
                "应用设置",
                asrOn ? "关闭AI字幕" : "AI字幕",
                "退出直播"));
        new LiveQuickMenuDialog(this, labels, new LiveQuickMenuDialog.OnActionListener() {
            @Override
            public void onAction(int index) {
                switch (index) {
                    case 0:
                        showChannelSearchDialog();
                        break;
                    case 1:
                        if (LiveRecordService.isRecording()) stopLiveRecord();
                        else startLiveRecord();
                        break;
                    case 2:
                        showEpgSubscribeDialog();
                        break;
                    case 3:
                        showMediaInfo();
                        break;
                    case 4:
                        startActivity(new Intent(LivePlayActivity.this, SettingActivity.class));
                        break;
                    case 5:
                        toggleAiSubtitle();
                        syncAiPrefItems();
                        break;
                    case 6:
                        finish();
                        break;
                }
            }
        }).show();
    }

    // ===== 相关信息（仿酷9）：媒体信息按信息面板风格分三档（简洁/标准/详细），地址行点击复制到剪贴板 =====
    private void showMediaInfo() {
        if (currentLiveChannelItem == null) return;
        int style = Hawk.get(HawkConfig.LIVE_INFO_STYLE, 0);
        java.util.List<String[]> rows = new java.util.ArrayList<>();
        String playUrl = currentPlayUrl != null && !currentPlayUrl.isEmpty() ? currentPlayUrl : currentLiveChannelItem.getUrl();
        String[] decodeNames = {"系统播放器", "IJK硬解", "IJK软解", "EXO硬解", "EXO软解", "MPV硬解", "MPV软解", "自动"};
        String[] scaleNames = {"默认", "16:9", "4:3", "填充", "原始", "裁剪", "电影"};
        rows.add(new String[]{"频道名称", currentLiveChannelItem.getChannelName()});
        if (style != 1) {
            int num = currentChannelNumber();
            if (num > 0) rows.add(new String[]{"频道序号", "" + num});
            if (currentChannelGroupIndex >= 0 && currentChannelGroupIndex < liveChannelGroupList.size())
                rows.add(new String[]{"分组名称", liveChannelGroupList.get(currentChannelGroupIndex).getGroupName()});
        }
        rows.add(new String[]{"解码方式", decodeNames[clampIdx(livePlayerManager.getLivePlayerType(), decodeNames.length)]});
        if (style != 1)
            rows.add(new String[]{"画面比例", scaleNames[clampIdx(livePlayerManager.getLivePlayerScale(), scaleNames.length)]});
        rows.add(new String[]{"频道地址", playUrl, "1"});
        int vw = 0, vh = 0;
        try {
            int[] size = mVideoView.getVideoSize();
            if (size != null && size.length >= 2) {
                vw = size[0];
                vh = size[1];
            }
        } catch (Throwable ignored) {
        }
        if (vw > 0) rows.add(new String[]{"视频质量", vw + "x" + vh});
        float fps = currentFps();
        if (style != 1 && fps > 0) rows.add(new String[]{"视频帧率", Math.round(fps) + "FPS"});
        if (style == 2) {
            String bitrate = currentBitrate();
            if (bitrate != null) rows.add(new String[]{"视频码率", bitrate});
            String vc = currentVideoCodec();
            if (vc != null) rows.add(new String[]{"视频编码", vc});
            String ac = currentAudioCodec();
            if (ac != null) rows.add(new String[]{"音频编码", ac});
            rows.add(new String[]{"视频解码", currentVideoDecoderLabel()});
            if (ac != null) rows.add(new String[]{"音频解码", ac});
            int ch = currentAudioChannels();
            if (ch > 0) rows.add(new String[]{"声道信息", channelsLabel(ch)});
            String ua = currentPlayHeaders == null ? null : currentPlayHeaders.get("User-Agent");
            rows.add(new String[]{"用户代理", ua == null ? "" : ua});
            rows.add(new String[]{"请求参数", currentPlayHeaders == null ? "" : currentPlayHeaders.toString()});
            rows.add(new String[]{"请求地址", playUrl, "1"});
        }
        new LiveInfoDialog(this, "媒体信息", rows).show();
    }

    private void showDeviceInfo() {
        java.util.List<String[]> rows = new java.util.ArrayList<>();
        rows.add(new String[]{"品牌", android.os.Build.BRAND});
        rows.add(new String[]{"型号", android.os.Build.MODEL});
        rows.add(new String[]{"系统版本", "Android " + android.os.Build.VERSION.RELEASE + "（API " + android.os.Build.VERSION.SDK_INT + "）"});
        android.util.DisplayMetrics dm = getResources().getDisplayMetrics();
        rows.add(new String[]{"分辨率", dm.widthPixels + "x" + dm.heightPixels});
        String abi = "";
        try {
            abi = android.os.Build.SUPPORTED_ABIS[0];
        } catch (Throwable ignored) {
        }
        rows.add(new String[]{"CPU架构", abi});
        rows.add(new String[]{"CPU核心", "" + Runtime.getRuntime().availableProcessors()});
        try {
            android.app.ActivityManager am = (android.app.ActivityManager) getSystemService(Context.ACTIVITY_SERVICE);
            android.app.ActivityManager.MemoryInfo mi = new android.app.ActivityManager.MemoryInfo();
            if (am != null) {
                am.getMemoryInfo(mi);
                rows.add(new String[]{"总内存", String.format(java.util.Locale.US, "%.2f GB", mi.totalMem / 1073741824.0)});
                rows.add(new String[]{"可用内存", String.format(java.util.Locale.US, "%.2f GB", mi.availMem / 1073741824.0)});
            }
        } catch (Throwable ignored) {
        }
        new LiveInfoDialog(this, "设备信息", rows).show();
    }

    private void showAppInfo() {
        java.util.List<String[]> rows = new java.util.ArrayList<>();
        try {
            android.content.pm.PackageInfo pi = getPackageManager().getPackageInfo(getPackageName(), 0);
            rows.add(new String[]{"应用名称", getPackageManager().getApplicationLabel(getApplicationInfo()).toString()});
            rows.add(new String[]{"版本", pi.versionName});
            long code = android.os.Build.VERSION.SDK_INT >= 28 ? pi.getLongVersionCode() : pi.versionCode;
            rows.add(new String[]{"版本号", "" + code});
            rows.add(new String[]{"包名", getPackageName()});
            java.text.SimpleDateFormat fmt = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.getDefault());
            rows.add(new String[]{"安装时间", fmt.format(new java.util.Date(pi.firstInstallTime))});
            rows.add(new String[]{"更新时间", fmt.format(new java.util.Date(pi.lastUpdateTime))});
        } catch (Throwable ignored) {
        }
        new LiveInfoDialog(this, "APP信息", rows).show();
    }

    private void showOpLog() {
        String text = OpLog.read(mContext);
        new LiveInfoDialog(this, "操作日志", text.isEmpty() ? "暂无日志" : text).show();
    }

    private int currentChannelNumber() {
        try {
            if (currentChannelGroupIndex >= 0 && currentChannelGroupIndex < liveChannelGroupList.size()) {
                java.util.ArrayList<LiveChannelItem> channels = liveChannelGroupList.get(currentChannelGroupIndex).getLiveChannels();
                for (int i = 0; i < channels.size(); i++) {
                    if (channels.get(i) == currentLiveChannelItem) return i + 1;
                }
            }
        } catch (Throwable ignored) {
        }
        return -1;
    }

    private AbstractPlayer currentPlayer() {
        try {
            return mVideoView == null ? null : mVideoView.getMediaPlayer();
        } catch (Throwable th) {
            return null;
        }
    }

    private float currentFps() {
        AbstractPlayer p = currentPlayer();
        try {
            if (p instanceof MpvPlayer) {
                Double f = ((MpvPlayer) p).getPropDouble("estimated-vf-fps");
                if (f != null && f > 0) return f.floatValue();
                Double f2 = ((MpvPlayer) p).getPropDouble("container-fps");
                if (f2 != null && f2 > 0) return f2.floatValue();
            } else if (p instanceof EXOmPlayer) {
                androidx.media3.common.Format f = ((EXOmPlayer) p).getVideoFormat();
                if (f != null && f.frameRate > 0) return f.frameRate;
            }
        } catch (Throwable ignored) {
        }
        return -1;
    }

    private String currentBitrate() {
        AbstractPlayer p = currentPlayer();
        try {
            if (p instanceof MpvPlayer) {
                Double b = ((MpvPlayer) p).getPropDouble("video-bitrate");
                if (b != null && b > 0)
                    return String.format(java.util.Locale.US, "%.2f Mbps", b / 1000000.0);
            } else if (p instanceof EXOmPlayer) {
                androidx.media3.common.Format f = ((EXOmPlayer) p).getVideoFormat();
                if (f != null) {
                    int br = f.averageBitrate > 0 ? f.averageBitrate : f.peakBitrate;
                    if (br > 0) return String.format(java.util.Locale.US, "%.2f Mbps", br / 1000000.0);
                }
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    private String currentVideoCodec() {
        AbstractPlayer p = currentPlayer();
        try {
            if (p instanceof MpvPlayer) {
                return videoCodecLabel(((MpvPlayer) p).getPropString("video-codec"));
            } else if (p instanceof EXOmPlayer) {
                androidx.media3.common.Format f = ((EXOmPlayer) p).getVideoFormat();
                if (f != null) return videoCodecLabel(f.codecs != null ? f.codecs : f.sampleMimeType);
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    private String currentAudioCodec() {
        AbstractPlayer p = currentPlayer();
        try {
            if (p instanceof MpvPlayer) {
                String c = ((MpvPlayer) p).getPropString("audio-codec");
                return c == null || c.isEmpty() ? null : c;
            } else if (p instanceof EXOmPlayer) {
                androidx.media3.common.Format f = ((EXOmPlayer) p).getAudioFormat();
                if (f != null) return audioCodecLabel(f.codecs != null ? f.codecs : f.sampleMimeType);
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    private int currentAudioChannels() {
        AbstractPlayer p = currentPlayer();
        try {
            if (p instanceof MpvPlayer) {
                Integer ch = ((MpvPlayer) p).getPropInt("audio-params/channel-count");
                if (ch != null && ch > 0) return ch;
            } else if (p instanceof EXOmPlayer) {
                androidx.media3.common.Format f = ((EXOmPlayer) p).getAudioFormat();
                if (f != null && f.channelCount > 0) return f.channelCount;
            }
        } catch (Throwable ignored) {
        }
        return -1;
    }

    private static String channelsLabel(int ch) {
        if (ch == 1) return "单声道";
        if (ch == 2) return "立体声";
        if (ch == 6) return "5.1声道";
        if (ch == 8) return "7.1声道";
        return ch + "声道";
    }

    private static String videoCodecLabel(String raw) {
        if (raw == null || raw.isEmpty()) return null;
        String c = raw.toLowerCase(java.util.Locale.US);
        if (c.contains("hevc") || c.contains("h265") || c.contains("265")) return "H.265";
        if (c.contains("h264") || c.contains("avc")) return "H.264";
        if (c.contains("av1")) return "AV1";
        if (c.contains("vp9")) return "VP9";
        if (c.contains("vp8")) return "VP8";
        if (c.contains("mpeg2")) return "MPEG-2";
        if (c.contains("mpeg4")) return "MPEG-4";
        return raw;
    }

    private static String audioCodecLabel(String raw) {
        if (raw == null || raw.isEmpty()) return null;
        String c = raw.toLowerCase(java.util.Locale.US);
        if (c.contains("aac") || c.contains("mp4a")) return "AAC";
        if (c.contains("eac3") || c.contains("ec-3")) return "E-AC-3";
        if (c.contains("ac3") || c.contains("ac-3")) return "AC-3";
        if (c.contains("dts")) return "DTS";
        if (c.contains("mp3")) return "MP3";
        if (c.contains("mp2") || c.contains("mpeg")) return "MP2";
        if (c.contains("opus")) return "Opus";
        if (c.contains("flac")) return "FLAC";
        return raw;
    }

    private String currentVideoDecoderLabel() {
        int type = livePlayerManager.getLivePlayerType();
        if (type == 5) {
            AbstractPlayer p = currentPlayer();
            if (p instanceof MpvPlayer) {
                String hw = ((MpvPlayer) p).getPropString("hwdec-current");
                return hw == null || hw.isEmpty() || "no".equals(hw) ? "软解" : "MediaCodec";
            }
            return "MediaCodec";
        }
        if (type == 2 || type == 4 || type == 6) return "软解";
        return "MediaCodec";
    }

    private static String qualityLabel(int w, int h) {
        if (h >= 2160 || w >= 3840) return "4K";
        if (h >= 1080 || w >= 1920) return "FHD";
        if (h >= 720 || w >= 1280) return "HD";
        return "SD";
    }

    // 记录当前播放地址的 IP 版本（字面量同步判定，域名走后台 DNS）：供信息栏 IPV4/IPV6 标记用
    private void notePlayIp(final String url) {
        currentIpVer = "";
        try {
            String host = android.net.Uri.parse(url).getHost();
            if (host == null || host.isEmpty()) return;
            if (host.contains(":")) {
                currentIpVer = "IPV6";
                return;
            }
            if (host.matches("[0-9.]+")) {
                currentIpVer = "IPV4";
                return;
            }
            final String domain = host;
            new Thread(new Runnable() {
                @Override
                public void run() {
                    try {
                        java.net.InetAddress addr = java.net.InetAddress.getByName(domain);
                        final String ver = addr instanceof java.net.Inet6Address ? "IPV6" : "IPV4";
                        runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                currentIpVer = ver;
                                updateInfoChips();
                            }
                        });
                    } catch (Throwable ignored) {
                    }
                }
            }).start();
        } catch (Throwable ignored) {
        }
    }

    // 屏保：3 分钟无操作且正在播放、无面板打开时显示（动态=卡片游走，静态=居中）
    private final Runnable mScreensaverRun = new Runnable() {
        @Override
        public void run() {
            showScreensaver();
        }
    };
    private final Runnable mSsClockRun = new Runnable() {
        @Override
        public void run() {
            if (screensaverView != null && screensaverView.getVisibility() == View.VISIBLE) {
                updateScreensaverClock();
                mHandler.postDelayed(this, 20000);
            }
        }
    };
    private final Runnable mSsMoveRun = new Runnable() {
        @Override
        public void run() {
            if (screensaverView != null && screensaverView.getVisibility() == View.VISIBLE && ssCard != null) {
                float dx = (float) ((Math.random() - 0.5) * 300);
                float dy = (float) ((Math.random() - 0.5) * 200);
                ssCard.animate().translationX(dx).translationY(dy).setDuration(800).start();
                mHandler.postDelayed(this, 5000);
            }
        }
    };

    private void resetScreensaverTimer() {
        mHandler.removeCallbacks(mScreensaverRun);
        if (Hawk.get(HawkConfig.LIVE_SCREENSAVER, 0) != 0)
            mHandler.postDelayed(mScreensaverRun, 3 * 60 * 1000L);
    }

    private void updateScreensaverClock() {
        if (tv_ss_clock != null)
            tv_ss_clock.setText(new SimpleDateFormat("HH:mm", java.util.Locale.getDefault()).format(new Date()));
    }

    private void showScreensaver() {
        if (screensaverView == null || mVideoView == null || !mVideoView.isPlaying()) return;
        if (isListOrSettingLayoutVisible()) {
            resetScreensaverTimer();
            return;
        }
        updateScreensaverClock();
        if (tv_ss_name != null && currentLiveChannelItem != null)
            tv_ss_name.setText(currentLiveChannelItem.getChannelName());
        screensaverView.setVisibility(View.VISIBLE);
        mHandler.postDelayed(mSsClockRun, 20000);
        if (Hawk.get(HawkConfig.LIVE_SCREENSAVER, 0) == 1)
            mHandler.postDelayed(mSsMoveRun, 5000);
    }

    private void hideScreensaver() {
        if (screensaverView != null) screensaverView.setVisibility(View.GONE);
        mHandler.removeCallbacks(mSsClockRun);
        mHandler.removeCallbacks(mSsMoveRun);
        if (ssCard != null) {
            ssCard.setTranslationX(0);
            ssCard.setTranslationY(0);
        }
    }

    // AI 字幕：开关、模型下载、引擎随切台重启
    private void toggleAiSubtitle() {
        if (asrOn) {
            stopAiSubtitle();
            Toast.makeText(mContext, "AI 字幕已关闭", Toast.LENGTH_SHORT).show();
            return;
        }
        if (!AsrModelManager.isReady(this)) {
            downloadAsrModelThenStart();
            return;
        }
        startAiSubtitle();
    }

    private void downloadAsrModelThenStart() {
        final android.app.ProgressDialog dialog = new android.app.ProgressDialog(this);
        dialog.setTitle("下载 AI 字幕模型");
        dialog.setMessage("SenseVoice 多语言模型（约 228MB），只下一次");
        dialog.setProgressStyle(android.app.ProgressDialog.STYLE_HORIZONTAL);
        dialog.setMax(100);
        dialog.setCancelable(false);
        dialog.show();
        AsrModelManager.downloadAsync(this, new AsrModelManager.DownloadListener() {
            @Override
            public void onProgress(int percent) {
                dialog.setProgress(percent);
            }

            @Override
            public void onDone() {
                dialog.dismiss();
                Toast.makeText(mContext, "模型下载完成", Toast.LENGTH_SHORT).show();
                startAiSubtitle();
                syncAiPrefItems();
            }

            @Override
            public void onError(String message) {
                dialog.dismiss();
                Toast.makeText(mContext, "模型下载失败：" + message, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void startAiSubtitle() {
        if (currentLiveChannelItem == null) return;
        if (asrEngine == null) {
            asrEngine = new LiveAsrEngine(this, new LiveAsrEngine.Callback() {
                @Override
                public void onCaption(String text, String lang) {
                    handleAiCaption(text, lang);
                }

                @Override
                public void onError(String message) {
                    Toast.makeText(mContext, message, Toast.LENGTH_LONG).show();
                    stopAiSubtitle();
                    syncAiPrefItems();
                }
            });
        }
        asrOn = true;
        Hawk.put(HawkConfig.LIVE_AI_SUBTITLE, true);
        asrEngine.start(currentLiveChannelItem.getUrl(), setPlayHeaders(currentLiveChannelItem.getUrl()));
        Toast.makeText(mContext, "AI 字幕已开启（识别有几秒延迟）", Toast.LENGTH_SHORT).show();
    }

    private void stopAiSubtitle() {
        asrOn = false;
        Hawk.put(HawkConfig.LIVE_AI_SUBTITLE, false);
        if (asrEngine != null) asrEngine.stop();
        if (tv_ai_caption != null) tv_ai_caption.setVisibility(View.GONE);
    }

    private void restartAsrIfOn() {
        if (asrOn && asrEngine != null && currentLiveChannelItem != null) {
            String asrUrl = currentPlayUrl == null || currentPlayUrl.isEmpty()
                    ? currentLiveChannelItem.getUrl() : currentPlayUrl;
            asrEngine.start(asrUrl, setPlayHeaders(currentLiveChannelItem.getUrl()));
        }
    }

    // 播放地址分发：直链直接播，非直链（网页源）先嗅探出真实流地址再播
    private void playChannelUrl(final String url) {
        stopLiveSniff();
        if (currentLiveChannelItem != null)
            OpLog.log(mContext, "播放 " + currentLiveChannelItem.getChannelName());
        if (LiveSniffer.isDirectUrl(url)) {
            currentPlayUrl = url;
            java.util.Map<String, String> headers = setPlayHeaders(url);
            currentPlayHeaders = headers;
            notePlayIp(url);
            mVideoView.setUrl(url, headers);
            mVideoView.start();
            restartAsrIfOn();
            return;
        }
        currentPlayUrl = "";
        Toast.makeText(mContext, "正在解析播放地址…", Toast.LENGTH_SHORT).show();
        liveSniffer = new LiveSniffer(this);
        liveSniffer.sniff(url, setPlayHeaders(url), new LiveSniffer.Callback() {
            @Override
            public void onFound(String streamUrl, java.util.Map<String, String> headers) {
                currentPlayUrl = streamUrl;
                currentPlayHeaders = headers;
                notePlayIp(streamUrl);
                mVideoView.setUrl(streamUrl, headers);
                mVideoView.start();
                restartAsrIfOn();
            }

            @Override
            public void onFail() {
                Toast.makeText(mContext, "解析失败，尝试直接播放", Toast.LENGTH_SHORT).show();
                currentPlayUrl = url;
                java.util.Map<String, String> headers = setPlayHeaders(url);
                currentPlayHeaders = headers;
                notePlayIp(url);
                mVideoView.setUrl(url, headers);
                mVideoView.start();
                restartAsrIfOn();
            }
        });
    }

    private void stopLiveSniff() {
        if (liveSniffer != null) {
            liveSniffer.stop();
            liveSniffer = null;
        }
    }

    private void syncAiPrefItems() {
        try {
            liveSettingGroupList.get(8).getLiveSettingItems().get(0).setItemSelected(asrOn);
            liveSettingItemAdapter.notifyDataSetChanged();
        } catch (Throwable th) {
        }
    }

    private void handleAiCaption(final String text, final String lang) {
        if (!Hawk.get(HawkConfig.LIVE_AI_TRANSLATE, false)
                || lang == null || lang.startsWith("zh") || lang.startsWith("yue") || lang.isEmpty()) {
            showAiCaption(text);
            return;
        }
        new Thread(new Runnable() {
            @Override
            public void run() {
                String translated = translateToChinese(text, lang);
                final String show = translated == null || translated.isEmpty() ? text : translated;
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        showAiCaption(show);
                    }
                });
            }
        }).start();
    }

    private String translateToChinese(String text, String lang) {
        try {
            String url = "https://api.mymemory.translated.net/get?q="
                    + URLEncoder.encode(text, "UTF-8")
                    + "&langpair=" + URLEncoder.encode(lang + "|zh-CN", "UTF-8");
            okhttp3.Response response = OkGo.<String>get(url).execute();
            if (response == null || response.body() == null) return null;
            org.json.JSONObject json = new org.json.JSONObject(response.body().string());
            org.json.JSONObject data = json.optJSONObject("responseData");
            if (data == null) return null;
            String translated = data.optString("translatedText", "");
            return translated.isEmpty() ? null : translated;
        } catch (Exception e) {
            return null;
        }
    }

    private void showAiCaption(String text) {
        if (tv_ai_caption == null) return;
        tv_ai_caption.setText(text);
        tv_ai_caption.setVisibility(View.VISIBLE);
        mHandler.removeCallbacks(mHideCaptionRun);
        mHandler.postDelayed(mHideCaptionRun, 6000);
    }

    private void startLiveRecord() {
        if (LiveRecordService.isRecording()) {
            Toast.makeText(mContext, "正在录制：" + LiveRecordService.getCurrentName(), Toast.LENGTH_SHORT).show();
            return;
        }
        if (currentLiveChannelItem == null) return;
        Intent intent = new Intent(this, LiveRecordService.class);
        intent.setAction(LiveRecordService.ACTION_START);
        intent.putExtra(LiveRecordService.EXTRA_URL, currentLiveChannelItem.getUrl());
        intent.putExtra(LiveRecordService.EXTRA_NAME, currentLiveChannelItem.getChannelName());
        intent.putExtra(LiveRecordService.EXTRA_HEADERS, setPlayHeaders(currentLiveChannelItem.getUrl()));
        ContextCompat.startForegroundService(this, intent);
        Toast.makeText(mContext, "开始录制：" + currentLiveChannelItem.getChannelName(), Toast.LENGTH_SHORT).show();
    }

    private void stopLiveRecord() {
        if (!LiveRecordService.isRecording()) {
            Toast.makeText(mContext, "当前没有录制", Toast.LENGTH_SHORT).show();
            return;
        }
        Intent intent = new Intent(this, LiveRecordService.class);
        intent.setAction(LiveRecordService.ACTION_STOP);
        startService(intent);
    }

    private void loadCurrentSourceList() {
        ArrayList<String> currentSourceNames = currentLiveChannelItem.getChannelSourceNames();
        ArrayList<LiveSettingItem> liveSettingItemList = new ArrayList<>();
        for (int j = 0; j < currentSourceNames.size(); j++) {
            LiveSettingItem liveSettingItem = new LiveSettingItem();
            liveSettingItem.setItemIndex(j);
            liveSettingItem.setItemName(currentSourceNames.get(j));
            liveSettingItemList.add(liveSettingItem);
        }
        liveSettingGroupList.get(0).setLiveSettingItems(liveSettingItemList);
    }

    private TrackInfo currentTrackInfo() {
        try {
            AbstractPlayer player = mVideoView.getMediaPlayer();
            if (player instanceof IjkmPlayer) return ((IjkmPlayer) player).getTrackInfo();
            if (player instanceof EXOmPlayer) return ((EXOmPlayer) player).getTrackInfo();
            if (player instanceof MpvPlayer) return ((MpvPlayer) player).getTrackInfo();
            if (player instanceof AndroidMediaPlayer) return ((AndroidMediaPlayer) player).getTrackInfo();
        } catch (Exception e) {
        }
        return null;
    }

    private void loadCurrentTrackList() {
        currentAudioTracks = new ArrayList<>();
        TrackInfo trackInfo = currentTrackInfo();
        if (trackInfo != null && trackInfo.getAudio() != null) {
            currentAudioTracks = trackInfo.getAudio();
        }
        ArrayList<LiveSettingItem> liveSettingItemList = new ArrayList<>();
        if (currentAudioTracks.isEmpty()) {
            LiveSettingItem liveSettingItem = new LiveSettingItem();
            liveSettingItem.setItemIndex(0);
            liveSettingItem.setItemName("无可用音轨");
            liveSettingItemList.add(liveSettingItem);
        } else {
            for (int j = 0; j < currentAudioTracks.size(); j++) {
                TrackInfoBean bean = currentAudioTracks.get(j);
                LiveSettingItem liveSettingItem = new LiveSettingItem();
                liveSettingItem.setItemIndex(j);
                liveSettingItem.setItemName(bean.name + (bean.language == null || bean.language.isEmpty() ? "" : " " + bean.language));
                liveSettingItem.setItemSelected(bean.selected);
                liveSettingItemList.add(liveSettingItem);
            }
        }
        if (liveSettingGroupList.size() > 3)
            liveSettingGroupList.get(2).setLiveSettingItems(liveSettingItemList);
    }

    private void applyAudioTrack(TrackInfoBean bean) {
        try {
            AbstractPlayer player = mVideoView.getMediaPlayer();
            if (player instanceof IjkmPlayer) ((IjkmPlayer) player).setTrack(bean.trackId);
            else if (player instanceof EXOmPlayer) ((EXOmPlayer) player).selectExoTrack(bean);
            else if (player instanceof MpvPlayer) ((MpvPlayer) player).setTrack(bean.trackId);
            else if (player instanceof AndroidMediaPlayer) ((AndroidMediaPlayer) player).setTrack(bean.trackId);
            for (TrackInfoBean b : currentAudioTracks) b.selected = b.trackId == bean.trackId;
        } catch (Exception e) {
        }
    }

    private void saveAudioTrackMemory(TrackInfoBean bean) {
        if (!Hawk.get(HawkConfig.LIVE_TRACK_MEMORY, false)) return;
        HashMap<String, Integer> map = Hawk.get(HawkConfig.LIVE_TRACK_MEMORY_MAP, new HashMap<String, Integer>());
        map.put(currentLiveChannelItem.getUrl(), bean.trackId);
        Hawk.put(HawkConfig.LIVE_TRACK_MEMORY_MAP, map);
    }

    private void restoreAudioTrackMemory() {
        if (!Hawk.get(HawkConfig.LIVE_TRACK_MEMORY, false)) return;
        HashMap<String, Integer> map = Hawk.get(HawkConfig.LIVE_TRACK_MEMORY_MAP, null);
        if (map == null) return;
        Integer trackId = map.get(currentLiveChannelItem.getUrl());
        if (trackId == null) return;
        TrackInfo trackInfo = currentTrackInfo();
        if (trackInfo == null || trackInfo.getAudio() == null) return;
        for (TrackInfoBean bean : trackInfo.getAudio()) {
            if (bean.trackId == trackId && !bean.selected) {
                currentAudioTracks = trackInfo.getAudio();
                applyAudioTrack(bean);
                break;
            }
        }
    }

    void showTime() {
        if (Hawk.get(HawkConfig.LIVE_SHOW_TIME, false)) {
            mHandler.post(mUpdateTimeRun);
            tvTime.setVisibility(View.VISIBLE);
        } else {
            mHandler.removeCallbacks(mUpdateTimeRun);
            tvTime.setVisibility(View.GONE);
        }
    }

    private final Runnable mUpdateTimeRun = new Runnable() {
        @Override
        public void run() {
            Date day = new Date();
            SimpleDateFormat df = new SimpleDateFormat("HH:mm:ss");
            tvTime.setText(df.format(day));
            mHandler.postDelayed(this, 1000);
        }
    };

    private void showNetSpeed() {
        if (Hawk.get(HawkConfig.LIVE_SHOW_NET_SPEED, false)) {
            mHandler.post(mUpdateNetSpeedRun);
            tvNetSpeed.setVisibility(View.VISIBLE);
        } else {
            mHandler.removeCallbacks(mUpdateNetSpeedRun);
            tvNetSpeed.setVisibility(View.GONE);
        }
    }

    private final Runnable mUpdateNetSpeedRun = new Runnable() {
        @Override
        public void run() {
            if (mVideoView == null) return;
            tvNetSpeed.setText(String.format("%.2fMB/s", (float) mVideoView.getTcpSpeed() / 1024.0 / 1024.0));
            mHandler.postDelayed(this, 1000);
        }
    };

    private void showPasswordDialog(int groupIndex, int liveChannelIndex) {
        if (tvLeftChannelListLayout.getVisibility() == View.VISIBLE)
            mHandler.removeCallbacks(mHideChannelListRun);

        LivePasswordDialog dialog = new LivePasswordDialog(this);
        dialog.setOnListener(new LivePasswordDialog.OnListener() {
            @Override
            public void onChange(String password) {
                if (password.equals(liveChannelGroupList.get(groupIndex).getGroupPassword())) {
                    channelGroupPasswordConfirmed.add(groupIndex);
                    loadChannelGroupDataAndPlay(groupIndex, liveChannelIndex);
                } else {
                    Toast.makeText(App.getInstance(), "密码错误", Toast.LENGTH_SHORT).show();
                }

                if (tvLeftChannelListLayout.getVisibility() == View.VISIBLE)
                    mHandler.postDelayed(mHideChannelListRun, OVERLAY_HIDE_DELAY_MS);
            }

            @Override
            public void onCancel() {
                if (tvLeftChannelListLayout.getVisibility() == View.VISIBLE) {
                    int groupIndex = liveChannelGroupAdapter.getSelectedGroupIndex();
                    liveChannelItemAdapter.setNewData(getLiveChannels(groupIndex));
                }
            }
        });
        dialog.show();
    }

    private void loadChannelGroupDataAndPlay(int groupIndex, int liveChannelIndex) {
        liveChannelItemAdapter.setNewData(getLiveChannels(groupIndex));
        if (groupIndex == currentChannelGroupIndex) {
            if (currentLiveChannelIndex > -1)
                mChannelGridView.scrollToPosition(currentLiveChannelIndex);
            liveChannelItemAdapter.setSelectedChannelIndex(currentLiveChannelIndex);
        } else {
            mChannelGridView.scrollToPosition(0);
            liveChannelItemAdapter.setSelectedChannelIndex(-1);
        }

        if (liveChannelIndex > -1) {
            clickLiveChannel(liveChannelIndex);
            mGroupGridView.scrollToPosition(groupIndex);
            mChannelGridView.scrollToPosition(liveChannelIndex);
            playChannel(groupIndex, liveChannelIndex, false);
        }
    }

    private boolean isNeedInputPassword(int groupIndex) {
        return !liveChannelGroupList.get(groupIndex).getGroupPassword().isEmpty()
                && !isPasswordConfirmed(groupIndex);
    }

    private boolean isPasswordConfirmed(int groupIndex) {
        if (Hawk.get(HawkConfig.LIVE_SKIP_PASSWORD, false)) {
            return true;
        } else {
            for (Integer confirmedNum : channelGroupPasswordConfirmed) {
                if (confirmedNum == groupIndex)
                    return true;
            }
            return false;
        }
    }

    private ArrayList<LiveChannelItem> getLiveChannels(int groupIndex) {
        if (!isNeedInputPassword(groupIndex)) {
            return liveChannelGroupList.get(groupIndex).getLiveChannels();
        } else {
            return new ArrayList<>();
        }
    }

    private Integer[] getNextChannel(int direction) {
        int channelGroupIndex = currentChannelGroupIndex;
        int liveChannelIndex = currentLiveChannelIndex;

        //跨选分组模式下跳过加密频道分组（遥控器上下键换台/超时换源）
        if (direction > 0) {
            liveChannelIndex++;
            if (liveChannelIndex >= getLiveChannels(channelGroupIndex).size()) {
                liveChannelIndex = 0;
                if (Hawk.get(HawkConfig.LIVE_CROSS_GROUP, false)) {
                    do {
                        channelGroupIndex++;
                        if (channelGroupIndex >= liveChannelGroupList.size())
                            channelGroupIndex = 0;
                    } while (!liveChannelGroupList.get(channelGroupIndex).getGroupPassword().isEmpty() || channelGroupIndex == currentChannelGroupIndex);
                }
            }
        } else {
            liveChannelIndex--;
            if (liveChannelIndex < 0) {
                if (Hawk.get(HawkConfig.LIVE_CROSS_GROUP, false)) {
                    do {
                        channelGroupIndex--;
                        if (channelGroupIndex < 0)
                            channelGroupIndex = liveChannelGroupList.size() - 1;
                    } while (!liveChannelGroupList.get(channelGroupIndex).getGroupPassword().isEmpty() || channelGroupIndex == currentChannelGroupIndex);
                }
                liveChannelIndex = getLiveChannels(channelGroupIndex).size() - 1;
            }
        }

        Integer[] groupChannelIndex = new Integer[2];
        groupChannelIndex[0] = channelGroupIndex;
        groupChannelIndex[1] = liveChannelIndex;

        return groupChannelIndex;
    }

    private int getFirstNoPasswordChannelGroup() {
        for (LiveChannelGroup liveChannelGroup : liveChannelGroupList) {
            if (liveChannelGroup.getGroupPassword().isEmpty())
                return liveChannelGroup.getGroupIndex();
        }
        return -1;
    }

    private boolean isCurrentLiveChannelValid() {
        if (currentLiveChannelItem == null) {
            Toast.makeText(App.getInstance(), "请先选择频道", Toast.LENGTH_SHORT).show();
            return false;
        }
        return true;
    }
}
