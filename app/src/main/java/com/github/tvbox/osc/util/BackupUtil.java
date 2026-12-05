package com.github.tvbox.osc.util;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Environment;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

// 配置备份/恢复：把全部 SharedPreferences（含 Hawk 的设置存储：订阅地址与历史、EPG、
// 全部偏好、解码记忆、轨道记忆等）打成一个 JSON 放到 /sdcard/Box/backup/。
// 换包名/换设备后，新应用从同一文件恢复即可搬走全部设置（JSON 带类型标签，逐项原样写回）。
public class BackupUtil {

    public static File backupDir() {
        return new File(Environment.getExternalStorageDirectory(), "Box/backup");
    }

    // 备份：成功返回文件绝对路径，失败返回 null
    public static String backup(Context context) {
        try {
            JSONObject root = new JSONObject();
            root.put("version", 1);
            root.put("time", System.currentTimeMillis());
            JSONObject prefsRoot = new JSONObject();
            File dir = new File(context.getApplicationInfo().dataDir, "shared_prefs");
            File[] files = dir.listFiles();
            if (files != null) {
                for (File f : files) {
                    String name = f.getName();
                    if (!name.endsWith(".xml")) continue;
                    String prefsName = name.substring(0, name.length() - 4);
                    SharedPreferences sp = context.getSharedPreferences(prefsName, Context.MODE_PRIVATE);
                    Map<String, ?> all = sp.getAll();
                    JSONObject entries = new JSONObject();
                    for (Map.Entry<String, ?> e : all.entrySet()) {
                        Object v = e.getValue();
                        if (v == null) continue;
                        JSONObject item = new JSONObject();
                        if (v instanceof String) {
                            item.put("t", "s");
                            item.put("v", v);
                        } else if (v instanceof Integer) {
                            item.put("t", "i");
                            item.put("v", v);
                        } else if (v instanceof Long) {
                            item.put("t", "l");
                            item.put("v", v);
                        } else if (v instanceof Boolean) {
                            item.put("t", "b");
                            item.put("v", v);
                        } else if (v instanceof Float) {
                            item.put("t", "f");
                            item.put("v", ((Float) v).doubleValue());
                        } else if (v instanceof Set) {
                            item.put("t", "set");
                            JSONArray arr = new JSONArray();
                            for (Object o : (Set<?>) v) arr.put(String.valueOf(o));
                            item.put("v", arr);
                        } else {
                            continue;
                        }
                        entries.put(e.getKey(), item);
                    }
                    prefsRoot.put(prefsName, entries);
                }
            }
            root.put("prefs", prefsRoot);
            File outDir = backupDir();
            if (!outDir.exists()) outDir.mkdirs();
            SimpleDateFormat fmt = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.ENGLISH);
            File out = new File(outDir, "backup_" + fmt.format(new Date()) + ".json");
            FileOutputStream fos = new FileOutputStream(out);
            fos.write(root.toString().getBytes("UTF-8"));
            fos.close();
            return out.getAbsolutePath();
        } catch (Throwable th) {
            th.printStackTrace();
            return null;
        }
    }

    // 已有备份（新到旧）
    public static List<File> listBackups() {
        List<File> result = new ArrayList<>();
        File[] files = backupDir().listFiles();
        if (files != null) {
            for (File f : files) {
                if (f.isFile() && f.getName().startsWith("backup_") && f.getName().endsWith(".json"))
                    result.add(f);
            }
        }
        Collections.sort(result, new Comparator<File>() {
            @Override
            public int compare(File a, File b) {
                return b.getName().compareTo(a.getName());
            }
        });
        return result;
    }

    // 恢复：备份里有的 prefs 文件整表覆盖（先清空再按类型写回），没有的保持不动
    public static boolean restore(Context context, File file) {
        try {
            FileInputStream fis = new FileInputStream(file);
            byte[] data = new byte[(int) file.length()];
            int read = 0;
            while (read < data.length) {
                int r = fis.read(data, read, data.length - read);
                if (r < 0) break;
                read += r;
            }
            fis.close();
            JSONObject root = new JSONObject(new String(data, 0, read, "UTF-8"));
            JSONObject prefsRoot = root.getJSONObject("prefs");
            java.util.Iterator<String> names = prefsRoot.keys();
            while (names.hasNext()) {
                String prefsName = names.next();
                JSONObject entries = prefsRoot.getJSONObject(prefsName);
                SharedPreferences sp = context.getSharedPreferences(prefsName, Context.MODE_PRIVATE);
                SharedPreferences.Editor editor = sp.edit();
                editor.clear();
                java.util.Iterator<String> keys = entries.keys();
                while (keys.hasNext()) {
                    String key = keys.next();
                    JSONObject item = entries.getJSONObject(key);
                    String t = item.getString("t");
                    if ("s".equals(t)) {
                        editor.putString(key, item.getString("v"));
                    } else if ("i".equals(t)) {
                        editor.putInt(key, item.getInt("v"));
                    } else if ("l".equals(t)) {
                        editor.putLong(key, item.getLong("v"));
                    } else if ("b".equals(t)) {
                        editor.putBoolean(key, item.getBoolean("v"));
                    } else if ("f".equals(t)) {
                        editor.putFloat(key, (float) item.getDouble("v"));
                    } else if ("set".equals(t)) {
                        JSONArray arr = item.getJSONArray("v");
                        HashSet<String> set = new HashSet<>();
                        for (int i = 0; i < arr.length(); i++) set.add(arr.getString(i));
                        editor.putStringSet(key, set);
                    }
                }
                editor.commit();
            }
            return true;
        } catch (Throwable th) {
            th.printStackTrace();
            return false;
        }
    }
}
