package com.app.zevix.data;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import android.provider.MediaStore;

import com.app.zevix.model.VideoItem;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

public class TrashManager {

    public static class TrashItem {
        private final long id;
        private final String originalPath;
        private final String trashPath;
        private final String title;
        private final long duration;
        private final long size;
        private final long dateAdded;
        private final long trashedTimestamp;
        private final String originalUriString;

        public TrashItem(long id, String originalPath, String trashPath, String title,
                         long duration, long size, long dateAdded, long trashedTimestamp) {
            this(id, originalPath, trashPath, title, duration, size, dateAdded, trashedTimestamp, null);
        }

        public TrashItem(long id, String originalPath, String trashPath, String title,
                         long duration, long size, long dateAdded, long trashedTimestamp, String originalUriString) {
            this.id = id;
            this.originalPath = originalPath;
            this.trashPath = trashPath;
            this.title = title;
            this.duration = duration;
            this.size = size;
            this.dateAdded = dateAdded;
            this.trashedTimestamp = trashedTimestamp;
            this.originalUriString = originalUriString;
        }

        public long getId() { return id; }
        public String getOriginalPath() { return originalPath; }
        public String getTrashPath() { return trashPath; }
        public String getTitle() { return title; }
        public long getDuration() { return duration; }
        public long getSize() { return size; }
        public long getDateAdded() { return dateAdded; }
        public long getTrashedTimestamp() { return trashedTimestamp; }
        public String getOriginalUriString() { return originalUriString; }
        public Uri getOriginalUri() {
            return (originalUriString != null && !originalUriString.isEmpty()) ? Uri.parse(originalUriString) : null;
        }

        public int getDaysRemaining() {
            long elapsedMillis = System.currentTimeMillis() - trashedTimestamp;
            int daysPassed = (int) (elapsedMillis / (1000L * 60 * 60 * 24));
            return Math.max(0, 30 - daysPassed);
        }
    }

    private static final String PREF_NAME = "zevix_trash_pref";
    private static final String KEY_TRASH_ITEMS = "trash_items_json";
    private static TrashManager instance;
    private final Context context;
    private final SharedPreferences prefs;

    private TrashManager(Context context) {
        this.context = context.getApplicationContext();
        this.prefs = this.context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        // An older version kept a list of deleted files here and also deleted new files with the same name
        prefs.edit().remove("perm_deleted_paths_set").apply();
    }

    public static synchronized TrashManager getInstance(Context context) {
        if (instance == null) {
            instance = new TrashManager(context);
        }
        return instance;
    }

    public File getTrashDirectory() {
        File dir = new File(context.getExternalFilesDir(null), "trash");
        if (!dir.exists()) {
            dir.mkdirs();
        }
        File nomedia = new File(dir, ".nomedia");
        if (!nomedia.exists()) {
            try {
                nomedia.createNewFile();
            } catch (Exception ignored) {}
        }
        return dir;
    }

    public synchronized boolean isPathTrashed(String path) {
        if (path == null) return false;
        List<TrashItem> items = loadItemsInternal();
        for (TrashItem item : items) {
            if (path.equalsIgnoreCase(item.getOriginalPath())) {
                return true;
            }
        }
        return false;
    }

    /**
     * Completely and permanently deletes a file from the device without leaving traces.
     */
    public static boolean forceDeleteFile(Context context, File file, Uri uri) {
        if (file == null && uri == null) return true;
        boolean deleted = false;

        // 1. Direct file deletion
        if (file != null && file.exists()) {
            try {
                deleted = file.delete();
            } catch (Exception ignored) {}
        }

        // 2. ContentResolver deletion by URI
        if (uri != null) {
            try {
                int count = context.getContentResolver().delete(uri, null, null);
                if (count > 0) deleted = true;
            } catch (Exception ignored) {}
        }

        // 3. ContentResolver deletion by path in Video MediaStore
        if (file != null) {
            try {
                int count = context.getContentResolver().delete(
                        MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                        MediaStore.Video.Media.DATA + "=?",
                        new String[]{file.getAbsolutePath()}
                );
                if (count > 0) deleted = true;
            } catch (Exception ignored) {}

            // 4. Also delete from generic MediaStore.Files
            try {
                Uri filesUri = MediaStore.Files.getContentUri("external");
                int count = context.getContentResolver().delete(
                        filesUri,
                        MediaStore.Files.FileColumns.DATA + "=?",
                        new String[]{file.getAbsolutePath()}
                );
                if (count > 0) deleted = true;
            } catch (Exception ignored) {}
        }

        // 5. Let Android's library notice that the file is gone
        if (file != null) {
            try {
                android.media.MediaScannerConnection.scanFile(context.getApplicationContext(),
                        new String[]{file.getAbsolutePath()}, null, null);
            } catch (Exception ignored) {}
        }

        return file != null ? !file.exists() : deleted;
    }

