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
import android.app.ActivityOptions;
import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.drawable.Icon;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Parcelable;
import android.os.RemoteException;
import android.os.ServiceManager;
import android.provider.Settings;
import android.service.notification.NotificationListenerService;
import android.service.notification.NotificationStats;
import android.service.notification.StatusBarNotification;
import android.util.AttributeSet;
import android.util.Log;
import android.util.Slog;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.Button;
import android.widget.CalendarView;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RemoteViews;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

//import com.android.server.statusbar.StatusBarManagerService;
//import android.service.notification.INotificationListener;
import com.android.internal.statusbar.NotificationVisibility;

import com.android.systemui.SystemUIApplication;
import com.android.systemui.res.R;
import com.android.systemui.statusbar.NotificationListener;
import com.android.internal.statusbar.IStatusBarService;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;

//import com.android.internal.widget.helper.ItemTouchHelper;

import java.util.List;
import java.util.Locale;
import java.util.Map;

import javax.inject.Inject;

import com.android.notification.utils.NotificationCallbacks;
import com.android.notification.utils.NotificationModels;
import com.android.notification.utils.NotificationUtils;

public class NotificationsPanel extends LinearLayout {
    private static final String TAG = "NotificationsPanel";

    // Constants
    private static final int TYPE_NORMAL = 0;
    private static final int TYPE_GROUP_HEADER = 1;
    private static final int TYPE_GROUP_ITEM = 2;

    // Views
    private RecyclerView mNotificationsRecyclerView;
    private View mNotificationsContainer;
    private View mEmptyView;
    private Button mClearAllButton;

    // Core components
    private NotificationAdapter mNotificationAdapter;
    private NotificationManager mNotificationManager;
    private Handler mHandler;
    private Context mContext;
    private IStatusBarService mBarService;

    // State tracking
    private final Map<String, Boolean> mGroupExpanded = new HashMap<>();
    private final Map<String, List<StatusBarNotification>> mGroupedNotifications = new HashMap<>();

    // Callbacks
    @Inject
    NotificationListener mNotificationListener;
    private NotificationCallbacks.NotificationClickListener mClickListener;
    private NotificationCallbacks.OnNotificationUpdateCallback mCallback;
    private NotificationCallbacks.OnTouchCallback mTouchCallback;

    // Notification handler
    private final NotificationListener.NotificationHandler mNotificationHandler =
            new NotificationListener.NotificationHandler() {
                @Override
                public void onNotificationPosted(StatusBarNotification sbn, 
                        NotificationListenerService.RankingMap rankingMap) {
                    Log.d(TAG, "Notification posted");
                    mHandler.post(() -> updateNotifications());
                }

                @Override
                public void onNotificationRemoved(StatusBarNotification sbn, 
                        NotificationListenerService.RankingMap rankingMap, int reason) {
                    Log.d(TAG, "Notification removed");
                    mHandler.post(() -> updateNotifications());
                }

                @Override
                public void onNotificationRemoved(StatusBarNotification sbn, NotificationListenerService.RankingMap rankingMap) {

                }

                @Override
                public void onNotificationRankingUpdate(NotificationListenerService.RankingMap rankingMap) {

                }

                @Override
                public void onNotificationsInitialized() {

                }
            };

    // Constructors and initialization
    public NotificationsPanel(Context context) {
        this(context, null);
    }

