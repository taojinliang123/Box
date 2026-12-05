package com.github.tvbox.osc.ui.dialog;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Color;
import android.text.method.ScrollingMovementMethod;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;

import com.github.tvbox.osc.R;
import com.github.tvbox.osc.base.BaseActivity;

import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * 直播页信息弹窗（深色样式，与直播页其他弹窗统一）：两种形态——
 * 键值行列表（媒体/设备/APP 信息），标了 copyable 的行（如地址）点击复制到剪贴板；
 * 纯文本（操作日志，可滚动）。
 */
public class LiveInfoDialog extends BaseDialog {

    /**
     * 行列表形态。rows 每行 {标签, 值} 或 {标签, 值, "1"}（第三项为 "1" 表示可点击复制）。
     */
    public LiveInfoDialog(@NonNull @NotNull Context context, String title, List<String[]> rows) {
        super(context);
        setContentView(R.layout.dialog_live_info);
        setCanceledOnTouchOutside(true);
        ((TextView) findViewById(R.id.infoTitle)).setText(title);
        LinearLayout container = findViewById(R.id.infoRows);
        int labelWidth = context.getResources().getDimensionPixelSize(R.dimen.vs_160);
        int padV = context.getResources().getDimensionPixelSize(R.dimen.vs_8);
        float textSize = context.getResources().getDimension(R.dimen.ts_22);
        // 尺寸资源是 mm 制自定义单位，getDimension 返回的已是像素换算值；TextView 默认按 sp 解释，
        // 与本工程其他代码建 View 的习惯一致，这里直接用 PX 单位设置
        for (String[] row : rows) {
            LinearLayout line = new LinearLayout(context);
            line.setOrientation(LinearLayout.HORIZONTAL);
            line.setPadding(0, padV, 0, padV);
            TextView label = new TextView(context);
            label.setLayoutParams(new LinearLayout.LayoutParams(labelWidth, ViewGroup.LayoutParams.WRAP_CONTENT));
            label.setText(row[0] + "：");
            label.setTextColor(Color.parseColor("#BBBBBB"));
            label.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, textSize);
            line.addView(label);
            final String value = row.length > 1 && row[1] != null ? row[1] : "";
            TextView val = new TextView(context);
            val.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            val.setText(value);
            val.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, textSize);
            boolean copyable = row.length > 2 && "1".equals(row[2]);
            if (copyable) {
                val.setTextColor(context instanceof BaseActivity
                        ? ((BaseActivity) context).getThemeColor() : Color.WHITE);
                val.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        try {
                            ClipboardManager cm = (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
                            if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("url", value));
                            Toast.makeText(context, "已复制到剪贴板", Toast.LENGTH_SHORT).show();
                        } catch (Throwable ignored) {
                        }
                    }
                });
            } else {
                val.setTextColor(Color.WHITE);
            }
            line.addView(val);
            container.addView(line);
        }
        findViewById(R.id.infoOk).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dismiss();
            }
        });
    }

    /**
     * 纯文本形态（操作日志）。
     */
    public LiveInfoDialog(@NonNull @NotNull Context context, String title, String text) {
        super(context);
        setContentView(R.layout.dialog_live_info);
        setCanceledOnTouchOutside(true);
        ((TextView) findViewById(R.id.infoTitle)).setText(title);
        findViewById(R.id.infoRows).setVisibility(View.GONE);
        // ScrollView 是 infoRows 的父容器，文本模式下要连它一起隐藏，只留 infoText
        View scroll = (View) findViewById(R.id.infoRows).getParent();
        if (scroll != null) scroll.setVisibility(View.GONE);
        TextView infoText = findViewById(R.id.infoText);
        infoText.setVisibility(View.VISIBLE);
        infoText.setText(text);
        infoText.setMovementMethod(new ScrollingMovementMethod());
        findViewById(R.id.infoOk).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dismiss();
            }
        });
    }
}
