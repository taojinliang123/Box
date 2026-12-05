package com.github.tvbox.osc.util;

import android.content.Context;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * 操作日志：把最近的关键操作（进入直播 / 播放 / 出错）记到应用私有文件，
 * 供「相关信息 - 操作日志」查看。最多保留最近 200 条，失败静默。
 */
public class OpLog {
    private static final String FILE_NAME = "op_log.txt";
    private static final int MAX_LINES = 200;

    public static synchronized void log(Context context, String message) {
        try {
            File file = new File(context.getFilesDir(), FILE_NAME);
            List<String> lines = readLines(file);
            String time = new SimpleDateFormat("MM-dd HH:mm:ss", Locale.getDefault()).format(new Date());
            lines.add(time + "  " + message);
            while (lines.size() > MAX_LINES) lines.remove(0);
            FileOutputStream fos = new FileOutputStream(file, false);
            for (String line : lines) fos.write((line + "\n").getBytes("UTF-8"));
            fos.close();
        } catch (Throwable ignored) {
        }
    }

    /**
     * 读全部日志，最新在前；没有返回空串。
     */
    public static synchronized String read(Context context) {
        try {
            List<String> lines = readLines(new File(context.getFilesDir(), FILE_NAME));
            StringBuilder sb = new StringBuilder();
            for (int i = lines.size() - 1; i >= 0; i--) {
                if (sb.length() > 0) sb.append("\n");
                sb.append(lines.get(i));
            }
            return sb.toString();
        } catch (Throwable ignored) {
            return "";
        }
    }

    private static List<String> readLines(File file) {
        List<String> lines = new ArrayList<>();
        if (!file.exists()) return lines;
        try {
            BufferedReader reader = new BufferedReader(new InputStreamReader(new FileInputStream(file), "UTF-8"));
            String line;
            while ((line = reader.readLine()) != null) {
                if (!line.trim().isEmpty()) lines.add(line);
            }
            reader.close();
        } catch (Throwable ignored) {
        }
        return lines;
    }
}
