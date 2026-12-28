package com.app.zevix.ui;

import android.app.Notification;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.Bitmap;
import android.os.Build;
import android.os.IBinder;

import androidx.annotation.Nullable;
import androidx.annotation.OptIn;
import androidx.media3.common.Player;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.session.MediaSession;
import androidx.media3.ui.PlayerNotificationManager;

import com.app.zevix.R;

/** Keeps a video's sound playing, with a notification, while the player is out of sight. */
@OptIn(markerClass = UnstableApi.class)
public class PlaybackService extends Service {

    private static final int NOTIFICATION_ID = 42;
    private static final String CHANNEL_ID = "background_play";

    private static Player player;
    private static String title = "";
    private static PlaybackService running;

    private MediaSession session;
    private PlayerNotificationManager notifications;

    /** Call while the player is still on screen: Android does not let a hidden app start this. */
    static void start(Context context, Player activePlayer, String videoTitle) {
        player = activePlayer;
        title = videoTitle;
        try {
            context.startService(new Intent(context, PlaybackService.class));
        } catch (IllegalStateException ignored) {
            // Already hidden: the sound goes on for as long as Android allows
        }
    }

    static boolean isRunning() {
        return running != null;
    }

    static void setTitle(String videoTitle) {
        title = videoTitle;
        if (running != null && running.notifications != null) running.notifications.invalidate();
    }

    static void stop(Context context) {
        player = null;
        if (running != null) running.release(); // before the player itself goes away
        context.stopService(new Intent(context, PlaybackService.class));
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (player == null) {
            stopSelf();
            return START_NOT_STICKY;
        }
        if (notifications != null) return START_NOT_STICKY;
        running = this;
        session = new MediaSession.Builder(this, player).setId("background_play").build();
        notifications = new PlayerNotificationManager.Builder(this, NOTIFICATION_ID, CHANNEL_ID)
                .setChannelNameResourceId(R.string.background_play_channel)
                .setSmallIconResourceId(R.drawable.ic_play)
                .setMediaDescriptionAdapter(new PlayerNotificationManager.MediaDescriptionAdapter() {
                    @Override
                    public CharSequence getCurrentContentTitle(Player p) { return title; }

                    @Nullable
                    @Override
                    public PendingIntent createCurrentContentIntent(Player p) {
                        Intent open = getPackageManager().getLaunchIntentForPackage(getPackageName());
                        return open == null ? null : PendingIntent.getActivity(PlaybackService.this, 0, open,
                                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
                    }

                    @Nullable
                    @Override
                    public CharSequence getCurrentContentText(Player p) { return null; }

                    @Nullable
                    @Override
                    public Bitmap getCurrentLargeIcon(Player p, PlayerNotificationManager.BitmapCallback callback) { return null; }
                })
                .setNotificationListener(new PlayerNotificationManager.NotificationListener() {
                    @Override
                    public void onNotificationPosted(int id, Notification notification, boolean ongoing) {
                        if (!ongoing) return;
                        try {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                startForeground(id, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
                            } else {
                                startForeground(id, notification);
                            }
                        } catch (IllegalStateException ignored) {
                            // Android refused: keep the plain notification
                        }
                    }

                    @Override
                    public void onNotificationCancelled(int id, boolean dismissedByUser) {
                        stopSelf();
                    }
                })
                .build();
        notifications.setUseNextAction(false);
        notifications.setUsePreviousAction(false);
        notifications.setMediaSessionToken(session.getSessionCompatToken());
        notifications.setPlayer(player);
        return START_NOT_STICKY;
    }

    private void release() {
        if (notifications != null) {
            PlayerNotificationManager old = notifications;
            notifications = null;
            old.setPlayer(null);
        }
        if (session != null) {
            session.release();
            session = null;
        }
        if (running == this) running = null;
    }

    @Override
    public void onDestroy() {
        release();
        super.onDestroy();
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
