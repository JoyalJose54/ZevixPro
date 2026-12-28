package com.app.zevix.data;

import android.content.Context;
import android.content.SharedPreferences;
import android.media.MediaMetadataRetriever;
import android.net.Uri;

import com.app.zevix.model.VideoItem;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.List;

public class PrivateVaultManager {

    private static final String VAULT_DIR_NAME = ".ZevixVault";
    private static final String LEGACY_VAULT_DIR_NAME = ".PrivateVault";

    public static File getVaultDir(Context context) {
        File dir = new File(context.getExternalFilesDir(null), VAULT_DIR_NAME);
        if (!dir.exists()) {
            File legacy = new File(context.getExternalFilesDir(null), LEGACY_VAULT_DIR_NAME);
            if (legacy.exists()) {
                legacy.renameTo(dir);
            } else {
                dir.mkdirs();
            }
        }
        File nomedia = new File(dir, ".nomedia");
        if (!nomedia.exists()) {
            try {
                nomedia.createNewFile();
            } catch (Exception ignored) {}
        }
        return dir;
    }

    /** True for anything in this app's own storage, such as private videos and their thumbnails. */
    public static boolean isAppFile(Context context, String path) {
        if (path == null) return false;
        try {
            String file = new File(path).getCanonicalPath();
            List<File> own = new ArrayList<>(java.util.Arrays.asList(context.getExternalFilesDirs(null)));
            own.add(new File(context.getApplicationInfo().dataDir));
            for (File dir : own) {
                if (dir != null && file.startsWith(dir.getCanonicalPath() + File.separator)) return true;
            }
            return false;
        } catch (java.io.IOException e) {
            return true;
        }
    }

    /** Private videos can only be shared through an address that opens this one file. */
    public static Uri shareUri(Context context, VideoItem video) {
        return androidx.core.content.FileProvider.getUriForFile(context, context.getPackageName() + ".files",
                new File(video.getPath()));
    }

    /** Copies a video picked in another app. Its name comes from that app, so only the last part is used. */
    public static boolean importVideo(Context context, Uri uri, String name) {
        File dest = freeName(new File(getVaultDir(context), visibleName(name)));
        try (java.io.InputStream in = context.getContentResolver().openInputStream(uri);
             FileOutputStream out = new FileOutputStream(dest)) {
            if (in == null) throw new java.io.IOException("no data");
            byte[] buf = new byte[64 * 1024];
            int len;
            while ((len = in.read(buf)) > 0) {
                out.write(buf, 0, len);
            }
            return true;
        } catch (Exception e) {
            dest.delete(); // half a video
            return false;
        }
    }

    /** A plain file name: no folders in it, and not hidden, or the private folder would not list it. */
    private static String visibleName(String name) {
        String plain = name.substring(Math.max(name.lastIndexOf('/'), name.lastIndexOf('\\')) + 1)
                .replaceAll("[\\x00-\\x1f:*?\"<>|]", "_").replaceFirst("^\\.+", "").trim();
        return plain.isEmpty() ? "Private_" + System.currentTimeMillis() + ".mp4" : plain;
    }

