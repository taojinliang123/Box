package com.github.tvbox.osc.ui.adapter;

import android.graphics.Color;
import android.widget.ImageView;
import android.widget.TextView;

import com.bumptech.glide.Glide;
import com.github.tvbox.osc.util.EpgUtil;
import com.github.tvbox.osc.util.EpgXmltv;
import com.github.tvbox.osc.util.live.TxtSubscribe;

import com.chad.library.adapter.base.BaseQuickAdapter;
import com.chad.library.adapter.base.BaseViewHolder;
import com.github.tvbox.osc.R;
import com.github.tvbox.osc.base.BaseActivity;
import com.github.tvbox.osc.bean.LiveChannelItem;

import java.util.ArrayList;

/**
 * @author pj567
 * @date :2021/1/12
 * @description:
 */
public class LiveChannelItemAdapter extends BaseQuickAdapter<LiveChannelItem, BaseViewHolder> {
    private int selectedChannelIndex = -1;
    private int focusedChannelIndex = -1;

    public LiveChannelItemAdapter() {
        super(R.layout.item_live_channel, new ArrayList<>());
    }

    @Override
    protected void convert(BaseViewHolder holder, LiveChannelItem item) {
        TextView tvChannelNum = holder.getView(R.id.tvChannelNum);
        TextView tvChannel = holder.getView(R.id.tvChannelName);
        tvChannelNum.setVisibility(com.orhanobut.hawk.Hawk.get(com.github.tvbox.osc.util.HawkConfig.LIVE_HIDE_NUMBER, false) ? android.view.View.GONE : android.view.View.VISIBLE);
        int sizeOffset = com.orhanobut.hawk.Hawk.get(com.github.tvbox.osc.util.HawkConfig.LIVE_TEXT_SIZE, 0);
        if (tvChannel.getTag() == null) tvChannel.setTag(tvChannel.getTextSize());
        if (tvChannelNum.getTag() == null) tvChannelNum.setTag(tvChannelNum.getTextSize());
        float delta = sizeOffset * 2 * tvChannel.getResources().getDisplayMetrics().density;
        tvChannel.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, (Float) tvChannel.getTag() + delta);
        tvChannelNum.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, (Float) tvChannelNum.getTag() + delta);
        // 列表图标（台标）：开关在显示设置，台标地址来自内置 EPG 数据
        ImageView ivChannelLogo = holder.getView(R.id.ivChannelLogo);
        String channelLogo = null;
        if (com.orhanobut.hawk.Hawk.get(com.github.tvbox.osc.util.HawkConfig.LIVE_LIST_LOGO, true)) {
            // 台标来源优先级：m3u 源自带 tvg-logo → EPG(XMLTV) 频道 icon → 内置对照表
            String name = item.getChannelName();
            channelLogo = TxtSubscribe.channelLogos.get(name);
            String[] epgInfo = EpgUtil.getEpgInfo(name);
            if ((channelLogo == null || channelLogo.isEmpty()) && epgInfo != null && epgInfo.length > 1)
                channelLogo = EpgXmltv.iconFor(name, epgInfo[1]);
            if ((channelLogo == null || channelLogo.isEmpty()) && epgInfo != null && epgInfo.length > 0)
                channelLogo = epgInfo[0];
        }
        if (channelLogo != null && !channelLogo.isEmpty()) {
            ivChannelLogo.setVisibility(android.view.View.VISIBLE);
            Glide.with(mContext).load(channelLogo).into(ivChannelLogo);
        } else {
            ivChannelLogo.setVisibility(android.view.View.GONE);
        }
        tvChannelNum.setText(String.format("%s", item.getChannelNum()));
        tvChannel.setText(item.getChannelName());
        int channelIndex = item.getChannelIndex();
        if (channelIndex == selectedChannelIndex && channelIndex != focusedChannelIndex) {
            // takagen99: Added Theme Color
//            tvChannelNum.setTextColor(mContext.getResources().getColor(R.color.color_theme));
//            tvChannel.setTextColor(mContext.getResources().getColor(R.color.color_theme));
            tvChannelNum.setTextColor(((BaseActivity) mContext).getThemeColor());
            tvChannel.setTextColor(((BaseActivity) mContext).getThemeColor());
        }
        else{
            tvChannelNum.setTextColor(Color.WHITE);
            tvChannel.setTextColor(Color.WHITE);
        }
    }

    public void setSelectedChannelIndex(int selectedChannelIndex) {
        if (selectedChannelIndex == this.selectedChannelIndex) return;
        int preSelectedChannelIndex = this.selectedChannelIndex;
        this.selectedChannelIndex = selectedChannelIndex;
        if (preSelectedChannelIndex != -1)
            notifyItemChanged(preSelectedChannelIndex);
        if (this.selectedChannelIndex != -1)
            notifyItemChanged(this.selectedChannelIndex);
    }

    public void setFocusedChannelIndex(int focusedChannelIndex) {
        int preFocusedChannelIndex = this.focusedChannelIndex;
        this.focusedChannelIndex = focusedChannelIndex;
        if (preFocusedChannelIndex != -1)
            notifyItemChanged(preFocusedChannelIndex);
        if (this.focusedChannelIndex != -1)
            notifyItemChanged(this.focusedChannelIndex);
        else if (this.selectedChannelIndex != -1)
            notifyItemChanged(this.selectedChannelIndex);
    }
}