    public NotificationsPanel(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public NotificationsPanel(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        mContext = context;
        mHandler = new Handler(Looper.getMainLooper());
    }

    @Override
    protected void onFinishInflate() {
        super.onFinishInflate();
        mBarService = IStatusBarService.Stub.asInterface(
                ServiceManager.getService(Context.STATUS_BAR_SERVICE));
        init();
    }

    private void init() {
        initNotificationManager();
        initViews();
        setupNotificationsRecyclerView();
        updateNotifications();
    }

    private void initNotificationManager() {
        mNotificationManager = (NotificationManager) 
                mContext.getSystemService(Context.NOTIFICATION_SERVICE);
        if (mNotificationListener == null) {
            ((SystemUIApplication) mContext.getApplicationContext())
                    .getmSysUIComponent()
                    .inject(this);
        }
        mNotificationListener.registerAsSystemService();
    }

    private void initViews() {
        mNotificationsRecyclerView = findViewById(R.id.pc_mode_notifications_recycler_view);
        mNotificationsContainer = findViewById(R.id.notifications_container);
        mEmptyView = findViewById(R.id.empty_view);
        mClearAllButton = findViewById(R.id.clear_all_button);
        setupClearAllButton();
    }

    // View setup methods
    private void setupNotificationsRecyclerView() {
        mNotificationAdapter = new NotificationAdapter();
        LinearLayoutManager layoutManager = new LinearLayoutManager(mContext);
        layoutManager.setAutoMeasureEnabled(true);

        mNotificationsRecyclerView.setLayoutManager(layoutManager);
        mNotificationsRecyclerView.setAdapter(mNotificationAdapter);
        setupSwipeToDelete();
    }

    private void setupSwipeToDelete() {
        ItemTouchHelper.SimpleCallback swipeCallback =
                new ItemTouchHelper.SimpleCallback(0, ItemTouchHelper.LEFT | ItemTouchHelper.RIGHT) {
                    @Override
                    public boolean onMove(@NonNull RecyclerView recyclerView,
                            @NonNull RecyclerView.ViewHolder viewHolder,
                            @NonNull RecyclerView.ViewHolder target) {
                        return false;
                    }

                    @Override
                    public void onSwiped(@NonNull RecyclerView.ViewHolder viewHolder, int direction) {
                        handleNotificationSwipe(viewHolder.getAdapterPosition());
                    }
                };

        new ItemTouchHelper(swipeCallback).attachToRecyclerView(mNotificationsRecyclerView);
    }

    // Notification handling methods
    private void handleNotificationSwipe(int position) {
        /*StatusBarNotification sbn = mNotificationAdapter.getNotificationAt(position);
        if (sbn != null) {
            try {
                cancelNotification(sbn, position);
            } catch (Exception e) {
                Log.e(TAG, "Failed to cancel notification", e);
                mNotificationAdapter.notifyItemChanged(position);
            }
        }*/
        Object item = mNotificationAdapter.mItems.get(position);
        Slog.d(TAG,"handleNotifications swip "+position+" item "+item);
        if (item == null) return;

        try {
            if (item instanceof NotificationModels.GroupHeader) {
                // 处理未展开的分组
                NotificationModels.GroupHeader header = (NotificationModels.GroupHeader) item;
                cancelGroupNotifications(header.groupKey);

            } else {
                if(item instanceof NotificationModels.GroupItem){
                    NotificationModels.GroupItem groupItem = (NotificationModels.GroupItem) item;
                    cancelNotification(groupItem.notification);
                }
                // 处理单个通知
                cancelNotification((StatusBarNotification) item);
            }
        } catch (Exception e) {
            Log.e(TAG, "Failed to cancel notification", e);
            mNotificationAdapter.notifyItemChanged(position);
        }
    }

    private void cancelGroupNotifications(String groupKey) throws RemoteException {
        StatusBarNotification[] activeNotifications = mNotificationListener.getActiveNotifications();
        if (activeNotifications == null) return;

        // 清除该组所有通知
        for (StatusBarNotification sbn : activeNotifications) {
            Slog.d(TAG,"cancel group notification groupkey "+groupKey+" "+sbn);
            Slog.d(TAG,"sbn group key "+sbn.getGroup());
            if (groupKey.equals(NotificationUtils.getNotificationGroup(sbn))) {
                cancelNotification(sbn);
            }
        }
    }


    private void cancelNotification(StatusBarNotification sbn) {
        try {
            Slog.d(TAG,"cancelNotification "+sbn);
            if (sbn.getPackageName().equals("android") ||
                    sbn.getPackageName().equals("com.android.systemui") ||
                    sbn.getPackageName().equals("com.android.deskclock")) {
                // 系统通知使用 IStatusBarService
                Slog.d(TAG,"barser notificationclear.....");
                mBarService.onNotificationClear(
                        sbn.getPackageName(),
                        sbn.getUserId(),
                        sbn.getKey(),
                        NotificationStats.DISMISSAL_SHADE,
                        NotificationStats.DISMISS_SENTIMENT_NEUTRAL,
                        NotificationVisibility.obtain(sbn.getKey(), -1, -1, true)
                );
            } else {
                Slog.d(TAG,"listener cancel......");
                // 第三方应用通知使用 NotificationListener
                mNotificationListener.cancelNotification(sbn.getKey());
            }
        } catch (Exception e) {
            Log.e(TAG, "Failed to clear notification", e);
        }
    }


    // Lifecycle methods
    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        setLayerType(View.LAYER_TYPE_HARDWARE, null);
        registerNotificationListener();
        updateNotifications();
    }

    @Override
    protected void onDetachedFromWindow() {
        setLayerType(View.LAYER_TYPE_NONE, null);
        if (mNotificationsRecyclerView != null) {
            for (int i = 0; i < mNotificationsRecyclerView.getChildCount(); i++) {
                View child = mNotificationsRecyclerView.getChildAt(i);
                if (child != null) {
                    child.setLayerType(View.LAYER_TYPE_NONE, null);
                }
            }
        }
        super.onDetachedFromWindow();
        if (mNotificationListener != null) {
            mNotificationListener.removeNotificationHandler(mNotificationHandler);
        }
        mHandler.removeCallbacksAndMessages(null);
    }

    // Touch handling
    @Override
    public boolean onInterceptTouchEvent(MotionEvent ev) {
        if (ev.getAction() == MotionEvent.ACTION_DOWN) {
            if (isOutsideTouch(ev)) {
                mTouchCallback.onTouchCallback();
            }
        }
        return super.onInterceptTouchEvent(ev);
    }

