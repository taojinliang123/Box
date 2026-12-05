package com.github.tvbox.osc.player.controller;

import android.content.Context;
import android.view.MotionEvent;
import android.widget.ProgressBar;

import com.github.tvbox.osc.R;

import org.jetbrains.annotations.NotNull;

import xyz.doikki.videoplayer.util.PlayerUtils;

/**
 * 直播控制器
 */

public class LiveController extends BaseController {
    protected ProgressBar mLoading;
    private int minFlingDistance = 100;             //最小识别距离
    private int minFlingVelocity = 10;              //最小识别速度
    // 触屏三分区：左 1/3 亮度、右 1/3 音量（父类按半屏分，见 onScroll 的拦截）、中 1/3 上下滑动换台
    private int mTouchMode = 0;                     // 0 未定 1 交父类处理 2 中间区换台
    private float mChannelBaseY;                    // 换台步进的基准 Y（每跨一步重置，可连续滑连续换）
    private boolean mChannelFired;                  // 本次手势已由滑动步进换过台，fling 不再重复触发
    private boolean mGestureEnabled = true;         // setGestureEnabled 的镜像（父类字段私有，本地记一份做拦截判断）

    public LiveController(@NotNull Context context) {
        super(context);
    }

    @Override
    protected int getLayoutId() {
        return R.layout.player_live_control_view;
    }

    @Override
    protected void initView() {
        super.initView();
        mLoading = findViewById(R.id.loading);
    }

    public interface LiveControlListener {
        boolean singleTap(MotionEvent e);

        void longPress();

        void playStateChanged(int playState);

        void changeSource(int direction);

        void changeChannel(int direction);
    }

    private LiveController.LiveControlListener listener = null;

    public void setListener(LiveController.LiveControlListener listener) {
        this.listener = listener;
    }

    @Override
    public void setGestureEnabled(boolean gestureEnabled) {
        mGestureEnabled = gestureEnabled;
        super.setGestureEnabled(gestureEnabled);
    }

    @Override
    public boolean onDown(MotionEvent e) {
        mTouchMode = 0;
        mChannelFired = false;
        return super.onDown(e);
    }

    /**
     * 滑动分发：本次手势第一次滑动时定区——竖滑且起点在中间三分之一时拦截为换台
     * （上滑下一个、下滑上一个，每滑过 120dp 换一台、可连续滑），其余情况（横滑、
     * 起点在左右两区）全部交父类原逻辑（进度/左半亮度/右半音量）。
     */
    @Override
    public boolean onScroll(MotionEvent e1, MotionEvent e2, float distanceX, float distanceY) {
        if (mTouchMode == 2) {
            slideToChangeChannel(e2);
            return true;
        }
        if (mTouchMode == 0) {
            if (mGestureEnabled && isInPlaybackState() && !isLocked()
                    && !PlayerUtils.isEdge(getContext(), e1)
                    && Math.abs(distanceY) > Math.abs(distanceX)) {
                int width = getMeasuredWidth();
                float x = e1.getX();
                if (width > 0 && x > width / 3f && x < width * 2f / 3f) {
                    mTouchMode = 2;
                    mChannelBaseY = e1.getY();
                    slideToChangeChannel(e2);
                    return true;
                }
            }
            mTouchMode = 1;
        }
        return super.onScroll(e1, e2, distanceX, distanceY);
    }

    private void slideToChangeChannel(MotionEvent e2) {
        float step = 120f * getResources().getDisplayMetrics().density;
        float dy = mChannelBaseY - e2.getY();
        if (dy > step) {
            mChannelBaseY = e2.getY();
            mChannelFired = true;
            if (listener != null) listener.changeChannel(1);   // 上滑 → 下一个频道
        } else if (dy < -step) {
            mChannelBaseY = e2.getY();
            mChannelFired = true;
            if (listener != null) listener.changeChannel(-1);  // 下滑 → 上一个频道
        }
    }

    private boolean isMiddleThird(float x) {
        int width = getMeasuredWidth();
        return width > 0 && x > width / 3f && x < width * 2f / 3f;
    }

    @Override
    public boolean onSingleTapConfirmed(MotionEvent e) {
        if (listener.singleTap(e))
            return true;
        return super.onSingleTapConfirmed(e);
    }

    @Override
    public void onLongPress(MotionEvent e) {
        listener.longPress();
        super.onLongPress(e);
    }

    @Override
    protected void onPlayStateChanged(int playState) {
        super.onPlayStateChanged(playState);
        listener.playStateChanged(playState);
    }

    @Override
    public boolean onFling(MotionEvent e1, MotionEvent e2, float velocityX, float velocityY) {
        if (e1.getX() - e2.getX() > minFlingDistance && Math.abs(velocityX) > minFlingVelocity) {
            listener.changeSource(-1);          //左滑
        } else if (e2.getX() - e1.getX() > minFlingDistance && Math.abs(velocityX) > minFlingVelocity) {
            listener.changeSource(1);           //右滑
        } else if (e1.getY() - e2.getY() > minFlingDistance && Math.abs(velocityY) > minFlingVelocity) {
            // 中间区快速上滑（滑动步进没触发过时）→ 下一个频道
            if (!mChannelFired && isMiddleThird(e1.getX()) && listener != null)
                listener.changeChannel(1);
        } else if (e2.getY() - e1.getY() > minFlingDistance && Math.abs(velocityY) > minFlingVelocity) {
            // 中间区快速下滑（滑动步进没触发过时）→ 上一个频道
            if (!mChannelFired && isMiddleThird(e1.getX()) && listener != null)
                listener.changeChannel(-1);
        }
        return false;
    }
}
