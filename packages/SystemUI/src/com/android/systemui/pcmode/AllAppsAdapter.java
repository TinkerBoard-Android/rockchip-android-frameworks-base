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
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.recyclerview.widget.RecyclerView;

import java.util.List;
import com.android.systemui.res.R;

public class AllAppsAdapter extends RecyclerView.Adapter<AllAppsAdapter.ViewHolder>{
    private List<ResolveInfo> apps;
    private PackageManager packageManager;
    private Context mContext;

    public interface OnAppClickListener {
        void onAppLaunched();
    }

    private OnAppClickListener mAppClickListener;

    public void setOnAppClickListener(OnAppClickListener listener) {
        mAppClickListener = listener;
    }

    AllAppsAdapter(List<ResolveInfo> apps, PackageManager packageManager,Context context) {
        this.apps = apps;
        this.packageManager = packageManager;
        mContext=context;
    }

    public void updateApps(List<ResolveInfo> newApps) {
        this.apps = newApps;
    }

    @Override
    public ViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.pc_mode_app_item, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(ViewHolder holder, int position) {
        ResolveInfo app = apps.get(position);
        holder.icon.setImageDrawable(app.loadIcon(packageManager));
        holder.name.setText(app.loadLabel(packageManager));
    }

    @Override
    public int getItemCount() {
        return apps.size();
    }

    class ViewHolder extends RecyclerView.ViewHolder implements View.OnClickListener {
        ImageView icon;
        TextView name;

        ViewHolder(View itemView) {
            super(itemView);
            itemView.setOnClickListener(this);
            icon = itemView.findViewById(R.id.icon);
            name = itemView.findViewById(R.id.name);
        }

        @Override
        public void onClick(View v) {
            ResolveInfo app = apps.get(getAdapterPosition());
            Intent launchIntent = packageManager.getLaunchIntentForPackage(app.activityInfo.packageName);
            if (launchIntent != null) {
                mContext.startActivity(launchIntent);
            }
            if(mAppClickListener!=null){
                mAppClickListener.onAppLaunched();
            }
        }
    }
}