    private boolean isOutsideTouch(MotionEvent ev) {
        return ev.getRawX() < getLeft() || ev.getRawX() > getRight() ||
                ev.getRawY() < getTop() || ev.getRawY() > getBottom();
    }

    private void registerNotificationListener() {
        if (mNotificationListener != null) {
            mNotificationListener.addNotificationHandler(mNotificationHandler);
            Log.d(TAG, "Notification handler registered");
        }
    }

    private void updateEmptyView() {
        boolean hasNotifications = mNotificationAdapter != null &&
                mNotificationAdapter.getItemCount() > 0;

        if (mEmptyView != null) {
            mEmptyView.setVisibility(hasNotifications ? View.GONE : View.VISIBLE);
        }
        if (mNotificationsRecyclerView != null) {
            mNotificationsRecyclerView.setVisibility(hasNotifications ? View.VISIBLE : View.GONE);
        }
    }

    private void setupClearAllButton() {
        if (mClearAllButton != null) {
            mClearAllButton.setOnClickListener(v -> clearAllNotifications());
        }
        updateClearAllButton();
    }

    private void updateClearAllButton() {
        boolean hasNotifications = mNotificationAdapter != null &&
                mNotificationAdapter.getItemCount() > 0;
        if (mClearAllButton != null) {
            mClearAllButton.setEnabled(hasNotifications);
            mClearAllButton.setAlpha(hasNotifications ? 0.8f : 0.3f);
        }
    }

    private void clearAllNotifications() {
        if (mNotificationAdapter != null && mNotificationAdapter.getItemCount() > 0) {
            /*
            // 获取所有通知
            List<StatusBarNotification> notifications = new ArrayList<>();
            for (int i = 0; i < mNotificationAdapter.getItemCount(); i++) {
                StatusBarNotification sbn = mNotificationAdapter.getNotificationAt(i);
                if(sbn!=null) {
                    notifications.add(sbn);
                }else{
                    GroupHeader header = (GroupHeader) mNotificationAdapter.mItems.get(i);
                    String groupKey = header.groupKey;
                }
            }*/
            if (mNotificationListener == null) return;

            // 获取所有活跃的通知
            StatusBarNotification[] activeNotifications = mNotificationListener.getActiveNotifications();
            if (activeNotifications == null || activeNotifications.length == 0) return;

            // 清除所有通知
            for (StatusBarNotification sbn : activeNotifications) {
                try {
                    if (sbn.getPackageName().equals("android") ||
                            sbn.getPackageName().equals("com.android.systemui") ||
                            sbn.getPackageName().equals("com.android.deskclock")) {
                        // 系统通知使用 IStatusBarService
                        mBarService.onNotificationClear(
                                sbn.getPackageName(),
                                sbn.getUserId(),
                                sbn.getKey(),
                                NotificationStats.DISMISSAL_SHADE,
                                NotificationStats.DISMISS_SENTIMENT_NEUTRAL,
                                NotificationVisibility.obtain(sbn.getKey(), -1, -1, true)
                        );
                    } else {
                        // 第三方应用通知使用 NotificationListener
                        mNotificationListener.cancelNotification(sbn.getKey());
                    }
                } catch (Exception e) {
                    Log.e(TAG, "Failed to clear notification", e);
                }
            }
        }
    }

    public void updateNotifications() {
        if (mNotificationListener != null && mNotificationAdapter != null) {
            StatusBarNotification[] activeNotifications =
                    mNotificationListener.getActiveNotifications();

            if (activeNotifications != null) {
                List<StatusBarNotification> notificationList = new ArrayList<>();

                // 只显示最近的两条通知
                //int start = Math.max(0, activeNotifications.length - 2);
                for (int i = /*start*/0; i < activeNotifications.length; i++) {
                    notificationList.add(activeNotifications[i]);
                }

                Log.d(TAG, "Updating notifications: " + notificationList.size());
                mNotificationAdapter.updateNotifications(notificationList);
                // 更新通知容器的可见性
               // boolean hasNotifications = !notificationList.isEmpty();
                //mNotificationsContainer.setVisibility(hasNotifications ? View.VISIBLE : View.GONE);

                // 通知 NavigationBar 更新
                if (mCallback != null) {
                    mCallback.onNotificationCountChanged(mNotificationAdapter.getItemCount());
                }
            }
        }
    }

    // 修改 GroupHeader 类以支持更多信息
    private static class GroupHeader {
        final String groupKey;
        final String title;
        final int count;
        final Icon groupIcon;  // 使用通知的 Icon

        GroupHeader(String key, String title, int count,Icon icon) {
            this.groupKey = key;
            this.title = title;
            this.count = count;
            this.groupIcon = icon;
        }
    }

