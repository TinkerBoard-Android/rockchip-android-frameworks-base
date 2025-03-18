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

import android.content.ContentResolver;
import android.content.Context;
import android.database.ContentObserver;
import android.hardware.display.BrightnessInfo;
import android.hardware.display.DisplayManager;
import android.media.AudioManager;
import android.net.Uri;
import android.os.AsyncTask;
import android.os.Handler;
import android.provider.Settings;
import android.util.AttributeSet;
import android.util.Log;
import android.util.MathUtils;
import android.view.MotionEvent;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.bluetooth.BluetoothDevice;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.android.internal.display.BrightnessSynchronizer;
import com.android.systemui.SystemUIApplication;
import com.android.systemui.res.R;
import com.android.systemui.statusbar.connectivity.NetworkController;
import com.android.systemui.statusbar.connectivity.SignalCallback;
import com.android.systemui.statusbar.connectivity.WifiIndicators;
import com.android.systemui.statusbar.policy.BluetoothController;

import static com.android.settingslib.display.BrightnessUtils.GAMMA_SPACE_MAX;
import static com.android.settingslib.display.BrightnessUtils.convertGammaToLinearFloat;
import static com.android.settingslib.display.BrightnessUtils.convertLinearToGammaFloat;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import javax.inject.Inject;

/**
 * Panel that displays Quick Settings and brightness control in PC mode.
 */
public class QuickSettingsPanel extends LinearLayout implements SeekBar.OnSeekBarChangeListener {
    private static final String TAG = "QuickSettingsPanel";
    private static final int GRID_COLUMN_COUNT = 3;

    // Core components
    private final Context mContext;
    private final Handler mHandler;
    private final List<QSItemInfo> mQuickSettingsItems;

    // Views
    private SeekBar mBrightnessBar;
    private SeekBar mVolumeBar;
    private RecyclerView mRecyclerView;
    private QuickSettingsAdapter mQuickSettingsAdapter;

    // Controllers
    @Inject BluetoothController mBluetoothController;
    @Inject NetworkController mNetworkController;
    @Inject QuickSettingsItemFactory.WifiSettingInfoFactory mWifiSettingInfoFactory;
    @Inject QuickSettingsItemFactory.BluetoothSettingInfoFactory mBluetoothSettingInfoFactory;

    // Brightness control
    private DisplayManager mDisplayManager;
    private float mBrightnessMin;
    private float mBrightnessMax;
    private boolean mTracking;

    // Volume control
    private AudioManager mAudioManager;
    private boolean mVolumeTracking;

    // Settings observer
    private SettingsObserver mSettingsObserver;
    private OnTouchCallback mTouchCallback;

    // Callbacks
    protected final InternetSignalCallback mSignalCallback = new InternetSignalCallback();
    private final BluetoothController.Callback mBluetoothCallback = new BluetoothCallback();

    public interface OnTouchCallback {
        void onTouchCallback();
    }

    @Inject
    public QuickSettingsPanel(Context context, 
            QuickSettingsItemFactory.WifiSettingInfoFactory wifiSettingInfoFactory) {
        super(context);
        mContext = context;
        mHandler = new Handler();
        mWifiSettingInfoFactory = wifiSettingInfoFactory;
        mQuickSettingsItems = new ArrayList<>();
    }

