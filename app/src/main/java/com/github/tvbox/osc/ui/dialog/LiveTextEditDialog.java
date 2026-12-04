package com.github.tvbox.osc.ui.dialog;

import android.content.Context;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;

import androidx.annotation.NonNull;

import com.github.tvbox.osc.R;

import org.jetbrains.annotations.NotNull;

/**
 * 通用多行文本编辑弹窗（深色风格与直播页弹窗统一）：标题 + 输入框 + 取消/确定。
 * 目前用于 MPV 设置里的 conf 文本编辑。
 */
public class LiveTextEditDialog extends BaseDialog {

    public interface OnConfirmListener {
        void onConfirm(String text);
    }

    public LiveTextEditDialog(@NonNull @NotNull Context context, String title, String initial, String hint, final OnConfirmListener listener) {
        super(context);
        setContentView(R.layout.dialog_live_text_edit);
        ((TextView) findViewById(R.id.textEditTitle)).setText(title);
        final EditText input = findViewById(R.id.textEditInput);
        input.setText(initial == null ? "" : initial);
        if (hint != null) input.setHint(hint);
        findViewById(R.id.textEditCancel).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dismiss();
            }
        });
        findViewById(R.id.textEditOk).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dismiss();
                if (listener != null) listener.onConfirm(input.getText().toString());
            }
        });
    }
}
