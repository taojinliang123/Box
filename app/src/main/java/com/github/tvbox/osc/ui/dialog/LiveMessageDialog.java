package com.github.tvbox.osc.ui.dialog;

import android.content.Context;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.NonNull;

import com.github.tvbox.osc.R;

import org.jetbrains.annotations.NotNull;

/**
 * 直播页通用信息弹窗（标题 + 正文 + 知道了），样式与直播页其他弹窗统一（深灰底）。
 * 替代系统 AlertDialog——其浅色样式与直播页深色界面不一致。
 */
public class LiveMessageDialog extends BaseDialog {

    public LiveMessageDialog(@NonNull @NotNull Context context, String title, String message) {
        super(context);
        setContentView(R.layout.dialog_live_message);
        setCanceledOnTouchOutside(true);
        ((TextView) findViewById(R.id.messageTitle)).setText(title);
        ((TextView) findViewById(R.id.messageText)).setText(message);
        findViewById(R.id.messageOk).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dismiss();
            }
        });
    }
}
