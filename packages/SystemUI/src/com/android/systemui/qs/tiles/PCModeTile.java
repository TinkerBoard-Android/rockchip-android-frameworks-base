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

package com.android.systemui.qs.tiles;
import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.os.ServiceManager;
import android.os.SystemProperties;
import android.provider.Settings;
import android.service.quicksettings.Tile;
import android.util.Slog;

import androidx.annotation.Nullable;
import com.android.internal.logging.MetricsLogger;

import com.android.systemui.animation.Expandable;
import com.android.systemui.dagger.qualifiers.Background;
import com.android.systemui.dagger.qualifiers.Main;
import com.android.systemui.plugins.ActivityStarter;
import com.android.systemui.plugins.FalsingManager;
import com.android.systemui.plugins.qs.QSTile;
import com.android.systemui.plugins.statusbar.StatusBarStateController;
import com.android.systemui.qs.QSHost;
import com.android.systemui.qs.QsEventLogger;
import com.android.systemui.qs.logging.QSLogger;
import com.android.systemui.qs.tileimpl.QSTileImpl;
import com.android.systemui.res.R;

import javax.inject.Inject;
import android.content.om.IOverlayManager;


/** Quick settings tile: PC Mode **/
public class PCModeTile extends QSTileImpl<QSTile.BooleanState> {

    public static final String TILE_SPEC = "pc_mode";
    private final CharSequence mLabel = mContext.getString(R.string.qr_code_scanner_title);
    private IOverlayManager mOverlayManager;


    @Inject
    public PCModeTile(
            QSHost host,
            QsEventLogger uiEventLogger,
            @Background Looper backgroundLooper,
            @Main Handler mainHandler,
            FalsingManager falsingManager,
            MetricsLogger metricsLogger,
            StatusBarStateController statusBarStateController,
            ActivityStarter activityStarter,
            QSLogger qsLogger) {
        super(host, uiEventLogger, backgroundLooper, mainHandler, falsingManager, metricsLogger,
                statusBarStateController, activityStarter, qsLogger);
        mOverlayManager = IOverlayManager.Stub.asInterface(
                ServiceManager.getService(Context.OVERLAY_SERVICE));
    }

    @Override
    protected void handleInitialize() {
    }

    @Override
    protected void handleDestroy() {
        super.handleDestroy();
    }

    @Override
    public BooleanState newTileState() {
        BooleanState state = new BooleanState();
        state.handlesLongClick = false;
        state.disabledByPolicy =false;
        return state;
    }

    @Override
    protected void handleClick(@Nullable Expandable expandable) {
        boolean PcModeEnable= Settings.System.getInt(mContext.getContentResolver(),Settings.System.PC_MODE_ENABLED,0)==1;
        Settings.System.putInt(mContext.getContentResolver(),Settings.System.PC_MODE_ENABLED,PcModeEnable?0:1);
        Intent intent = new Intent("com.android.systemui.PC_MODE_CHANGED");
        intent.putExtra("pc_mode_enabled", !PcModeEnable);
        mContext.sendBroadcast(intent);
    }


    @Override
    protected void handleUpdateState(BooleanState state, Object arg) {
        Slog.d("tile","===handleUpdateState========",new Throwable());
        state.label = mContext.getString(R.string.pc_mode_title);
        state.contentDescription = state.label;
        state.icon = ResourceIcon.get(R.drawable.ic_pc_mode);
        boolean PCModeEnable= Settings.System.getInt(mContext.getContentResolver(),Settings.System.PC_MODE_ENABLED,0)==1;
        state.state=PCModeEnable?Tile.STATE_ACTIVE:Tile.STATE_INACTIVE;
        //state.state=SystemProperties.getBoolean("sys.wm.desktop_mode_enable",false)? Tile.STATE_ACTIVE:Tile.STATE_INACTIVE;
    }

    @Override
    public int getMetricsCategory() {
        // New logging doesn't use this, keeping the function for legacy code.
        return 0;
    }

    @Override
    public boolean isAvailable() {
        return SystemProperties.getBoolean("ro.rk.pc_mode",false) ? true:false;
    }

    @Nullable
    @Override
    public Intent getLongClickIntent() {
        return null;
    }

    @Override
    public CharSequence getTileLabel() {
        return mLabel;
    }
}