    /** Deletes a video from the device for good. Returns true only if it is really gone. */
    public static boolean deleteForever(Context context, VideoItem video) {
        if (video == null) return false;
        File file = video.getPath() != null ? new File(video.getPath()) : null;
        if (file == null || !file.exists()) {
            // Opened from another app: there is only a content address
            if (video.getUri() == null) return false;
            try {
                return context.getContentResolver().delete(video.getUri(), null, null) > 0;
            } catch (Exception e) {
                return false;
            }
        }
        forceDeleteFile(context, file, video.getUri());
        return !file.exists();
    }

    /** Videos left from when deleting still used a trash folder. */
    public synchronized boolean hasItems() {
        return !loadItemsInternal().isEmpty();
    }

    /**
     * Checks all items in Trash and permanently deletes files that are older than 30 days.
     */
    public synchronized void cleanExpiredTrash() {
        long now = System.currentTimeMillis();
        long thirtyDaysMillis = 30L * 24 * 60 * 60 * 1000L;
        List<TrashItem> list = loadItemsInternal();
        List<TrashItem> expired = new ArrayList<>();
        for (TrashItem item : list) {
            if (now - item.getTrashedTimestamp() >= thirtyDaysMillis || item.getDaysRemaining() <= 0) {
                expired.add(item);
            }
        }
        for (TrashItem item : expired) {
            deletePermanently(item);
        }

        // Also clean up any orphan files in trash folder older than 30 days
        try {
            File trashDir = getTrashDirectory();
            File[] files = trashDir.listFiles();
            if (files != null) {
                for (File f : files) {
                    if (f.getName().equals(".nomedia")) continue;
                    if (now - f.lastModified() >= thirtyDaysMillis) {
                        forceDeleteFile(context, f, null);
                    }
                }
            }
        } catch (Exception ignored) {}
    }

    private List<TrashItem> loadItemsInternal() {
        List<TrashItem> list = new ArrayList<>();
        try {
            String jsonStr = prefs.getString(KEY_TRASH_ITEMS, "[]");
            JSONArray arr = new JSONArray(jsonStr);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject obj = arr.getJSONObject(i);
                list.add(new TrashItem(
                        obj.optLong("id"),
                        obj.optString("originalPath"),
                        obj.optString("trashPath"),
                        obj.optString("title"),
                        obj.optLong("duration"),
                        obj.optLong("size"),
                        obj.optLong("dateAdded"),
                        obj.optLong("trashedTimestamp"),
                        obj.optString("originalUri", null)
                ));
            }
        } catch (Exception ignored) {}
        return list;
    }

    public synchronized List<TrashItem> getTrashItems() {
        cleanExpiredTrash();
        return loadItemsInternal();
    }

    public synchronized boolean restoreItem(TrashItem item) {
        if (item == null) return false;
        File trashFile = new File(item.getTrashPath());
        if (!trashFile.exists()) {
            removeFromPreferences(item.getId());
            return false;
        }
        // Never over another file that has the same name by now
        File restored = PrivateVaultManager.freeName(new File(item.getOriginalPath()));
        if (!PrivateVaultManager.moveFile(context, trashFile, restored)) return false; // it stays in the trash
        removeFromPreferences(item.getId());
        android.media.MediaScannerConnection.scanFile(context, new String[]{restored.getAbsolutePath()}, null, null);
        return true;
    }

    /** Deletes the copy in the trash. A file that has the original name by now is another one and stays. */
    public synchronized void deletePermanently(TrashItem item) {
        if (item == null) return;
        if (item.getTrashPath() != null && !item.getTrashPath().isEmpty()
                && !forceDeleteFile(context, new File(item.getTrashPath()), null)) return;
        removeFromPreferences(item.getId());
    }

    public synchronized void emptyTrash() {
        List<TrashItem> items = loadItemsInternal();
        for (TrashItem item : items) {
            deletePermanently(item);
        }
        // Also wipe any physical files in trash directory
        try {
            File trashDir = getTrashDirectory();
            File[] files = trashDir.listFiles();
            if (files != null) {
                for (File f : files) {
                    if (!f.getName().equals(".nomedia")) {
                        forceDeleteFile(context, f, null);
                    }
                }
            }
        } catch (Exception ignored) {}

        prefs.edit().putString(KEY_TRASH_ITEMS, "[]").apply();
    }

    private void removeFromPreferences(long id) {
        try {
            String jsonStr = prefs.getString(KEY_TRASH_ITEMS, "[]");
            JSONArray arr = new JSONArray(jsonStr);
            JSONArray newArr = new JSONArray();
            for (int i = 0; i < arr.length(); i++) {
                JSONObject obj = arr.getJSONObject(i);
                if (obj.optLong("id") != id) {
                    newArr.put(obj);
                }
            }
            prefs.edit().putString(KEY_TRASH_ITEMS, newArr.toString()).apply();
        } catch (Exception ignored) {}
    }
}
