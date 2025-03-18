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

package com.android.systemui.navigationbar.views;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.BatteryManager;
import android.util.AttributeSet;
import android.util.Log;
import android.view.View;


public class PcModeBatteryView extends View {
    private static final String TAG = "PcModeBatteryView";
    private Paint mBatteryPaint;
    private Paint mTextPaint;
    private Paint mLightningPaint;
    private RectF mBatteryRect;
    private int mBatteryLevel = 100;
    private boolean mIsCharging = false;
    private boolean mIsPluggedIn = false;
    private BroadcastReceiver mBatteryReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (Intent.ACTION_BATTERY_CHANGED.equals(intent.getAction())) {
                int level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
                int scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1);
                int status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
                int plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, -1);
                if (level != -1 && scale != -1) {
                    mBatteryLevel = (int) ((level * 100.0f) / scale);
                }
                mIsPluggedIn = plugged != 0;
                mIsCharging = status == BatteryManager.BATTERY_STATUS_CHARGING || 
                             status == BatteryManager.BATTERY_STATUS_FULL;
                Log.d(TAG, "Battery level: " + mBatteryLevel + "%, charging: " + mIsCharging);
                invalidate();
            }
        }
    };

    public PcModeBatteryView(Context context) {
        super(context);
        init();
    }

    public PcModeBatteryView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public PcModeBatteryView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        mBatteryPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        mBatteryPaint.setStyle(Paint.Style.STROKE);
        mBatteryPaint.setStrokeWidth(1.5f);
        mBatteryPaint.setColor(Color.WHITE);
        mTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        mTextPaint.setColor(Color.WHITE);
        mTextPaint.setTextSize(10f);
        mTextPaint.setTextAlign(Paint.Align.LEFT);
        mLightningPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        mLightningPaint.setColor(Color.WHITE);
        mLightningPaint.setStyle(Paint.Style.FILL);
        mBatteryRect = new RectF();
        IntentFilter filter = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
        getContext().registerReceiver(mBatteryReceiver, filter);
        Intent intent = getContext().registerReceiver(null, filter);
        if (intent != null) {
            mBatteryReceiver.onReceive(getContext(), intent);
        }
    }
    
    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int width = getWidth();
        int height = getHeight();
        if (width == 0 || height == 0) return;
        int paddingLeft = getPaddingLeft();
        int paddingRight = getPaddingRight();
        int paddingTop = getPaddingTop();
        int paddingBottom = getPaddingBottom();
        int availableWidth = width - paddingLeft - paddingRight;
        int availableHeight = height - paddingTop - paddingBottom;
        float batteryHeight = availableHeight * 0.55f;
        float batteryWidth = batteryHeight * 0.5f;
        float batteryX = paddingLeft + (availableWidth - batteryWidth) / 2 - 2;
        float batteryY = paddingTop + (availableHeight - batteryHeight) / 2;
        mBatteryRect.set(batteryX, batteryY, batteryX + batteryWidth, batteryY + batteryHeight);
        mBatteryPaint.setColor(Color.WHITE);
        canvas.drawRect(mBatteryRect, mBatteryPaint);
        float positiveWidth = batteryWidth * 0.25f;
        float positiveHeight = batteryHeight * 0.06f;
        float positiveX = batteryX + (batteryWidth - positiveWidth) / 2;
        float positiveY = batteryY - positiveHeight;
        RectF positiveRect = new RectF(positiveX, positiveY, 
                                      positiveX + positiveWidth, positiveY + positiveHeight);
        canvas.drawRect(positiveRect, mBatteryPaint);
        float fillHeight = (batteryHeight - 2) * mBatteryLevel / 100f;
        if (fillHeight > 0) {
            Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            fillPaint.setStyle(Paint.Style.FILL);
            if (mIsCharging) {
                fillPaint.setColor(Color.WHITE);
            } else if (mBatteryLevel <= 20) {
                fillPaint.setColor(Color.WHITE);
                fillPaint.setAlpha(180);
            } else {
                fillPaint.setColor(Color.WHITE);
            }
            RectF fillRect = new RectF(batteryX + 1, 
                                      batteryY + batteryHeight - 1 - fillHeight,
                                      batteryX + batteryWidth - 1, 
                                      batteryY + batteryHeight - 1);
            canvas.drawRect(fillRect, fillPaint);
        }
        if (mIsCharging) {
            float lightningSize = Math.min(batteryWidth, batteryHeight) * 0.6f; // 增大闪电图标尺寸
            float lightningX = batteryX + batteryWidth / 2;
            float lightningY = batteryY + batteryHeight / 2;
            drawLightning(canvas, lightningX, lightningY, lightningSize);
        }
        String text = mBatteryLevel + "%";
        float textX = batteryX + batteryWidth + 4;
        float textY = batteryY + batteryHeight / 2 + 3;
        mTextPaint.setColor(Color.WHITE);
        mTextPaint.setTextSize(14f);
        canvas.drawText(text, textX, textY, mTextPaint);
    }
    

    private void drawLightning(Canvas canvas, float centerX, float centerY, float size) {
        float[] points = {
            centerX, centerY - size * 0.4f,
            centerX - size * 0.2f, centerY - size * 0.1f,
            centerX + size * 0.1f, centerY,
            centerX - size * 0.1f, centerY + size * 0.1f,
            centerX + size * 0.2f, centerY + size * 0.4f
        };
        android.graphics.Path path = new android.graphics.Path();
        path.moveTo(points[0], points[1]);
        path.lineTo(points[2], points[3]);
        path.lineTo(points[4], points[5]);
        path.lineTo(points[6], points[7]);
        path.lineTo(points[8], points[9]);
        path.close();
        Paint lightningPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        lightningPaint.setColor(Color.BLACK); // 使用黑色，在白色电池上更明显
        lightningPaint.setStyle(Paint.Style.FILL);
        canvas.drawPath(path, lightningPaint);
    }
    
    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        try {
            getContext().unregisterReceiver(mBatteryReceiver);
        } catch (Exception e) {
            Log.e(TAG, "Error unregistering battery receiver", e);
        }
    }
    
    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        super.onMeasure(widthMeasureSpec, heightMeasureSpec);
        int height = getMeasuredHeight();
        int minHeight = 30;
        if (height < minHeight) {
            setMeasuredDimension(getMeasuredWidth(), minHeight);
        }
    }
} 