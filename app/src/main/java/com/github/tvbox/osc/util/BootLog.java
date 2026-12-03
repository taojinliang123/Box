package com.github.tvbox.osc.util;

import android.content.Context;
import android.util.Log;

import java.io.File;
import java.io.FileWriter;
import java.io.PrintWriter;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * 临时诊断日志：把启动/直播页关键节点追加写到
 * Android/data/<包名>/files/boot_log.txt（文件管理器可直接取），
 * 用来定位纯直播启动后异常退出的问题，定位后删除。
 */
public class BootLog {

    public static synchronized void log(Context context, String message) {
        try {
            File dir = context.getExternalFilesDir(null);
            if (dir == null) dir = context.getFilesDir();
            File file = new File(dir, "boot_log.txt");
            PrintWriter writer = new PrintWriter(new FileWriter(file, true));
            writer.println(new SimpleDateFormat("HH:mm:ss.SSS", Locale.US).format(new Date()) + "  " + message);
            writer.close();
        } catch (Throwable ignored) {
        }
    }

    public static String stack() {
        return Log.getStackTraceString(new Throwable());
    }
}
