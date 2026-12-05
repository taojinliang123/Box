package com.github.tvbox.osc.ui.dialog;

import android.app.Activity;
import android.content.Context;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.TextView;

import androidx.annotation.NonNull;

import com.github.tvbox.osc.R;
import com.github.tvbox.osc.bean.LiveChannelGroup;
import com.github.tvbox.osc.bean.LiveChannelItem;
import com.github.tvbox.osc.util.PinyinInitials;

import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 频道搜索：跨全部分组按频道名过滤，点结果直接播放。
 */
public class LiveSearchDialog extends BaseDialog {

    public interface OnSelectListener {
        void onSelect(int groupIndex, int channelIndex);
    }

    private static class Hit {
        int groupIndex;
        int channelIndex;
        String text;
        String lowerText;   // 名字+组名的小写（原文匹配）
        String initials;    // 频道名拼音首字母（如 湖南卫视 -> hnws）
        String numStr;      // 频道号（纯数字关键词时按号匹配）
    }

    private final List<Hit> allHits = new ArrayList<>();
    private final List<Hit> shownHits = new ArrayList<>();
    private final ArrayAdapter<Hit> adapter;
    private final OnSelectListener listener;

    public LiveSearchDialog(@NonNull @NotNull Context context, List<LiveChannelGroup> groups, OnSelectListener listener) {
        super(context);
        setOwnerActivity((Activity) context);
        this.listener = listener;
        setContentView(R.layout.dialog_live_search);

        for (int g = 0; g < groups.size(); g++) {
            LiveChannelGroup group = groups.get(g);
            if (group.getLiveChannels() == null) continue;
            for (int c = 0; c < group.getLiveChannels().size(); c++) {
                LiveChannelItem item = group.getLiveChannels().get(c);
                Hit hit = new Hit();
                hit.groupIndex = g;
                hit.channelIndex = c;
                hit.text = item.getChannelName() + "（" + group.getGroupName() + "）";
                hit.lowerText = hit.text.toLowerCase(Locale.ROOT);
                hit.initials = PinyinInitials.of(item.getChannelName());
                hit.numStr = String.valueOf(item.getChannelNum());
                allHits.add(hit);
            }
        }
        shownHits.addAll(allHits);

        ListView listView = findViewById(R.id.searchResult);
        adapter = new ArrayAdapter<Hit>(context, R.layout.item_live_option, shownHits) {
            @Override
            public View getView(int position, View convertView, ViewGroup parent) {
                View view = super.getView(position, convertView, parent);
                TextView textView = (TextView) view;
                textView.setText(getItem(position).text);
                textView.setTextColor(getContext().getResources().getColor(R.color.color_FFFFFF));
                return view;
            }
        };
        listView.setAdapter(adapter);
        listView.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                Hit hit = shownHits.get(position);
                if (listener != null) listener.onSelect(hit.groupIndex, hit.channelIndex);
                dismiss();
            }
        });

        EditText input = findViewById(R.id.searchInput);
        input.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                String keyword = s.toString().trim().toLowerCase(Locale.ROOT);
                boolean numKeyword = isAllDigits(keyword);
                shownHits.clear();
                for (Hit hit : allHits) {
                    if (keyword.isEmpty()
                            || hit.lowerText.contains(keyword)
                            || hit.initials.contains(keyword)
                            || (numKeyword && hit.numStr.contains(keyword))) {
                        shownHits.add(hit);
                    }
                }
                adapter.notifyDataSetChanged();
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
        input.requestFocus();
    }

    private static boolean isAllDigits(String s) {
        if (s.isEmpty()) return false;
        for (int i = 0; i < s.length(); i++) {
            if (!Character.isDigit(s.charAt(i))) return false;
        }
        return true;
    }
}