    // 分组项数据类
    private static class GroupItem {
        final StatusBarNotification notification;
        GroupItem(StatusBarNotification sbn) {
            this.notification = sbn;
        }
    }

    // 分组头部 ViewHolder
    private class GroupHeaderViewHolder extends RecyclerView.ViewHolder {
        private final TextView titleView;
        private final TextView countView;
        private final ImageView expandIcon;
        private final ImageView groupIcon;
        private String packageName;

        GroupHeaderViewHolder(View view) {
            super(view);
            titleView = view.findViewById(R.id.group_title);
            countView = view.findViewById(R.id.notification_count);
            expandIcon = view.findViewById(R.id.expand_icon);
            groupIcon = view.findViewById(R.id.app_icon);

            view.setOnClickListener(v -> toggleGroup());
        }

        void bind(NotificationModels.GroupHeader header) {
            packageName = header.groupKey;
            titleView.setText(header.title);
            countView.setText(String.valueOf(header.count));
            boolean isExpanded = mGroupExpanded.getOrDefault(packageName, false);
            expandIcon.setRotation(isExpanded ? 180 : 0);

            // 设置通知组图标
            if (header.groupIcon != null) {
                groupIcon.setImageIcon(header.groupIcon);
                groupIcon.setVisibility(View.VISIBLE);
            } else {
                // 如果没有组图标，尝试使用第一个通知的小图标
                StatusBarNotification firstSbn = mGroupedNotifications.get(packageName).get(0);
                if (firstSbn != null && firstSbn.getNotification() != null) {
                    Icon smallIcon = firstSbn.getNotification().getSmallIcon();
                    if (smallIcon != null) {
                        groupIcon.setImageIcon(smallIcon);
                        groupIcon.setVisibility(View.VISIBLE);
                    } else {
                        groupIcon.setVisibility(View.GONE);
                    }
                } else {
                    groupIcon.setVisibility(View.GONE);
                }
            }
        }

        void toggleGroup() {
            Log.d(TAG,"toggleGroup===========");
            boolean isExpanded = mGroupExpanded.getOrDefault(packageName, false);
            mGroupExpanded.put(packageName, !isExpanded);
            mNotificationAdapter.updateItems();
        }
    }

    private class NotificationViewHolder extends RecyclerView.ViewHolder {
        private final TextView titleView;
        private final TextView contentView;
        private final ImageView iconView;  // 可选：显示通知图标
        private StatusBarNotification mNotification;

        private final FrameLayout remoteViewContainer;
        private View mCurrentRemoteView;

        private boolean isExpanded = false;  // 添加展开状态标记
        private RemoteViews normalRemoteView;  // 保存普通视图
        private RemoteViews expandedRemoteView;  // 保存展开视图

        NotificationViewHolder(View view) {
            super(view);
            titleView = view.findViewById(R.id.notification_title);
            contentView = view.findViewById(R.id.notification_content);
            iconView = view.findViewById(R.id.notification_icon);  // 可选
            remoteViewContainer = view.findViewById(R.id.remote_view_container);
        }

        public void removeRemoteView(){
            if(remoteViewContainer!=null){
                remoteViewContainer.removeAllViews();
            }
        }

        void bind(StatusBarNotification sbn) {
            mNotification = sbn;
            if (sbn != null) {
                Notification notification = sbn.getNotification();
                updateNotification(sbn);

                itemView.setOnClickListener(v -> {
                    if (notification != null && notification.contentIntent != null) {
                        try {
                            // 发送 PendingIntent
                            // 添加启动标志
                            Bundle options = ActivityOptions.makeBasic()
                                    .setPendingIntentBackgroundActivityStartMode(
                                            ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED)
                                    .toBundle();

                            // 如果是系统通知，添加额外权限
                            if (sbn.getPackageName().equals("android") ||
                                    sbn.getPackageName().equals("com.android.systemui")) {
                                options.putBoolean(
                                        "android.activity.launch_allow_background_activity_start_from_bg",
                                        true);
                            }

                            // 发送 PendingIntent
                            notification.contentIntent.send(
                                    getContext(),
                                    0,
                                    null,  // intent
                                    null,  // onFinished
                                    null,  // handler
                                    null,  // requiredPermission
                                    options);

                            Log.d(TAG,"===send content intent "+notification.contentIntent);
                            // 可选：如果需要在点击后自动关闭通知
                            if ((notification.flags & Notification.FLAG_AUTO_CANCEL) != 0) {
                                if (mNotificationListener != null) {
                                    //      mNotificationListener.cancelNotification(sbn.getKey());
                                }
                            }

                            if (mClickListener != null) {
                                mClickListener.onNotificationClicked(sbn);
                            }
                        } catch (PendingIntent.CanceledException e) {
                            Log.e(TAG, "Failed to send content intent", e);
                        }
                    }
                });

            }



        }

