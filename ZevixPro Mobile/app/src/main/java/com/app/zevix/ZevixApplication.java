package com.app.zevix;

import android.app.Activity;
import android.app.Application;
import android.content.Intent;
import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.app.zevix.data.AppLockManager;
import com.app.zevix.data.TrashManager;
import com.app.zevix.ui.AppLockVerifyActivity;
import com.app.zevix.worker.TrashCleanupWorker;

import java.util.concurrent.Executors;

public class ZevixApplication extends Application {

    private static ZevixApplication instance;
    private int runningActivityCount = 0;
    private boolean isChangingConfig = false;
    private static int timesLeft = 0;

    /** Goes up each time the app is left, so the private folder knows when to lock again. */
    public static int timesLeft() {
        return timesLeft;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;

        // Schedule periodic 24-hour background auto-cleanup for trash expired after 30 days
        TrashCleanupWorker.schedulePeriodic(this);

        // Run immediate background check for expired trash and lingering deleted files
        Executors.newSingleThreadExecutor().execute(() -> {
            try {
                TrashManager tm = TrashManager.getInstance(this);
                tm.cleanExpiredTrash();
            } catch (Exception ignored) {}
        });

        registerActivityLifecycleCallbacks(new ActivityLifecycleCallbacks() {
            @Override
            public void onActivityCreated(@NonNull Activity activity, @Nullable Bundle savedInstanceState) {
            }

            @Override
            public void onActivityStarted(@NonNull Activity activity) {
                // Every screen checks, so none can be opened over the lock screen
                AppLockManager lockManager = AppLockManager.getInstance(activity);
                if (lockManager.isAppLockEnabled() && !lockManager.isAppUnlocked()
                        && !(activity instanceof AppLockVerifyActivity)) {
                    Intent intent = new Intent(activity, AppLockVerifyActivity.class);
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION);
                    activity.startActivity(intent);
                }
                runningActivityCount++;
            }

            @Override
            public void onActivityResumed(@NonNull Activity activity) {
                // With app lock on, the list of recent apps does not show what was on screen
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                    activity.setRecentsScreenshotEnabled(!AppLockManager.getInstance(activity).isAppLockEnabled());
                }
            }

            @Override
            public void onActivityPaused(@NonNull Activity activity) {
            }

            @Override
            public void onActivityStopped(@NonNull Activity activity) {
                isChangingConfig = activity.isChangingConfigurations();
                runningActivityCount--;
                if (runningActivityCount <= 0 && !isChangingConfig) {
                    runningActivityCount = 0;
                    timesLeft++;
                    // App entered background - relock
                    AppLockManager.getInstance(activity).lockApp();
                }
            }

            @Override
            public void onActivitySaveInstanceState(@NonNull Activity activity, @NonNull Bundle outState) {
            }

            @Override
            public void onActivityDestroyed(@NonNull Activity activity) {
            }
        });
    }

    public static ZevixApplication getInstance() {
        return instance;
    }
}
