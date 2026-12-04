package com.github.tvbox.osc.ui.activity;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import com.github.tvbox.osc.R;

/**
 * 崩溃页：展示异常摘要，提供重启（回入口页自动进直播）与退出。
 * 刻意只继承原生 Activity，避免应用初始化链再次触发异常。
 */
public class CrashActivity extends Activity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        String error = getIntent() == null ? "" : getIntent().getStringExtra("error");
        try {
            setContentView(R.layout.activity_crash);
        } catch (Throwable th) {
            // 兜底：布局在个别 ROM 上仍inflate失败时，用纯代码拼一个最简页面（无任何主题属性依赖），保证崩溃页永远打得开
            TextView fallback = new TextView(this);
            fallback.setText("应用出现异常\n异常：" + (error == null ? "未知" : error) + "\n\n详细日志已保存到 last_crash.txt，点击屏幕退出");
            fallback.setTextColor(0xFFFFFFFF);
            fallback.setBackgroundColor(0xFF1A1A1A);
            fallback.setPadding(48, 48, 48, 48);
            fallback.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    finishAffinity();
                    android.os.Process.killProcess(android.os.Process.myPid());
                }
            });
            setContentView(fallback);
            return;
        }
        TextView errorView = findViewById(R.id.crashError);
        errorView.setText("异常：" + (error == null ? "未知" : error) + "\n\n详细日志已保存到应用缓存 last_crash.txt");
        findViewById(R.id.crashRestart).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(CrashActivity.this, HomeActivity.class);
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(intent);
                finish();
            }
        });
        findViewById(R.id.crashExit).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finishAffinity();
                android.os.Process.killProcess(android.os.Process.myPid());
            }
        });
    }
}
