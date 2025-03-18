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
import android.view.View;
import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.StringRes;

/**
 * Abstract base class for Quick Settings items.
 * Provides common functionality for icon, label, and click handling.
 */
public abstract class QSItemInfo implements View.OnClickListener {
    @DrawableRes
    private int mIconResId;
    @StringRes
    private int mLabelResId;
    private final int mType;
    protected final Context mContext;

    /**
     * Constructs a new QSItemInfo.
     *
     * @param iconResId Resource ID for the item's icon
     * @param labelResId Resource ID for the item's label
     * @param type Type identifier for the item
     * @param context Application context
     */
    public QSItemInfo(@DrawableRes int iconResId, 
                     @StringRes int labelResId,
                     int type,
                     @NonNull Context context) {
        mIconResId = iconResId;
        mLabelResId = labelResId;
        mType = type;
        mContext = context;
    }

    /**
     * Gets the resource ID for the item's icon.
     *
     * @return Drawable resource ID
     */
    @DrawableRes
    public int getIconResId() {
        return mIconResId;
    }

    /**
     * Gets the resource ID for the item's label.
     *
     * @return String resource ID
     */
    @StringRes
    public int getLabelResId() {
        return mLabelResId;
    }

    /**
     * Gets the type identifier for the item.
     *
     * @return Item type
     */
    public int getType() {
        return mType;
    }

    /**
     * Sets a new icon resource ID for the item.
     *
     * @param id New drawable resource ID
     */
    public void setIconResId(@DrawableRes int id) {
        mIconResId = id;
    }

    /**
     * Sets a new label resource ID for the item.
     *
     * @param id New string resource ID
     */
    public void setLabelResId(@StringRes int id) {
        mLabelResId = id;
    }
}
