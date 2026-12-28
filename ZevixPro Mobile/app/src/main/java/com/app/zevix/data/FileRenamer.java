package com.app.zevix.data;

import android.content.ContentValues;
import android.content.Context;
import android.media.MediaScannerConnection;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;

import com.app.zevix.model.VideoItem;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/** Renames videos and folders on the phone. Call it off the main thread. */
public class FileRenamer {

    /** Thrown with a message that can be shown to the user. */
    public static class RenameException extends Exception {
        RenameException(String message) { super(message); }
    }

    /** Renames a video and keeps its extension. Its position and bookmarks move with it. */
    public static File renameVideo(Context context, VideoItem video, String newName) throws RenameException {
        File src = new File(video.getPath());
        String fileName = src.getName();
        int dot = fileName.lastIndexOf('.');
        String extension = dot > 0 ? fileName.substring(dot) : "";
        String name = newName.trim();
        if (!extension.isEmpty() && name.length() > extension.length()
                && name.regionMatches(true, name.length() - extension.length(), extension, 0, extension.length())) {
            name = name.substring(0, name.length() - extension.length()).trim(); // typed with its extension
        }
        File dest = new File(src.getParentFile(), check(name, extension));
        rename(context, src, dest);
        return dest;
    }

    /** Renames a folder. Everything inside it, and videos locked from it, follow the new name. */
    public static File renameFolder(Context context, String folderPath, String newName) throws RenameException {
        File src = new File(folderPath);
        if (isSystemFolder(src)) {
            throw new RenameException("Your phone needs this folder, so it can't be renamed");
        }
        File dest = new File(src.getParentFile(), check(newName.trim(), ""));
        rename(context, src, dest);
        PrivateVaultManager.folderRenamed(context, src, dest);
        new PlaybackPreferences(context).markFolderSeen(dest.getAbsolutePath());
        return dest;
    }

    private static String check(String name, String extension) throws RenameException {
        if (name.isEmpty()) throw new RenameException("Type a name first");
        if (name.startsWith(".")) throw new RenameException("A name can't start with a dot");
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            if (c < 32 || "\\/:*?\"<>|".indexOf(c) >= 0) {
                throw new RenameException("A name can't contain \\ / : * ? \" < > |");
            }
        }
        if ((name + extension).getBytes(StandardCharsets.UTF_8).length > 255) {
            throw new RenameException("This name is too long");
        }
        return name + extension;
    }

    /** The storage itself, and the folders Android creates in it, such as DCIM and Movies. */
    private static boolean isSystemFolder(File folder) {
        String path = folder.getAbsolutePath();
        File parent = folder.getParentFile();
        if (parent == null || isStorageRoot(folder)) return true;
        if (path.contains("/Android/")) return true;
        if (!isStorageRoot(parent)) return false;
        List<String> names = new ArrayList<>(Arrays.asList(Environment.DIRECTORY_DCIM, Environment.DIRECTORY_MOVIES,
                Environment.DIRECTORY_PICTURES, Environment.DIRECTORY_DOWNLOADS, Environment.DIRECTORY_MUSIC,
                Environment.DIRECTORY_DOCUMENTS, Environment.DIRECTORY_PODCASTS, Environment.DIRECTORY_RINGTONES,
                Environment.DIRECTORY_ALARMS, Environment.DIRECTORY_NOTIFICATIONS, "Audiobooks", "Recordings", "Android"));
        for (String name : names) if (name.equalsIgnoreCase(folder.getName())) return true;
        return false;
    }

    private static boolean isStorageRoot(File folder) {
        return folder.equals(Environment.getExternalStorageDirectory())
                || folder.getAbsolutePath().matches("/storage/[^/]+");
    }

    private static void rename(Context context, File src, File dest) throws RenameException {
        if (!src.exists()) throw new RenameException("It is no longer on this phone");
        if (dest.equals(src)) return;
        // Storage ignores upper and lower case, so "Trip" to "trip" finds itself
        if (dest.exists() && !dest.getAbsolutePath().equalsIgnoreCase(src.getAbsolutePath())) {
            throw new RenameException("That name is already used in this folder");
        }
        List<String> oldPaths = new ArrayList<>();
        listFiles(src, oldPaths);
        if (!src.renameTo(dest)) throw new RenameException("Could not rename. The file may be in use or on a read-only card");

        PlaybackPreferences preferences = new PlaybackPreferences(context);
        List<String> changed = new ArrayList<>();
        for (String oldPath : oldPaths) {
            String newPath = dest.getAbsolutePath() + oldPath.substring(src.getAbsolutePath().length());
            preferences.moveVideoData(oldPath, newPath);
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) keepLibraryEntry(context, oldPath, newPath);
            changed.add(newPath);
            changed.add(oldPath);
        }
        refreshLibrary(context, changed);
    }

    private static void listFiles(File file, List<String> out) {
        File[] children = file.isDirectory() ? file.listFiles() : null;
        if (children == null) {
            if (!file.isDirectory()) out.add(file.getAbsolutePath());
            return;
        }
        for (File child : children) listFiles(child, out);
    }

    /** Older Android would list the file as a new one, and playlists would lose it. */
    private static void keepLibraryEntry(Context context, String oldPath, String newPath) {
        try {
            ContentValues values = new ContentValues();
            values.put(MediaStore.MediaColumns.DATA, newPath);
            values.put(MediaStore.MediaColumns.DISPLAY_NAME, new File(newPath).getName());
            context.getContentResolver().update(MediaStore.Files.getContentUri("external"), values,
                    MediaStore.MediaColumns.DATA + "=?", new String[]{oldPath});
        } catch (Exception ignored) {
            // The scan below still finds it
        }
    }

    private static void refreshLibrary(Context context, List<String> paths) {
        if (paths.isEmpty()) return;
        CountDownLatch done = new CountDownLatch(paths.size());
        MediaScannerConnection.scanFile(context, paths.toArray(new String[0]), null, (path, uri) -> done.countDown());
        try {
            done.await(5, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
