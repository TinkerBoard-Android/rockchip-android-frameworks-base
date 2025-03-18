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

import android.app.ActivityManager;
import android.app.ActivityTaskManager;
import android.app.IActivityTaskManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.RemoteException;
import android.util.AttributeSet;
import android.util.Slog;
import android.widget.LinearLayout;

import androidx.annotation.Nullable;

import com.android.systemui.res.R;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import androidx.recyclerview.widget.RecyclerView;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.android.systemui.pcmode.NavigationTaskListener;
import com.android.navigation.utils.NavigationTaskStackListener;

public class NavigationAppsLayout extends LinearLayout implements NavigationTaskListener.TaskListenerCallback {
   private RecyclerView mRecyclerView;
   private NavigationAppsAdapter mAdapter;
   private NavigationTaskListener mTaskListener;
   private IActivityTaskManager mActivityTaskManager;
   private static final String TAG="NavigationAppsLayout";
   private Handler mHandler=new Handler();

   private NavigationTaskStackListener taskStacklistener;

    public NavigationAppsLayout(Context context) {
        super(context);
        init();
    }

    public NavigationAppsLayout(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public NavigationAppsLayout(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    public NavigationAppsLayout(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
        init();
    }
    
    private void init() {
        mActivityTaskManager = ActivityTaskManager.getService();
        mTaskListener = new NavigationTaskListener(getContext(), this);
        taskStacklistener = new NavigationTaskStackListener(mTaskListener);
    }

    @Override
    protected void onFinishInflate() {
        super.onFinishInflate();
        mRecyclerView = findViewById(R.id.app_list);
        LinearLayoutManager manager= new LinearLayoutManager(this.getContext(),LinearLayoutManager.HORIZONTAL,false);
        mRecyclerView.setLayoutManager(manager);
        mTaskListener.initRunningTasks();
        mAdapter=new NavigationAppsAdapter(mContext, mTaskListener.getAppList());
        mRecyclerView.setAdapter(mAdapter);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        try {
            mActivityTaskManager.registerTaskStackListener(taskStacklistener);
        }catch (RemoteException e){
            e.printStackTrace();
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        try {
            mActivityTaskManager.unregisterTaskStackListener(taskStacklistener);
        }catch (RemoteException e){
            e.printStackTrace();
        }
    }

    // TaskListenerCallback implementation
    @Override
    public void onAppListChanged() {
        mRecyclerView.post(() -> mAdapter.notifyDataSetChanged());
    }

    @Override
    public void onTaskRemoved(int taskId) {
        Slog.d(TAG, "Task removed callback: " + taskId);
    }

    @Override
    public void onTaskFocused(int taskId) {
        Slog.d(TAG, "Task focused callback: " + taskId);
    }
}
