package com.github.tvbox.osc.ui.dialog;

import android.app.Activity;
import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.TextView;

import androidx.annotation.NonNull;

import com.github.tvbox.osc.R;

import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * 快捷菜单（长按菜单键）：频道搜索 / 录制 / EPG订阅 / 媒体信息 / 应用设置 / 退出直播。
 */
public class LiveQuickMenuDialog extends BaseDialog {

    public interface OnActionListener {
        void onAction(int index);
    }

    public LiveQuickMenuDialog(@NonNull @NotNull Context context, List<String> labels, final OnActionListener listener) {
        super(context);
        setOwnerActivity((Activity) context);
        setContentView(R.layout.dialog_live_quickmenu);
        ListView listView = findViewById(R.id.quickMenuList);
        ArrayAdapter<String> adapter = new ArrayAdapter<String>(context, android.R.layout.simple_list_item_1, labels) {
            @Override
            public View getView(int position, View convertView, ViewGroup parent) {
                View view = super.getView(position, convertView, parent);
                TextView textView = (TextView) view;
                textView.setTextColor(getContext().getResources().getColor(R.color.color_FFFFFF));
                return view;
            }
        };
        listView.setAdapter(adapter);
        listView.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                dismiss();
                if (listener != null) listener.onAction(position);
            }
        });
    }
}
