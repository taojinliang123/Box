package com.github.tvbox.osc.ui.dialog;

import android.content.Context;
import android.os.Environment;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.ListView;
import android.widget.TextView;

import androidx.annotation.NonNull;

import com.github.tvbox.osc.R;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * 本地文件订阅：存储目录浏览器（仿常见「选择直播配置文件」样式）。
 * 只列目录与 .txt/.m3u/.m3u8 文件，点目录进入、点文件回调。
 */
public class LiveFilePickerDialog extends BaseDialog {

    public interface OnPickListener {
        void onPick(File file);
    }

    private final OnPickListener listener;
    private final File rootDir;
    private File currentDir;
    private TextView tvPath;
    private final List<File> entries = new ArrayList<>();
    private BaseAdapter adapter;

    public LiveFilePickerDialog(@NonNull Context context, OnPickListener listener) {
        super(context);
        this.listener = listener;
        File root = Environment.getExternalStorageDirectory();
        rootDir = root == null ? new File("/") : root;
        setContentView(R.layout.dialog_live_file_picker);
        setCanceledOnTouchOutside(true);
        tvPath = findViewById(R.id.pickerPath);
        ListView listView = findViewById(R.id.pickerList);
        adapter = new BaseAdapter() {
            @Override
            public int getCount() {
                return entries.size() + (isAtRoot() ? 0 : 1);
            }

            @Override
            public Object getItem(int position) {
                return null;
            }

            @Override
            public long getItemId(int position) {
                return position;
            }

            @Override
            public View getView(int position, View convertView, ViewGroup parent) {
                if (convertView == null) {
                    convertView = LayoutInflater.from(getContext()).inflate(R.layout.item_live_file, parent, false);
                }
                TextView tvKind = convertView.findViewById(R.id.tvFileKind);
                TextView tvName = convertView.findViewById(R.id.tvFileName);
                TextView tvMeta = convertView.findViewById(R.id.tvFileMeta);
                if (!isAtRoot() && position == 0) {
                    tvKind.setText("目录");
                    tvName.setText("..");
                    tvMeta.setText("返回");
                    return convertView;
                }
                File file = entries.get(position - (isAtRoot() ? 0 : 1));
                if (file.isDirectory()) {
                    tvKind.setText("目录");
                    tvName.setText(file.getName());
                    tvMeta.setText("进入");
                } else {
                    tvKind.setText("文件");
                    tvName.setText(file.getName());
                    tvMeta.setText(formatSize(file.length()));
                }
                return convertView;
            }
        };
        listView.setAdapter(adapter);
        listView.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                if (!isAtRoot() && position == 0) {
                    File parentDir = currentDir.getParentFile();
                    load(parentDir == null ? rootDir : parentDir);
                    return;
                }
                File file = entries.get(position - (isAtRoot() ? 0 : 1));
                if (file.isDirectory()) {
                    load(file);
                } else {
                    dismiss();
                    if (listener != null) listener.onPick(file);
                }
            }
        });
        load(rootDir);
    }

    private boolean isAtRoot() {
        return currentDir == null || currentDir.equals(rootDir);
    }

    private void load(File dir) {
        currentDir = dir;
        tvPath.setText(dir.getAbsolutePath());
        entries.clear();
        File[] files = dir.listFiles();
        if (files != null) {
            List<File> dirs = new ArrayList<>();
            List<File> docs = new ArrayList<>();
            for (File file : files) {
                if (file.getName().startsWith(".")) continue;
                if (file.isDirectory()) {
                    dirs.add(file);
                } else {
                    String name = file.getName().toLowerCase(Locale.ENGLISH);
                    if (name.endsWith(".txt") || name.endsWith(".m3u") || name.endsWith(".m3u8")) docs.add(file);
                }
            }
            Comparator<File> byName = new Comparator<File>() {
                @Override
                public int compare(File a, File b) {
                    return a.getName().compareToIgnoreCase(b.getName());
                }
            };
            Collections.sort(dirs, byName);
            Collections.sort(docs, byName);
            entries.addAll(dirs);
            entries.addAll(docs);
        }
        adapter.notifyDataSetChanged();
    }

    private static String formatSize(long size) {
        if (size < 1024) return size + " B";
        if (size < 1024 * 1024) return String.format(Locale.ENGLISH, "%.1f KB", size / 1024.0);
        return String.format(Locale.ENGLISH, "%.1f MB", size / 1024.0 / 1024.0);
    }
}
