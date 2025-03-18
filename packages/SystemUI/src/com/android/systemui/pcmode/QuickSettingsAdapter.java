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
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.util.Slog;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.recyclerview.widget.RecyclerView;

import static com.android.systemui.pcmode.QuickSettingsConstants.*;
import java.util.List;
import com.android.systemui.res.R;

//import benchmarks.regression.R;

public class QuickSettingsAdapter extends RecyclerView.Adapter<QuickSettingsAdapter.ViewHolder>{
    private List<QSItemInfo> mQuickSettingsItems;
    //private PackageManager packageManager;
    private Context mContext;

    QuickSettingsAdapter(List<QSItemInfo> qsItems,Context context) {
        this.mQuickSettingsItems = qsItems;
        //this.packageManager = packageManager;
        mContext=context;
    }

    @Override
    public ViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.pc_mode_qs_item, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(ViewHolder holder, int position) {
        QSItemInfo item = mQuickSettingsItems.get(position);
        holder.icon.setImageResource(item.getIconResId());
        holder.name.setText(item.getLabelResId());
        //holder.name.setText(item.getLabelResId());
        holder.itemView.setOnClickListener(item);
        if(item.getIconResId()== R.drawable.pc_mode_qs_pc){
            holder.itemView.setTag("pcmode_qs");
        }

    }

    @Override
    public int getItemCount() {
        return mQuickSettingsItems.size();
    }

    class ViewHolder extends RecyclerView.ViewHolder {
        ImageView icon;
        TextView name;

        ViewHolder(View itemView) {
            super(itemView);
            //itemView.setOnClickListener(this);
            icon = itemView.findViewById(R.id.icon);
            name = itemView.findViewById(R.id.name);
        }
    }

    public void updateWifiState(boolean enabled) {
        for (int i = 0; i < mQuickSettingsItems.size(); i++) {
            QSItemInfo item = mQuickSettingsItems.get(i);
            if (item.getType()==QS_TYPE_WIFI) {
                item.setIconResId(enabled ?
                        R.drawable.ic_wifi_on : R.drawable.ic_wifi_off);
                notifyItemChanged(i);
                break;
            }
        }
    }

    public void updateBluetoothState(boolean enabled){
        for (int i = 0; i < mQuickSettingsItems.size(); i++) {
            QSItemInfo item = mQuickSettingsItems.get(i);
            if (item.getType()==QS_TYPE_BLUETOOTH) {
                item.setIconResId(enabled ?
                        R.drawable.ic_bluetooth_on : R.drawable.ic_bluetooth_off);
                notifyItemChanged(i);
                break;
            }
        }
    }

    public void updateAirplaneModeState(boolean enabled) {
        for (int i = 0; i < mQuickSettingsItems.size(); i++) {
            QSItemInfo item = mQuickSettingsItems.get(i);
            if (item.getType() == QS_TYPE_AIRPLANE) {
                item.setIconResId(enabled ?
                        R.drawable.ic_airplane_on : R.drawable.ic_airplane_off);
                notifyItemChanged(i);
                break;
            }
        }
    }

    public void updatePcModeState(boolean enabled) {
        for (int i = 0; i < mQuickSettingsItems.size(); i++) {
            QSItemInfo item = mQuickSettingsItems.get(i);
            if (item.getType() == QS_TYPE_PCMODE) {
                item.setIconResId(enabled ?
                        R.drawable.ic_pcmode_on : R.drawable.ic_pcmode_off);
                notifyItemChanged(i);
                break;
            }
        }
    }

    private void updateItemState(int itemType, boolean isEnabled) {
        /*for (int i = 0; i < mItems.size(); i++) {
            QSItemInfo item = mItems.get(i);
            if (item.getType() == itemType) {
                //item.setEnabled(isEnabled);
                //notifyItemChanged(i);
                break;
            }
        }*/
    }
}