    public QuickSettingsPanel(@NonNull Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public QuickSettingsPanel(@NonNull Context context, @Nullable AttributeSet attrs, 
            int defStyleAttr) {
        this(context, attrs, defStyleAttr, 0);
    }

    public QuickSettingsPanel(@NonNull Context context, AttributeSet attrs, int defStyleAttr, 
            int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
        mContext = context;
        mHandler = new Handler();
        mQuickSettingsItems = new ArrayList<>();
        injectDependencies();
    }

    private void injectDependencies() {
        ((SystemUIApplication) mContext.getApplicationContext())
                .getmSysUIComponent()
                .inject(this);
    }

    @Override
    protected void onFinishInflate() {
        super.onFinishInflate();
        initBrightnessControl();
        initVolumeControl();
        initQuickSettings();
        setupSettingsObserver();
    }

    private void initBrightnessControl() {
        mBrightnessBar = findViewById(R.id.brightness_bar);
        mBrightnessBar.setMax(GAMMA_SPACE_MAX);
        BrightnessInfo info = mContext.getDisplay().getBrightnessInfo();
        if (info != null) {
            mBrightnessMax = info.brightnessMaximum;
            mBrightnessMin = info.brightnessMinimum;
            updateBrightnessSlider(info.brightness);
        }
        mDisplayManager = mContext.getSystemService(DisplayManager.class);
    }

    private void initVolumeControl() {
        mVolumeBar = findViewById(R.id.volume_bar);
        mAudioManager = (AudioManager) mContext.getSystemService(Context.AUDIO_SERVICE);
        // 设置音量条最大值
        int maxVolume = mAudioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
        mVolumeBar.setMax(maxVolume);
        mVolumeBar.setProgress(mAudioManager.getStreamVolume(AudioManager.STREAM_MUSIC));
    }

    private void updateBrightnessSlider(float brightness) {
        int sliderVal = convertLinearToGammaFloat(brightness, mBrightnessMin, mBrightnessMax);
        mBrightnessBar.setProgress(sliderVal, true);
    }

    private void initQuickSettings() {
        if (mWifiSettingInfoFactory == null) {
            injectDependencies();
        }

        setupQuickSettingsItems();
        setupRecyclerView();
    }

    private void setupQuickSettingsItems() {
        mQuickSettingsItems.clear();
        mQuickSettingsItems.add(mWifiSettingInfoFactory.getQsItem(mContext));
        mQuickSettingsItems.add(mBluetoothSettingInfoFactory.getQsItem(mContext));
        mQuickSettingsItems.add(QuickSettingsItemFactory.AIRPLANE_MODE_OPTION.getQsItem(mContext));
        mQuickSettingsItems.add(QuickSettingsItemFactory.PC_MODE_OPTION.getQsItem(mContext));
        mQuickSettingsItems.add(QuickSettingsItemFactory.CLOCK_OPTION.getQsItem(mContext));

    }

    private void setupRecyclerView() {
        mQuickSettingsAdapter = new QuickSettingsAdapter(mQuickSettingsItems, mContext);
        mRecyclerView = findViewById(R.id.pc_mode_qs_recycler_view);
        mRecyclerView.setLayoutManager(new GridLayoutManager(mContext, GRID_COLUMN_COUNT));
        mRecyclerView.setAdapter(mQuickSettingsAdapter);
    }

    // Brightness control methods
    private void updateBrightness(int progress) {
        final float brightness = convertGammaToLinearFloat(progress, mBrightnessMin, mBrightnessMax);
        final float clampedBrightness = MathUtils.min(brightness, mBrightnessMax);
        setBrightness(clampedBrightness);
        if (!mTracking) {
            AsyncTask.execute(() -> mDisplayManager.setBrightness(
                    mContext.getDisplayId(), clampedBrightness));
        }
    }

     // Volume control methods
     private void updateVolume(int progress) {
        if (mAudioManager != null) {
            mAudioManager.setStreamVolume(AudioManager.STREAM_MUSIC, progress, 0);
        }
    }

    private void setBrightness(float brightness) {
        mDisplayManager.setTemporaryBrightness(mContext.getDisplayId(), brightness);
    }

    // SeekBar.OnSeekBarChangeListener implementation
    @Override
    public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
        if (seekBar == mBrightnessBar) {
            updateBrightness(progress);
        } else if (seekBar == mVolumeBar) {
            updateVolume(progress);
        }
    }

    @Override
    public void onStartTrackingTouch(SeekBar seekBar) {
        if (seekBar == mBrightnessBar) {
            mTracking = true;
        } else if (seekBar == mVolumeBar) {
            mVolumeTracking = true;
        }
        if (seekBar == mBrightnessBar) {
            updateBrightness(seekBar.getProgress());
        }
    }

    @Override
    public void onStopTrackingTouch(SeekBar seekBar) {
        if (seekBar == mBrightnessBar) {
            mTracking = false;
        } else if (seekBar == mVolumeBar) {
            mVolumeTracking = false;
        }
        if (seekBar == mBrightnessBar) {
            updateBrightness(seekBar.getProgress());
        }
    }

