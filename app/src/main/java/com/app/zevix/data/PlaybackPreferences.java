package com.app.zevix.data;

import android.content.Context;
import android.content.SharedPreferences;

public class PlaybackPreferences {
    private static final String PREF_NAME = "zevix_prefs";
    private static final String LEGACY_PREF_NAME = "legacy_app_prefs";
    private static final String KEY_RESUME_PREFIX = "resume_pos_";
    private static final String KEY_SORT_ORDER = "sort_order";
    private static final String KEY_FOLDER_SORT_ORDER = "folder_sort_order";
    private static final String KEY_FOLDER_GRID_MODE = "folder_grid_mode";
    private static final String KEY_ASPECT_RATIO = "aspect_ratio";
    private static final String KEY_NIGHT_MODE = "night_mode";
    private static final String KEY_EQ_ENABLED = "eq_enabled";
    private static final String KEY_EQ_PRESET = "eq_preset";
    private static final String KEY_BASS_BOOST = "bass_boost";
    private static final String KEY_PRIVATE_PIN = "private_pin";
    private static final String KEY_FAVORITES = "favorite_video_ids";
    private static final String KEY_THEME = "app_theme_index";

    private final SharedPreferences prefs;

    public PlaybackPreferences(Context context) {
        SharedPreferences oldPrefs = context.getSharedPreferences(LEGACY_PREF_NAME, Context.MODE_PRIVATE);
        this.prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        if (oldPrefs.getAll().size() > 0 && prefs.getAll().isEmpty()) {
            SharedPreferences.Editor editor = prefs.edit();
            for (java.util.Map.Entry<String, ?> entry : oldPrefs.getAll().entrySet()) {
                Object val = entry.getValue();
                if (val instanceof String) editor.putString(entry.getKey(), (String) val);
                else if (val instanceof Integer) editor.putInt(entry.getKey(), (Integer) val);
                else if (val instanceof Boolean) editor.putBoolean(entry.getKey(), (Boolean) val);
                else if (val instanceof Long) editor.putLong(entry.getKey(), (Long) val);
                else if (val instanceof Float) editor.putFloat(entry.getKey(), (Float) val);
                else if (val instanceof java.util.Set) editor.putStringSet(entry.getKey(), (java.util.Set<String>) val);
            }
            editor.apply();
        }
    }

