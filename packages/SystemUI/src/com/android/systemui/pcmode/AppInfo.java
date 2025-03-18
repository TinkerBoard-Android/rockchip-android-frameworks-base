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

import android.graphics.drawable.Drawable;
import androidx.annotation.NonNull;
import java.util.ArrayList;
import java.util.List;

/**
 * Class representing information about an application in PC mode.
 * Contains app metadata and task management functionality.
 */
public class AppInfo {
    private final String appName;
    private final Drawable appIcon;
    private final String packageName;
    private final List<Integer> taskList;

    public AppInfo(@NonNull String appName, @NonNull Drawable appIcon, 
            @NonNull String packageName, int taskId) {
        this.appName = appName;
        this.appIcon = appIcon;
        this.packageName = packageName;
        this.taskList = new ArrayList<>();
        this.taskList.add(taskId);
    }

    // Getters
    public String getAppName() {
        return appName;
    }

    public Drawable getAppIcon() {
        return appIcon;
    }

    public String getPackageName() {
        return packageName;
    }

    public List<Integer> getTaskList() {
        return taskList;
    }

    public Drawable getIcon() {
        return appIcon;
    }

    // Task management methods
    public void addTaskId(int taskId) {
        if (!taskList.contains(taskId)) {
            taskList.add(taskId);
        }
    }

    public void removeTaskId(int taskId) {
        taskList.remove(Integer.valueOf(taskId));
    }

    public int getTaskId() {
        return taskList.isEmpty() ? -1 : taskList.get(0);
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (obj == null || getClass() != obj.getClass()) return false;

        AppInfo other = (AppInfo) obj;
        return packageName.equals(other.packageName);
    }

    @Override
    public int hashCode() {
        return packageName.hashCode();
    }

    @Override
    public String toString() {
        return "AppInfo{" +
                "appName='" + appName + '\'' +
                ", packageName='" + packageName + '\'' +
                ", taskCount=" + taskList.size() +
                '}';
    }
}
