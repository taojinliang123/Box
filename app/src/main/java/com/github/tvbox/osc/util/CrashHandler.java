package com.github.tvbox.osc.util;

import android.content.Context;
import android.content.Intent;

import com.github.tvbox.osc.ui.activity.CrashActivity;

import java.io.File;
import java.io.FileWriter;
import java.io.PrintWriter;

/**
 * 全局崩溃捕获：写日志到 cache/last_crash.txt 并打开崩溃页（重启/退出），
 * 15 秒内连续崩溃则交回系统默认处理，避免崩溃页循环拉起。
 */
public class CrashHandler implements Thread.UncaughtExceptionHandler {

    private final Thread.UncaughtExceptionHandler defaultHandler;
    private final Context appContext;
    private static long lastCrashAt = 0;

    private CrashHandler(Context context) {
        appContext = context.getApplicationContext();
        defaultHandler = Thread.getDefaultUncaughtExceptionHandler();
    }

    public static void install(Context context) {
        Thread.setDefaultUncaughtExceptionHandler(new CrashHandler(context));
    }

    @Override
    public void uncaughtException(Thread thread, Throwable throwable) {
        long now = System.currentTimeMillis();
        if (now - lastCrashAt < 15000) {
            if (defaultHandler != null) defaultHandler.uncaughtException(thread, throwable);
            return;
        }
        lastCrashAt = now;
        try {
            File file = new File(appContext.getCacheDir(), "last_crash.txt");
            PrintWriter writer = new PrintWriter(new FileWriter(file, false));
            throwable.printStackTrace(writer);
            writer.close();

            Intent intent = new Intent(appContext, CrashActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            intent.putExtra("error", throwable.toString());
            appContext.startActivity(intent);
            android.os.Process.killProcess(android.os.Process.myPid());
            System.exit(1);
        } catch (Throwable th) {
            if (defaultHandler != null) defaultHandler.uncaughtException(thread, throwable);
        }
    }
}
