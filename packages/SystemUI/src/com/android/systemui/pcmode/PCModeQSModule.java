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

import com.android.systemui.qs.tiles.dialog.InternetDialogManager;
import com.android.systemui.statusbar.connectivity.AccessPointController;
import com.android.systemui.statusbar.connectivity.NetworkController;
//import com.android.systemui.bluetooth.qsdialog.BluetoothTileDialogViewModel;
import com.android.systemui.bluetooth.qsdialog.BluetoothDetailsContentViewModel;

import dagger.Lazy;
import dagger.Module;
import dagger.Provides;
import com.android.systemui.res.R;

@Module
public class PCModeQSModule {
    @Provides
    QuickSettingsItemFactory.WifiSettingInfoFactory provideWifiSettingInfoFactory(
            NetworkController networkController,
            AccessPointController accessPointController,
            InternetDialogManager internetDialogManager) {
        return new QuickSettingsItemFactory.WifiSettingInfoFactoryImpl(
                R.drawable.pc_mode_qs_wifi,
                R.string.wifi_setting,
                networkController,
                accessPointController,
                internetDialogManager);
    }

    @Provides
    QuickSettingsItemFactory.BluetoothSettingInfoFactory provideBluetoothSettingInfoFactory(Lazy<BluetoothDetailsContentViewModel> bluetoothTileDialogViewModel ){
        return new QuickSettingsItemFactory.BluetoothSettingInfoFactoryImpl(
                R.drawable.pc_mode_qs_bt,
                R.string.bt_setting,
                bluetoothTileDialogViewModel);

    }
}
