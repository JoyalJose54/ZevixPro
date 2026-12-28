package com.app.zevix.ui;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SwitchCompat;
import androidx.core.content.ContextCompat;

import com.app.zevix.R;
import com.app.zevix.data.AppLockManager;
import com.app.zevix.data.PlaybackPreferences;
import com.bumptech.glide.Glide;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Executors;

public class SettingsActivity extends AppCompatActivity {

    /** Tells MainActivity to reload (hidden folders, music tab, history changed). */
    public static final int RESULT_LIBRARY_CHANGED = 2001;

    private ImageView btnBack;

    // App Lock Views
    private SwitchCompat switchAppLock;
    private TextView tvAppLockStatus;
    private View rowChangeLock;
    private TextView tvCurrentLockType;
    private View rowBiometricToggle;
    private SwitchCompat switchBiometricToggle;

    private PlaybackPreferences preferences;
    private AppLockManager lockManager;
    private LinearLayout container;

    // Languages offered for preferred audio / subtitle tracks
    private static final String[] LANG_CODES = {"", "en", "hi", "ml", "ta", "te", "kn", "bn", "mr",
            "ar", "es", "fr", "de", "pt", "ru", "ja", "ko", "zh"};

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);

        preferences = new PlaybackPreferences(this);
        lockManager = AppLockManager.getInstance(this);

        btnBack = findViewById(R.id.btn_back);
        switchAppLock = findViewById(R.id.switch_app_lock);
        tvAppLockStatus = findViewById(R.id.tv_app_lock_status);
        rowChangeLock = findViewById(R.id.row_change_lock);
        tvCurrentLockType = findViewById(R.id.tv_current_lock_type);
        rowBiometricToggle = findViewById(R.id.row_biometric_toggle);
        switchBiometricToggle = findViewById(R.id.switch_biometric_toggle);
        container = findViewById(R.id.settings_dynamic);

        btnBack.setOnClickListener(v -> finish());

        setupAppLockSection();
        buildSettings();
    }

    // ------------------------------------------------------------------
    // Settings content
    // ------------------------------------------------------------------

    private void buildSettings() {
        container.removeAllViews();
        PlaybackPreferences p = preferences;

        // ---- Video: Display ----
        header("DISPLAY");
        toggle("Show status bar during playback", "Clock, battery and notifications stay visible",
                p.isShowStatusBar(), p::setShowStatusBar);
        String[] orientations = {"Auto rotate", "Landscape", "Portrait", "Match video shape"};
        choice("Screen orientation", orientations, p.getScreenOrientation(), p::setScreenOrientation);

        // ---- Video: Playback ----
        header("PLAYBACK");
        String[] resume = {"Ask every time", "Always resume", "Start from beginning"};
        choice("Resume", resume, p.getResumeMode(), p::setResumeMode);
        toggle("Auto miniplayer", "Keep playing in a floating window when you leave the app",
                p.isAutoMiniplayer(), p::setAutoMiniplayer);
        toggle("Auto play next", "Play the next video when the current one ends",
                p.isAutoPlayNext(), p::setAutoPlayNext);
        toggle("Hardware acceleration (HW decoder)", "Use the phone's video chip. Turn off if a video won't play",
                !p.isSoftwareDecoder(), v -> p.setSoftwareDecoder(!v));

        // ---- Video: Control ----
        header("CONTROL");
        action("Gesture control", "Brightness, volume, seek and zoom gestures", v -> showGestureDialog());
        String[] seekLabels = {"5s", "10s", "15s", "20s", "30s", "60s"};
        int[] seekValues = {5, 10, 15, 20, 30, 60};
        choice("Fast forward / rewind interval", seekLabels, indexOf(seekValues, p.getSeekIntervalSec()),
                i -> p.setSeekIntervalSec(seekValues[i]));
        toggle("Double tap to fast forward / rewind", "Double tap the left or right side of the screen",
                p.isDoubleTapSeek(), p::setDoubleTapSeek);
        toggle("Long press to speed up", "Hold anywhere on the video to play faster",
                p.isLongPressSpeedUp(), p::setLongPressSpeedUp);
        String[] lpLabels = {"1.5x", "2x", "2.5x", "3x"};
        float[] lpValues = {1.5f, 2f, 2.5f, 3f};
        choice("Long-press speed", lpLabels, indexOf(lpValues, p.getLongPressSpeed()), i -> p.setLongPressSpeed(lpValues[i]));
        toggle("Long press vibration", "Short vibration when speed-up starts",
                p.isLongPressVibration(), p::setLongPressVibration);
        toggle("Tap ratios to switch directly", "Tap to switch, long press for the full menu",
                p.isDirectRatioSwitchEnabled(), p::setDirectRatioSwitchEnabled);
        toggle("Show screenshot button", "Camera button on the side of the player",
                p.isScreenshotButtonEnabled(), p::setScreenshotButtonEnabled);

        // ---- Video: Memory ----
        header("MEMORY");
        toggle("Remember background play", "Keep background play on for the next video",
                p.isRememberBackgroundPlay(), p::setRememberBackgroundPlay);
        toggle("Remember speed", "Use the last playback speed for all videos",
                p.isRememberSpeed(), p::setRememberSpeed);
        toggle("Remember brightness", "Use the last player brightness for all videos",
                p.isRememberBrightness(), p::setRememberBrightness);

        // ---- Video: Advanced ----
        header("LANGUAGE");
        choice("Preferred audio language", langLabels(), indexOf(LANG_CODES, p.getPreferredAudioLanguage()),
                i -> p.setPreferredAudioLanguage(LANG_CODES[i]));
        choice("Preferred subtitle language", langLabels(), indexOf(LANG_CODES, p.getPreferredSubtitleLanguage()),
                i -> p.setPreferredSubtitleLanguage(LANG_CODES[i]));

        // ---- Subtitle ----
        header("SUBTITLE");
        toggle("Enable subtitles", "Show subtitles when a video has them",
                p.isSubtitleEnabled(), p::setSubtitleEnabled);
        String[] rendering = {"Keep the built-in style", "Use my subtitle style"};
        choice("Subtitle rendering", rendering, p.isSubtitleBuiltInStyle() ? 0 : 1,
                i -> p.setSubtitleBuiltInStyle(i == 0));
        toggle("Remember subtitle customization", "Remember subtitle size, color and position for all videos",
                p.isRememberSubtitleStyle(), p::setRememberSubtitleStyle);

        // ---- Audio ----
        header("AUDIO");
        action("Equalizer", "Bass boost, virtualizer, presets", v -> startActivity(new Intent(this, EqualizerActivity.class)));

        // ---- General ----
        header("GENERAL");
        toggle("Show history", "Show recently played videos on the home screen", p.isShowHistory(), v -> {
            p.setShowHistory(v);
            setResult(RESULT_LIBRARY_CHANGED);
        });
        action("Manage scan list", hiddenSummary(), v -> showManageScanList());
        action("Clear video thumbnail cache", null, v -> Executors.newSingleThreadExecutor().execute(() -> {
            Glide.get(getApplicationContext()).clearDiskCache();
            runOnUiThread(() -> Toast.makeText(this, "Video thumbnail cache cleared", Toast.LENGTH_SHORT).show());
        }));
        action("About Zevix Pro", "Version " + appVersion(), v -> new AlertDialog.Builder(this, R.style.Theme_ZevixPro_Dialog)
                .setTitle("Zevix Pro")
                .setMessage("Zevix Pro - Video Player\nVersion " + appVersion())
                .setPositiveButton("OK", null)
                .show());
    }

    private String appVersion() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (android.content.pm.PackageManager.NameNotFoundException e) {
            return "";
        }
    }

    private String hiddenSummary() {
        int n = preferences.getHiddenFolders().size();
        return n == 0 ? "No hidden folders" : n + (n == 1 ? " hidden folder" : " hidden folders");
    }

    private void showGestureDialog() {
        PlaybackPreferences p = preferences;
        String[] items = {"Brightness (swipe up/down on the left)", "Volume (swipe up/down on the right)",
                "Seek (swipe left/right)", "Pinch to zoom"};
        boolean[] checked = {p.isGestureBrightness(), p.isGestureVolume(), p.isGestureSeek(), p.isGestureZoom()};
        new AlertDialog.Builder(this, R.style.Theme_ZevixPro_Dialog)
                .setTitle("Gesture control")
                .setMultiChoiceItems(items, checked, (d, which, isChecked) -> checked[which] = isChecked)
                .setPositiveButton("OK", (d, w) -> {
                    p.setGestureBrightness(checked[0]);
                    p.setGestureVolume(checked[1]);
                    p.setGestureSeek(checked[2]);
                    p.setGestureZoom(checked[3]);
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showManageScanList() {
        List<String> hidden = new ArrayList<>(preferences.getHiddenFolders());
        java.util.Collections.sort(hidden);
        if (hidden.isEmpty()) {
            new AlertDialog.Builder(this, R.style.Theme_ZevixPro_Dialog)
                    .setTitle("Manage scan list")
                    .setMessage("No hidden folders.\n\nTo hide a folder, tap ⋮ next to it on the home screen and choose \"Hide from Scan List\".")
                    .setPositiveButton("OK", null)
                    .show();
            return;
        }
        String[] items = hidden.toArray(new String[0]);
        boolean[] keepHidden = new boolean[items.length];
        java.util.Arrays.fill(keepHidden, true);
        new AlertDialog.Builder(this, R.style.Theme_ZevixPro_Dialog)
                .setTitle("Hidden folders (untick to show again)")
                .setMultiChoiceItems(items, keepHidden, (d, which, isChecked) -> keepHidden[which] = isChecked)
                .setPositiveButton("Save", (d, w) -> {
                    int shown = 0;
                    for (int i = 0; i < items.length; i++) {
                        if (!keepHidden[i]) {
                            preferences.setFolderHidden(items[i], false);
                            shown++;
                        }
                    }
                    if (shown > 0) {
                        setResult(RESULT_LIBRARY_CHANGED);
                        Toast.makeText(this, shown + " folder(s) will show again", Toast.LENGTH_SHORT).show();
                        buildSettings();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private String[] langLabels() {
        String[] out = new String[LANG_CODES.length];
        for (int i = 0; i < LANG_CODES.length; i++) {
            out[i] = LANG_CODES[i].isEmpty() ? "None (use the file's default)"
                    : new Locale(LANG_CODES[i]).getDisplayLanguage(Locale.ENGLISH);
        }
        return out;
    }

    // ------------------------------------------------------------------
    // Row builders (same look as the security rows in the XML)
    // ------------------------------------------------------------------

    private interface BoolSetter { void set(boolean v); }
    private interface IntSetter { void set(int v); }

    private int dp(float v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    private void header(String title) {
        if (container.getChildCount() > 0) {
            View divider = new View(this);
            divider.setBackgroundColor(ContextCompat.getColor(this, R.color.divider_line));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1));
            lp.topMargin = dp(8);
            container.addView(divider, lp);
        }
        TextView tv = new TextView(this);
        tv.setText(title);
        tv.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
        tv.setTextSize(12);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(dp(20), dp(20), 0, dp(8));
        container.addView(tv, lp);
    }

    /** Row with title + optional subtitle on the left, and a control on the right. */
    private LinearLayout row(String title, String subtitle, TextView[] subtitleOut) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(56));
        row.setPadding(dp(20), dp(10), dp(20), dp(10));
        TypedValue tv = new TypedValue();
        getTheme().resolveAttribute(android.R.attr.selectableItemBackground, tv, true);
        row.setBackgroundResource(tv.resourceId);

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        TextView t = new TextView(this);
        t.setText(title);
        t.setTextColor(ContextCompat.getColor(this, R.color.white));
        t.setTextSize(15);
        texts.addView(t);
        TextView s = new TextView(this);
        s.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
        s.setTextSize(12);
        s.setPadding(0, dp(2), 0, 0);
        if (subtitle != null) s.setText(subtitle); else s.setVisibility(View.GONE);
        texts.addView(s);
        if (subtitleOut != null) subtitleOut[0] = s;

        row.addView(texts, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        container.addView(row, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        return row;
    }

    private void toggle(String title, String subtitle, boolean value, BoolSetter setter) {
        LinearLayout row = row(title, subtitle, null);
        SwitchCompat sw = new SwitchCompat(this);
        sw.setChecked(value);
        sw.setThumbTintList(ColorStateList.valueOf(ContextCompat.getColor(this, R.color.accent_color)));
        sw.setOnCheckedChangeListener((b, checked) -> setter.set(checked));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = dp(12);
        row.addView(sw, lp);
        row.setOnClickListener(v -> sw.toggle());
    }

    private void choice(String title, String[] options, int selected, IntSetter setter) {
        TextView[] sub = new TextView[1];
        int sel = Math.max(0, Math.min(options.length - 1, selected));
        LinearLayout row = row(title, options[sel], sub);
        sub[0].setTextColor(ContextCompat.getColor(this, R.color.accent_color));
        row.setOnClickListener(v -> {
            int current = indexOf(options, sub[0].getText().toString());
            new AlertDialog.Builder(this, R.style.Theme_ZevixPro_Dialog)
                    .setTitle(title)
                    .setSingleChoiceItems(options, Math.max(0, current), (d, which) -> {
                        setter.set(which);
                        sub[0].setText(options[which]);
                        d.dismiss();
                    })
                    .setNegativeButton("Cancel", null)
                    .show();
        });
    }

    private void action(String title, String subtitle, View.OnClickListener onClick) {
        LinearLayout row = row(title, subtitle, null);
        ImageView chevron = new ImageView(this);
        chevron.setImageResource(R.drawable.ic_back);
        chevron.setRotation(180f);
        chevron.setImageTintList(ColorStateList.valueOf(ContextCompat.getColor(this, R.color.text_secondary)));
        row.addView(chevron, new LinearLayout.LayoutParams(dp(18), dp(18)));
        row.setOnClickListener(onClick);
    }

    private static int indexOf(int[] arr, int v) {
        for (int i = 0; i < arr.length; i++) if (arr[i] == v) return i;
        return 0;
    }

    private static int indexOf(float[] arr, float v) {
        for (int i = 0; i < arr.length; i++) if (Math.abs(arr[i] - v) < 0.01f) return i;
        return 0;
    }

    private static int indexOf(String[] arr, String v) {
        for (int i = 0; i < arr.length; i++) if (arr[i].equals(v)) return i;
        return 0;
    }

    // ------------------------------------------------------------------
    // App lock
    // ------------------------------------------------------------------

    /** The current PIN or pattern is needed to change the lock or turn it off. */
    private Intent confirmLockIntent() {
        return new Intent(this, AppLockVerifyActivity.class).putExtra(AppLockVerifyActivity.EXTRA_CONFIRM, true);
    }

    private final androidx.activity.result.ActivityResultLauncher<Intent> turnOffLockLauncher =
            registerForActivityResult(new androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK) {
                    lockManager.setAppLockEnabled(false);
                    Toast.makeText(this, "App Lock turned off", Toast.LENGTH_SHORT).show();
                }
                updateAppLockUI();
            });

    private final androidx.activity.result.ActivityResultLauncher<Intent> changeLockLauncher =
            registerForActivityResult(new androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK) startActivity(new Intent(this, AppLockSetupActivity.class));
            });

    private void setupAppLockSection() {
        switchAppLock.setOnClickListener(v -> {
            boolean isChecked = switchAppLock.isChecked();
            if (isChecked) {
                if (lockManager.hasPin() || lockManager.hasPattern()) {
                    lockManager.setAppLockEnabled(true);
                    lockManager.setAppUnlocked(true); // locks the next time the app is left
                    updateAppLockUI();
                    Toast.makeText(this, "App Lock enabled", Toast.LENGTH_SHORT).show();
                } else {
                    // Open setup flow
                    switchAppLock.setChecked(false);
                    startActivity(new Intent(this, AppLockSetupActivity.class));
                }
            } else {
                turnOffLockLauncher.launch(confirmLockIntent());
            }
        });

        rowChangeLock.setOnClickListener(v -> changeLockLauncher.launch(confirmLockIntent()));

        switchBiometricToggle.setOnCheckedChangeListener((btn, isChecked) -> {
            lockManager.setBiometricEnabled(isChecked);
        });
    }

    private void updateAppLockUI() {
        boolean enabled = lockManager.isAppLockEnabled();
        switchAppLock.setChecked(enabled);

        if (enabled) {
            String lockType = lockManager.getLockType();
            tvAppLockStatus.setText("Locked with " + (AppLockManager.LOCK_TYPE_PATTERN.equals(lockType) ? "Pattern" : "PIN"));
            tvCurrentLockType.setText(AppLockManager.LOCK_TYPE_PATTERN.equals(lockType) ? "Pattern" : "PIN");
            rowChangeLock.setVisibility(View.VISIBLE);

            if (lockManager.isBiometricSupported(this)) {
                rowBiometricToggle.setVisibility(View.VISIBLE);
                switchBiometricToggle.setChecked(lockManager.isBiometricEnabled());
            } else {
                rowBiometricToggle.setVisibility(View.GONE);
            }
        } else {
            tvAppLockStatus.setText("Lock Zevix with PIN, Pattern or Biometrics");
            rowChangeLock.setVisibility(View.GONE);
            rowBiometricToggle.setVisibility(View.GONE);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateAppLockUI();
    }
}
