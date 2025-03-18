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

import static android.os.UserHandle.USER_CURRENT;
import static android.view.WindowManagerPolicyConstants.*;
import static com.android.systemui.pcmode.QuickSettingsConstants.*;

import android.annotation.DrawableRes;
import android.annotation.StringRes;
import android.app.StatusBarManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.om.IOverlayManager;
import android.os.Handler;
import android.os.RemoteException;
import android.os.ServiceManager;
import android.provider.AlarmClock;
import android.provider.Settings;
import android.util.Log;
import android.view.View;

import com.android.systemui.bluetooth.qsdialog.BluetoothDetailsContentViewModel;
//import com.android.systemui.bluetooth.qsdialog.BluetoothTileDialogViewModel;
import com.android.systemui.qs.tiles.dialog.InternetDialogManager;
import com.android.systemui.res.R;
import com.android.systemui.statusbar.connectivity.AccessPointController;
import com.android.systemui.statusbar.connectivity.NetworkController;

import javax.inject.Inject;

import dagger.Lazy;

/**
 * Factory interface for creating Quick Settings items.
 */
public interface QuickSettingsItemFactory {
    QSItemInfo getQsItem(Context context);

    /**
     * PC Mode Quick Settings implementation.
     */
    QuickSettingsItemFactory PC_MODE_OPTION = new PcModeSettingInfoFactory(
            R.drawable.pc_mode_qs_pc, R.string.pc_mode_setting) {

        @Override
        protected void setHandler(Handler handler) {
            mHandler = handler;
        }

        @Override
        protected boolean isAvailable() {
            return true;
        }

        @Override
        public QSItemInfo getQsItem(Context context) {
            return new QSItemInfo(mIconResId, mLabelResId, QS_TYPE_PCMODE, context) {
                @Override
                public void onClick(View v) {
                    handlePcModeClick(context);
                }
            };
        }

        private void handlePcModeClick(Context context) {
            boolean pcModeEnabled = Settings.System.getInt(
                    context.getContentResolver(),
                    Settings.System.PC_MODE_ENABLED,
                    0) == 1;
            togglePcMode(context, pcModeEnabled);
            //updateNavigationBar(context, pcModeEnabled);
        }

        private void togglePcMode(Context context, boolean currentState) {
            Settings.System.putInt(
                    context.getContentResolver(),
                    Settings.System.PC_MODE_ENABLED,
                    currentState ? 0 : 1
            );
            context.sendBroadcast(new Intent("android.intent.action.SHOW_STATUS_BAR"));
        }
    };

    /**
     * Clock Quick Settings implementation.
     */
    QuickSettingsItemFactory CLOCK_OPTION = new ClockSettingInfoFactory(
            R.drawable.ic_deskclock, R.string.clock_setting) {
        @Override
        protected boolean isAvailable() {
            return true;
        }
    };

    /**
     * Airplane Mode Quick Settings implementation.
     */
    QuickSettingsItemFactory AIRPLANE_MODE_OPTION = new AirplaneSettingInfoFactory(
            R.drawable.ic_airplane_off, R.string.airplane_mode_setting) {
        @Override
        protected boolean isAvailable() {
            return true;
        }
    };

    /**
     * Base factory class for WiFi settings.
     */
    abstract class WifiSettingInfoFactory implements QuickSettingsItemFactory {
        protected int mIconResId;
        protected int mLabelResId;

        WifiSettingInfoFactory(@DrawableRes int iconResId, @StringRes int labelResId) {
            mIconResId = iconResId;
            mLabelResId = labelResId;
        }

        protected abstract boolean isAvailable();
    }

    /**
     * WiFi settings factory implementation.
     */
    class WifiSettingInfoFactoryImpl extends WifiSettingInfoFactory {
        private final NetworkController mNetworkController;
        private final AccessPointController mAccessPointController;
        private final InternetDialogManager mInternetDialogManager;

        @Inject
        WifiSettingInfoFactoryImpl(
                @DrawableRes int iconResId,
                @StringRes int labelResId,
                NetworkController networkController,
                AccessPointController accessPointController,
                InternetDialogManager internetDialogManager) {
            super(iconResId, labelResId);
            mNetworkController = networkController;
            mAccessPointController = accessPointController;
            mInternetDialogManager = internetDialogManager;
        }

        @Override
        public QSItemInfo getQsItem(Context context) {
            return new QSItemInfo(R.drawable.ic_wifi_on, mLabelResId, QS_TYPE_WIFI, context) {
                @Override
                public void onClick(View v) {
                    mInternetDialogManager.create(true,
                            mAccessPointController.canConfigMobileData(),
                            mAccessPointController.canConfigWifi(), 
                            null);
                }
            };
        }

