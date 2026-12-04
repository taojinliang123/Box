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

/**
 * 直播设置的单选弹窗（酷9 分类展开风格）：标题 + 选项列表，当前值高亮，点击即生效。
 */
public class LiveOptionDialog extends BaseDialog {

    // 选中色与设置面板一致：用应用主题色（原为自创蓝，与界面 accent 对不上）
    private int themeColor() {
        Context context = getContext();
        if (context instanceof com.github.tvbox.osc.base.BaseActivity) {
            return ((com.github.tvbox.osc.base.BaseActivity) context).getThemeColor();
        }
        return 0xFFFF0000;
    }

    public interface OnSelectListener {
        void onSelect(int index);
    }

    public LiveOptionDialog(@NonNull @NotNull Context context, String title, String[] options, final int selectedIndex, final OnSelectListener listener) {
        super(context);
        setOwnerActivity((Activity) context);
        setContentView(R.layout.dialog_live_option);
        TextView tvTitle = findViewById(R.id.optionTitle);
        tvTitle.setText(title);
        ListView listView = findViewById(R.id.optionList);
        ArrayAdapter<String> adapter = new ArrayAdapter<String>(context, R.layout.item_live_option, options) {
            @Override
            public View getView(int position, View convertView, ViewGroup parent) {
                View view = super.getView(position, convertView, parent);
                TextView tv = (TextView) view;
                tv.setTextColor(position == selectedIndex ? themeColor() : getContext().getResources().getColor(R.color.color_FFFFFF));
                return view;
            }
        };
        listView.setAdapter(adapter);
        listView.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                dismiss();
                if (listener != null) listener.onSelect(position);
            }
        });
    }
}
