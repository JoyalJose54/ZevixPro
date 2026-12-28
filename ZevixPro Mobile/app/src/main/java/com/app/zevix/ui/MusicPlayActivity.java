package com.app.zevix.ui;

import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.media.audiofx.BassBoost;
import android.media.audiofx.Equalizer;
import android.os.Bundle;
import android.os.Handler;
import android.view.View;
import android.view.animation.LinearInterpolator;
import android.widget.ImageView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.PopupMenu;

import com.app.zevix.R;
import com.app.zevix.data.MusicPlayerManager;
import com.app.zevix.data.PlaybackPreferences;
import com.app.zevix.model.MusicItem;
import com.app.zevix.utils.FormatUtils;

import java.util.ArrayList;
import java.util.List;

public class MusicPlayActivity extends AppCompatActivity implements MusicPlayerManager.OnMusicStateChangeListener {

    private ImageView btnBack;
    private ImageView btnEqualizer;
    private ImageView btnMore;
    private ImageView ivDiscArt;
    private ImageView btnTimer;
    private TextView tvSongTitle;
    private TextView tvSongArtist;

    private TextView tvTimeCurrent;
    private SeekBar musicSeekBar;
    private TextView tvTimeTotal;

    private ImageView btnLoopMode;
    private ImageView btnPrevious;
    private ImageView btnPlayPause;
    private ImageView btnNext;
    private ImageView btnPlaylistQueue;

    private ImageView btnFb10;
    private TextView btnSpeed;
    private ImageView btnFf10;

    private MusicPlayerManager playerManager;
    private PlaybackPreferences preferences;
    private ObjectAnimator discAnimator;
    private boolean isUserSeeking = false;
    private final Handler sleepTimerHandler = new Handler();