    private static String hashPin(String input) {
        if (input == null || input.isEmpty()) return "";
        try {
            java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(input.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (byte b : hash) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (Exception e) {
            return input;
        }
    }

    public void setPrivatePin(String pin) {
        prefs.edit().putString(KEY_PRIVATE_PIN, hashPin(pin)).apply();
    }

    public String getPrivatePin() {
        return prefs.getString(KEY_PRIVATE_PIN, "");
    }

    public boolean hasPrivatePin() {
        return !getPrivatePin().isEmpty();
    }

    public boolean checkPrivatePin(String inputPin) {
        if (inputPin == null) return false;
        String stored = getPrivatePin();
        if (stored.isEmpty()) return false;
        if (stored.equals(hashPin(inputPin))) {
            return true;
        }
        if (stored.equals(inputPin)) {
            setPrivatePin(inputPin); // upgrade to SHA-256
            return true;
        }
        return false;
    }

    public void addFavorite(long id) {
        java.util.Set<String> set = new java.util.HashSet<>(prefs.getStringSet(KEY_FAVORITES, new java.util.HashSet<>()));
        set.add(String.valueOf(id));
        prefs.edit().putStringSet(KEY_FAVORITES, set).apply();
    }

    public void removeFavorite(long id) {
        java.util.Set<String> set = new java.util.HashSet<>(prefs.getStringSet(KEY_FAVORITES, new java.util.HashSet<>()));
        set.remove(String.valueOf(id));
        prefs.edit().putStringSet(KEY_FAVORITES, set).apply();
    }

    public boolean isFavorite(long id) {
        java.util.Set<String> set = prefs.getStringSet(KEY_FAVORITES, java.util.Collections.emptySet());
        return set.contains(String.valueOf(id));
    }

    public boolean toggleFavorite(long id) {
        if (isFavorite(id)) {
            removeFavorite(id);
            return false;
        } else {
            addFavorite(id);
            return true;
        }
    }

    public boolean isSubtitleEnabled() {
        return prefs.getBoolean("subtitle_enabled", true);
    }

    public void setSubtitleEnabled(boolean enabled) {
        prefs.edit().putBoolean("subtitle_enabled", enabled).apply();
    }

    public int getThemeIndex() {
        return prefs.getInt(KEY_THEME, 0);
    }

    public void setThemeIndex(int index) {
        prefs.edit().putInt(KEY_THEME, index).apply();
    }

    public void savePosition(String path, long position) {
        if (path == null) return;
        prefs.edit().putLong(KEY_RESUME_PREFIX + path.hashCode(), position).apply();
    }

    public long getPosition(String path) {
        if (path == null) return 0;
        return prefs.getLong(KEY_RESUME_PREFIX + path.hashCode(), 0);
    }

    public void savePlaybackPosition(long id, long position) {
        prefs.edit().putLong(KEY_RESUME_PREFIX + id, position).apply();
    }

    public long getPlaybackPosition(long id) {
        return prefs.getLong(KEY_RESUME_PREFIX + id, 0);
    }

    public void savePlaybackPosition(String path, long id, long position) {
        SharedPreferences.Editor editor = prefs.edit();
        if (path != null) {
            editor.putLong(KEY_RESUME_PREFIX + path.hashCode(), position);
        }
        if (id > 0) {
            editor.putLong(KEY_RESUME_PREFIX + id, position);
        }
        editor.apply();
    }

    public long getSavedPosition(String path, long id) {
        long pos = 0;
        if (path != null) {
            pos = prefs.getLong(KEY_RESUME_PREFIX + path.hashCode(), 0);
        }
        if (pos <= 0 && id > 0) {
            pos = prefs.getLong(KEY_RESUME_PREFIX + id, 0);
        }
        return pos;
    }

    public void savePlayerVolume(int volume) {
        prefs.edit().putInt("pref_player_volume", volume).apply();
    }

    public int getPlayerVolume() {
        return prefs.getInt("pref_player_volume", -1);
    }

    public void savePlayerBrightness(float brightness) {
        prefs.edit().putFloat("pref_player_brightness", brightness).apply();
    }

    public float getPlayerBrightness() {
        return prefs.getFloat("pref_player_brightness", -1f);
    }

    public void setSortOrder(int order) {
        prefs.edit().putInt(KEY_SORT_ORDER, order).apply();
    }

    public int getSortOrder() {
        return prefs.getInt(KEY_SORT_ORDER, 0); // 0: Date Descending default
    }

    public void setFolderSortOrder(int order) {
        prefs.edit().putInt(KEY_FOLDER_SORT_ORDER, order).apply();
    }

    public int getFolderSortOrder() {
        return prefs.getInt(KEY_FOLDER_SORT_ORDER, 2); // 2: Name Ascending default
    }

    public void setFolderGridMode(boolean isGrid) {
        prefs.edit().putBoolean(KEY_FOLDER_GRID_MODE, isGrid).apply();
    }

    public boolean isFolderGridMode() {
        return prefs.getBoolean(KEY_FOLDER_GRID_MODE, true); // true: Grid default (matching screenshot)
    }

    public void setAspectRatio(int ratio) {
        prefs.edit().putInt(KEY_ASPECT_RATIO, ratio).apply();
    }

    public int getAspectRatio() {
        return prefs.getInt(KEY_ASPECT_RATIO, 0); // 0: Fit
    }

    public void setNightMode(boolean enabled) {
        prefs.edit().putBoolean(KEY_NIGHT_MODE, enabled).apply();
    }

    public boolean isNightMode() {
        return prefs.getBoolean(KEY_NIGHT_MODE, false);
    }

    public void setEqualizerEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_EQ_ENABLED, enabled).apply();
    }

    public boolean isEqualizerEnabled() {
        return prefs.getBoolean(KEY_EQ_ENABLED, false);
    }

    public void setEqualizerPreset(int preset) {
        prefs.edit().putInt(KEY_EQ_PRESET, preset).apply();
    }

    public int getEqualizerPreset() {
        return prefs.getInt(KEY_EQ_PRESET, 0);
    }

    public void setBassBoostStrength(int strength) {
        prefs.edit().putInt(KEY_BASS_BOOST, strength).apply();
    }

    public int getBassBoostStrength() {
        return prefs.getInt(KEY_BASS_BOOST, 0);
    }

    public void setVirtualizerStrength(int strength) {
        prefs.edit().putInt("virtualizer_strength", strength).apply();
    }

    public int getVirtualizerStrength() {
        return prefs.getInt("virtualizer_strength", 0);
    }

    public void setReverbPreset(int preset) {
        prefs.edit().putInt("reverb_preset", preset).apply();
    }

    public int getReverbPreset() {
        return prefs.getInt("reverb_preset", 0);
    }

