package com.github.tvbox.osc.ui.dialog;

import android.app.Activity;
import android.content.Context;
import android.content.pm.PackageInfo;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;

import com.github.tvbox.osc.R;

import org.jetbrains.annotations.NotNull;

/**
 * 退出对话框（酷9 非快速退出模式）：左应用图标，右「休息一会」（退出）/「设置选项」两个按钮与版本信息。
 * 返回键关窗（Dialog 默认行为），不退出。
 */
public class LiveExitDialog extends BaseDialog {

    public interface OnExitListener {
        void onRest();

        void onSettings();
    }

    public LiveExitDialog(@NonNull @NotNull Context context, final OnExitListener listener) {
        super(context);
        setOwnerActivity((Activity) context);
        setContentView(R.layout.dialog_live_exit);

        ImageView icon = findViewById(R.id.exitIcon);
        try {
            icon.setImageDrawable(context.getPackageManager().getApplicationIcon(context.getPackageName()));
        } catch (Throwable ignored) {
        }
        TextView info = findViewById(R.id.exitInfo);
        String version = "";
        try {
            PackageInfo packageInfo = context.getPackageManager().getPackageInfo(context.getPackageName(), 0);
            version = packageInfo.versionName;
        } catch (Throwable ignored) {
        }
        info.setText("APP版本：" + version + "\n软件仅供测试\n禁止非法使用及商业用途");

        Button rest = findViewById(R.id.exitRest);
        rest.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dismiss();
                if (listener != null) listener.onRest();
            }
        });
        Button settings = findViewById(R.id.exitSettings);
        settings.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dismiss();
                if (listener != null) listener.onSettings();
            }
        });
        rest.requestFocus();
    }
}