        private void updateNotification(StatusBarNotification sbn) {
        try {
            // 1. 尝试处理 RemoteView
            boolean hasRemoteView = false;
            Notification notification=sbn.getNotification();
            try {
                Notification.Builder builder = Notification.Builder.recoverBuilder(
                        getContext(),
                        notification);

                // 同时获取普通视图和展开视图
                normalRemoteView = builder.createContentView();
                expandedRemoteView = builder.createBigContentView();


                // 默认使用普通视图
                RemoteViews remoteViews = isExpanded ? expandedRemoteView : normalRemoteView;
                //RemoteViews remoteViews = null;
              /*  String templateClass = notification.extras != null ?
                        notification.extras.getString("android.template") : null;
                Log.d(TAG, "Notification template: " + templateClass);

                // 根据不同的通知样式创建对应的 ContentView
                if (templateClass != null) {
                    switch (templateClass) {
                        case "android.app.Notification$MediaStyle":
                            remoteViews = builder.createContentView();
                            break;
                        case "android.app.Notification$BigTextStyle":
                            remoteViews = builder.createBigContentView();
                            break;
                        default:
                            remoteViews = builder.createContentView();
                            break;
                    }
                } else {
                    remoteViews = builder.createContentView();
                }
                if (remoteViews != null) {
                    // 应用 RemoteViews
                    remoteViewContainer.removeAllViews();
                    View view = remoteViews.apply(
                            getContext(),
                            remoteViewContainer,
                            mInteractionHandler
                    );
                    remoteViewContainer.addView(view);
                    remoteViewContainer.setVisibility(View.VISIBLE);
                    hasRemoteView = true;
                    Log.d(TAG, "Successfully applied RemoteViews");
                }*/


                if (remoteViews != null) {
                    remoteViewContainer.removeAllViews();
                    if(!isExpanded && "android".equals(sbn.getPackageName())){
                         remoteViewContainer.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,mContext.getResources().getDimensionPixelSize(R.dimen.notification_item_height)));
                    }
                    View view = remoteViews.apply(
                            getContext(),
                            remoteViewContainer,
                            mInteractionHandler
                    );
                    remoteViewContainer.addView(view);
                    remoteViewContainer.setVisibility(View.VISIBLE);
                    hasRemoteView = true;

                    // 添加展开按钮的点击监听
                    View expandButton = view.findViewById(com.android.internal.R.id.expand_button);
                    if (expandButton != null) {
                        expandButton.setOnClickListener(v -> toggleExpansion());
                    }

                    Log.d(TAG, "Successfully applied RemoteViews, isExpanded: " + isExpanded);
                }

            } catch (Exception e) {
                Log.e(TAG, "Error applying RemoteViews", e);
                remoteViewContainer.setVisibility(View.GONE);
                hasRemoteView = false;
            }
            // 2. 根据是否有 RemoteView 来显示基本信息
            if (!hasRemoteView) {
                // 没有 RemoteView，显示基本信息
                Bundle extras = notification.extras;
                if (extras != null) {
                    // 设置标题
                    CharSequence title = extras.getCharSequence(Notification.EXTRA_TITLE);
                    if (title != null) {
                        titleView.setText(title);
                        titleView.setVisibility(View.VISIBLE);
                    } else {
                        titleView.setVisibility(View.GONE);
                    }

                    // 设置内容
                    CharSequence text = extras.getCharSequence(Notification.EXTRA_TEXT);
                    if (text != null) {
                        contentView.setText(text);
                        contentView.setVisibility(View.VISIBLE);
                    } else {
                        contentView.setVisibility(View.GONE);
                    }
                }
            } else {
                // 有 RemoteView，隐藏基本信息
                titleView.setVisibility(View.GONE);
                contentView.setVisibility(View.GONE);
            }

            // 3. 始终显示图标
            if (notification.getSmallIcon() != null) {
                iconView.setImageIcon(notification.getSmallIcon());
                iconView.setVisibility(View.VISIBLE);
            } else {
                iconView.setVisibility(View.GONE);
            }