    public void setEqualizerBands(int[] bands) {
        if (bands == null) return;
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < bands.length; i++) {
            sb.append(bands[i]);
            if (i < bands.length - 1) sb.append(",");
        }
        prefs.edit().putString("eq_custom_bands", sb.toString()).apply();
    }

    public int[] getEqualizerBands() {
        String saved = prefs.getString("eq_custom_bands", null);
        if (saved != null && !saved.isEmpty()) {
            String[] parts = saved.split(",");
            if (parts.length == 5) {
                int[] res = new int[5];
                try {
                    for (int i = 0; i < 5; i++) res[i] = Integer.parseInt(parts[i]);
                    return res;
                } catch (Exception ignored) {}
            }
        }
        return new int[]{1500, 1500, 1500, 1500, 1500};
    }

    public boolean isSoftwareDecoder() {
        return prefs.getBoolean("software_decoder", false);
    }

    public void setSoftwareDecoder(boolean sw) {
        prefs.edit().putBoolean("software_decoder", sw).apply();
    }

    public boolean isScreenshotButtonEnabled() {
        return prefs.getBoolean("screenshot_btn_enabled", true);
    }

    public void setScreenshotButtonEnabled(boolean enabled) {
        prefs.edit().putBoolean("screenshot_btn_enabled", enabled).apply();
    }

    public int getRepeatMode() {
        return prefs.getInt("player_repeat_mode", 0); // default: Sequence (stop after the last video)
    }

    public void setRepeatMode(int mode) {
        prefs.edit().putInt("player_repeat_mode", mode).apply();
    }

    public boolean isDirectRatioSwitchEnabled() {
        return prefs.getBoolean("direct_ratio_switch", false);
    }

    public void setDirectRatioSwitchEnabled(boolean enabled) {
        prefs.edit().putBoolean("direct_ratio_switch", enabled).apply();
    }

    public boolean isRememberRatioEnabled() {
        return prefs.getBoolean("remember_ratio", false);
    }

    public void setRememberRatioEnabled(boolean enabled) {
        prefs.edit().putBoolean("remember_ratio", enabled).apply();
    }

    // ------------------------------------------------------------------
    // Settings (Settings screen → used by PlayerActivity / MainActivity)
    // ------------------------------------------------------------------

    // Display
    public boolean isShowStatusBar() { return prefs.getBoolean("show_status_bar", false); }
    public void setShowStatusBar(boolean v) { prefs.edit().putBoolean("show_status_bar", v).apply(); }

    /** 0 = Auto rotate (system), 1 = Landscape, 2 = Portrait, 3 = Match video shape */
    public int getScreenOrientation() { return prefs.getInt("screen_orientation", 0); }
    public void setScreenOrientation(int v) { prefs.edit().putInt("screen_orientation", v).apply(); }

    // Playback
    public static final int RESUME_ASK = 0;
    public static final int RESUME_ALWAYS = 1;
    public static final int RESUME_NEVER = 2;
    public int getResumeMode() { return prefs.getInt("resume_mode", RESUME_ALWAYS); }
    public void setResumeMode(int v) { prefs.edit().putInt("resume_mode", v).apply(); }

    public boolean isAutoMiniplayer() { return prefs.getBoolean("auto_miniplayer", false); }
    public void setAutoMiniplayer(boolean v) { prefs.edit().putBoolean("auto_miniplayer", v).apply(); }

    public boolean isAutoPlayNext() { return prefs.getBoolean("auto_play_next", true); }
    public void setAutoPlayNext(boolean v) { prefs.edit().putBoolean("auto_play_next", v).apply(); }

    // Control
    public boolean isGestureBrightness() { return prefs.getBoolean("gesture_brightness", true); }
    public void setGestureBrightness(boolean v) { prefs.edit().putBoolean("gesture_brightness", v).apply(); }
    public boolean isGestureVolume() { return prefs.getBoolean("gesture_volume", true); }
    public void setGestureVolume(boolean v) { prefs.edit().putBoolean("gesture_volume", v).apply(); }
    public boolean isGestureSeek() { return prefs.getBoolean("gesture_seek", true); }
    public void setGestureSeek(boolean v) { prefs.edit().putBoolean("gesture_seek", v).apply(); }
    public boolean isGestureZoom() { return prefs.getBoolean("gesture_zoom", true); }
    public void setGestureZoom(boolean v) { prefs.edit().putBoolean("gesture_zoom", v).apply(); }

    /** Fast forward / rewind interval for buttons and double tap, in seconds. */
    public int getSeekIntervalSec() { return prefs.getInt("seek_interval_sec", 10); }
    public void setSeekIntervalSec(int v) { prefs.edit().putInt("seek_interval_sec", v).apply(); }

    public boolean isDoubleTapSeek() { return prefs.getBoolean("double_tap_seek", true); }
    public void setDoubleTapSeek(boolean v) { prefs.edit().putBoolean("double_tap_seek", v).apply(); }

    public boolean isLongPressSpeedUp() { return prefs.getBoolean("long_press_speedup", true); }
    public void setLongPressSpeedUp(boolean v) { prefs.edit().putBoolean("long_press_speedup", v).apply(); }
    public float getLongPressSpeed() { return prefs.getFloat("long_press_speed", 2.0f); }
    public void setLongPressSpeed(float v) { prefs.edit().putFloat("long_press_speed", v).apply(); }
    public boolean isLongPressVibration() { return prefs.getBoolean("long_press_vibration", true); }
    public void setLongPressVibration(boolean v) { prefs.edit().putBoolean("long_press_vibration", v).apply(); }

    // Memory
    public boolean isRememberBackgroundPlay() { return prefs.getBoolean("remember_bg_play", false); }
    public void setRememberBackgroundPlay(boolean v) { prefs.edit().putBoolean("remember_bg_play", v).apply(); }
    public boolean getSavedBackgroundPlay() { return prefs.getBoolean("saved_bg_play", false); }
    public void setSavedBackgroundPlay(boolean v) { prefs.edit().putBoolean("saved_bg_play", v).apply(); }

    public boolean isRememberSpeed() { return prefs.getBoolean("remember_speed", false); }
    public void setRememberSpeed(boolean v) { prefs.edit().putBoolean("remember_speed", v).apply(); }
    public float getSavedSpeed() { return prefs.getFloat("saved_speed", 1.0f); }
    public void setSavedSpeed(float v) { prefs.edit().putFloat("saved_speed", v).apply(); }

    public boolean isRememberBrightness() { return prefs.getBoolean("remember_brightness", true); }
    public void setRememberBrightness(boolean v) { prefs.edit().putBoolean("remember_brightness", v).apply(); }

    // Languages ("" = no preference). Stored as ISO 639 codes, e.g. "en", "ml".
    public String getPreferredAudioLanguage() { return prefs.getString("pref_audio_lang", ""); }
    public void setPreferredAudioLanguage(String v) { prefs.edit().putString("pref_audio_lang", v).apply(); }
    public String getPreferredSubtitleLanguage() { return prefs.getString("pref_sub_lang", ""); }
    public void setPreferredSubtitleLanguage(String v) { prefs.edit().putString("pref_sub_lang", v).apply(); }

    // Library
    public boolean isShowMusic() { return prefs.getBoolean("show_music", true); }
    public void setShowMusic(boolean v) { prefs.edit().putBoolean("show_music", v).apply(); }
    public boolean isShowHistory() { return prefs.getBoolean("show_history", true); }
    public void setShowHistory(boolean v) { prefs.edit().putBoolean("show_history", v).apply(); }

    /** Folders hidden from the scan list ("Hide from Scan List"). */
    public java.util.Set<String> getHiddenFolders() {
        return new java.util.HashSet<>(prefs.getStringSet("hidden_folders", new java.util.HashSet<>()));
    }
    public boolean isFolderHidden(String folderPath) {
        return folderPath != null && prefs.getStringSet("hidden_folders", java.util.Collections.emptySet()).contains(folderPath);
    }
    public void setFolderHidden(String folderPath, boolean hidden) {
        java.util.Set<String> set = getHiddenFolders();
        if (hidden) set.add(folderPath); else set.remove(folderPath);
        prefs.edit().putStringSet("hidden_folders", set).apply();
    }

    // Bookmarks: per-video list of "positionMs|name" entries, newest last.
    private String bookmarkKey(String path) { return "bookmarks_" + (path == null ? "" : path).hashCode(); }
    public java.util.List<String[]> getBookmarks(String path) {
        java.util.List<String[]> out = new java.util.ArrayList<>();
        String raw = prefs.getString(bookmarkKey(path), "");
        if (raw.isEmpty()) return out;
        for (String line : raw.split("\n")) {
            int bar = line.indexOf('|');
            if (bar > 0) out.add(new String[]{line.substring(0, bar), line.substring(bar + 1)});
        }
        return out;
    }
    public void setBookmarks(String path, java.util.List<String[]> marks) {
        StringBuilder sb = new StringBuilder();
        for (String[] m : marks) {
            if (sb.length() > 0) sb.append('\n');
            sb.append(m[0]).append('|').append(m[1].replace('\n', ' '));
        }
        prefs.edit().putString(bookmarkKey(path), sb.toString()).apply();
    }

    // ------------------------------------------------------------------
    // Visual enhancer, shuffle, speed extras
    // ------------------------------------------------------------------

    public int getEnhancerPreset() { return prefs.getInt("enhancer_preset", 0); }
    public void setEnhancerPreset(int v) { prefs.edit().putInt("enhancer_preset", v).apply(); }
    public boolean isEnhancerForAll() { return prefs.getBoolean("enhancer_for_all", false); }
    public void setEnhancerForAll(boolean v) { prefs.edit().putBoolean("enhancer_for_all", v).apply(); }

    public boolean isShuffle() { return prefs.getBoolean("player_shuffle", false); }
    public void setShuffle(boolean v) { prefs.edit().putBoolean("player_shuffle", v).apply(); }

    public boolean isSkipSilence() { return prefs.getBoolean("skip_silence", false); }
    public void setSkipSilence(boolean v) { prefs.edit().putBoolean("skip_silence", v).apply(); }

    // ------------------------------------------------------------------
    // Subtitle style
    // ------------------------------------------------------------------

    /** true: keep the style stored in the subtitle file; false: always use the user's style. */
    public boolean isSubtitleBuiltInStyle() { return prefs.getBoolean("sub_builtin_style", true); }
    public void setSubtitleBuiltInStyle(boolean v) { prefs.edit().putBoolean("sub_builtin_style", v).apply(); }

    public boolean isRememberSubtitleStyle() { return prefs.getBoolean("sub_remember_style", false); }
    public void setRememberSubtitleStyle(boolean v) { prefs.edit().putBoolean("sub_remember_style", v).apply(); }

    public int getSubtitleSize() { return prefs.getInt("sub_size", 100); }
    public void setSubtitleSize(int percent) { prefs.edit().putInt("sub_size", percent).apply(); }
    public int getSubtitlePosition() { return prefs.getInt("sub_position", 8); }
    public void setSubtitlePosition(int percent) { prefs.edit().putInt("sub_position", percent).apply(); }
    public int getSubtitleColor() { return prefs.getInt("sub_color", 0xFFFFFFFF); }
    public void setSubtitleColor(int color) { prefs.edit().putInt("sub_color", color).apply(); }
    public boolean isSubtitleBackground() { return prefs.getBoolean("sub_background", false); }
    public void setSubtitleBackground(boolean v) { prefs.edit().putBoolean("sub_background", v).apply(); }

    public void resetSubtitleStyle() {
        prefs.edit().remove("sub_size").remove("sub_position").remove("sub_color").remove("sub_background").apply();
    }

    // ------------------------------------------------------------------
    // Watch history (home screen)
    // ------------------------------------------------------------------

    public void markPlayed(String path) {
        if (path != null && !path.isEmpty()) {
            prefs.edit().putLong("last_played_" + path, System.currentTimeMillis()).apply();
        }
    }

    /** Time the video was last opened, or 0 if never. */
    public long getLastPlayed(String path) {
        return path == null ? 0 : prefs.getLong("last_played_" + path, 0);
    }

    // ------------------------------------------------------------------
    // "NEW" folders on the home screen
    // ------------------------------------------------------------------

    /** First run only: folders already on the phone are not new. */
    public void rememberExistingFolders(java.util.List<com.app.zevix.model.FolderItem> folders) {
        if (folders.isEmpty() || prefs.getBoolean("folders_remembered", false)) return;
        long now = System.currentTimeMillis() / 1000;
        SharedPreferences.Editor editor = prefs.edit();
        for (com.app.zevix.model.FolderItem folder : folders) {
            editor.putLong("folder_seen_" + folder.getFolderPath(), now);
        }
        editor.putBoolean("folders_remembered", true).apply();
    }

    public void markFolderSeen(String folderPath) {
        if (folderPath == null || folderPath.isEmpty()) return;
        prefs.edit().putLong("folder_seen_" + folderPath, System.currentTimeMillis() / 1000).apply();
    }

    /** New folder, or a folder that got videos since it was last opened. */
    public boolean isFolderNew(com.app.zevix.model.FolderItem folder) {
        if (folder.getFolderPath().isEmpty()) return false; // "Recent Added" isn't a real folder
        long seen = prefs.getLong("folder_seen_" + folder.getFolderPath(), -1);
        if (seen < 0) return true;
        for (com.app.zevix.model.VideoItem video : folder.getVideos()) {
            if (video.getDateAdded() > seen) return true; // both in seconds
        }
        return false;
    }
}
