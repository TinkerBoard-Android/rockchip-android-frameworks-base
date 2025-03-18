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

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.UserHandle;
import android.provider.Settings;
import android.util.AttributeSet;
import android.util.Slog;
import android.view.View;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.SearchView;

import androidx.annotation.Nullable;

import androidx.recyclerview.widget.RecyclerView;
import androidx.recyclerview.widget.GridLayoutManager;
import java.util.List;
import java.util.ArrayList;
import com.android.systemui.res.R;

public class AllAppsPanel extends LinearLayout {
    private static final String TAG = "AllAppsPanel";
    private static final int GRID_COLUMN_COUNT = 5;

    // Core components
    private final Context mContext;
    private RecyclerView mRecyclerView;
    private AllAppsAdapter mAdapter;
    private ImageButton mPowerButton;
    private ImageButton mPcModeButton;
    private SearchView mSearchView;
    private BroadcastReceiver mPackageReceiver;
    private List<ResolveInfo> mAllApps; // Store all apps for filtering

    public interface OnPcModeClickListener {
        void onPcModeClick();
    }

    private OnPcModeClickListener mPcModeClickListener;

    public void setOnPcModeClickListener(OnPcModeClickListener listener) {
        mPcModeClickListener = listener;
    }

    // Constructors
    public AllAppsPanel(Context context) {
        this(context, null);
    }

    public AllAppsPanel(Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public AllAppsPanel(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        this(context, attrs, defStyleAttr, 0);
    }

    public AllAppsPanel(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
        mContext = context;
    }

    @Override
    protected void onFinishInflate() {
        super.onFinishInflate();
        initViews();
        setupPowerButton();
        setupAppsList();
        initPackageReceiver();
    }

    private void initViews() {
        mRecyclerView = findViewById(R.id.all_apps_list);
        mPowerButton = findViewById(R.id.power_button);
        mPcModeButton = findViewById(R.id.pcmode_button);
        mSearchView = findViewById(R.id.search_app);
        setupSearchView();
    }

    private void setupPowerButton() {
        mPowerButton.setOnClickListener(v -> handlePowerButtonClick());
        mPcModeButton.setOnClickListener(v -> handlePcModeButtonClick());
    }

    private void handlePowerButtonClick() {
        Slog.d(TAG, "power button clicked");
        Intent intent = new Intent(Intent.ACTION_REQUEST_SHUTDOWN)
                .putExtra(Intent.EXTRA_KEY_CONFIRM, true)
                .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        mContext.startActivityAsUser(intent, UserHandle.CURRENT);
    }

    private void handlePcModeButtonClick(){
        if(mPcModeClickListener!=null){
            mPcModeClickListener.onPcModeClick();
        }
        Settings.System.putInt(
                mContext.getContentResolver(),
                Settings.System.PC_MODE_ENABLED,
                0
        );
        mContext.sendBroadcast(new Intent("android.intent.action.SHOW_STATUS_BAR"));

    }

    private void setupSearchView() {
        mSearchView.setOnQueryTextListener(new SearchView.OnQueryTextListener() {
            @Override
            public boolean onQueryTextSubmit(String query) {
                filterApps(query);
                return true;
            }

            @Override
            public boolean onQueryTextChange(String newText) {
                filterApps(newText);
                return true;
            }
        });

        mSearchView.setOnCloseListener(() -> {
            // When search is closed, show all apps
            filterApps("");
            return true;
        });
    }

    private void filterApps(String query) {
        if (mAllApps == null) return;
        List<ResolveInfo> filteredApps = new ArrayList<>();
        String lowerQuery = query.toLowerCase();
        for (ResolveInfo app : mAllApps) {
            String appName = app.loadLabel(getContext().getPackageManager()).toString().toLowerCase();
            String packageName = app.activityInfo.packageName.toLowerCase();
            if (appName.contains(lowerQuery) || packageName.contains(lowerQuery)) {
                filteredApps.add(app);
            }
        }
        // Update adapter with filtered results
        mAdapter.updateApps(filteredApps);
        mAdapter.notifyDataSetChanged();
        Slog.d(TAG, "Filtered apps: " + filteredApps.size() + " for query: " + query);
    }

    private void setupAppsList() {
        mAllApps = queryLauncherApps();
        mAdapter = new AllAppsAdapter(mAllApps, getContext().getPackageManager(), mContext);
        Slog.d(TAG, "mAdapter size " + mAdapter.getItemCount() + " apps " + mAllApps.size() + mAllApps);

        GridLayoutManager layoutManager = new GridLayoutManager(mContext, GRID_COLUMN_COUNT);
        mRecyclerView.setLayoutManager(layoutManager);
        mRecyclerView.setAdapter(mAdapter);

        int spacing = (int) (3 * getResources().getDisplayMetrics().density);
        mRecyclerView.addItemDecoration(new RecyclerView.ItemDecoration() {
            @Override
            public void getItemOffsets(android.graphics.Rect outRect, View view, RecyclerView parent, RecyclerView.State state) {
                outRect.bottom = spacing;
            }
        });

    }

    private List<ResolveInfo> queryLauncherApps() {
        PackageManager packageManager = getContext().getPackageManager();
        Intent mainIntent = new Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_LAUNCHER);
        return packageManager.queryIntentActivities(mainIntent, 0);
    }

    private void initPackageReceiver() {
        mPackageReceiver = new PackageReceiver();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        registerPackageReceiver();
    }

    private void registerPackageReceiver() {
        IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_PACKAGE_ADDED);
        filter.addAction(Intent.ACTION_PACKAGE_REMOVED);
        filter.addDataScheme("package");
        getContext().registerReceiver(mPackageReceiver, filter);
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        getContext().unregisterReceiver(mPackageReceiver);
    }

    public AllAppsAdapter getAdapter() {
        return mAdapter;
    }

    private class PackageReceiver extends BroadcastReceiver {
        @Override
        public void onReceive(Context context, Intent intent) {
            String action = intent.getAction();
            if (Intent.ACTION_PACKAGE_ADDED.equals(action) || 
                Intent.ACTION_PACKAGE_REMOVED.equals(action)) {
                updateAppsList();
            }
        }

        private void updateAppsList() {
            mAllApps = queryLauncherApps();
            mAdapter = new AllAppsAdapter(mAllApps, getContext().getPackageManager(), 
                    AllAppsPanel.this.getContext());
            mRecyclerView.setAdapter(mAdapter);
        }
    }
}