            iconView.setVisibility(View.GONE);
        } catch (Exception e) {
            Log.e(TAG, "Error updating notification", e);
            // 发生错误时显示基本信息
            showBasicInfo(sbn.getNotification());
        }
    }

        // 切换展开状态
        private void toggleExpansion() {
            isExpanded = !isExpanded;
            Log.d(TAG, "Toggling expansion to: " + isExpanded);

            try {
                RemoteViews remoteViews = isExpanded ? expandedRemoteView : normalRemoteView;
                if (remoteViews != null) {
                    remoteViewContainer.removeAllViews();
                    if("android".equals(mNotification.getPackageName())){
                        remoteViewContainer.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,isExpanded? LinearLayout.LayoutParams.WRAP_CONTENT:mContext.getResources().getDimensionPixelSize(R.dimen.notification_item_height)));
                    }
                    View view = remoteViews.apply(
                            getContext(),
                            remoteViewContainer,
                            mInteractionHandler
                    );
                    remoteViewContainer.addView(view);

                    // 重新添加展开按钮的点击监听
                    View expandButton = view.findViewById(com.android.internal.R.id.expand_button);
                    if (expandButton != null) {
                        expandButton.setOnClickListener(v -> toggleExpansion());
                    }
                }
            } catch (Exception e) {
                Log.e(TAG, "Error toggling expansion", e);
            }
        }

        private final RemoteViews.InteractionHandler mInteractionHandler =
                new RemoteViews.InteractionHandler() {
                    @Override
                    public boolean onInteraction(View view, PendingIntent pendingIntent,
                                                 android.widget.RemoteViews.RemoteResponse response) {
                        try {
                            // 检查是否是展开按钮的点击
                            if (view.getId() == com.android.internal.R.id.expand_button) {
                                toggleExpansion();
                                return true;
                            }

                            Bundle options = ActivityOptions.makeBasic()
                                    .setPendingIntentBackgroundActivityStartMode(
                                            ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED)
                                    .toBundle();

                            pendingIntent.send(getContext(), 0, null, null, null, null, options);
                            return true;
                        } catch (PendingIntent.CanceledException e) {
                            Log.e(TAG, "Failed to send pending intent", e);
                            return false;
                        }
                    }
                };


        private void showBasicInfo(Notification notification) {
        remoteViewContainer.setVisibility(View.GONE);

        Bundle extras = notification.extras;
        if (extras != null) {
            CharSequence title = extras.getCharSequence(Notification.EXTRA_TITLE);
            if (title != null) {
                titleView.setText(title);
                titleView.setVisibility(View.VISIBLE);
            }

            CharSequence text = extras.getCharSequence(Notification.EXTRA_TEXT);
            if (text != null) {
                contentView.setText(text);
                contentView.setVisibility(View.VISIBLE);
            }
        }

        if (notification.getSmallIcon() != null) {
            iconView.setImageIcon(notification.getSmallIcon());
            iconView.setVisibility(View.VISIBLE);
        }
    }

    /*private final RemoteViews.OnClickHandler mRemoteViewClickHandler =
            new RemoteViews.OnClickHandler() {
                @Override
                public boolean onClickHandler(View view, PendingIntent pendingIntent,
                                              Intent fillInIntent) {
                    try {
                        Bundle options = ActivityOptions.makeBasic()
                                .setPendingIntentBackgroundActivityStartMode(
                                        ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED)
                                .toBundle();

                        pendingIntent.send(getContext(), 0, null, null, null, null, options);
                        return true;
                    } catch (PendingIntent.CanceledException e) {
                        Log.e(TAG, "Failed to send pending intent", e);
                        return false;
                    }
                }
            };
*/
    private void applyRemoteView(Notification notification,String packageName) {
            RemoteViews remoteViews = notification.contentView;

            if (remoteViews == null) {
                remoteViews = notification.bigContentView;
            }

            Bundle extras = notification.extras;
            Log.d("dzy","remote view "+remoteViews);


            // 1. 首先尝试获取大视图
            if (notification.bigContentView != null) {
                remoteViews = notification.bigContentView;
                Log.d(TAG, "Using bigContentView");
            }
            // 2. 然后是标准视图
            else if (notification.contentView != null) {
                remoteViews = notification.contentView;
                Log.d(TAG, "Using contentView");
            }
            // 3. 最后尝试获取公共版本
            else if (notification.publicVersion != null &&
                    notification.publicVersion.contentView != null) {
                remoteViews = notification.publicVersion.contentView;
                Log.d(TAG, "Using publicVersion contentView");
            }


            // 4. 尝试获取模板视图
            else if (extras != null) {
                // 检查通知样式
                String template = extras.getString("android.template");
                Log.d(TAG, "Notification template: " + template);

                // 获取可能的 RemoteViews
                for (String key : extras.keySet()) {
                    Object value = extras.get(key);
                    if (value instanceof RemoteViews) {
                        remoteViews = (RemoteViews) value;
                        Log.d(TAG, "Found RemoteViews in extras with key: " + key);
                        break;
                    }
                }
            }



            try {
                // 清除旧的 RemoteView
                remoteViewContainer.removeAllViews();
                mCurrentRemoteView = null;

                Context pkgContext = getContext().createPackageContext(
                        packageName,
                        Context.CONTEXT_RESTRICTED |
                                Context.CONTEXT_INCLUDE_CODE
                );


                if (remoteViews != null) {
                    // 应用新的 RemoteView
                    mCurrentRemoteView = remoteViews.apply(
                            /*itemView.getContext()*/pkgContext,
                            remoteViewContainer
                    );
                    remoteViewContainer.addView(mCurrentRemoteView);

                    // 隐藏默认布局
                    titleView.setVisibility(View.GONE);
                    contentView.setVisibility(View.GONE);
                    remoteViewContainer.setVisibility(View.VISIBLE);
                } else {
                    remoteViewContainer.setVisibility(View.GONE);
                }
            } catch (Exception e) {
                Log.e(TAG, "Error applying RemoteViews", e);
                // 发生错误时回退到默认布局
                remoteViewContainer.setVisibility(View.GONE);
            }
        }




        private void showDefaultLayout(Notification notification) {
            Bundle extras = notification.extras;

            // 设置标题
            CharSequence title = extras.getCharSequence(Notification.EXTRA_TITLE);
            if (title != null) {
                titleView.setText(title);
                titleView.setVisibility(View.VISIBLE);
            } else {
                titleView.setVisibility(View.GONE);
            }

            // 设置内容
            CharSequence text = extras.getCharSequence(Notification.EXTRA_TEXT);
            if (text != null) {
                contentView.setText(text);
                contentView.setVisibility(View.VISIBLE);
            } else {
                contentView.setVisibility(View.GONE);
            }
        }

        private void updateIcon(Notification notification) {
            if (iconView != null && notification.getSmallIcon() != null) {
                iconView.setImageIcon(notification.getSmallIcon());
                iconView.setVisibility(View.VISIBLE);
            } else if (iconView != null) {
                iconView.setVisibility(View.GONE);
            }
        }
    }


    // NotificationAdapter 内部类
    private class NotificationAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
        private final List<Object> mItems = new ArrayList<>();
        private List<StatusBarNotification> mNotifications = new ArrayList<>();

        @Override
        public int getItemViewType(int position) {
            Object item = mItems.get(position);
            if (item instanceof NotificationModels.GroupHeader) {
                return TYPE_GROUP_HEADER;
            } else if (item instanceof NotificationModels.GroupItem) {
                return TYPE_GROUP_ITEM;
            }
            return TYPE_NORMAL;
        }

        @Override
        public int getItemCount() {
            return mItems.size();
        }

        @Override
        public void onViewRecycled(RecyclerView.ViewHolder holder) {
            holder.itemView.setLayerType(View.LAYER_TYPE_NONE, null);
            super.onViewRecycled(holder);
            // 在 View 被回收时清理
            if (holder != null && holder instanceof NotificationViewHolder) {
                ((NotificationViewHolder)holder).removeRemoteView();
            }
        }

        @Override
        public RecyclerView.ViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
            LayoutInflater inflater = LayoutInflater.from(parent.getContext());
            Log.d(TAG,"onCreateViewHolder viewType "+viewType);
            switch (viewType) {
                case TYPE_GROUP_HEADER:
                    return new GroupHeaderViewHolder(inflater.inflate(
                            R.layout.pc_mode_notification_group_header, parent, false));
                case TYPE_GROUP_ITEM:
                case TYPE_NORMAL:
                default:
                    return new NotificationViewHolder(inflater.inflate(
                            R.layout.pc_mode_notification_item, parent, false));
            }
        }

        @Override
        public void onBindViewHolder(RecyclerView.ViewHolder holder, int position) {
            holder.itemView.setLayerType(View.LAYER_TYPE_HARDWARE, null);
            Log.d(TAG,"onBindViewHolder position "+position);
            Object item = mItems.get(position);
            if (holder instanceof GroupHeaderViewHolder) {
                ((GroupHeaderViewHolder) holder).bind((NotificationModels.GroupHeader) item);
            } else if (holder instanceof NotificationViewHolder) {
                StatusBarNotification sbn;
                if (item instanceof NotificationModels.GroupItem) {
                    sbn = ((NotificationModels.GroupItem) item).notification;
                } else {
                    sbn = (StatusBarNotification) item;
                }
                ((NotificationViewHolder) holder).bind(sbn);
            }


        }

        public void onViewAttachedToWindow(NotificationViewHolder holder) {
            super.onViewAttachedToWindow(holder);
            // 设置 item 可以改变大小
            ViewGroup.LayoutParams lp = holder.itemView.getLayoutParams();

               // lp.setFullSpan(true);

        }

        void updateNotifications(List<StatusBarNotification> notifications) {
            mNotifications = new ArrayList<>(notifications);
            updateItems();
        }

        private boolean isEmptyRankerGroup(StatusBarNotification sbn) {
            return "ranker_group".equals(sbn.getTag()) &&
                    (sbn.getNotification() == null ||
                            sbn.getNotification().extras == null ||
                            (sbn.getNotification().extras.getCharSequence(Notification.EXTRA_TITLE) == null &&
                                    sbn.getNotification().extras.getCharSequence(Notification.EXTRA_TEXT) == null));
        }

        private void updateItems() {
            Log.d(TAG, "Updating items, notifications count: " + mNotifications.size());
            mItems.clear();
            mGroupedNotifications.clear();

            // 按通知组分组
            Map<String, List<StatusBarNotification>> groupedNotifications = new HashMap<>();

            for (StatusBarNotification sbn : mNotifications) {
                // 跳过空的 ranker_group 通知
                if (isEmptyRankerGroup(sbn)) {
                    Log.d(TAG, "Skipping empty ranker_group notification");
                    continue;
                }

                String groupKey = NotificationUtils.getNotificationGroup(sbn);
                if (groupKey != null) {
                    groupedNotifications.computeIfAbsent(groupKey, k -> new ArrayList<>()).add(sbn);
                    Log.d(TAG, "Added notification to group: " + groupKey);
                }
            }

            // 处理每个分组
            for (Map.Entry<String, List<StatusBarNotification>> entry : groupedNotifications.entrySet()) {
                String groupKey = entry.getKey();
                List<StatusBarNotification> notifications = entry.getValue();

                if (notifications.size() > 1) {
                    // 创建分组头部
                    NotificationModels.GroupHeader header = NotificationUtils.createGroupHeader(groupKey, notifications);
                    mItems.add(header);

                    // 如果分组展开，添加所有通知
                    if (mGroupExpanded.getOrDefault(groupKey, false)) {
                        for (StatusBarNotification sbn : notifications) {
                            mItems.add(new NotificationModels.GroupItem(sbn));
                        }
                    }

                    mGroupedNotifications.put(groupKey,notifications);
                } else if (notifications.size() == 1) {
                    // 单个通知直接添加
                    mItems.add(notifications.get(0));
                }
            }

            Log.d(TAG, "Items updated, count: " + mItems.size());
            notifyDataSetChanged();
            int itemHeight = getResources().getDimensionPixelSize(R.dimen.notification_item_height);
            int maxHeight = getResources().getDimensionPixelSize(R.dimen.notification_item_height)*3;
            int totalHeight = itemHeight * mNotificationAdapter.getItemCount();

            // 设置实际高度（不超过最大高度）
            ViewGroup.LayoutParams params = mNotificationsRecyclerView.getLayoutParams();
            //params.height = Math.min(totalHeight, maxHeight);
            Log.d(TAG,"------====notification recycler view set layout params"+params.height+"  totalHeight "+totalHeight);
            //mNotificationsRecyclerView.setLayoutParams(params);
            updateEmptyView();
            updateClearAllButton();
        }

        public String getNotificationGroup(StatusBarNotification sbn) {
            if (sbn == null) return null;

            Notification notification = sbn.getNotification();
            if (notification == null) return null;

            // 获取通知的分组 key
            String groupKey = notification.getGroup();
            if (groupKey != null) {
                Log.d(TAG, "Notification group key: " + groupKey + " for pkg: " + sbn.getPackageName());
                return sbn.getPackageName() + ":" + groupKey;
            }

            // 如果没有分组，使用包名作为默认分组
            return sbn.getPackageName();
        }

        private String getGroupTitle(String groupKey, List<StatusBarNotification> notifications) {
            // 尝试获取应用名称
            try {
                String packageName = groupKey.split(":")[0];
                PackageManager pm = mContext.getPackageManager();
                ApplicationInfo ai = pm.getApplicationInfo(packageName, 0);
                return pm.getApplicationLabel(ai).toString();
            } catch (Exception e) {
                Log.w(TAG, "Could not get app name for " + groupKey, e);
                return groupKey.split(":")[0];
            }
        }

        StatusBarNotification getNotificationAt(int position) {
            Object item = mItems.get(position);
            if (item instanceof NotificationModels.GroupItem) {
                return ((NotificationModels.GroupItem) item).notification;
            } else if (item instanceof StatusBarNotification) {
                return (StatusBarNotification) item;
            }
            return null;
        }

        private NotificationModels.GroupHeader createGroupHeader(String groupKey, List<StatusBarNotification> notifications) {
            String title = getGroupTitle(groupKey, notifications);
            Icon groupIcon = null;

            // 尝试获取组图标
            for (StatusBarNotification sbn : notifications) {
                Notification notification = sbn.getNotification();
                if (notification != null) {
                    // 使用第一个有效的通知图标
                    if (groupIcon == null) {
                        groupIcon = notification.getSmallIcon();
                    }
                    // 如果通知有组摘要，优先使用其图标
                    if (notification.isGroupSummary()) {
                        groupIcon = notification.getSmallIcon();
                        break;
                    }
                }
            }

            return new NotificationModels.GroupHeader(groupKey, title, notifications.size(), groupIcon);
        }
    }


    // 面板显示时调用
    public void onPanelVisible() {
        updateNotifications();
    }

    // 面板隐藏时调用
    public void onPanelHidden() {
        // 可以在这里做一些清理工作
    }

    public void setNotificationClickListener(NotificationCallbacks.NotificationClickListener listener) {
        mClickListener = listener;
    }

    public void setOnNotificationUpdateCallback(NotificationCallbacks.OnNotificationUpdateCallback callback) {
        mCallback = callback;
    }

    public void setOnTouchCallback(NotificationCallbacks.OnTouchCallback callback) {
        mTouchCallback = callback;
    }
}
