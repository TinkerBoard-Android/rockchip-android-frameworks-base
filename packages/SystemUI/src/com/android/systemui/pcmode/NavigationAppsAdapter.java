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

import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.app.ActivityManager;
import android.app.ActivityTaskManager;
import android.app.IActivityTaskManager;
import android.app.TaskInfo;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.hardware.input.InputManager;
import android.os.RemoteException;
import android.os.SystemClock;
import android.util.Log;
import android.util.Slog;
import android.view.InputDevice;
import android.view.KeyCharacterMap;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.ImageView;

import androidx.recyclerview.widget.RecyclerView;

import com.android.systemui.res.R;

import java.util.ArrayList;
import java.util.List;

public class NavigationAppsAdapter extends RecyclerView.Adapter<NavigationAppsAdapter.ViewHolder> {
    private static final String TAG = "NavigationAppsAdapter";
    private static final int ANIMATION_DURATION = 300;
    private static final String[] SYSTEM_DIALOG_PACKAGES = {
            "com.android.permissioncontroller",  // 权限弹窗
            "com.android.systemui",              // 系统UI弹窗
            "android"                            // 系统弹窗
    };
    
    private final ArrayList<AppInfo> appList;
    private final Context mContext;
    private final IActivityTaskManager mActivityTaskManager;

    public NavigationAppsAdapter(Context context, ArrayList<AppInfo> list) {
        this.mContext = context;
        this.appList = list;
        mActivityTaskManager = ActivityTaskManager.getService();
    }

    @Override
    public ViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.pc_mode_navigation_apps_item, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(ViewHolder holder, int position) {
        AppInfo info = appList.get(position);
        holder.appIcon.setImageDrawable(info.getAppIcon());

        String topPackageName = getCurrentForegroundPackage();
        boolean isCurrentApp = info.getPackageName().equals(topPackageName);
        setHighlightEffect(holder.itemView, isCurrentApp);

        holder.appIcon.setOnClickListener(v -> handleAppClick(info));
    }

    private String getCurrentForegroundPackage() {
        ActivityManager am = (ActivityManager) mContext.getSystemService(Context.ACTIVITY_SERVICE);
        List<ActivityManager.RunningTaskInfo> tasks = am.getRunningTasks(1);
        if (tasks != null && !tasks.isEmpty()) {
            ActivityManager.RunningTaskInfo topTask = tasks.get(0);
            if (isSystemDialog(topTask.topActivity.getPackageName())) {
                return topTask.baseActivity != null ?
                        topTask.baseActivity.getPackageName() : "";
            }
            return topTask.topActivity != null ?
                    topTask.topActivity.getPackageName() : "";
        }
        return "";
    }

    private boolean isSystemDialog(String packageName) {
        for (String systemPackage : SYSTEM_DIALOG_PACKAGES) {
            if (systemPackage.equals(packageName)) {
                return true;
            }
        }
        return false;
    }

    private void handleAppClick(AppInfo info) {
        try {
            String packageName = info.getPackageName();
            List<ActivityManager.RunningTaskInfo> tasks =
                    mActivityTaskManager.getTasks(Integer.MAX_VALUE, false, false, -1);
            
            if (tasks == null || tasks.isEmpty()) {
                return;
            }

            boolean isTopTask = isTopTask(tasks.get(0), packageName);
            
            if (!isTopTask) {
                moveAppToFront(tasks, packageName);
            } else {


                mActivityTaskManager.moveTaskToBack(tasks.get(0).taskId);
                //injectMoveTaskBackKey(0);
            }
        } catch (RemoteException e) {
            Slog.e(TAG, "Failed to handle task", e);
        }
    }

    private boolean isTopTask(ActivityManager.RunningTaskInfo task, String packageName) {
        if (task.topActivity != null && isSystemDialog(task.topActivity.getPackageName())) {
            return task.baseActivity != null &&
                    task.baseActivity.getPackageName().equals(packageName);
        }
        return task.topActivity != null &&
                task.topActivity.getPackageName().equals(packageName);
    }

    private void moveAppToFront(List<ActivityManager.RunningTaskInfo> tasks, String packageName) {
        ActivityManager am = (ActivityManager) mContext.getSystemService(Context.ACTIVITY_SERVICE);
        for (ActivityManager.RunningTaskInfo task : tasks) {
            if (isTopTask(task, packageName)) {
                am.moveTaskToFront(task.taskId, 0);
                return;
            }
        }
    }

    private void setHighlightEffect(View view, boolean isHighlight) {
        if (isHighlight) {
            applyHighlightEffect(view);
        } else {
            clearHighlightEffect(view);
        }
    }

    private void applyHighlightEffect(View view) {
        GradientDrawable drawable = createHighlightBackground();
        view.setBackground(drawable);
        AnimatorSet animatorSet = new AnimatorSet();
        ObjectAnimator alpha = ObjectAnimator.ofFloat(view, "alpha", 0f, 1f);
        ObjectAnimator scaleX = ObjectAnimator.ofFloat(view, "scaleX", 0.95f, 1f);
        ObjectAnimator scaleY = ObjectAnimator.ofFloat(view, "scaleY", 0.95f, 1f);

        animatorSet.playTogether(alpha, scaleX, scaleY);
        animatorSet.setDuration(ANIMATION_DURATION);
        animatorSet.setInterpolator(new DecelerateInterpolator());
        animatorSet.start();
    }

    private GradientDrawable createHighlightBackground() {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setShape(GradientDrawable.RECTANGLE);
        drawable.setCornerRadius(mContext.getResources()
                .getDimensionPixelSize(R.dimen.highlight_corner_radius));
        drawable.setGradientType(GradientDrawable.LINEAR_GRADIENT);
        drawable.setColors(new int[]{
                Color.argb(50, 255, 255, 255),
                Color.argb(20, 255, 255, 255)
        });
        drawable.setOrientation(GradientDrawable.Orientation.TL_BR);
        drawable.setStroke(1, Color.argb(70, 255, 255, 255));
        return drawable;
    }

    private void clearHighlightEffect(View view) {
        view.setBackground(null);
        view.clearAnimation();
        view.setAlpha(1f);
        view.setScaleX(1f);
        view.setScaleY(1f);
    }

    private void injectMoveTaskBackKey(int displayId) {
        Log.d(TAG, "Sending move task back event");
        sendMoveTaskBackEvent(KeyEvent.ACTION_DOWN, displayId);
        sendMoveTaskBackEvent(KeyEvent.ACTION_UP, displayId);
    }

    private void sendMoveTaskBackEvent(int action, int displayId) {
        //final long when = SystemClock.uptimeMillis();
        //final KeyEvent ev = new KeyEvent(when, when, action,
        //        KeyEvent.KEYCODE_MOVE_TASK_BACK,
        //        0, 0, KeyCharacterMap.VIRTUAL_KEYBOARD,
         //       0, KeyEvent.FLAG_FROM_SYSTEM | KeyEvent.FLAG_VIRTUAL_HARD_KEY,
         //       InputDevice.SOURCE_KEYBOARD);

        //ev.setDisplayId(displayId);
        //if (!mContext.getSystemService(InputManager.class)
        //        .injectInputEvent(ev, InputManager.INJECT_INPUT_EVENT_MODE_ASYNC)) {
         //   Slog.e(TAG, "Inject input event failed");
        //}
    }

    @Override
    public int getItemCount() {
        return appList.size();
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        ImageView appIcon;

        public ViewHolder(View itemView) {
            super(itemView);
            appIcon = itemView.findViewById(R.id.app_icon);
        }
    }
}