        @Override
        protected boolean isAvailable() {
            return false;
        }
    }

    /**
     * Base factory class for Bluetooth settings.
     */
    abstract class BluetoothSettingInfoFactory implements QuickSettingsItemFactory {
        protected int mBtIconResId;
        protected int mBtLabelResId;

        BluetoothSettingInfoFactory(@DrawableRes int iconResId, @StringRes int labelResId) {
            mBtIconResId = iconResId;
            mBtLabelResId = labelResId;
        }

        protected abstract boolean isAvailable();
    }

    /**
     * Bluetooth settings factory implementation.
     */
    class BluetoothSettingInfoFactoryImpl extends BluetoothSettingInfoFactory {
        private final Lazy<BluetoothDetailsContentViewModel> mDetailsContentViewModel;

        @Inject
        BluetoothSettingInfoFactoryImpl(
                @DrawableRes int iconResId,
                @StringRes int labelResId,
                Lazy<BluetoothDetailsContentViewModel> dialogViewModel) {
            super(iconResId, labelResId);
            mDetailsContentViewModel = dialogViewModel;
        }

        @Override
        public QSItemInfo getQsItem(Context context) {
            return new QSItemInfo(mBtIconResId, mBtLabelResId, QS_TYPE_BLUETOOTH, context) {
                @Override
                public void onClick(View v) {
                    mDetailsContentViewModel.get().showDialog(null);
                }
            };
        }

        @Override
        protected boolean isAvailable() {
            return false;
        }
    }

    /**
     * Base factory class for PC Mode settings.
     */
    abstract class PcModeSettingInfoFactory implements QuickSettingsItemFactory {
        protected int mIconResId;
        protected int mLabelResId;
        protected IOverlayManager mOverlayManager;
        protected Handler mHandler;

        protected static final String PREFS_NAME = "navigation_prefs";
        protected static final String KEY_LAST_NAV_MODE = "last_nav_mode";

        PcModeSettingInfoFactory(@DrawableRes int iconResId, @StringRes int labelResId) {
            mIconResId = iconResId;
            mLabelResId = labelResId;
            mOverlayManager = IOverlayManager.Stub.asInterface(
                    ServiceManager.getService(Context.OVERLAY_SERVICE));
            mHandler = new Handler();
        }

        protected abstract void setHandler(Handler handler);
        protected abstract boolean isAvailable();
    }

    /**
     * Base factory class for Clock settings.
     */
    abstract class ClockSettingInfoFactory implements QuickSettingsItemFactory {
        private int mIconResId;
        private int mLabelResId;

        ClockSettingInfoFactory(@DrawableRes int iconResId, @StringRes int labelResId) {
            mIconResId = iconResId;
            mLabelResId = labelResId;
        }

        @Override
        public QSItemInfo getQsItem(Context context) {
            return new QSItemInfo(mIconResId, mLabelResId, QS_TYPE_CLOCK, context) {
                @Override
                public void onClick(View v) {
                    Intent intent = new Intent(AlarmClock.ACTION_SET_ALARM)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    context.startActivity(intent);
                }
            };
        }

        protected abstract boolean isAvailable();
    }

    /**
     * Base factory class for Airplane Mode settings.
     */
    abstract class AirplaneSettingInfoFactory implements QuickSettingsItemFactory {
        private int mIconResId;
        private int mLabelResId;

        AirplaneSettingInfoFactory(@DrawableRes int iconResId, @StringRes int labelResId) {
            mIconResId = iconResId;
            mLabelResId = labelResId;
        }

        @Override
        public QSItemInfo getQsItem(Context context) {
            return new QSItemInfo(mIconResId, mLabelResId, QS_TYPE_AIRPLANE, context) {
                @Override
                public void onClick(View v) {
                    toggleAirplaneMode(context);
                }
            };
        }

        private void toggleAirplaneMode(Context context) {
            int currentMode = Settings.Global.getInt(
                    context.getContentResolver(),
                    Settings.Global.AIRPLANE_MODE_ON,
                    0);
            boolean newState = currentMode == 0;
            Settings.Global.putInt(
                    context.getContentResolver(),
                    Settings.Global.AIRPLANE_MODE_ON,
                    newState ? 1 : 0);

            // Broadcast the change
            Intent intent = new Intent(Intent.ACTION_AIRPLANE_MODE_CHANGED)
                    .putExtra("state", newState);
            context.sendBroadcast(intent);
        }

        protected abstract boolean isAvailable();
    }
}