    // Touch handling
    @Override
    public boolean onInterceptTouchEvent(MotionEvent ev) {
        if (ev.getAction() == MotionEvent.ACTION_DOWN && isOutsideTouch(ev)) {
            mTouchCallback.onTouchCallback();
        }
        return super.onInterceptTouchEvent(ev);
    }

    private boolean isOutsideTouch(MotionEvent ev) {
        return ev.getRawX() < getLeft() || ev.getRawX() > getRight() ||
                ev.getRawY() < getTop() || ev.getRawY() > getBottom();
    }

    public void setOnTouchCallback(OnTouchCallback callback) {
        mTouchCallback = callback;
    }

    // Lifecycle methods
    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        mBrightnessBar.setOnSeekBarChangeListener(this);
        mVolumeBar.setOnSeekBarChangeListener(this);
        registerCallbacks();
        mSettingsObserver.startObserving();
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        mBrightnessBar.setOnSeekBarChangeListener(null);
        mVolumeBar.setOnSeekBarChangeListener(null);
        unregisterCallbacks();
        mSettingsObserver.stopObserving();
    }

    private void registerCallbacks() {
        if (mNetworkController != null) {
            mNetworkController.addCallback(mSignalCallback);
        }
        if (mBluetoothController != null) {
            mBluetoothController.addCallback(mBluetoothCallback);
        }
    }

    private void unregisterCallbacks() {
        if (mNetworkController != null) {
            mNetworkController.removeCallback(mSignalCallback);
        }
        if (mBluetoothController != null) {
            mBluetoothController.removeCallback(mBluetoothCallback);
        }
    }

    // Inner classes
    private class BluetoothCallback implements BluetoothController.Callback {
        @Override
        public void onBluetoothStateChange(boolean enabled) {
            mHandler.post(() -> {
                if (mQuickSettingsAdapter != null) {
                    mQuickSettingsAdapter.updateBluetoothState(enabled);
                }
            });
        }

        @Override
        public void onBluetoothDevicesChanged() {
            // Implementation not needed for this use case
        }
    }

    protected class InternetSignalCallback implements SignalCallback {
        @Override
        public void setWifiIndicators(@NonNull WifiIndicators indicators) {
            mHandler.post(() -> {
                if (mQuickSettingsAdapter != null) {
                    mQuickSettingsAdapter.updateWifiState(indicators.enabled);
                }
            });
        }
    }

    private class SettingsObserver extends ContentObserver {
        public SettingsObserver(Handler handler) {
            super(handler);
        }

        public void startObserving() {
            ContentResolver resolver = mContext.getContentResolver();
            resolver.registerContentObserver(
                    Settings.Global.getUriFor(Settings.Global.AIRPLANE_MODE_ON),
                    false, this);
            resolver.registerContentObserver(
                    Settings.System.getUriFor(Settings.System.PC_MODE_ENABLED),
                    false, this);
            updateAirplaneMode();
            updatePcMode();
        }

        public void stopObserving() {
            mContext.getContentResolver().unregisterContentObserver(this);
        }

        @Override
        public void onChange(boolean selfChange, Uri uri) {
            if (uri == null) return;

            String setting = uri.getLastPathSegment();
            if (setting == null) return;

            switch (setting) {
                case Settings.Global.AIRPLANE_MODE_ON:
                    updateAirplaneMode();
                    break;
                case Settings.System.PC_MODE_ENABLED:
                    updatePcMode();
                    break;
            }
        }

        private void updateAirplaneMode() {
            boolean isEnabled = Settings.Global.getInt(mContext.getContentResolver(),
                    Settings.Global.AIRPLANE_MODE_ON, 0) == 1;
            mHandler.post(() -> {
                if (mQuickSettingsAdapter != null) {
                    mQuickSettingsAdapter.updateAirplaneModeState(isEnabled);
                }
            });
        }

        private void updatePcMode() {
            boolean isEnabled = Settings.System.getInt(mContext.getContentResolver(),
                    Settings.System.PC_MODE_ENABLED, 0) == 1;
            mHandler.post(() -> {
                if (mQuickSettingsAdapter != null) {
                    mQuickSettingsAdapter.updatePcModeState(isEnabled);
                }
            });
        }
    }

    private void setupSettingsObserver() {
        mSettingsObserver = new SettingsObserver(mHandler);
        mSettingsObserver.startObserving();
    }
}