    public static boolean moveToVault(Context context, VideoItem video) {
        if (video == null || video.getPath() == null) return false;
        try {
            File src = new File(video.getPath());
            if (!src.exists()) return false;

            File vaultDir = getVaultDir(context);
            File dest = freeName(new File(vaultDir, visibleName(src.getName())));
            originals(context).edit().putString(dest.getName(), src.getAbsolutePath()).commit();
            boolean moved = moveFile(context, src, dest);
            if (moved && src.exists()) {
                dest.delete(); // the public copy could not be removed, so nothing was hidden
                moved = false;
            }
            if (!moved) {
                originals(context).edit().remove(dest.getName()).apply();
                return false;
            }
            android.media.MediaScannerConnection.scanFile(context, new String[]{src.getAbsolutePath()}, null, null);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /** Videos locked from this folder go back to it under its new name. */
    static void folderRenamed(Context context, File from, File to) {
        String prefix = from.getAbsolutePath() + File.separator;
        SharedPreferences.Editor editor = originals(context).edit();
        for (java.util.Map.Entry<String, ?> entry : originals(context).getAll().entrySet()) {
            String path = String.valueOf(entry.getValue());
            if (path.startsWith(prefix)) {
                editor.putString(entry.getKey(), to.getAbsolutePath() + File.separator + path.substring(prefix.length()));
            }
        }
        editor.apply();
    }

    /** Remembers where each private video came from: name in the private folder → original path. */
    private static SharedPreferences originals(Context context) {
        return context.getSharedPreferences("zevix_vault_originals", Context.MODE_PRIVATE);
    }

    /** "name.mp4", or "name (1).mp4" when that name is already taken. */
    static File freeName(File wanted) {
        String name = wanted.getName();
        int dot = name.lastIndexOf('.');
        String base = dot > 0 ? name.substring(0, dot) : name;
        String ext = dot > 0 ? name.substring(dot) : "";
        File result = wanted;
        for (int i = 1; result.exists(); i++) {
            result = new File(wanted.getParentFile(), base + " (" + i + ")" + ext);
        }
        return result;
    }

    static boolean moveFile(Context context, File src, File dest) {
        File dir = dest.getParentFile();
        if (dir == null || (!dir.isDirectory() && !dir.mkdirs())) return false;
        try {
            if (src.renameTo(dest)) return true;
        } catch (Exception ignored) {}

        // Another storage volume, such as an SD card: copy, check, then remove the private copy
        long modified = src.lastModified();
        try (FileInputStream in = new FileInputStream(src);
             FileOutputStream out = new FileOutputStream(dest)) {
            byte[] buf = new byte[64 * 1024];
            int len;
            while ((len = in.read(buf)) > 0) {
                out.write(buf, 0, len);
            }
        } catch (Exception e) {
            dest.delete();
            return false;
        }
        if (dest.length() != src.length()) {
            dest.delete();
            return false;
        }
        dest.setLastModified(modified);
        TrashManager.forceDeleteFile(context, src, null);
        return true;
    }

    public static List<VideoItem> getVaultVideos(Context context) {
        List<VideoItem> list = new ArrayList<>();
        File vaultDir = getVaultDir(context);
        File[] files = vaultDir.listFiles();
        if (files == null) return list;

        MediaMetadataRetriever retriever = new MediaMetadataRetriever();
        for (File file : files) {
            if (file.isDirectory() || file.getName().startsWith(".")) continue;
            String name = file.getName();
            long size = file.length();
            long date = file.lastModified() / 1000;
            long duration = 0;
            int width = 0;
            int height = 0;

            try {
                retriever.setDataSource(file.getAbsolutePath());
                String durStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);
                if (durStr != null) duration = Long.parseLong(durStr);
                String wStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH);
                if (wStr != null) width = Integer.parseInt(wStr);
                String hStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT);
                if (hStr != null) height = Integer.parseInt(hStr);
            } catch (Exception ignored) {}

            Uri uri = Uri.fromFile(file);
            list.add(new VideoItem(file.hashCode(), name, name, file.getAbsolutePath(), uri,
                    duration, size, date, width, height, "Private Vault", vaultDir.getAbsolutePath()));
        }
        try {
            retriever.release();
        } catch (Exception ignored) {}

        return list;
    }

    /**
     * Moves a video back to the folder it was locked from. Videos without a known folder
     * (imported ones, or locked by an older version) go to Movies.
     * Returns the restored file, or null if it could not be moved.
     */
    public static File restoreFromVault(Context context, VideoItem video) {
        if (video == null || video.getPath() == null) return null;
        try {
            File src = new File(video.getPath());
            if (!src.exists()) return null;

            File dest = null;
            String original = originals(context).getString(src.getName(), null);
            if (original != null) {
                dest = freeName(new File(original));
                if (!moveFile(context, src, dest)) dest = null; // for example the SD card was taken out
            }
            if (dest == null) {
                File movies = android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_MOVIES);
                dest = freeName(new File(movies, original != null ? new File(original).getName() : src.getName()));
                if (!moveFile(context, src, dest)) return null;
            }
            originals(context).edit().remove(src.getName()).apply();
            android.media.MediaScannerConnection.scanFile(context, new String[]{dest.getAbsolutePath()}, null, null);
            return dest;
        } catch (Exception e) {
            return null;
        }
    }

    public static boolean deleteFromVault(Context context, VideoItem video) {
        if (video == null || video.getPath() == null) return false;
        try {
            File src = new File(video.getPath());
            boolean deleted = TrashManager.forceDeleteFile(context, src, video.getUri());
            if (deleted) originals(context).edit().remove(src.getName()).apply();
            return deleted;
        } catch (Exception e) {
            return false;
        }
    }
}

