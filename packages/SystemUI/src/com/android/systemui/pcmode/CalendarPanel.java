/*
 * Copyright (C) 2025 The Rockchip Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.systemui.pcmode;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.AttributeSet;
import android.util.Log;
import android.view.MotionEvent;
import android.widget.CalendarView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;

import com.android.systemui.res.R;

public class CalendarPanel extends LinearLayout {


    private static final String TAG = "CalendarPanel";
    private CalendarView mCalendarView;
    private TextView mDateText;
    private TextView mWeekText;
    private Context mContext;
    private SimpleDateFormat mDateFormat;
    private SimpleDateFormat mWeekFormat;
    private Calendar mCalendar;
    private Handler mHandler;

    public interface OnTouchCallback{
        void onTouchCallback();
    }

    private OnTouchCallback mTouchCallback;

    public void setOnTouchCallback(OnTouchCallback touchCallback){
        mTouchCallback=touchCallback;
    }

    public CalendarPanel(Context context) {
        super(context);
    }

    public CalendarPanel(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
    }

    public CalendarPanel(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
    }

    public CalendarPanel(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
        mContext = context;
        //mCalendar = Calendar.getInstance();
        //mHandler = new Handler(Looper.getMainLooper());
    }

    @Override
    protected void onFinishInflate() {
        super.onFinishInflate();
        mCalendar = Calendar.getInstance();
        mHandler = new Handler(Looper.getMainLooper());
        mDateFormat = new SimpleDateFormat("yyyy年MM月dd日", Locale.getDefault());
        mWeekFormat = new SimpleDateFormat("EEEE", Locale.getDefault());
        initViews();
        setupCalendarView();
        updateDateTime();

    }

    private void initViews() {
        mCalendarView = findViewById(R.id.pc_mode_calendar_view);
        Log.d(TAG, "mCalendarView: " + mCalendarView);

        mDateText = findViewById(R.id.date_text);
        Log.d(TAG, "mDateText: " + mDateText);

        mWeekText = findViewById(R.id.week_text);
        Log.d(TAG, "mWeekText: " + mWeekText+"  "+mCalendar );
    }



    private void setupCalendarView() {
        if (mCalendarView != null) {
            mCalendarView.setOnDateChangeListener((view, year, month, dayOfMonth) -> {
                // 更新选中日期显示
                mCalendar.set(year, month, dayOfMonth);
                updateDateTime();
            });
        }
    }

    private void updateDateTime() {
        if (mDateText != null && mWeekText != null) {
            // 更新日期显示
            String dateStr = mDateFormat.format(mCalendar.getTime());
            String weekStr = mWeekFormat.format(mCalendar.getTime());

            mDateText.setText(dateStr);
            mWeekText.setText(weekStr);
        }
    }

    private void startTimeUpdate() {
        // 每分钟更新一次时间
        mHandler.postDelayed(new Runnable() {
            @Override
            public void run() {
                mCalendar.setTimeInMillis(System.currentTimeMillis());
                updateDateTime();
                mHandler.postDelayed(this, 60000); // 1分钟后再次更新
            }
        }, 60000 - (System.currentTimeMillis() % 60000)); // 对齐到下一分钟
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        updateDateTime();
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        mHandler.removeCallbacksAndMessages(null);
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent ev) {
        if (ev.getAction() == MotionEvent.ACTION_DOWN) {
            if (ev.getRawX() < getLeft() || ev.getRawX() > getRight() ||
                    ev.getRawY() < getTop() || ev.getRawY() > getBottom()) {
                mTouchCallback.onTouchCallback(); // 拦截外部点击
            }
        }
        return super.onInterceptTouchEvent(ev);
    }
}


