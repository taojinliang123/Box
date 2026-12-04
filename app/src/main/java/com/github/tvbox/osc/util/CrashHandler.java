package com.github.tvbox.osc.util;

import android.content.Context;
import android.content.Intent;

import com.github.tvbox.osc.ui.activity.CrashActivity;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.PrintWriter;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * 全局崩溃捕获：写日志到 last_crash.txt 并打开崩溃页（重启/退出）。
 * 防循环必须跨进程有效（崩溃后进程会被杀、静态变量清零）：上次崩溃时间存文件；
 * 日志改为追加模式并带时间戳，原始崩溃不会被后续二次崩溃覆盖；
 * 崩溃页自身崩溃时不再拉起崩溃页、也不写日志，直接交回系统处理。
 */
public class CrashHandler implements Thread.UncaughtExceptionHandler {

    private final Thread.UncaughtExceptionHandler defaultHandler;
    private final Context appContext;

    private CrashHandler(Context context) {
        appContext = context.getApplicationContext();
        defaultHandler = Thread.getDefaultUncaughtExceptionHandler();
    }

    public static void install(Context context) {
        Thread.setDefaultUncaughtExceptionHandler(new CrashHandler(context));
    }

    @Override
    public void uncaughtException(Thread thread, Throwable throwable) {
        // 崩溃页自身崩溃：不再拉起、不覆盖原始日志，安静退出
        if (isCrashActivityCrash(throwable)) {
            if (defaultHandler != null) defaultHandler.uncaughtException(thread, throwable);
            return;
        }
        long now = System.currentTimeMillis();
        if (now - readGuardTime() < 15000) {
            if (defaultHandler != null) defaultHandler.uncaughtException(thread, throwable);
            return;
        }
        writeGuardTime(now);
        try {
            String header = "\n===== crash " + new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.ENGLISH).format(new Date(now)) + " =====\n";
            appendTrace(new File(appContext.getCacheDir(), "last_crash.txt"), header, throwable);
            // 再写一份到外部应用目录（Android/data/<包名>/files/last_crash.txt），便于把日志发出来定位
            try {
                File extDir = appContext.getExternalFilesDir(null);
                if (extDir != null) appendTrace(new File(extDir, "last_crash.txt"), header, throwable);
            } catch (Throwable ignored) {
            }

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

    private boolean isCrashActivityCrash(Throwable throwable) {
        Throwable t = throwable;
        while (t != null) {
            for (StackTraceElement element : t.getStackTrace()) {
                if (element.getClassName().contains("CrashActivity")) return true;
            }
            t = t.getCause();
        }
        return false;
    }

    private void appendTrace(File file, String header, Throwable throwable) {
        try {
            PrintWriter writer = new PrintWriter(new FileWriter(file, true));
            writer.print(header);
            throwable.printStackTrace(writer);
            writer.close();
        } catch (Throwable ignored) {
        }
    }

    private File guardFile() {
        return new File(appContext.getCacheDir(), "crash_guard.txt");
    }

    private long readGuardTime() {
        try {
            File file = guardFile();
            if (!file.exists()) return 0;
            BufferedReader reader = new BufferedReader(new FileReader(file));
            String text = reader.readLine();
            reader.close();
            return text == null ? 0 : Long.parseLong(text.trim());
        } catch (Throwable th) {
            return 0;
        }
    }

    private void writeGuardTime(long time) {
        try {
            FileWriter writer = new FileWriter(guardFile(), false);
            writer.write(Long.toString(time));
            writer.close();
        } catch (Throwable ignored) {
        }
    }
}