    private Equalizer audioEqualizer;
    private BassBoost bassBoost;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_music_play);

        preferences = new PlaybackPreferences(this);
        playerManager = MusicPlayerManager.getInstance(this);

        initViews();
        setupDiscAnimation();
        setupListeners();
    }

    private void initViews() {
        btnBack = findViewById(R.id.btn_back);
        btnEqualizer = findViewById(R.id.btn_equalizer);
        btnMore = findViewById(R.id.btn_more);
        ivDiscArt = findViewById(R.id.iv_disc_art);
        btnTimer = findViewById(R.id.btn_timer);
        tvSongTitle = findViewById(R.id.tv_song_title);
        tvSongArtist = findViewById(R.id.tv_song_artist);

        tvTimeCurrent = findViewById(R.id.tv_time_current);
        musicSeekBar = findViewById(R.id.music_seek_bar);
        tvTimeTotal = findViewById(R.id.tv_time_total);

        btnLoopMode = findViewById(R.id.btn_loop_mode);
        btnPrevious = findViewById(R.id.btn_previous);
        btnPlayPause = findViewById(R.id.btn_play_pause);
        btnNext = findViewById(R.id.btn_next);
        btnPlaylistQueue = findViewById(R.id.btn_playlist_queue);

        btnFb10 = findViewById(R.id.btn_fb10);
        btnSpeed = findViewById(R.id.btn_speed);
        btnFf10 = findViewById(R.id.btn_ff10);

        tvSongTitle.setSelected(true);
        updateLoopModeIcon(playerManager.getLoopMode());
        btnSpeed.setText(String.format(java.util.Locale.US, "%.1fX", playerManager.getSpeed()));
    }

    private void setupDiscAnimation() {
        discAnimator = ObjectAnimator.ofFloat(ivDiscArt, "rotation", 0f, 360f);
        discAnimator.setDuration(12000);
        discAnimator.setInterpolator(new LinearInterpolator());
        discAnimator.setRepeatCount(ValueAnimator.INFINITE);
        discAnimator.setRepeatMode(ValueAnimator.RESTART);
    }

    private void setupListeners() {
        btnBack.setOnClickListener(v -> finish());
        btnEqualizer.setOnClickListener(v -> startActivity(new android.content.Intent(this, EqualizerActivity.class)));
        btnMore.setOnClickListener(this::showMoreMenu);
        btnTimer.setOnClickListener(v -> showSleepTimerDialog());

        btnPlayPause.setOnClickListener(v -> playerManager.togglePlayPause());
        btnPrevious.setOnClickListener(v -> playerManager.playPrev());
        btnNext.setOnClickListener(v -> playerManager.playNext());

        btnFb10.setOnClickListener(v -> playerManager.seekBy(-10000));
        btnFf10.setOnClickListener(v -> playerManager.seekBy(10000));
        btnSpeed.setOnClickListener(v -> showSpeedDialog());

        btnLoopMode.setOnClickListener(v -> {
            int newMode = playerManager.cycleLoopMode();
            updateLoopModeIcon(newMode);
            String modeName = newMode == MusicPlayerManager.LOOP_ALL ? "Repeat All" :
                    (newMode == MusicPlayerManager.LOOP_ONE ? "Repeat Current" : "Shuffle");
            Toast.makeText(this, modeName, Toast.LENGTH_SHORT).show();
        });

        btnPlaylistQueue.setOnClickListener(v -> showQueueDialog());

        musicSeekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser && playerManager.getDuration() > 0) {
                    long target = (playerManager.getDuration() * progress) / 1000;
                    tvTimeCurrent.setText(FormatUtils.formatDuration(target));
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
                isUserSeeking = true;
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
                if (playerManager.getDuration() > 0) {
                    long target = (playerManager.getDuration() * seekBar.getProgress()) / 1000;
                    playerManager.seekTo(target);
                }
                isUserSeeking = false;
            }
        });
    }

    private void updateLoopModeIcon(int mode) {
        if (mode == MusicPlayerManager.LOOP_ONE) {
            btnLoopMode.setImageResource(R.drawable.ic_repeat_repeat);
        } else if (mode == MusicPlayerManager.LOOP_SHUFFLE) {
            btnLoopMode.setImageResource(R.drawable.ic_repeat_shuffle);
        } else {
            btnLoopMode.setImageResource(R.drawable.ic_repeat_order);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        playerManager.addListener(this);
        initEqualizer();
    }

    @Override
    protected void onPause() {
        super.onPause();
        playerManager.removeListener(this);
    }

    @Override
    public void onSongChanged(MusicItem item) {
        if (item == null) return;
        tvSongTitle.setText(item.getTitle());
        tvSongArtist.setText(item.getArtist());
        tvTimeTotal.setText(FormatUtils.formatDuration(item.getDuration()));
    }

    @Override
    public void onPlaybackStateChanged(boolean isPlaying) {
        btnPlayPause.setImageResource(isPlaying ? R.drawable.ic_pause : R.drawable.ic_play);
        if (isPlaying) {
            if (discAnimator.isPaused()) {
                discAnimator.resume();
            } else if (!discAnimator.isStarted()) {
                discAnimator.start();
            }
        } else {
            discAnimator.pause();
        }
    }

    @Override
    public void onProgressUpdate(long currentPos, long duration) {
        if (isUserSeeking) return;
        tvTimeCurrent.setText(FormatUtils.formatDuration(currentPos));
        if (duration > 0) {
            tvTimeTotal.setText(FormatUtils.formatDuration(duration));
            int progress = (int) ((currentPos * 1000) / duration);
            musicSeekBar.setProgress(progress);
        }
    }

    private void showSpeedDialog() {
        String[] speeds = new String[]{"0.5x", "0.75x", "1.0x (Normal)", "1.25x", "1.5x", "2.0x"};
        float[] speedValues = new float[]{0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f};

        int selected = 2;
        for (int i = 0; i < speedValues.length; i++) {
            if (Math.abs(speedValues[i] - playerManager.getSpeed()) < 0.05f) {
                selected = i;
                break;
            }
        }

        new AlertDialog.Builder(this, R.style.Theme_ZevixPro_Dialog)
                .setTitle("Playback Speed")
                .setSingleChoiceItems(speeds, selected, (dialog, which) -> {
                    playerManager.setSpeed(speedValues[which]);
                    btnSpeed.setText(String.format(java.util.Locale.US, "%.2fX", speedValues[which]).replace(".00", ""));
                    dialog.dismiss();
                })
                .show();
    }

    private void showSleepTimerDialog() {
        String[] options = new String[]{"Turn Off", "15 Minutes", "30 Minutes", "60 Minutes"};
        new AlertDialog.Builder(this, R.style.Theme_ZevixPro_Dialog)
                .setTitle("Sleep Timer")
                .setItems(options, (dialog, which) -> {
                    sleepTimerHandler.removeCallbacksAndMessages(null);
                    if (which == 0) {
                        Toast.makeText(this, "Sleep timer turned off", Toast.LENGTH_SHORT).show();
                    } else if (which == 1) {
                        sleepTimerHandler.postDelayed(() -> playerManager.stop(), 15 * 60 * 1000);
                        Toast.makeText(this, "Music will stop in 15 minutes", Toast.LENGTH_SHORT).show();
                    } else if (which == 2) {
                        sleepTimerHandler.postDelayed(() -> playerManager.stop(), 30 * 60 * 1000);
                        Toast.makeText(this, "Music will stop in 30 minutes", Toast.LENGTH_SHORT).show();
                    } else if (which == 3) {
                        sleepTimerHandler.postDelayed(() -> playerManager.stop(), 60 * 60 * 1000);
                        Toast.makeText(this, "Music will stop in 60 minutes", Toast.LENGTH_SHORT).show();
                    }
                })
                .show();
    }

    private void showQueueDialog() {
        List<MusicItem> queue = playerManager.getPlayQueue();
        if (queue.isEmpty()) return;

        String[] titles = new String[queue.size()];
        int selectedIndex = 0;
        MusicItem current = playerManager.getCurrentSong();

        for (int i = 0; i < queue.size(); i++) {
            titles[i] = (i + 1) + ". " + queue.get(i).getTitle();
            if (current != null && queue.get(i).getId() == current.getId()) {
                selectedIndex = i;
            }
        }

        new AlertDialog.Builder(this, R.style.Theme_ZevixPro_Dialog)
                .setTitle("Now Playing Queue (" + queue.size() + ")")
                .setSingleChoiceItems(titles, selectedIndex, (dialog, which) -> {
                    dialog.dismiss();
                    playerManager.playSong(queue, which);
                })
                .setNegativeButton("Close", null)
                .show();
    }

    private void showMoreMenu(View anchor) {
        PopupMenu popup = new PopupMenu(this, anchor);
        popup.getMenu().add(0, 1, 0, "Sleep Timer");
        popup.getMenu().add(0, 2, 1, "Track Properties");
        popup.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == 1) {
                showSleepTimerDialog();
                return true;
            } else if (item.getItemId() == 2) {
                MusicItem song = playerManager.getCurrentSong();
                if (song != null) {
                    Toast.makeText(this, song.getTitle() + "\nArtist: " + song.getArtist() + "\nAlbum: " + song.getAlbum() + "\nSize: " + FormatUtils.formatFileSize(song.getSize()), Toast.LENGTH_LONG).show();
                }
                return true;
            }
            return false;
        });
        popup.show();
    }

    private void initEqualizer() {
        try {
            int audioSessionId = playerManager.getAudioSessionId();
            if (audioSessionId != 0) {
                if (audioEqualizer != null) audioEqualizer.release();
                if (bassBoost != null) bassBoost.release();

                audioEqualizer = new Equalizer(0, audioSessionId);
                bassBoost = new BassBoost(0, audioSessionId);

                boolean eqEnabled = preferences.isEqualizerEnabled();
                audioEqualizer.setEnabled(eqEnabled);
                bassBoost.setEnabled(eqEnabled);

                int[] bands = preferences.getEqualizerBands();
                short[] range = audioEqualizer.getBandLevelRange();
                if (bands.length == audioEqualizer.getNumberOfBands()) {
                    for (short b = 0; b < bands.length; b++) {
                        audioEqualizer.setBandLevel(b, (short) (range[0] + bands[b] / 3000f * (range[1] - range[0])));
                    }
                }

                int strength = preferences.getBassBoostStrength();
                if (bassBoost.getStrengthSupported()) {
                    bassBoost.setStrength((short) strength);
                }
            }
        } catch (Exception ignored) {}
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (discAnimator != null) discAnimator.cancel();
        if (audioEqualizer != null) audioEqualizer.release();
        if (bassBoost != null) bassBoost.release();
        sleepTimerHandler.removeCallbacksAndMessages(null);
    }
}

