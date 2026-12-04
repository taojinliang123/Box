package com.github.tvbox.osc.ui.dialog;

import android.content.Context;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;

import com.github.tvbox.osc.R;
import com.github.tvbox.osc.util.HawkConfig;
import com.orhanobut.hawk.Hawk;

import org.jetbrains.annotations.NotNull;

/**
 * MPV 设置（酷9 网格风格）：硬解/渲染/图形API 点击循环切换，开关类点击翻转，
 * 缓存为输入框，conf 可编辑/清除；恢复默认只重置表单，保存才落盘并回调（调用方负责立即重播生效）。
 */
public class LiveMpvSettingsDialog extends BaseDialog {

    public interface OnSaveListener {
        void onSaved();
    }

    private static final String[] HWDEC_VALUES = {"mediacodec", "mediacodec-copy", "no"};
    private static final String[] VO_VALUES = {"gpu", "gpu-next"};
    private static final String[] GPU_API_VALUES = {"opengl", "vulkan"};

    private final OnSaveListener mSaveListener;
    private String mHwdec, mVo, mGpuApi, mConf;
    private boolean mDeinterlace, mProbe, mAudioSoft, mAudioSpdif, mDolby;

    private TextView tvHwdec, tvVo, tvGpuApi, tvDeinterlace, tvProbe, tvAudioSoft, tvAudioSpdif, tvDolby, tvConf;
    private EditText etCache;

    public LiveMpvSettingsDialog(@NonNull @NotNull Context context, OnSaveListener saveListener) {
        super(context);
        mSaveListener = saveListener;
        setContentView(R.layout.dialog_live_mpv_settings);
        loadFromHawk();
        bindViews();
        refreshValues();
        etCache.setText(String.valueOf(Hawk.get(HawkConfig.MPV_CACHE_MB, 32)));
    }

    private void loadFromHawk() {
        mHwdec = Hawk.get(HawkConfig.MPV_HWDEC, "mediacodec-copy");
        mVo = Hawk.get(HawkConfig.MPV_VO, "gpu");
        mGpuApi = Hawk.get(HawkConfig.MPV_GPU_API, "opengl");
        mDeinterlace = Hawk.get(HawkConfig.MPV_DEINTERLACE, false);
        mProbe = Hawk.get(HawkConfig.MPV_BEST_PROBE, false);
        mAudioSoft = Hawk.get(HawkConfig.MPV_AUDIO_SOFT, false);
        mAudioSpdif = Hawk.get(HawkConfig.MPV_AUDIO_PASSTHROUGH, false);
        mDolby = Hawk.get(HawkConfig.MPV_DOLBY, false);
        mConf = Hawk.get(HawkConfig.MPV_CONF, "");
        if (mConf == null) mConf = "";
    }

    private void bindViews() {
        tvHwdec = findViewById(R.id.mpvHwdecValue);
        tvVo = findViewById(R.id.mpvVoValue);
        tvGpuApi = findViewById(R.id.mpvGpuApiValue);
        tvDeinterlace = findViewById(R.id.mpvDeinterlaceValue);
        tvProbe = findViewById(R.id.mpvProbeValue);
        tvAudioSoft = findViewById(R.id.mpvAudioSoftValue);
        tvAudioSpdif = findViewById(R.id.mpvAudioSpdifValue);
        tvDolby = findViewById(R.id.mpvDolbyValue);
        tvConf = findViewById(R.id.mpvConfValue);
        etCache = findViewById(R.id.mpvCacheInput);

        findViewById(R.id.cellHwdec).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                mHwdec = cycle(HWDEC_VALUES, mHwdec);
                refreshValues();
            }
        });
        findViewById(R.id.cellVo).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                mVo = cycle(VO_VALUES, mVo);
                refreshValues();
            }
        });
        findViewById(R.id.cellGpuApi).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                mGpuApi = cycle(GPU_API_VALUES, mGpuApi);
                refreshValues();
            }
        });
        findViewById(R.id.cellDeinterlace).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                mDeinterlace = !mDeinterlace;
                refreshValues();
            }
        });
        findViewById(R.id.cellProbe).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                mProbe = !mProbe;
                refreshValues();
            }
        });
        findViewById(R.id.cellAudioSoft).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                mAudioSoft = !mAudioSoft;
                refreshValues();
            }
        });
        findViewById(R.id.cellAudioSpdif).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                mAudioSpdif = !mAudioSpdif;
                refreshValues();
            }
        });
        findViewById(R.id.cellDolby).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                mDolby = !mDolby;
                refreshValues();
            }
        });
        findViewById(R.id.cellConf).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                new LiveTextEditDialog(getContext(), "mpv.conf", mConf,
                        "每行一个 key=value，如：\nhwdec=auto\nvolume=80", new LiveTextEditDialog.OnConfirmListener() {
                    @Override
                    public void onConfirm(String text) {
                        mConf = text == null ? "" : text;
                        refreshValues();
                    }
                }).show();
            }
        });
        findViewById(R.id.cellClearConf).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                mConf = "";
                refreshValues();
            }
        });
        findViewById(R.id.cellReset).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                mHwdec = "mediacodec-copy";
                mVo = "gpu";
                mGpuApi = "opengl";
                mDeinterlace = false;
                mProbe = false;
                mAudioSoft = false;
                mAudioSpdif = false;
                mDolby = false;
                mConf = "";
                etCache.setText("32");
                refreshValues();
            }
        });
        findViewById(R.id.cellSave).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                save();
            }
        });
        findViewById(R.id.cellHwdec).requestFocus();
    }

    private void refreshValues() {
        tvHwdec.setText(mHwdec);
        tvVo.setText(mVo);
        tvGpuApi.setText(mGpuApi);
        tvDeinterlace.setText(mDeinterlace ? "开" : "关");
        tvProbe.setText(mProbe ? "开" : "关");
        tvAudioSoft.setText(mAudioSoft ? "开" : "关");
        tvAudioSpdif.setText(mAudioSpdif ? "开" : "关");
        tvDolby.setText(mDolby ? "开" : "关");
        tvConf.setText(mConf.trim().isEmpty() ? "未设置" : "已设置");
    }

    private static String cycle(String[] values, String current) {
        for (int i = 0; i < values.length; i++) {
            if (values[i].equals(current)) return values[(i + 1) % values.length];
        }
        return values[0];
    }

    private void save() {
        int cacheMb;
        try {
            cacheMb = Integer.parseInt(etCache.getText().toString().trim());
        } catch (Exception e) {
            Toast.makeText(getContext(), "缓存大小请输入整数（-1 为关闭）", Toast.LENGTH_SHORT).show();
            return;
        }
        Hawk.put(HawkConfig.MPV_HWDEC, mHwdec);
        Hawk.put(HawkConfig.MPV_VO, mVo);
        Hawk.put(HawkConfig.MPV_GPU_API, mGpuApi);
        Hawk.put(HawkConfig.MPV_DEINTERLACE, mDeinterlace);
        Hawk.put(HawkConfig.MPV_BEST_PROBE, mProbe);
        Hawk.put(HawkConfig.MPV_AUDIO_SOFT, mAudioSoft);
        Hawk.put(HawkConfig.MPV_AUDIO_PASSTHROUGH, mAudioSpdif);
        Hawk.put(HawkConfig.MPV_DOLBY, mDolby);
        Hawk.put(HawkConfig.MPV_CACHE_MB, cacheMb);
        Hawk.put(HawkConfig.MPV_CONF, mConf);
        dismiss();
        if (mSaveListener != null) mSaveListener.onSaved();
    }
}
