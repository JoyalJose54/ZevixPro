package com.app.zevix.data;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;

/** Makes guessing a PIN or pattern slow: after five wrong tries there is a wait before the next one. */
public class LockAttempts {

    public static final String APP = "app";
    public static final String PRIVATE_FOLDER = "private_folder";

    private final SharedPreferences prefs;
    private final String lock;

    public LockAttempts(Context context, String lock) {
        prefs = context.getApplicationContext().getSharedPreferences("zevix_lock_attempts", Context.MODE_PRIVATE);
        this.lock = lock;
    }

    /** How long to wait before the next try, or 0. */
    public long waitMillis() {
        long wait = waitAfter(prefs.getInt(lock + "_failed", 0));
        if (wait == 0) return 0;
        // Time since the phone started, so changing the clock does not help
        long passed = SystemClock.elapsedRealtime() - prefs.getLong(lock + "_failed_at", 0);
        if (passed < 0) { // the phone was restarted: wait again in full
            prefs.edit().putLong(lock + "_failed_at", SystemClock.elapsedRealtime()).apply();
            return wait;
        }
        return Math.max(0, wait - passed);
    }

    /** "Too many tries. Wait 25 seconds", or null when a try is allowed. */
    public String waitMessage() {
        long seconds = (waitMillis() + 999) / 1000;
        if (seconds == 0) return null;
        return "Too many tries. Wait " + (seconds > 90 ? (seconds + 59) / 60 + " minutes" : seconds + " seconds");
    }

    public void failed() {
        prefs.edit().putInt(lock + "_failed", prefs.getInt(lock + "_failed", 0) + 1)
                .putLong(lock + "_failed_at", SystemClock.elapsedRealtime()).commit();
    }

    public void succeeded() {
        prefs.edit().remove(lock + "_failed").remove(lock + "_failed_at").apply();
    }

    private static long waitAfter(int failed) {
        if (failed < 5) return 0;
        return failed < 10 ? 30_000 : 5 * 60_000;
    }
}
