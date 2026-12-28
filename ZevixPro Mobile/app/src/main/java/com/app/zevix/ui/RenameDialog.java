package com.app.zevix.ui;

import android.app.Activity;
import android.content.Context;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import com.app.zevix.R;
import com.app.zevix.data.FileRenamer;
import com.app.zevix.utils.PermissionHelper;

import java.io.File;

/** Asks for a new name, renames in the background and tells the user what happened. */
class RenameDialog {

    interface Action {
        File rename(Context context, String newName) throws FileRenamer.RenameException;
    }

    static void show(Activity activity, String title, String currentName, Action action, Runnable onRenamed) {
        if (!PermissionHelper.hasFullStorageAccess(activity)) {
            PermissionHelper.showFullStorageAccessDialog(activity, null);
            return;
        }
        EditText input = new EditText(activity);
        input.setSingleLine(true);
        input.setText(currentName);
        input.setSelectAllOnFocus(true);
        input.requestFocus();
        FrameLayout box = new FrameLayout(activity);
        int side = Math.round(20 * activity.getResources().getDisplayMetrics().density);
        box.setPadding(side, side / 2, side, 0);
        box.addView(input);

        AlertDialog dialog = new AlertDialog.Builder(activity, R.style.Theme_ZevixPro_Dialog)
                .setTitle(title)
                .setView(box)
                .setPositiveButton("Rename", (d, which) -> run(activity, input.getText().toString(), action, onRenamed))
                .setNegativeButton("Cancel", null)
                .create();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
        }
        dialog.show();
    }

    private static void run(Activity activity, String newName, Action action, Runnable onRenamed) {
        Context app = activity.getApplicationContext();
        new Thread(() -> {
            String message;
            boolean renamed = false;
            try {
                message = "Renamed to " + action.rename(app, newName).getName();
                renamed = true;
            } catch (FileRenamer.RenameException e) {
                message = e.getMessage();
            }
            String text = message;
            boolean ok = renamed;
            activity.runOnUiThread(() -> {
                Toast.makeText(app, text, Toast.LENGTH_SHORT).show();
                if (ok && !activity.isDestroyed()) onRenamed.run();
            });
        }).start();
    }
}
