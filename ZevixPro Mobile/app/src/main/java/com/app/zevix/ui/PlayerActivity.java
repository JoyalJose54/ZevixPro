package com.app.zevix.ui;

import android.app.Dialog;
import android.app.PictureInPictureParams;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.view.Gravity;
import android.view.animation.Animation;
import android.widget.FrameLayout;
import android.widget.ScrollView;
import android.util.TypedValue;
import android.media.AudioManager;
import android.media.MediaMetadataRetriever;
import android.media.audiofx.BassBoost;
import android.media.audiofx.Equalizer;
import android.media.audiofx.PresetReverb;
import android.media.audiofx.Virtualizer;
import com.app.zevix.widget.EqualizerView;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.util.DisplayMetrics;
import android.util.LruCache;
import android.util.Rational;
import android.view.GestureDetector;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.TextureView;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.view.animation.AnimationUtils;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.CheckBox;
import android.widget.HorizontalScrollView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.PopupMenu;
import androidx.appcompat.widget.SwitchCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.media3.common.MediaItem;
import androidx.media3.common.PlaybackParameters;
import androidx.media3.common.Player;
import androidx.media3.common.TrackSelectionOverride;
import androidx.media3.common.Tracks;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.DefaultRenderersFactory;
import androidx.media3.exoplayer.mediacodec.MediaCodecInfo;
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector;
import androidx.media3.exoplayer.mediacodec.MediaCodecUtil;
import android.media.audiofx.LoudnessEnhancer;
import androidx.media3.ui.AspectRatioFrameLayout;
import androidx.media3.ui.PlayerView;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.app.zevix.R;
import com.app.zevix.data.PlaybackPreferences;
import com.app.zevix.data.TrashManager;
import com.app.zevix.model.VideoItem;
import com.app.zevix.utils.FormatUtils;
import com.app.zevix.utils.VisualEnhancer;
import com.bumptech.glide.Glide;
import com.google.android.material.bottomsheet.BottomSheetDialog;

import android.view.LayoutInflater;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;

public class PlayerActivity extends AppCompatActivity {

    private static final String EXTRA_VIDEO = "extra_video";
    /** Start with background play switched on. */
    public static final String EXTRA_BACKGROUND_PLAY = "extra_background_play";

    // Lists are handed over in memory: Android limits what an Intent can carry to about 1 MB,
    // which a folder with a thousand videos exceeds.
    private static List<VideoItem> nextPlaylist;
    private static int nextIndex;

    public static Intent createIntent(Context context, List<VideoItem> videos, int index) {
        Intent intent = new Intent(context, PlayerActivity.class);
        nextPlaylist = new ArrayList<>(videos);
        nextIndex = index;
        if (index >= 0 && index < videos.size()) {
            intent.putExtra(EXTRA_VIDEO, videos.get(index)); // enough to continue if Android restarts the app
        }
        return intent;
    }

    // Player engine & View
    private ExoPlayer player;
    private PlayerView playerView;
    private PlaybackPreferences preferences;
    private AudioManager audioManager;

    // UI overlays & Containers
    private View nightModeMask;
    private View appVideoBox;
    private View appVideoTopBox;
    private View llBottomBar;
    private ImageView appVideoLockedLeft;
    private ImageView appVideoLockedRight;

    // Top Bar Views
    private ImageView appVideoFinish;
    private TextView appVideoTitle;
    private ImageView ivAudioTrack;
    private ImageView visualBoostBtn;
    private ImageView subtitleBtn;
    private ImageView appVideoList;
    private ImageView appVideoMenu;

    // Quick Tools Bar Views
    private View containerNightMode;
    private ImageView nightMode;
    private View containerAbRepeat;
    private ImageView abRepeat;
    private View pipModeLayout;
    private ImageView pipMode;
    private View equalizerLayout;
    private ImageView equalizer;
    private View containerMirror;
    private ImageView ivMirror;
    private View containerRotate;
    private ImageView rotation;
    private View containerMute;
    private ImageView mute;
    private View containerAudioMode;
    private ImageView audioMode;
    private View containerSpeed;
    private TextView speedText;
    private HorizontalScrollView containerScroll;
    private View more;
    private View layoutExtraTools;
    private ImageView ivMoreExpand;
    private View speed2xLayout;

    // Gestures and Scale
    private boolean isLongPressSpeedBoost = false;
    private long lastScrubEndTime = 0;
    private int currentRepeatMode = Player.REPEAT_MODE_ALL;

    // Floating Camera Button
    private View screenshotContainer;
    private ImageView screenshotBtn;

    // Subtitle View
    private TextView subtitleText;

    // Bottom Bar Views
    private View appVideoProcessPanl;
    private View bottomBar;
    private TextView appVideoCurrentTime;
    private TextView appVideoEndTime;
    private SeekBar appVideoSeekBar;

    private ImageView appVideoLock;
    private ImageView videoFb10;
    private ImageView videoPrevious;
    private ImageView appVideoPlay;
    private ImageView videoNext;
    private ImageView videoFf10;
    private ImageView appVideoScaleType;
    private View containerScaleType;
    private TextView tvScaleTypeText;
    private boolean isDirectRatioSwitchEnabled = false;

    // Authentic Gesture HUD Views
    private View soundProgressLayout;
    private ProgressBar soundProgress;
    private View brightnessProgressLayout;
    private ProgressBar brightnessProgress;
    private View appVideoFastForwardBox;
    private TextView appVideoFastForwardAll;
    private TextView appVideoFastForward;

    // Thumbnail Scrubbing Bubble HUD (Matching original Zevix)
    private View thumbLayoutRoot;
    private View thumbLayout;
    private ImageView thumbImageView;
    private TextView textProgress;
    private View arrowDown;
    private MediaMetadataRetriever thumbRetriever;
    private String currentRetrieverVideoKey = null;
    private volatile long latestThumbTargetTimeMs = -1;
    private volatile boolean previewActive = false;
    private final java.util.concurrent.atomic.AtomicBoolean thumbWorkerBusy =
            new java.util.concurrent.atomic.AtomicBoolean(false);
    private volatile long exactDecodeMs = 0; // how long an exact frame took to decode for this video
    private final java.util.concurrent.ExecutorService thumbExecutor = java.util.concurrent.Executors.newSingleThreadExecutor();
    // Seek-preview frames, limited by size (6 MB) rather than count so it can never hold
    // dozens of full-resolution frames.
    private final LruCache<Long, Bitmap> thumbCache = new LruCache<Long, Bitmap>(6 * 1024 * 1024) {
        @Override
        protected int sizeOf(Long key, Bitmap value) {
            return value.getAllocationByteCount();
        }
    };

    // The seek-preview retriever runs its own video decoder; free it shortly after scrubbing stops.
    private final Handler thumbReleaseHandler = new Handler(Looper.getMainLooper());
    private final Runnable releaseThumbRetriever = () -> {
        if (!thumbExecutor.isShutdown()) thumbExecutor.execute(this::releaseThumbRetrieverNow);
    };

    /** Only ever runs on thumbExecutor, so the retriever is never closed while it is decoding. */
    private void releaseThumbRetrieverNow() {
        if (thumbRetriever != null) {
            try { thumbRetriever.release(); } catch (Exception ignored) {}
            thumbRetriever = null;
            currentRetrieverVideoKey = null;
        }
    }
    private long lastSavedPosition = 0;

    private View appVideoVolumeBox;
    private TextView appVideoVolumeText;
    private TextView appVideoVolume;
    private TextView appVideoVolumeBoost;
    private ImageView appVideoVolumeIcon;
    private View appVideoBrightnessBox;
    private TextView appVideoBrightness;
    private ImageView appVideoBrightnessIcon;

    private int gestureStartVolume = -1;
    private float gestureStartBrightness = -1f;

    private boolean isControlsShowing = true;

    // Floating A-B Repeat Card
    private View abRepeatLayout;
    private TextView tvStartSet;
    private TextView tvEndSet;
    private TextView tvAbClear;
    private ImageView abClose;

    // Floating Subtitle Sync
    private View adjustSubtitleLayout;
    private ImageView adjustClose;
    private ImageView adjustReduce;
    private ImageView adjustAdd;
    private TextView adjustText;
    private float subtitleOffsetSec = 0.0f;

    // EndTime display mode
    private boolean isShowingRemainingTime = false;

    // Playlist state
    private List<VideoItem> playlist = new ArrayList<>();
    private int currentIndex = 0;
    private VideoItem currentVideo;

    // Player states
    private boolean isLocked = false;
    private boolean isUserSeeking = false;
    private int currentAspectRatioMode = 0; // 0: Fit, 1: Fill/Crop, 2: Stretch, 3: 16:9, 4: 4:3
    private float currentSpeed = 1.0f;
    private boolean isBackgroundPlayEnabled = false;
    private boolean isMirrored = false;
    private boolean isMuted = false;
    private boolean stopAfterCurrentVideo = false;

    // A-B Repeat state
    private long repeatPointA = -1;
    private long repeatPointB = -1;

    // Equalizer & AudioFX
    private Equalizer audioEqualizer;
    private BassBoost bassBoost;
    private Virtualizer virtualizer;
    private PresetReverb presetReverb;
    private LoudnessEnhancer loudnessEnhancer;
    private int currentVolumeBoostLevel = 15; // 0 to 30 scale

    // Handlers
    private final Handler progressHandler = new Handler(Looper.getMainLooper());
    private final Handler controlsHideHandler = new Handler(Looper.getMainLooper());
    private final Handler hudHideHandler = new Handler(Looper.getMainLooper());
    private final Handler sleepTimerHandler = new Handler(Looper.getMainLooper());

    private GestureDetector gestureDetector;
    private float initialTouchX;
    private float initialTouchY;
    private boolean isHorizontalScrubbing = false;
    private boolean isVerticalAdjusting = false;
    private boolean isAdjustingBrightness = false;
    private long scrubStartPosition = 0;
    private long scrubTargetPosition = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN, WindowManager.LayoutParams.FLAG_FULLSCREEN);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            WindowManager.LayoutParams lp = getWindow().getAttributes();
            lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            getWindow().setAttributes(lp);
        }

        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        hideSystemBars();

        setContentView(R.layout.activity_player);

        preferences = new PlaybackPreferences(this);
        hideSystemBars(); // re-apply now that the status-bar setting can be read
        applyOrientationSetting();
        isBackgroundPlayEnabled = preferences.isRememberBackgroundPlay() && preferences.getSavedBackgroundPlay();
        applyBackgroundPlayExtra();
        audioManager = (AudioManager) getSystemService(Context.AUDIO_SERVICE);

        initViews();
        applyRotateMode(); // the button exists now: show the right icon
        updateLandscapeButtons();
        parseIntentData();
        if (isFinishing()) return;
        restoreSession(savedInstanceState);
        setupGestureDetector();
        initPlayer();
        setupClickListeners();

        // Restore saved settings
        currentAspectRatioMode = preferences.getAspectRatio();
        applyAspectRatio(currentAspectRatioMode);
        nightModeMask.setVisibility(preferences.isNightMode() ? View.VISIBLE : View.GONE);
        if (preferences.isRememberSpeed()) {
            setPlayerSpeed(preferences.getSavedSpeed());
        }
        enhancerPreset = preferences.isEnhancerForAll() ? preferences.getEnhancerPreset() : 0;
        applyVisualEnhancer();
        if (!preferences.isRememberSubtitleStyle()) preferences.resetSubtitleStyle();
        applySubtitleStyle();
        appVideoTitle.setSelected(true); // long names scroll
        showControls();
    }

    /** Settings → Screen orientation: the mode the rotate button starts in. */
    private void applyOrientationSetting() {
        rotateMode = preferences.getScreenOrientation();
        applyRotateMode();
    }

    private long lastOrientedVideoId = Long.MIN_VALUE;

    /** "Match video shape": landscape for wide videos, portrait for tall ones (once per video). */
    private void matchOrientationToVideo(int width, int height) {
        if (rotateMode != ROTATE_MATCH_VIDEO || width <= 0 || height <= 0 || currentVideo == null) return;
        long key = currentVideo.getId() ^ currentVideo.getPath().hashCode();
        if (key == lastOrientedVideoId) return;
        lastOrientedVideoId = key;
        setRequestedOrientation(width >= height
                ? ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                : ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT);
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) {
            hideSystemBars();
        }
    }

    private void hideSystemBars() {
        WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        if (controller != null) {
            // With the controls, or always if Settings → Show status bar during playback is on
            if (preferences != null && (preferences.isShowStatusBar() || (isControlsShowing && !isLocked))) {
                controller.show(WindowInsetsCompat.Type.statusBars());
                controller.hide(WindowInsetsCompat.Type.navigationBars());
            } else {
                controller.hide(WindowInsetsCompat.Type.systemBars());
            }
            controller.setSystemBarsBehavior(WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
        }
    }

    private void initViews() {
        playerView = findViewById(R.id.player_view);
        // A zoomed picture may grow over the black bars, up to the edges of the screen
        playerView.setClipChildren(false);
        ViewGroup contentFrame = playerView.findViewById(androidx.media3.ui.R.id.exo_content_frame);
        if (contentFrame != null) contentFrame.setClipChildren(false);
        playerView.setOnTouchListener((v, event) -> onTouchEvent(event));
        nightModeMask = findViewById(R.id.night_mode_mask);
        appVideoBox = findViewById(R.id.app_video_box);
        appVideoTopBox = findViewById(R.id.app_video_top_box);
        if (appVideoTopBox != null) {
            ViewCompat.setOnApplyWindowInsetsListener(appVideoTopBox, (v, insets) -> {
                int statusBarHeight = insets.getInsets(WindowInsetsCompat.Type.statusBars()).top;
                if (statusBarHeight <= 0) {
                    int resourceId = getResources().getIdentifier("status_bar_height", "dimen", "android");
                    if (resourceId > 0) {
                        statusBarHeight = getResources().getDimensionPixelSize(resourceId);
                    }
                }
                v.setPadding(0, Math.max(0, statusBarHeight), 0, (int) (12 * getResources().getDisplayMetrics().density));
                return insets;
            });
        }
        llBottomBar = findViewById(R.id.ll_bottom_bar);
        if (llBottomBar != null) {
            ViewCompat.setOnApplyWindowInsetsListener(llBottomBar, (v, insets) -> {
                int navBarHeight = insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom;
                v.setPadding(0, (int) (48 * getResources().getDisplayMetrics().density), 0, Math.max(0, navBarHeight));
                return insets;
            });
        }
        appVideoLockedLeft = findViewById(R.id.app_video_locked_left);
        appVideoLockedRight = findViewById(R.id.app_video_locked_right);

        // Top bar
        appVideoFinish = findViewById(R.id.app_video_finish);
        appVideoTitle = findViewById(R.id.app_video_title);
        ivAudioTrack = findViewById(R.id.iv_audio_track);
        visualBoostBtn = findViewById(R.id.visual_boost_btn);
        subtitleBtn = findViewById(R.id.subtitle_btn);
        appVideoList = findViewById(R.id.app_video_list);
        appVideoMenu = findViewById(R.id.app_video_menu);

        // Quick tools bar
        containerNightMode = findViewById(R.id.container_night_mode);
        nightMode = findViewById(R.id.night_mode);
        containerAbRepeat = findViewById(R.id.container_ab_repeat);
        abRepeat = findViewById(R.id.ab_repeat);
        pipModeLayout = findViewById(R.id.pip_mode_layout);
        pipMode = findViewById(R.id.pip_mode);
        equalizerLayout = findViewById(R.id.equalizer_layout);
        equalizer = findViewById(R.id.equalizer);
        containerMirror = findViewById(R.id.container_mirror);
        ivMirror = findViewById(R.id.iv_mirror);
        containerRotate = findViewById(R.id.container_rotate);
        rotation = findViewById(R.id.rotation);
        containerMute = findViewById(R.id.container_mute);
        mute = findViewById(R.id.mute);
        containerAudioMode = findViewById(R.id.container_audio_mode);
        audioMode = findViewById(R.id.audio_mode);
        containerSpeed = findViewById(R.id.container_speed);
        speedText = findViewById(R.id.speed_text);
        containerScroll = findViewById(R.id.container_scroll);
        more = findViewById(R.id.more);
        layoutExtraTools = findViewById(R.id.layout_extra_tools);
        ivMoreExpand = findViewById(R.id.iv_more_expand);
        speed2xLayout = findViewById(R.id.speed2xLayout);

        // Floating Camera
        screenshotContainer = findViewById(R.id.screenshot);
        screenshotBtn = findViewById(R.id.screenshotBtn);

        // Subtitle
        subtitleText = findViewById(R.id.subtitle_text);

        // Bottom Bar
        appVideoProcessPanl = findViewById(R.id.app_video_process_panl);
        bottomBar = findViewById(R.id.bottom_bar);
        appVideoCurrentTime = findViewById(R.id.app_video_currentTime);
        appVideoEndTime = findViewById(R.id.app_video_endTime);
        appVideoSeekBar = findViewById(R.id.app_video_seekBar);

        appVideoLock = findViewById(R.id.app_video_lock);
        videoFb10 = findViewById(R.id.video_fb10);
        videoPrevious = findViewById(R.id.video_previous);
        appVideoPlay = findViewById(R.id.app_video_play);
        videoNext = findViewById(R.id.video_next);
        videoFf10 = findViewById(R.id.video_ff10);
        appVideoScaleType = findViewById(R.id.app_video_scale_type);
        containerScaleType = findViewById(R.id.container_scale_type);
        tvScaleTypeText = findViewById(R.id.tv_scale_type_text);

        isDirectRatioSwitchEnabled = preferences.isDirectRatioSwitchEnabled();

        // Thumbnail Scrubbing Bubble HUD
        thumbLayoutRoot = findViewById(R.id.thumb_layout_root);
        thumbLayout = findViewById(R.id.thumb_layout);
        thumbImageView = findViewById(R.id.thumb);
        textProgress = findViewById(R.id.text_progress);
        arrowDown = findViewById(R.id.arrow_down);

        // Authentic Gesture HUD views
        soundProgressLayout = findViewById(R.id.sound_progress_layout);
        soundProgress = findViewById(R.id.sound_progress);
        appVideoVolumeIcon = findViewById(R.id.app_video_volume_icon);

        brightnessProgressLayout = findViewById(R.id.brightness_progress_layout);
        brightnessProgress = findViewById(R.id.brightness_progress);
        appVideoBrightnessIcon = findViewById(R.id.app_video_brightness_icon);

        appVideoFastForwardBox = findViewById(R.id.app_video_fastForward_box);
        appVideoFastForwardAll = findViewById(R.id.app_video_fastForward_all);
        appVideoFastForward = findViewById(R.id.app_video_fastForward);

        appVideoVolumeBox = findViewById(R.id.app_video_volume_box);
        appVideoVolumeText = findViewById(R.id.app_video_volume_text);
        appVideoVolume = findViewById(R.id.app_video_volume);
        appVideoVolumeBoost = findViewById(R.id.app_video_volume_boost);

        appVideoBrightnessBox = findViewById(R.id.app_video_brightness_box);
        appVideoBrightness = findViewById(R.id.app_video_brightness);

        screenshotContainer = findViewById(R.id.screenshot);
        screenshotBtn = findViewById(R.id.screenshotBtn);
        if (screenshotContainer != null) {
            screenshotContainer.setVisibility(preferences.isScreenshotButtonEnabled() ? View.VISIBLE : View.GONE);
        }

        // Restore remembered volume level
        int savedVol = preferences.getPlayerVolume();
        if (savedVol >= 0) {
            setVolumeLevel(savedVol, false);
        } else {
            int streamMax = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
            int streamCurrent = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC);
            currentVolumeBoostLevel = streamMax > 0 ? Math.round((streamCurrent / (float) streamMax) * 15f) : 10;
            preferences.savePlayerVolume(currentVolumeBoostLevel);
        }

        // Restore remembered brightness level
        float savedBrightness = preferences.getPlayerBrightness();
        if (savedBrightness >= 0 && preferences.isRememberBrightness()) {
            setBrightnessLevel(savedBrightness, false);
        }

        // Floating A-B Repeat Card
        abRepeatLayout = findViewById(R.id.ab_repeat_layout);
        tvStartSet = findViewById(R.id.tv_start_set);
        tvEndSet = findViewById(R.id.tv_end_set);
        tvAbClear = findViewById(R.id.tv_ab_clear);
        abClose = findViewById(R.id.ab_close);

        // Floating Subtitle Sync
        adjustSubtitleLayout = findViewById(R.id.adjust_subtitle_layout);
        adjustClose = findViewById(R.id.adjust_close);
        adjustReduce = findViewById(R.id.adjust_reduce);
        adjustAdd = findViewById(R.id.adjust_add);
        adjustText = findViewById(R.id.adjust_text);
    }

    private void parseIntentData() {
        boolean fromOtherApp = getIntent().getComponent() != null
                && !PlayerActivity.class.getName().equals(getIntent().getComponent().getClassName());
        VideoItem chosen = fromOtherApp ? null : (VideoItem) getIntent().getSerializableExtra(EXTRA_VIDEO);
        playlist = null;
        if (chosen != null) {
            if (nextPlaylist != null && nextIndex >= 0 && nextIndex < nextPlaylist.size()
                    && nextPlaylist.get(nextIndex).getPath().equals(chosen.getPath())) {
                playlist = new ArrayList<>(nextPlaylist);
                currentIndex = nextIndex;
            } else {
                playlist = new ArrayList<>();
                playlist.add(chosen);
                currentIndex = 0;
            }
        } else if (getIntent().getData() != null && mayOpen(getIntent().getData())) {
            Uri uri = getIntent().getData();
            String title = displayName(uri);
            // Only a file address has a path; the one inside another app's address could name a different file
            String path = "file".equals(uri.getScheme()) ? uri.getPath() : uri.toString();
            VideoItem singleVideo = new VideoItem(0, title, title, path, uri, 0, 0, 0, 0, 0, "", "");
            playlist = new ArrayList<>();
            playlist.add(singleVideo);
            currentIndex = 0;
        }

        if (playlist == null || playlist.isEmpty()) {
            Toast.makeText(this, "No video to play", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        if (currentIndex < 0 || currentIndex >= playlist.size()) {
            currentIndex = 0;
        }

        currentVideo = playlist.get(currentIndex);
        appVideoTitle.setText(currentVideo.getTitle());
    }

    /** Other apps can't use the player to show private videos. */
    private boolean mayOpen(Uri uri) {
        if ("file".equals(uri.getScheme())) {
            return !com.app.zevix.data.PrivateVaultManager.isAppFile(this, uri.getPath());
        }
        String authority = uri.getAuthority();
        return "content".equals(uri.getScheme()) && authority != null
                && !authority.substring(authority.lastIndexOf('@') + 1).startsWith(getPackageName());
    }

    private String displayName(Uri uri) {
        if ("content".equals(uri.getScheme())) {
            try (android.database.Cursor c = getContentResolver().query(uri,
                    new String[]{android.provider.OpenableColumns.DISPLAY_NAME}, null, null, null)) {
                if (c != null && c.moveToFirst() && c.getString(0) != null) return c.getString(0);
            } catch (Exception ignored) {}
        }
        return uri.getLastPathSegment() != null ? uri.getLastPathSegment() : "Video";
    }

    private static final String STATE_VIDEO = "state_video";
    private static final String STATE_POSITION = "state_position";
    private static final String STATE_PLAYING = "state_playing";
    private long restorePosition = -1; // -1: follow the Resume setting
    private boolean restorePlaying = true;

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        if (player == null || currentVideo == null || player.getPlaybackState() == Player.STATE_ENDED) return;
        outState.putSerializable(STATE_VIDEO, currentVideo);
        outState.putLong(STATE_POSITION, player.getCurrentPosition());
        outState.putBoolean(STATE_PLAYING, player.getPlayWhenReady());
    }

    /** Android closed the player while the app was minimized: reopen the same video at the same place. */
    private void restoreSession(Bundle state) {
        VideoItem video = state != null ? (VideoItem) state.getSerializable(STATE_VIDEO) : null;
        if (video == null || video.getPath() == null || playlist == null) return;
        int index = -1;
        for (int i = 0; i < playlist.size(); i++) {
            if (video.getPath().equals(playlist.get(i).getPath())) {
                index = i;
                break;
            }
        }
        if (index < 0) {
            playlist = new ArrayList<>();
            playlist.add(video);
            index = 0;
        }
        currentIndex = index;
        currentVideo = playlist.get(index);
        appVideoTitle.setText(currentVideo.getTitle());
        restorePosition = Math.max(0, state.getLong(STATE_POSITION, 0));
        restorePlaying = state.getBoolean(STATE_PLAYING, true);
    }

    @Override
    protected void onStart() {
        super.onStart();
        reviveStoppedPlayer();
    }

    /** Android can take the video decoder away while the app is minimized; this keeps the position. */
    private void reviveStoppedPlayer() {
        if (player != null && player.getPlaybackState() == Player.STATE_IDLE && player.getCurrentMediaItem() != null) {
            player.prepare();
        }
    }

    /** Another video was opened while this player was still alive, for example in pop-up play. */
    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (player == null) return;
        applyBackgroundPlayExtra();
        VideoItem previous = currentVideo;
        long previousPosition = player.getCurrentPosition();
        boolean previousEnded = player.getPlaybackState() == Player.STATE_ENDED;
        if (previous != null) {
            preferences.savePlaybackPosition(previous.getPath(), previous.getId(), previousPosition);
        }
        parseIntentData();
        if (isFinishing()) return;
        if (previous != null && !previousEnded && previous.getPath() != null
                && previous.getPath().equals(currentVideo.getPath())) {
            restorePosition = previousPosition; // same video opened again: just continue
            restorePlaying = true;
        }
        currentVideo = null; // its position is already saved
        playVideoAtIndex(currentIndex);
    }

    private void initPlayer() {
        DefaultRenderersFactory renderersFactory = new DefaultRenderersFactory(this)
                .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER)
                .setEnableDecoderFallback(true);

        if (preferences.isSoftwareDecoder()) {
            renderersFactory.setMediaCodecSelector((mimeType, requiresSecure, requiresTunneling) -> {
                List<MediaCodecInfo> decoders = MediaCodecUtil.getDecoderInfos(mimeType, requiresSecure, requiresTunneling);
                List<MediaCodecInfo> sw = new ArrayList<>();
                for (MediaCodecInfo info : decoders) {
                    if (info.softwareOnly || info.name.startsWith("c2.android.") || info.name.startsWith("omx.google.")) {
                        sw.add(info);
                    }
                }
                return sw.isEmpty() ? decoders : sw;
            });
        } else {
            renderersFactory.setMediaCodecSelector((mimeType, requiresSecure, requiresTunneling) -> {
                List<MediaCodecInfo> decoders = MediaCodecUtil.getDecoderInfos(mimeType, requiresSecure, requiresTunneling);
                List<MediaCodecInfo> hw = new ArrayList<>();
                for (MediaCodecInfo info : decoders) {
                    if (!info.softwareOnly && !info.name.startsWith("c2.android.") && !info.name.startsWith("omx.google.")) {
                        hw.add(info);
                    }
                }
                return hw.isEmpty() ? decoders : hw;
            });
        }

        // ExoPlayer's default buffer is tuned for streaming (up to 50 s and ~140 MB of video).
        // Videos here are local files that read instantly, so a short buffer is enough.
        androidx.media3.exoplayer.DefaultLoadControl loadControl = new androidx.media3.exoplayer.DefaultLoadControl.Builder()
                .setBufferDurationsMs(5000, 15000, 1000, 2000)
                .setTargetBufferBytes(32 * 1024 * 1024)
                .setPrioritizeTimeOverSizeThresholds(false)
                .build();

        player = new ExoPlayer.Builder(this, renderersFactory)
                .setLoadControl(loadControl)
                .build();
        playerView.setPlayer(player);

        // Settings → preferred audio / subtitle language and "Enable subtitles"
        androidx.media3.common.TrackSelectionParameters.Builder tsp = player.getTrackSelectionParameters().buildUpon();
        String audioLang = preferences.getPreferredAudioLanguage();
        String subLang = preferences.getPreferredSubtitleLanguage();
        if (!audioLang.isEmpty()) tsp.setPreferredAudioLanguage(audioLang);
        if (!subLang.isEmpty()) tsp.setPreferredTextLanguage(subLang);
        tsp.setTrackTypeDisabled(androidx.media3.common.C.TRACK_TYPE_TEXT, !preferences.isSubtitleEnabled());
        player.setTrackSelectionParameters(tsp.build());

        androidx.media3.common.AudioAttributes audioAttributes = new androidx.media3.common.AudioAttributes.Builder()
                .setUsage(androidx.media3.common.C.USAGE_MEDIA)
                .setContentType(androidx.media3.common.C.AUDIO_CONTENT_TYPE_MOVIE)
                .build();
        player.setAudioAttributes(audioAttributes, true);

        // Apply saved repeat mode
        currentRepeatMode = preferences.getRepeatMode();
        player.setRepeatMode(Player.REPEAT_MODE_OFF);
        player.setShuffleModeEnabled(preferences.isShuffle());
        player.setSkipSilenceEnabled(preferences.isSkipSilence());

        player.addListener(new Player.Listener() {
            @Override
            public void onVideoSizeChanged(@NonNull androidx.media3.common.VideoSize videoSize) {
                applyAspectRatio(currentAspectRatioMode);
                int w = Math.round(videoSize.width * videoSize.pixelWidthHeightRatio);
                boolean rotated = videoSize.unappliedRotationDegrees == 90 || videoSize.unappliedRotationDegrees == 270;
                matchOrientationToVideo(rotated ? videoSize.height : w, rotated ? w : videoSize.height);
            }

            @Override
            public void onPlaybackStateChanged(int playbackState) {
                if (playbackState == Player.STATE_READY) {
                    updateDurationDisplay();
                    initEqualizer();
                } else if (playbackState == Player.STATE_ENDED) {
                    if (isUserSeeking || isHorizontalScrubbing) return; // decided when the finger lifts
                    if (currentVideo != null) {
                        long dur = player != null && player.getDuration() > 0 ? player.getDuration() : 1000;
                        preferences.savePlaybackPosition(currentVideo.getPath(), currentVideo.getId(), dur);
                    }
                    if (stopAfterCurrentVideo) {
                        stopAfterCurrentVideo = false;
                        player.pause();
                        Toast.makeText(PlayerActivity.this, "Playback ended", Toast.LENGTH_SHORT).show();
                    } else if (currentRepeatMode == Player.REPEAT_MODE_ONE) {
                        player.seekTo(0);
                        player.play();
                    } else if (!preferences.isAutoPlayNext()) {
                        // Settings → Auto play next is off: stop at the end
                        player.pause();
                        showControls();
                    } else {
                        playNextAfterEnd();
                    }
                }
            }

            @Override
            public void onPlayerError(@NonNull androidx.media3.common.PlaybackException error) {
                Toast.makeText(PlayerActivity.this, error.errorCode == androidx.media3.common.PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND
                        ? "This video is no longer on your phone"
                        : "This video can't be played. It may be damaged or in a format this phone doesn't support",
                        Toast.LENGTH_LONG).show();
                showControls();
            }

            @Override
            public void onTracksChanged(Tracks tracks) {
                int audioCount = 0;
                for (Tracks.Group group : tracks.getGroups()) {
                    if (group.getType() == androidx.media3.common.C.TRACK_TYPE_AUDIO) {
                        audioCount += group.length;
                    }
                }
                ivAudioTrack.setVisibility(audioCount > 1 ? View.VISIBLE : View.GONE);
            }

            @Override
            public void onIsPlayingChanged(boolean isPlaying) {
                boolean playWhenReady = player != null && player.getPlayWhenReady();
                appVideoPlay.setImageResource(playWhenReady ? R.drawable.ic_pause : R.drawable.ic_play);
                if (isPlaying) {
                    startProgressTracker();
                    if (!isHorizontalScrubbing && !isUserSeeking) {
                        scheduleHideControls();
                    }
                } else {
                    stopProgressTracker();
                    if (!playWhenReady && !isHorizontalScrubbing && !isUserSeeking) {
                        showControls();
                    }
                }
            }
        });

        playVideoAtIndex(currentIndex);
    }

    private void switchDecoderMode(boolean swMode) {
        if (preferences.isSoftwareDecoder() == swMode) return;
        preferences.setSoftwareDecoder(swMode);
        Toast.makeText(this, swMode ? "Switched to SW Decoder" : "Switched to HW Decoder", Toast.LENGTH_SHORT).show();

        if (player != null) {
            long currentPos = player.getCurrentPosition();
            boolean isPlaying = player.isPlaying();
            player.release();
            skipResumePrompt = true;
            initPlayer();
            player.seekTo(currentPos);
            if (isPlaying) {
                player.play();
            }
        }
    }

    private void playVideoAtIndex(int index) {
        if (index < 0 || index >= playlist.size()) return;

        // Save position of current video before switching
        // (a freshly created player has nothing loaded: saving its 0 would erase the real position)
        if (player != null && currentVideo != null && player.getCurrentMediaItem() != null) {
            long cur = player.getCurrentPosition();
            long dur = player.getDuration();
            if (dur > 0 && cur >= dur - 1500) {
                preferences.savePlaybackPosition(currentVideo.getPath(), currentVideo.getId(), dur);
            } else {
                preferences.savePlaybackPosition(currentVideo.getPath(), currentVideo.getId(), cur);
            }
        }

        // New video: drop the old preview frames and start unzoomed
        previewActive = false;
        thumbExecutor.execute(this::releaseThumbRetrieverNow);
        thumbCache.evictAll();
        latestThumbTargetTimeMs = -1;
        exactDecodeMs = 0;
        resetZoom();
        lastSavedPosition = 0;

        currentIndex = index;
        currentVideo = playlist.get(currentIndex);
        appVideoTitle.setText(currentVideo.getTitle());
        PlaybackService.setTitle(backgroundTitle());
        // Private videos stay out of screenshots and the list of recent apps
        getWindow().setFlags(isPrivateVideo() ? WindowManager.LayoutParams.FLAG_SECURE : 0, WindowManager.LayoutParams.FLAG_SECURE);
        if (resumeDialog != null) resumeDialog.dismiss(); // it was about the previous video
        preferences.markPlayed(currentVideo.getPath());
        if (!preferences.isEnhancerForAll() && enhancerPreset != 0) {
            enhancerPreset = 0;
            applyVisualEnhancer();
        }

        // Reset AB repeat
        repeatPointA = -1;
        repeatPointB = -1;

        MediaItem mediaItem = MediaItem.fromUri(currentVideo.getUri());
        player.setMediaItem(mediaItem);

        externalSubtitle = null;
        externalSubtitleUri = null;
        resetSubtitleOffset();
        if (restorePosition >= 0) {
            // Coming back to a video that was already open: continue exactly where it was
            player.seekTo(restorePosition);
            player.setPlayWhenReady(restorePlaying);
            restorePosition = -1;
            skipResumePrompt = false;
            player.prepare();
            return;
        }
        long savedPos = preferences.getSavedPosition(currentVideo.getPath(), currentVideo.getId());
        boolean canResume = savedPos > 3000 && (currentVideo.getDuration() <= 0 || savedPos < currentVideo.getDuration() - 2000);
        int resumeMode = preferences.getResumeMode();

        if (canResume && resumeMode == PlaybackPreferences.RESUME_ALWAYS) {
            player.seekTo(savedPos);
        } else {
            player.seekTo(0);
        }

        player.prepare();
        boolean skipPrompt = skipResumePrompt;
        skipResumePrompt = false;
        if (canResume && resumeMode == PlaybackPreferences.RESUME_ASK && !skipPrompt) {
            // Settings → Resume: Ask every time
            player.seekTo(savedPos);
            if (isInPictureInPictureMode() || PlaybackService.isRunning()) {
                player.play(); // out of sight: nobody can answer
            } else {
                player.pause();
                askToResume(savedPos);
            }
        } else {
            player.play();
        }
    }

    private void askToResume(long position) {
        resumeDialog = new AlertDialog.Builder(this, R.style.Theme_ZevixPro_Dialog)
                .setTitle("Continue watching?")
                .setMessage("You stopped at " + FormatUtils.formatDuration(position) + ".")
                .setPositiveButton("Continue", (d, which) -> {
                    if (player != null) player.play();
                })
                .setNegativeButton("Start over", (d, which) -> {
                    if (player == null) return;
                    player.seekTo(0);
                    player.play();
                })
                .setOnCancelListener(d -> {
                    if (player != null) player.play();
                })
                .show();
    }

    private void initEqualizer() {
        try {
            int audioSessionId = player.getAudioSessionId();
            if (audioSessionId != 0) {
                if (audioEqualizer != null) audioEqualizer.release();
                if (bassBoost != null) bassBoost.release();
                if (virtualizer != null) virtualizer.release();
                if (presetReverb != null) presetReverb.release();
                if (loudnessEnhancer != null) loudnessEnhancer.release();

                audioEqualizer = new Equalizer(0, audioSessionId);
                bassBoost = new BassBoost(0, audioSessionId);
                virtualizer = new Virtualizer(0, audioSessionId);
                presetReverb = new PresetReverb(0, audioSessionId);

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT) {
                    loudnessEnhancer = new LoudnessEnhancer(audioSessionId);
                    loudnessEnhancer.setEnabled(true);
                }

                boolean eqEnabled = preferences.isEqualizerEnabled();
                audioEqualizer.setEnabled(eqEnabled);
                bassBoost.setEnabled(eqEnabled);
                virtualizer.setEnabled(eqEnabled);
                presetReverb.setEnabled(eqEnabled);

                int preset = preferences.getEqualizerPreset();
                int[] savedBands = preferences.getEqualizerBands();
                if (savedBands != null && savedBands.length == audioEqualizer.getNumberOfBands()) {
                    short[] range = audioEqualizer.getBandLevelRange();
                    for (short b = 0; b < savedBands.length; b++) {
                        float ratio = (float) savedBands[b] / 3000f;
                        short level = (short) (range[0] + ratio * (range[1] - range[0]));
                        try {
                            audioEqualizer.setBandLevel(b, level);
                        } catch (Exception ignored) {}
                    }
                } else if (preset >= 0 && preset < audioEqualizer.getNumberOfPresets()) {
                    try {
                        audioEqualizer.usePreset((short) preset);
                    } catch (Exception ignored) {}
                }

                int strength = preferences.getBassBoostStrength();
                if (bassBoost.getStrengthSupported()) {
                    bassBoost.setStrength((short) strength);
                }

                int virStrength = preferences.getVirtualizerStrength();
                if (virtualizer.getStrengthSupported()) {
                    virtualizer.setStrength((short) virStrength);
                }

                int revPreset = preferences.getReverbPreset();
                try {
                    presetReverb.setPreset((short) revPreset);
                } catch (Exception ignored) {}

                // Apply existing volume boost if above 15
                if (currentVolumeBoostLevel > 15 && loudnessEnhancer != null) {
                    int boost = currentVolumeBoostLevel - 15;
                    try { loudnessEnhancer.setTargetGain(boost * 30); } catch (Exception ignored) {}
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void setupClickListeners() {
        // Back
        appVideoFinish.setOnClickListener(v -> finish());

        // Play/Pause
        appVideoPlay.setOnClickListener(v -> {
            if (isHorizontalScrubbing || isUserSeeking || System.currentTimeMillis() - lastScrubEndTime < 300) {
                return;
            }
            togglePlayPause();
        });

        // Prev & Next
        videoPrevious.setOnClickListener(v -> playPrevVideo());
        videoNext.setOnClickListener(v -> playNextVideo());

        // Lock & Unlock
        appVideoLock.setOnClickListener(v -> toggleLock(true));
        appVideoLockedLeft.setOnClickListener(v -> toggleLock(false));
        appVideoLockedRight.setOnClickListener(v -> toggleLock(false));

        // Fast Rewind 10s & Forward 10s
        videoFb10.setOnClickListener(v -> {
            if (player != null) {
                long target = Math.max(0, player.getCurrentPosition() - seekIntervalMs());
                player.seekTo(target);
            }
        });
        videoFf10.setOnClickListener(v -> {
            if (player != null) {
                if (player.getDuration() <= 0) return; // still opening
                long target = Math.min(player.getDuration(), player.getCurrentPosition() + seekIntervalMs());
                player.seekTo(target);
            }
        });

        // Scale type (aspect ratio) - opens authentic ratio bottom sheet matching Zevix
        View.OnClickListener scaleClick = v -> {
            if (isDirectRatioSwitchEnabled) {
                cycleNextRatio();
            } else {
                showRatioBottomSheet();
            }
        };
        View.OnLongClickListener scaleLongClick = v -> {
            showRatioBottomSheet();
            return true;
        };

        if (containerScaleType != null) {
            containerScaleType.setOnClickListener(scaleClick);
            containerScaleType.setOnLongClickListener(scaleLongClick);
        }
        if (appVideoScaleType != null) {
            appVideoScaleType.setOnClickListener(scaleClick);
            appVideoScaleType.setOnLongClickListener(scaleLongClick);
        }

        // Top actions
        ivAudioTrack.setOnClickListener(v -> showAudioTrackBottomSheet());
        visualBoostBtn.setOnClickListener(v -> showVisualBoostDialog());
        subtitleBtn.setOnClickListener(v -> showSubtitleBottomSheet());
        appVideoList.setOnClickListener(v -> showQueueBottomSheet());
        appVideoMenu.setOnClickListener(v -> showPlayerMenuBottomSheet());

        // Quick tools bar actions (bound to both container and icon)
        View.OnClickListener nightModeClick = v -> toggleNightMode();
        containerNightMode.setOnClickListener(nightModeClick);
        nightMode.setOnClickListener(nightModeClick);

        View.OnClickListener abRepeatClick = v -> handleAbRepeat();
        containerAbRepeat.setOnClickListener(abRepeatClick);
        abRepeat.setOnClickListener(abRepeatClick);

        View.OnClickListener pipClick = v -> enterPipMode();
        pipModeLayout.setOnClickListener(pipClick);
        pipMode.setOnClickListener(pipClick);

        View.OnClickListener eqClick = v -> showEqualizerDialog();
        equalizerLayout.setOnClickListener(eqClick);
        equalizer.setOnClickListener(eqClick);

        View.OnClickListener mirrorClick = v -> toggleMirror();
        containerMirror.setOnClickListener(mirrorClick);
        ivMirror.setOnClickListener(mirrorClick);

        View.OnClickListener rotateClick = v -> toggleOrientation();
        containerRotate.setOnClickListener(rotateClick);
        rotation.setOnClickListener(rotateClick);

        View.OnClickListener muteClick = v -> toggleMute();
        containerMute.setOnClickListener(muteClick);
        mute.setOnClickListener(muteClick);

        View.OnClickListener audioModeClick = v -> toggleBackgroundPlay();
        containerAudioMode.setOnClickListener(audioModeClick);
        audioMode.setOnClickListener(audioModeClick);

        View.OnClickListener speedClick = v -> showSpeedBottomSheet();
        containerSpeed.setOnClickListener(speedClick);
        speedText.setOnClickListener(speedClick);
        View speedBtn = findViewById(R.id.speed_btn);
        if (speedBtn != null) speedBtn.setOnClickListener(speedClick);
        View speedLandscape = findViewById(R.id.speed_landscape);
        if (speedLandscape != null) speedLandscape.setOnClickListener(speedClick);

        View.OnClickListener moreClick = v -> {
            if (layoutExtraTools != null) {
                setQuickRowExpanded(layoutExtraTools.getVisibility() != View.VISIBLE);
                scheduleHideControls();
            }
        };
        more.setOnClickListener(moreClick);
        if (ivMoreExpand != null) {
            ivMoreExpand.setOnClickListener(moreClick);
        }

        // Floating camera
        screenshotBtn.setOnClickListener(v -> captureScreenshot());

        // Duration / Remaining Time toggle
        appVideoEndTime.setOnClickListener(v -> {
            isShowingRemainingTime = !isShowingRemainingTime;
            updateDurationDisplay();
        });

        // Tap empty area of controls container to hide controls
        if (appVideoBox != null) {
            appVideoBox.setClickable(false);
            appVideoBox.setOnTouchListener((v, event) -> onTouchEvent(event));
        }

        // A-B Repeat Card Actions
        tvStartSet.setOnClickListener(v -> {
            if (player == null) return;
            repeatPointA = player.getCurrentPosition();
            tvStartSet.setText(FormatUtils.formatDuration(repeatPointA));
            Toast.makeText(this, "Point A: " + FormatUtils.formatDuration(repeatPointA), Toast.LENGTH_SHORT).show();
        });
        tvEndSet.setOnClickListener(v -> {
            if (player == null) return;
            long cur = player.getCurrentPosition();
            if (repeatPointA >= 0 && cur > repeatPointA) {
                repeatPointB = cur;
                tvEndSet.setText(FormatUtils.formatDuration(repeatPointB));
                Toast.makeText(this, "Point B: " + FormatUtils.formatDuration(repeatPointB) + " (Looping A-B)", Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(this, "Set Point A first, Point B must be after Point A", Toast.LENGTH_SHORT).show();
            }
        });
        tvAbClear.setOnClickListener(v -> {
            repeatPointA = -1;
            repeatPointB = -1;
            tvStartSet.setText("A");
            tvEndSet.setText("B");
            Toast.makeText(this, "A-B Repeat cleared", Toast.LENGTH_SHORT).show();
        });
        abClose.setOnClickListener(v -> abRepeatLayout.setVisibility(View.GONE));

        // Floating Subtitle Sync Actions
        adjustReduce.setOnClickListener(v -> {
            changeSubtitleOffset(-0.1f);
        });
        adjustAdd.setOnClickListener(v -> {
            changeSubtitleOffset(0.1f);
        });
        adjustClose.setOnClickListener(v -> adjustSubtitleLayout.setVisibility(View.GONE));

        // Seekbar
        appVideoSeekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser && isUserSeeking && player != null && player.getDuration() > 0) {
                    long duration = player.getDuration();
                    long targetPos = (duration * progress) / seekBar.getMax();
                    long seekDelta = targetPos - scrubStartPosition;
                    showThumbSeekHUD(seekDelta, targetPos, duration);
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
                if (player == null) return;
                isUserSeeking = true;
                scrubStartPosition = player.getCurrentPosition();
                beginScrub();
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
                if (!isUserSeeking) return;
                long target = -1;
                if (player != null && player.getDuration() > 0) {
                    target = (player.getDuration() * seekBar.getProgress()) / Math.max(1, seekBar.getMax());
                }
                isUserSeeking = false;
                endScrub(target);
            }
        });
    }

    private void playNextVideo() {
        if (playlist == null || playlist.isEmpty()) return;
        if (currentIndex < playlist.size() - 1) {
            playVideoAtIndex(currentIndex + 1);
        } else {
            // Folders videos are over, don't start from first again. Return to folder files!
            finish();
        }
    }

    /** What plays when a video finishes, following the repeat mode. */
    private void playNextAfterEnd() {
        if (playlist == null || playlist.isEmpty()) return;
        int size = playlist.size();
        if (preferences.isShuffle() && size > 1) {
            int next = new java.util.Random().nextInt(size - 1);
            playVideoAtIndex(next >= currentIndex ? next + 1 : next);
        } else if (currentRepeatMode == Player.REPEAT_MODE_ALL && currentIndex >= size - 1) {
            playVideoAtIndex(0);
        } else {
            playNextVideo();
        }
    }

    /** Collapsed: rotate, mute, background, speed. Expanded: every tool, with names. */
    private void setQuickRowExpanded(boolean expanded) {
        if (layoutExtraTools == null) return;
        layoutExtraTools.setVisibility(expanded ? View.VISIBLE : View.GONE);
        ViewGroup[] rows = {findViewById(R.id.display_container), (ViewGroup) layoutExtraTools};
        for (ViewGroup row : rows) {
            for (int i = 0; i < row.getChildCount(); i++) {
                View label = row.getChildAt(i).findViewWithTag("quick_label");
                if (label != null) label.setVisibility(expanded ? View.VISIBLE : View.GONE);
            }
        }
        if (ivMoreExpand != null) ivMoreExpand.setRotation(expanded ? 180f : 0f);
        if (containerScroll != null) containerScroll.post(() -> containerScroll.scrollTo(0, 0));
    }

    private void playPrevVideo() {
        if (currentIndex > 0) {
            playVideoAtIndex(currentIndex - 1);
        } else {
            player.seekTo(0);
        }
    }

    private void toggleLock(boolean lock) {
        isLocked = lock;
        hideSystemBars();
        if (isLocked) {
            appVideoBox.setVisibility(View.GONE);
            abRepeatLayout.setVisibility(View.GONE);
            adjustSubtitleLayout.setVisibility(View.GONE);
            appVideoLockedLeft.setVisibility(View.VISIBLE);
            appVideoLockedRight.setVisibility(View.VISIBLE);
            Toast.makeText(this, R.string.lock, Toast.LENGTH_SHORT).show();
        } else {
            appVideoLockedLeft.setVisibility(View.GONE);
            appVideoLockedRight.setVisibility(View.GONE);
            showControls();
            Toast.makeText(this, R.string.unlock, Toast.LENGTH_SHORT).show();
        }
    }

    private static final int[] RATIO_ICONS = {
        R.drawable.ic_ratio_fit,
        R.drawable.ic_ratio_fill,
        R.drawable.ic_ratio_original,
        R.drawable.ic_ratio_stretch,
        R.drawable.ic_ratio_16_9,
        R.drawable.ic_ratio_4_3,
        R.drawable.ic_ratio_18_9,
        R.drawable.ic_ratio_195_9,
        R.drawable.ic_ratio_20_9,
        R.drawable.ic_ratio_21_9,
        R.drawable.ic_ratio_185_1,
        R.drawable.ic_ratio_221_1,
        R.drawable.ic_ratio_235_1,
        R.drawable.ic_ratio_239_1
    };

    private String getRatioName(int mode) {
        switch (mode) {
            case 0: return "Fit";
            case 1: return "Fill";
            case 2: return "Original";
            case 3: return "Stretch";
            case 4: return "16:9";
            case 5: return "4:3";
            case 6: return "18:9";
            case 7: return "19.5:9";
            case 8: return "20:9";
            case 9: return "21:9";
            case 10: return "1.85:1";
            case 11: return "2.21:1";
            case 12: return "2.35:1";
            case 13: return "2.39:1";
            default: return "Fit";
        }
    }

    private void cycleNextRatio() {
        int[] cycleModes = {0, 1, 2, 3, 4, 5};
        int nextIndex = 0;
        for (int i = 0; i < cycleModes.length; i++) {
            if (cycleModes[i] == currentAspectRatioMode) {
                nextIndex = (i + 1) % cycleModes.length;
                break;
            }
        }
        applyAspectRatio(cycleModes[nextIndex]);
    }

    /** Width / height of the fixed ratios, 0 for the modes that follow the video. */
    private static float fixedRatio(int mode) {
        switch (mode) {
            case 4: return 16f / 9f;
            case 5: return 4f / 3f;
            case 6: return 18f / 9f;
            case 7: return 19.5f / 9f;
            case 8: return 20f / 9f;
            case 9: return 21f / 9f;
            case 10: return 1.85f;
            case 11: return 2.21f;
            case 12: return 2.35f;
            case 13: return 2.39f;
            default: return 0f;
        }
    }

    private void applyAspectRatio(int mode) {
        if (mode != currentAspectRatioMode) resetZoom();
        currentAspectRatioMode = mode;
        preferences.setAspectRatio(mode); // always remembered, for every video

        if (playerView != null) {
            AspectRatioFrameLayout contentFrame =
                playerView.findViewById(androidx.media3.ui.R.id.exo_content_frame);
            androidx.media3.common.VideoSize videoSize = player != null ? player.getVideoSize() : null;
            float ratio = fixedRatio(mode); // the same shape in portrait and landscape
            if (ratio == 0f && videoSize != null && videoSize.width > 0 && videoSize.height > 0) {
                ratio = videoSize.width * videoSize.pixelWidthHeightRatio / videoSize.height;
            }
            if (contentFrame != null) contentFrame.setAspectRatio(ratio);
            playerView.setResizeMode(mode == 1 ? AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                    : mode == 3 ? AspectRatioFrameLayout.RESIZE_MODE_FILL
                    : AspectRatioFrameLayout.RESIZE_MODE_FIT);
        }

        if (appVideoScaleType != null && mode >= 0 && mode < RATIO_ICONS.length) {
            appVideoScaleType.setVisibility(View.VISIBLE);
            appVideoScaleType.setImageResource(RATIO_ICONS[mode]);
        }
        if (tvScaleTypeText != null) {
            tvScaleTypeText.setVisibility(View.GONE);
        }
    }

    private static final int ROTATE_AUTO = 0;
    private static final int ROTATE_LANDSCAPE = 1;
    private static final int ROTATE_PORTRAIT = 2;
    private static final int ROTATE_MATCH_VIDEO = 3; // only from Settings
    private int rotateMode = ROTATE_AUTO;

    /** Rotate button: auto rotate, locked landscape, locked portrait, and round again. */
    private void toggleOrientation() {
        rotateMode = rotateMode == ROTATE_AUTO || rotateMode == ROTATE_MATCH_VIDEO ? ROTATE_LANDSCAPE
                : rotateMode == ROTATE_LANDSCAPE ? ROTATE_PORTRAIT : ROTATE_AUTO;
        applyRotateMode();
        Toast.makeText(this, rotateMode == ROTATE_LANDSCAPE ? "Landscape"
                : rotateMode == ROTATE_PORTRAIT ? "Portrait" : "Auto rotate", Toast.LENGTH_SHORT).show();
    }

    private void applyRotateMode() {
        if (rotateMode == ROTATE_LANDSCAPE) {
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
        } else if (rotateMode == ROTATE_PORTRAIT) {
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
        } else if (rotateMode == ROTATE_AUTO) {
            // Follows the phone even when the system's own rotation is locked
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR);
        }
        if (rotation != null) {
            rotation.setImageResource(rotateMode == ROTATE_LANDSCAPE ? R.drawable.ic_rotate_landscape
                    : rotateMode == ROTATE_PORTRAIT ? R.drawable.ic_rotate_portrait : R.drawable.ic_rotation);
        }
        TextView label = findViewById(R.id.rotate_label);
        if (label != null) {
            label.setText(rotateMode == ROTATE_LANDSCAPE ? "Landscape"
                    : rotateMode == ROTATE_PORTRAIT ? "Portrait" : "Auto Rotate");
        }
    }

    /** Landscape has room for 10-second jumps and a speed button in the bottom row. */
    private void updateLandscapeButtons() {
        boolean landscape = getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
        int visibility = landscape ? View.VISIBLE : View.GONE;
        videoFb10.setVisibility(visibility);
        videoFf10.setVisibility(visibility);
        View speed = findViewById(R.id.speed_landscape);
        if (speed != null) speed.setVisibility(visibility);

        int gap = Math.round((landscape ? 32 : 20) * getResources().getDisplayMetrics().density);
        ((ViewGroup.MarginLayoutParams) videoPrevious.getLayoutParams()).setMarginEnd(gap);
        ((ViewGroup.MarginLayoutParams) videoNext.getLayoutParams()).setMarginStart(gap);
        videoPrevious.requestLayout();
    }

    private void toggleNightMode() {
        boolean night = !preferences.isNightMode();
        preferences.setNightMode(night);
        nightModeMask.setVisibility(night ? View.VISIBLE : View.GONE);
        Toast.makeText(this, night ? "Night Mode Enabled" : "Night Mode Disabled", Toast.LENGTH_SHORT).show();
    }

    private void handleAbRepeat() {
        abRepeatLayout.setVisibility(View.VISIBLE);
        if (repeatPointA >= 0) {
            tvStartSet.setText(FormatUtils.formatDuration(repeatPointA));
        } else {
            tvStartSet.setText("A");
        }
        if (repeatPointB >= 0) {
            tvEndSet.setText(FormatUtils.formatDuration(repeatPointB));
        } else {
            tvEndSet.setText("B");
        }
    }

    private void toggleMirror() {
        isMirrored = !isMirrored;
        applyZoom();
        Toast.makeText(this, isMirrored ? "Video Mirrored" : "Mirror Off", Toast.LENGTH_SHORT).show();
    }

    private void toggleMute() {
        isMuted = !isMuted;
        if (player != null) {
            player.setVolume(isMuted ? 0f : 1f);
        }
        mute.setImageResource(isMuted ? R.drawable.ic_mute_on : R.drawable.ic_mute_off);
        Toast.makeText(this, isMuted ? "Muted" : "Unmuted", Toast.LENGTH_SHORT).show();
    }

    private long seekIntervalMs() {
        return preferences.getSeekIntervalSec() * 1000L;
    }

    /** Opened with a folder's "Background Play": the sound goes on after leaving the player. */
    private void applyBackgroundPlayExtra() {
        if (!getIntent().getBooleanExtra(EXTRA_BACKGROUND_PLAY, false)) return;
        isBackgroundPlayEnabled = true;
        Toast.makeText(this, "Background play is on. Leave the app and the sound keeps playing", Toast.LENGTH_SHORT).show();
    }

    private void toggleBackgroundPlay() {
        isBackgroundPlayEnabled = !isBackgroundPlayEnabled;
        preferences.setSavedBackgroundPlay(isBackgroundPlayEnabled);
        Toast.makeText(this, "Background play " + (isBackgroundPlayEnabled ? "enabled" : "disabled"), Toast.LENGTH_SHORT).show();
    }

    private Dialog activeSheetDialog;

    private Dialog createPlayerSheetDialog(View sheetView) {
        boolean isLandscape = getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
        if (!isLandscape) {
            BottomSheetDialog bsd = new BottomSheetDialog(this, R.style.BottomSheetDialogTheme);
            bsd.setContentView(sheetView);
            activeSheetDialog = bsd;
            return bsd;
        }

        // Landscape Right-Side Drawer Dialog matching original Zevix
        Dialog dialog = new Dialog(this, R.style.Theme_Zevix_SideSheet);

        FrameLayout rootContainer = new FrameLayout(this);
        rootContainer.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        rootContainer.setBackgroundColor(Color.TRANSPARENT);

        DisplayMetrics dm = getResources().getDisplayMetrics();
        int minWidth = (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 360, dm);
        int maxWidth = (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 440, dm);
        int calcWidth = (int) (dm.widthPixels * 0.45f);
        int panelWidth = Math.max(minWidth, Math.min(calcWidth, maxWidth));

        FrameLayout.LayoutParams panelParams = new FrameLayout.LayoutParams(
                panelWidth, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.END);
        sheetView.setLayoutParams(panelParams);
        sheetView.setBackgroundResource(R.drawable.bg_dialog_dark_left_radius);
        sheetView.setClickable(true);

        if (sheetView instanceof androidx.core.widget.NestedScrollView) {
            ((androidx.core.widget.NestedScrollView) sheetView).setFillViewport(true);
        } else {
            View scrollView = sheetView.findViewById(R.id.scroll_view);
            if (scrollView == null && sheetView instanceof ViewGroup) {
                ViewGroup vg = (ViewGroup) sheetView;
                for (int i = 0; i < vg.getChildCount(); i++) {
                    View child = vg.getChildAt(i);
                    if (child instanceof androidx.core.widget.NestedScrollView || child instanceof ScrollView) {
                        scrollView = child;
                        break;
                    }
                }
            }
            if (scrollView != null && scrollView.getLayoutParams() instanceof LinearLayout.LayoutParams) {
                LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) scrollView.getLayoutParams();
                lp.height = 0;
                lp.weight = 1.0f;
                scrollView.setLayoutParams(lp);
            }
        }

        rootContainer.addView(sheetView);
        dialog.setContentView(rootContainer);

        // Clicking dimmed area outside panel dismisses with animation
        rootContainer.setOnClickListener(v -> dismissPlayerSheetDialog(dialog, sheetView));

        // Back button inside panel also dismisses with animation
        View backBtn = sheetView.findViewById(R.id.iv_back);
        if (backBtn != null) {
            backBtn.setOnClickListener(v -> dismissPlayerSheetDialog(dialog, sheetView));
        }

        Window window = dialog.getWindow();
        if (window != null) {
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));

            // Prevent system bars popping up in immersive player mode
            window.setFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE);
            dialog.setOnShowListener(d -> {
                window.clearFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE);
                WindowInsetsControllerCompat insetsController = WindowCompat.getInsetsController(window, window.getDecorView());
                if (insetsController != null) {
                    insetsController.hide(WindowInsetsCompat.Type.systemBars());
                    insetsController.setSystemBarsBehavior(WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                }
                sheetView.startAnimation(AnimationUtils.loadAnimation(this, R.anim.right_in));
            });
        }

        activeSheetDialog = dialog;
        return dialog;
    }

    private void dismissPlayerSheetDialog(Dialog dialog, View panelView) {
        if (dialog == null || !dialog.isShowing()) return;
        boolean isLandscape = getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
        if (!isLandscape || panelView == null) {
            dialog.dismiss();
            activeSheetDialog = null;
            return;
        }
        try {
            Animation outAnim = AnimationUtils.loadAnimation(this, R.anim.right_out);
            outAnim.setAnimationListener(new Animation.AnimationListener() {
                @Override public void onAnimationStart(Animation animation) {}
                @Override
                public void onAnimationEnd(Animation animation) {
                    try {
                        dialog.dismiss();
                    } catch (Exception ignored) {}
                    activeSheetDialog = null;
                }
                @Override public void onAnimationRepeat(Animation animation) {}
            });
            panelView.startAnimation(outAnim);
        } catch (Exception e) {
            dialog.dismiss();
            activeSheetDialog = null;
        }
    }

    private void showSpeedBottomSheet() {
        View sheetView = getLayoutInflater().inflate(R.layout.dialog_player_speed, null);
        Dialog dialog = createPlayerSheetDialog(sheetView);

        sheetView.findViewById(R.id.iv_back).setOnClickListener(v -> dismissPlayerSheetDialog(dialog, sheetView));
        TextView tvSpeed = sheetView.findViewById(R.id.speed_value_text);
        SeekBar sbSpeed = sheetView.findViewById(R.id.speed_seekbar);

        int[] btnIds = {R.id.speed_text_025, R.id.speed_text_050, R.id.speed_text_100, R.id.speed_text_125,
                R.id.speed_text_150, R.id.speed_text_200, R.id.speed_text_400, R.id.speed_text_800};
        float[] spdValues = {0.25f, 0.5f, 1.0f, 1.25f, 1.5f, 2.0f, 4.0f, 8.0f};

        Runnable refresh = () -> {
            tvSpeed.setText(String.format(java.util.Locale.US, "%.2fx", currentSpeed));
            for (int i = 0; i < btnIds.length; i++) {
                boolean selected = Math.abs(spdValues[i] - currentSpeed) < 0.01f;
                sheetView.findViewById(btnIds[i]).setBackgroundResource(
                        selected ? R.drawable.bg_accent_btn20 : R.drawable.bg_2a2a2a_btn20);
            }
        };
        sbSpeed.setProgress(speedToProgress(currentSpeed, sbSpeed.getMax()));
        refresh.run();

        sbSpeed.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int p, boolean fromUser) {
                if (fromUser) {
                    setPlayerSpeed(progressToSpeed(p, seekBar.getMax()));
                    refresh.run();
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        for (int i = 0; i < btnIds.length; i++) {
            final float val = spdValues[i];
            sheetView.findViewById(btnIds[i]).setOnClickListener(v -> {
                setPlayerSpeed(val);
                sbSpeed.setProgress(speedToProgress(val, sbSpeed.getMax()));
                refresh.run();
            });
        }

        // Advanced settings
        View advanced = sheetView.findViewById(R.id.layout_speed_advanced);
        View arrow = sheetView.findViewById(R.id.iv_speed_advanced);
        sheetView.findViewById(R.id.row_speed_advanced).setOnClickListener(v -> {
            boolean show = advanced.getVisibility() != View.VISIBLE;
            advanced.setVisibility(show ? View.VISIBLE : View.GONE);
            arrow.setRotation(show ? 90f : 270f);
        });
        SwitchCompat swRemember = sheetView.findViewById(R.id.sw_remember_speed);
        swRemember.setChecked(preferences.isRememberSpeed());
        swRemember.setOnCheckedChangeListener((b, checked) -> preferences.setRememberSpeed(checked));
        SwitchCompat swSilence = sheetView.findViewById(R.id.sw_skip_silence);
        swSilence.setChecked(preferences.isSkipSilence());
        swSilence.setOnCheckedChangeListener((b, checked) -> {
            preferences.setSkipSilence(checked);
            if (player != null) player.setSkipSilenceEnabled(checked);
        });

        dialog.show();
    }

    // The slider gives more room to slow speeds: 1x sits about a fifth of the way along.
    private static float progressToSpeed(int progress, int max) {
        double speed = 0.25 + 7.75 * Math.pow(progress / (double) max, 1.5);
        return Math.round(speed * 20.0) / 20f;
    }

    private static int speedToProgress(float speed, int max) {
        double part = Math.max(0, Math.min(1, (speed - 0.25) / 7.75));
        return (int) Math.round(Math.pow(part, 1 / 1.5) * max);
    }

    private void setPlayerSpeed(float speed) {
        currentSpeed = speed;
        if (preferences != null) preferences.setSavedSpeed(speed);
        if (player != null) {
            player.setPlaybackParameters(new PlaybackParameters(currentSpeed));
        }
        if (speedText != null) {
            speedText.setText(String.format(java.util.Locale.US, "%.2fX", currentSpeed).replace(".00", ""));
        }
    }

    private void showAudioTrackBottomSheet() {
        if (player == null) return;
        View sheetView = getLayoutInflater().inflate(R.layout.dialog_player_audio, null);
        Dialog dialog = createPlayerSheetDialog(sheetView);

        sheetView.findViewById(R.id.iv_back).setOnClickListener(v -> dismissPlayerSheetDialog(dialog, sheetView));
        LinearLayout layoutTracks = sheetView.findViewById(R.id.layout_audio_tracks);

        Tracks tracks = player.getCurrentTracks();
        List<Tracks.Group> audioGroups = new ArrayList<>();
        for (Tracks.Group group : tracks.getGroups()) {
            if (group.getType() == androidx.media3.common.C.TRACK_TYPE_AUDIO) {
                audioGroups.add(group);
            }
        }

        if (audioGroups.isEmpty()) {
            TextView tvDefault = new TextView(this);
            tvDefault.setText("1. Default Audio Track");
            tvDefault.setTextColor(getResources().getColor(R.color.accent_color, getTheme()));
            tvDefault.setPadding(24, 24, 24, 24);
            tvDefault.setTextSize(15);
            tvDefault.setBackgroundResource(R.drawable.bg_common_btn_light);
            layoutTracks.addView(tvDefault);
        } else {
            int trackIdx = 1;
            for (Tracks.Group group : audioGroups) {
                for (int i = 0; i < group.length; i++) {
                    final Tracks.Group targetGroup = group;
                    final int targetTrack = i;
                    androidx.media3.common.Format format = group.getTrackFormat(i);
                    String lang = format.language != null ? format.language.toUpperCase() : "Track " + trackIdx;
                    String label = trackIdx + ". " + lang + (format.channelCount > 2 ? " (Surround)" : " (Stereo)");

                    TextView tvTrack = new TextView(this);
                    tvTrack.setText(label);
                    boolean isSelected = group.isTrackSelected(i);
                    tvTrack.setTextColor(isSelected ? getResources().getColor(R.color.accent_color, getTheme()) : 0xffffffff);
                    tvTrack.setPadding(24, 24, 24, 24);
                    tvTrack.setTextSize(15);
                    tvTrack.setBackgroundResource(R.drawable.bg_common_btn_light);
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    lp.bottomMargin = 8;
                    tvTrack.setLayoutParams(lp);

                    tvTrack.setOnClickListener(v -> {
                        player.setTrackSelectionParameters(
                                player.getTrackSelectionParameters()
                                        .buildUpon()
                                        .setOverrideForType(new TrackSelectionOverride(targetGroup.getMediaTrackGroup(), targetTrack))
                                        .build());
                        Toast.makeText(this, "Selected: " + label, Toast.LENGTH_SHORT).show();
                        dismissPlayerSheetDialog(dialog, sheetView);
                    });

                    layoutTracks.addView(tvTrack);
                    trackIdx++;
                }
            }
        }

        sheetView.findViewById(R.id.tv_audio_delay).setOnClickListener(v -> {
            dismissPlayerSheetDialog(dialog, sheetView);
            Toast.makeText(this, "Audio sync offset: 0.0s", Toast.LENGTH_SHORT).show();
        });

        dialog.show();
    }

    private void showSubtitleBottomSheet() {
        View sheetView = getLayoutInflater().inflate(R.layout.dialog_player_subtitle_menu, null);
        Dialog dialog = createPlayerSheetDialog(sheetView);

        sheetView.findViewById(R.id.iv_back).setOnClickListener(v -> dismissPlayerSheetDialog(dialog, sheetView));
        androidx.appcompat.widget.SwitchCompat swSub = sheetView.findViewById(R.id.sw_subtitle);
        TextView tvContent = sheetView.findViewById(R.id.tv_subtitle_content);

        swSub.setChecked(preferences.isSubtitleEnabled());
        tvContent.setText(currentSubtitleLabel());

        swSub.setOnCheckedChangeListener((btn, isChecked) -> {
            setSubtitlesOn(isChecked);
            tvContent.setText(isChecked ? currentSubtitleLabel() : "None");
        });

        sheetView.findViewById(R.id.cl_current_subtitle).setOnClickListener(v -> {
            dismissPlayerSheetDialog(dialog, sheetView);
            showSubtitleTrackDialog();
        });

        sheetView.findViewById(R.id.tv_subtitle_style).setOnClickListener(v -> {
            dismissPlayerSheetDialog(dialog, sheetView);
            showSubtitleStyleSheet();
        });

        sheetView.findViewById(R.id.tv_import_file).setOnClickListener(v -> {
            dismissPlayerSheetDialog(dialog, sheetView);
            openSubtitlePicker();
        });

        sheetView.findViewById(R.id.tv_subtitle_delay).setOnClickListener(v -> {
            dismissPlayerSheetDialog(dialog, sheetView);
            if (externalSubtitleUri == null) {
                Toast.makeText(this, "Open a .srt or .vtt file first to adjust its timing", Toast.LENGTH_LONG).show();
                return;
            }
            adjustSubtitleLayout.setVisibility(View.VISIBLE);
        });

        dialog.show();
    }

    private void setSubtitlesOn(boolean on) {
        preferences.setSubtitleEnabled(on);
        if (player != null) {
            player.setTrackSelectionParameters(player.getTrackSelectionParameters().buildUpon()
                    .setTrackTypeDisabled(androidx.media3.common.C.TRACK_TYPE_TEXT, !on)
                    .build());
        }
    }

    private static String subtitleTrackLabel(androidx.media3.common.Format format, int number) {
        if (format.label != null && !format.label.isEmpty()) return format.label;
        if (format.language != null && !format.language.isEmpty()) {
            return new java.util.Locale(format.language).getDisplayLanguage();
        }
        return "Subtitle " + number;
    }

    private String currentSubtitleLabel() {
        if (player == null || !preferences.isSubtitleEnabled()) return "None";
        int number = 1;
        for (Tracks.Group group : player.getCurrentTracks().getGroups()) {
            if (group.getType() != androidx.media3.common.C.TRACK_TYPE_TEXT) continue;
            for (int i = 0; i < group.length; i++, number++) {
                if (group.isTrackSelected(i)) return subtitleTrackLabel(group.getTrackFormat(i), number);
            }
        }
        return "None";
    }

    /** Pick one of the video's subtitle tracks, or none. */
    private void showSubtitleTrackDialog() {
        if (player == null) return;
        List<String> labels = new ArrayList<>();
        List<TrackSelectionOverride> choices = new ArrayList<>();
        labels.add("None");
        choices.add(null);
        int selected = 0;
        for (Tracks.Group group : player.getCurrentTracks().getGroups()) {
            if (group.getType() != androidx.media3.common.C.TRACK_TYPE_TEXT) continue;
            for (int i = 0; i < group.length; i++) {
                if (group.isTrackSelected(i)) selected = labels.size();
                labels.add(subtitleTrackLabel(group.getTrackFormat(i), labels.size()));
                choices.add(new TrackSelectionOverride(group.getMediaTrackGroup(), i));
            }
        }
        if (labels.size() == 1) {
            Toast.makeText(this, "This video has no subtitles. Use Open file to add one.", Toast.LENGTH_LONG).show();
            return;
        }
        new AlertDialog.Builder(this, R.style.Theme_ZevixPro_Dialog)
                .setTitle("Current subtitle")
                .setSingleChoiceItems(labels.toArray(new String[0]), selected, (d, which) -> {
                    TrackSelectionOverride choice = choices.get(which);
                    setSubtitlesOn(choice != null);
                    if (choice != null && player != null) {
                        player.setTrackSelectionParameters(player.getTrackSelectionParameters().buildUpon()
                                .setOverrideForType(choice)
                                .build());
                    }
                    d.dismiss();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private static final int[] SUBTITLE_COLORS = {
            0xFFFFFFFF, 0xFFFFEB3B, 0xFF4CAF50, 0xFF29B6F6, 0xFFFF9800, 0xFFF06292
    };

    private void applySubtitleStyle() {
        androidx.media3.ui.SubtitleView view = playerView.getSubtitleView();
        if (view == null) return;
        boolean builtIn = preferences.isSubtitleBuiltInStyle();
        view.setApplyEmbeddedStyles(builtIn);
        view.setApplyEmbeddedFontSizes(builtIn);
        view.setStyle(new androidx.media3.ui.CaptionStyleCompat(
                preferences.getSubtitleColor(),
                preferences.isSubtitleBackground() ? 0xB0000000 : Color.TRANSPARENT,
                Color.TRANSPARENT,
                androidx.media3.ui.CaptionStyleCompat.EDGE_TYPE_OUTLINE,
                Color.BLACK,
                null));
        view.setFractionalTextSize(androidx.media3.ui.SubtitleView.DEFAULT_TEXT_SIZE_FRACTION
                * preferences.getSubtitleSize() / 100f);
        view.setBottomPaddingFraction(preferences.getSubtitlePosition() / 100f);
    }

    private void showSubtitleStyleSheet() {
        View sheetView = getLayoutInflater().inflate(R.layout.dialog_player_subtitle_style, null);
        Dialog dialog = createPlayerSheetDialog(sheetView);
        sheetView.findViewById(R.id.iv_back).setOnClickListener(v -> dismissPlayerSheetDialog(dialog, sheetView));

        // Size: 50% to 200% in steps of 10
        SeekBar sbSize = sheetView.findViewById(R.id.sb_sub_size);
        TextView tvSize = sheetView.findViewById(R.id.tv_sub_size);
        sbSize.setProgress((preferences.getSubtitleSize() - 50) / 10);
        tvSize.setText(preferences.getSubtitleSize() + "%");
        sbSize.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (!fromUser) return;
                preferences.setSubtitleSize(50 + progress * 10);
                tvSize.setText((50 + progress * 10) + "%");
                applySubtitleStyle();
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        // Position: distance from the bottom, in % of the video height
        SeekBar sbPosition = sheetView.findViewById(R.id.sb_sub_position);
        TextView tvPosition = sheetView.findViewById(R.id.tv_sub_position);
        sbPosition.setProgress(preferences.getSubtitlePosition());
        tvPosition.setText(preferences.getSubtitlePosition() + "%");
        sbPosition.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (!fromUser) return;
                preferences.setSubtitlePosition(progress);
                tvPosition.setText(progress + "%");
                applySubtitleStyle();
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        // Color dots
        LinearLayout colors = sheetView.findViewById(R.id.layout_sub_colors);
        float density = getResources().getDisplayMetrics().density;
        for (int color : SUBTITLE_COLORS) {
            View dot = new View(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams((int) (32 * density), (int) (32 * density));
            lp.setMargins((int) (6 * density), 0, (int) (6 * density), 0);
            dot.setTag(color);
            dot.setOnClickListener(v -> {
                preferences.setSubtitleColor(color);
                applySubtitleStyle();
                paintSubtitleColorDots(colors);
            });
            colors.addView(dot, lp);
        }
        paintSubtitleColorDots(colors);

        SwitchCompat swBackground = sheetView.findViewById(R.id.sw_sub_background);
        swBackground.setChecked(preferences.isSubtitleBackground());
        swBackground.setOnCheckedChangeListener((b, checked) -> {
            preferences.setSubtitleBackground(checked);
            applySubtitleStyle();
        });
        SwitchCompat swRemember = sheetView.findViewById(R.id.sw_sub_remember);
        swRemember.setChecked(preferences.isRememberSubtitleStyle());
        swRemember.setOnCheckedChangeListener((b, checked) -> preferences.setRememberSubtitleStyle(checked));

        dialog.show();
    }

    private void paintSubtitleColorDots(LinearLayout colors) {
        float density = getResources().getDisplayMetrics().density;
        for (int i = 0; i < colors.getChildCount(); i++) {
            View dot = colors.getChildAt(i);
            int color = (Integer) dot.getTag();
            android.graphics.drawable.GradientDrawable circle = new android.graphics.drawable.GradientDrawable();
            circle.setShape(android.graphics.drawable.GradientDrawable.OVAL);
            circle.setColor(color);
            if (color == preferences.getSubtitleColor()) {
                circle.setStroke((int) (3 * density), getResources().getColor(R.color.accent_color, getTheme()));
            }
            dot.setBackground(circle);
        }
    }

    // ---- Subtitle timing (external .srt / .vtt files) ----

    private final Handler subtitleSyncHandler = new Handler(Looper.getMainLooper());

    private void resetSubtitleOffset() {
        subtitleSyncHandler.removeCallbacksAndMessages(null);
        subtitleOffsetSec = 0f;
        if (adjustText != null) adjustText.setText("0.0s");
        if (adjustSubtitleLayout != null) adjustSubtitleLayout.setVisibility(View.GONE);
    }

    private void changeSubtitleOffset(float delta) {
        subtitleOffsetSec = Math.round((subtitleOffsetSec + delta) * 10f) / 10f;
        adjustText.setText(String.format(java.util.Locale.US, "%+.1fs", subtitleOffsetSec));
        // Reload once, after the last tap
        subtitleSyncHandler.removeCallbacksAndMessages(null);
        subtitleSyncHandler.postDelayed(this::applySubtitleOffset, 600);
    }

    /** Writes a copy of the subtitle file with every time shifted, and plays that copy. */
    private void applySubtitleOffset() {
        if (player == null || externalSubtitleUri == null) return;
        try {
            byte[] data;
            try (InputStream in = getContentResolver().openInputStream(externalSubtitleUri)) {
                if (in == null) throw new java.io.IOException("no data");
                java.io.ByteArrayOutputStream buffer = new java.io.ByteArrayOutputStream();
                byte[] chunk = new byte[8192];
                int n;
                while ((n = in.read(chunk)) > 0) buffer.write(chunk, 0, n);
                data = buffer.toByteArray();
            }
            // ISO-8859-1 keeps every byte as it is, whatever the file's real encoding
            java.nio.charset.Charset raw = java.nio.charset.StandardCharsets.ISO_8859_1;
            String shifted = com.app.zevix.utils.SubtitleShifter.shift(new String(data, raw),
                    Math.round(subtitleOffsetSec * 1000f));
            if (shifted == null) {
                Toast.makeText(this, "Timing can only be adjusted for .srt and .vtt files", Toast.LENGTH_SHORT).show();
                return;
            }
            File copy = new File(getCacheDir(), "subtitle_synced");
            try (FileOutputStream out = new FileOutputStream(copy)) {
                out.write(shifted.getBytes(raw));
            }
            attachSubtitle(Uri.fromFile(copy), externalSubtitleMime, externalSubtitleName);
        } catch (Exception e) {
            Toast.makeText(this, "Could not adjust subtitle timing", Toast.LENGTH_SHORT).show();
        }
    }

    private final ActivityResultLauncher<String[]> subtitlePickerLauncher =
            registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri != null) {
                    loadExternalSubtitle(uri);
                }
            });

    private void openSubtitlePicker() {
        try {
            playAfterPicking = player != null && player.getPlayWhenReady();
            pickingSubtitle = true;
            subtitlePickerLauncher.launch(new String[]{"*/*"});
        } catch (Exception e) {
            pickingSubtitle = false;
            Toast.makeText(this, "Unable to open file picker", Toast.LENGTH_SHORT).show();
        }
    }

    private MediaItem.SubtitleConfiguration externalSubtitle;
    private Uri externalSubtitleUri;
    private String externalSubtitleMime;
    private String externalSubtitleName;
    private boolean skipResumePrompt = false;
    private boolean pickingSubtitle = false;
    private boolean playAfterPicking = false;
    private AlertDialog resumeDialog;

    /** Attach a subtitle file (.srt/.vtt/.ass/.ssa/.ttml) to the current video and keep playing. */
    private void loadExternalSubtitle(Uri uri) {
        if (player == null || currentVideo == null) return;
        try {
            try {
                getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
            } catch (Exception ignored) {}

            String name = null;
            try (android.database.Cursor c = getContentResolver().query(uri,
                    new String[]{android.provider.OpenableColumns.DISPLAY_NAME}, null, null, null)) {
                if (c != null && c.moveToFirst()) name = c.getString(0);
            } catch (Exception ignored) {}
            if (name == null) name = uri.getLastPathSegment() != null ? uri.getLastPathSegment() : "subtitle";
            String lower = name.toLowerCase(java.util.Locale.US);

            String mime;
            if (lower.endsWith(".vtt")) mime = androidx.media3.common.MimeTypes.TEXT_VTT;
            else if (lower.endsWith(".ass") || lower.endsWith(".ssa")) mime = androidx.media3.common.MimeTypes.TEXT_SSA;
            else if (lower.endsWith(".ttml") || lower.endsWith(".xml") || lower.endsWith(".dfxp")) mime = androidx.media3.common.MimeTypes.APPLICATION_TTML;
            else if (lower.endsWith(".srt")) mime = androidx.media3.common.MimeTypes.APPLICATION_SUBRIP;
            else {
                Toast.makeText(this, "Unsupported subtitle file", Toast.LENGTH_SHORT).show();
                return;
            }

            externalSubtitleUri = uri;
            externalSubtitleMime = mime;
            externalSubtitleName = name;
            resetSubtitleOffset();
            attachSubtitle(uri, mime, name);
            Toast.makeText(this, "Subtitle loaded: " + name, Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, "Failed to load subtitle", Toast.LENGTH_SHORT).show();
        }
    }

    private void attachSubtitle(Uri uri, String mime, String name) {
        externalSubtitle = new MediaItem.SubtitleConfiguration.Builder(uri)
                .setMimeType(mime)
                .setLabel(name)
                .setSelectionFlags(androidx.media3.common.C.SELECTION_FLAG_DEFAULT)
                .build();

        long pos = player.getCurrentPosition();
        boolean wasPlaying = player.getPlayWhenReady();
        MediaItem item = new MediaItem.Builder()
                .setUri(currentVideo.getUri())
                .setSubtitleConfigurations(java.util.Collections.singletonList(externalSubtitle))
                .build();
        player.setTrackSelectionParameters(player.getTrackSelectionParameters().buildUpon()
                .clearOverridesOfType(androidx.media3.common.C.TRACK_TYPE_TEXT)
                .build());
        player.setMediaItem(item, pos);
        setSubtitlesOn(true);
        player.prepare();
        player.setPlayWhenReady(wasPlaying);
        subtitleText.setVisibility(View.GONE);
    }

    private int enhancerPreset = 0;

    private void applyVisualEnhancer() {
        View surface = playerView.getVideoSurfaceView();
        if (surface instanceof TextureView) {
            android.graphics.Paint paint = new android.graphics.Paint();
            paint.setColorFilter(VisualEnhancer.filter(enhancerPreset));
            ((TextureView) surface).setLayerPaint(paint);
        }
    }

    /** Grid of picture presets, each previewed on the current frame. */
    private void showVisualBoostDialog() {
        View sheetView = getLayoutInflater().inflate(R.layout.dialog_player_visual_boost, null);
        Dialog dialog = createPlayerSheetDialog(sheetView);
        sheetView.findViewById(R.id.iv_back).setOnClickListener(v -> dismissPlayerSheetDialog(dialog, sheetView));

        Bitmap frame = null;
        View surface = playerView.getVideoSurfaceView();
        if (surface instanceof TextureView && surface.getWidth() > 0 && surface.getHeight() > 0) {
            int w = 360;
            int h = Math.max(1, w * surface.getHeight() / surface.getWidth());
            try { frame = ((TextureView) surface).getBitmap(w, h); } catch (Exception ignored) {}
        }

        android.widget.GridLayout grid = sheetView.findViewById(R.id.enhancer_grid);
        float density = getResources().getDisplayMetrics().density;
        List<View> outlines = new ArrayList<>();
        for (int i = 0; i < VisualEnhancer.NAMES.length; i++) {
            final int preset = i;
            FrameLayout tile = new FrameLayout(this);
            tile.setBackgroundResource(R.drawable.bg_enhancer_tile);
            tile.setClipToOutline(true);

            ImageView image = new ImageView(this);
            image.setScaleType(ImageView.ScaleType.CENTER_CROP);
            if (frame != null) image.setImageBitmap(frame);
            image.setColorFilter(VisualEnhancer.filter(preset));
            tile.addView(image, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

            TextView name = new TextView(this);
            name.setText(VisualEnhancer.NAMES[preset]);
            name.setTextColor(Color.WHITE);
            name.setTextSize(12);
            name.setGravity(Gravity.CENTER);
            name.setShadowLayer(6f, 0f, 1f, Color.BLACK);
            name.setPadding(0, 0, 0, (int) (8 * density));
            tile.addView(name, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM));

            View outline = new View(this);
            outline.setBackgroundResource(R.drawable.bg_enhancer_tile_selected);
            outline.setVisibility(preset == enhancerPreset ? View.VISIBLE : View.GONE);
            tile.addView(outline, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            outlines.add(outline);

            tile.setOnClickListener(v -> {
                enhancerPreset = preset;
                preferences.setEnhancerPreset(preset);
                applyVisualEnhancer();
                for (int j = 0; j < outlines.size(); j++) {
                    outlines.get(j).setVisibility(j == preset ? View.VISIBLE : View.GONE);
                }
            });

            android.widget.GridLayout.LayoutParams lp = new android.widget.GridLayout.LayoutParams(
                    android.widget.GridLayout.spec(android.widget.GridLayout.UNDEFINED),
                    android.widget.GridLayout.spec(android.widget.GridLayout.UNDEFINED, 1f));
            lp.width = 0;
            lp.height = (int) (96 * density);
            int margin = (int) (6 * density);
            lp.setMargins(margin, margin, margin, margin);
            grid.addView(tile, lp);
        }

        SwitchCompat swAll = sheetView.findViewById(R.id.sw_apply_all);
        swAll.setChecked(preferences.isEnhancerForAll());
        swAll.setOnCheckedChangeListener((b, checked) -> {
            preferences.setEnhancerForAll(checked);
            preferences.setEnhancerPreset(enhancerPreset);
        });

        dialog.show();
    }

    private void showQueueBottomSheet() {
        if (playlist == null || playlist.isEmpty()) return;
        View sheetView = getLayoutInflater().inflate(R.layout.dialog_player_playlist, null);
        Dialog dialog = createPlayerSheetDialog(sheetView);

        sheetView.findViewById(R.id.iv_back).setOnClickListener(v -> dismissPlayerSheetDialog(dialog, sheetView));

        TextView tvCount = sheetView.findViewById(R.id.play_list_count);
        tvCount.setText("(" + playlist.size() + ")");

        TextView tvRepeat = sheetView.findViewById(R.id.repeat_mode_text);
        ImageView ivRepeat = sheetView.findViewById(R.id.repeat_mode);
        updateRepeatModeDisplay(tvRepeat, ivRepeat);

        View.OnClickListener repeatClick = v -> {
            cycleRepeatMode();
            updateRepeatModeDisplay(tvRepeat, ivRepeat);
        };
        tvRepeat.setOnClickListener(repeatClick);
        ivRepeat.setOnClickListener(repeatClick);

        RecyclerView rv = sheetView.findViewById(R.id.rv_play_list);
        rv.setLayoutManager(new LinearLayoutManager(this));
        rv.setAdapter(new QueueAdapter(playlist, currentIndex, position -> {
            playVideoAtIndex(position);
            dismissPlayerSheetDialog(dialog, sheetView);
        }, removedPos -> {
            if (playlist.size() > 1) {
                playlist.remove(removedPos);
                if (removedPos < currentIndex) currentIndex--;
                tvCount.setText("(" + playlist.size() + ")");
                if (rv.getAdapter() != null) rv.getAdapter().notifyItemRemoved(removedPos);
            } else {
                Toast.makeText(this, "Cannot remove the only playing video", Toast.LENGTH_SHORT).show();
            }
        }));

        dialog.show();
    }

    private void updateRatioDialogUI(View sheetView, int activeMode) {
        if (sheetView == null) return;

        ImageView ivFit = sheetView.findViewById(R.id.iv_ratio_fit);
        TextView tvFit = sheetView.findViewById(R.id.tv_ratio_fit);
        ImageView ivFill = sheetView.findViewById(R.id.iv_ratio_fill);
        TextView tvFill = sheetView.findViewById(R.id.tv_ratio_fill);
        ImageView ivOriginal = sheetView.findViewById(R.id.iv_ratio_original);
        TextView tvOriginal = sheetView.findViewById(R.id.tv_ratio_original);
        ImageView ivStretch = sheetView.findViewById(R.id.iv_ratio_stretch);
        TextView tvStretch = sheetView.findViewById(R.id.tv_ratio_stretch);

        int greenColor = Color.parseColor("#25d366");
        int whiteColor = Color.parseColor("#ffffff");
        int unselectedTextColor = Color.parseColor("#ccffffff");

        if (ivFit != null) ivFit.setBackgroundResource(activeMode == 0 ? R.drawable.bg_oval_accent : R.drawable.bg_oval_802a);
        if (tvFit != null) tvFit.setTextColor(activeMode == 0 ? greenColor : whiteColor);

        if (ivFill != null) ivFill.setBackgroundResource(activeMode == 1 ? R.drawable.bg_oval_accent : R.drawable.bg_oval_802a);
        if (tvFill != null) tvFill.setTextColor(activeMode == 1 ? greenColor : whiteColor);

        if (ivOriginal != null) ivOriginal.setBackgroundResource(activeMode == 2 ? R.drawable.bg_oval_accent : R.drawable.bg_oval_802a);
        if (tvOriginal != null) tvOriginal.setTextColor(activeMode == 2 ? greenColor : whiteColor);

        if (ivStretch != null) ivStretch.setBackgroundResource(activeMode == 3 ? R.drawable.bg_oval_accent : R.drawable.bg_oval_802a);
        if (tvStretch != null) tvStretch.setTextColor(activeMode == 3 ? greenColor : whiteColor);

        int[] stdIds = {R.id.tv_ratio_16_9, R.id.tv_ratio_4_3, R.id.tv_ratio_18_9, R.id.tv_ratio_195_9, R.id.tv_ratio_20_9, R.id.tv_ratio_21_9};
        int[] stdModes = {4, 5, 6, 7, 8, 9};
        for (int i = 0; i < stdIds.length; i++) {
            TextView tv = sheetView.findViewById(stdIds[i]);
            if (tv != null) {
                boolean isSel = (activeMode == stdModes[i]);
                tv.setBackgroundResource(isSel ? R.drawable.bg_oval_accent : R.drawable.bg_oval_802a);
                tv.setTextColor(isSel ? whiteColor : unselectedTextColor);
            }
        }

        int[] cinIds = {R.id.tv_ratio_185, R.id.tv_ratio_221, R.id.tv_ratio_235, R.id.tv_ratio_239};
        int[] cinModes = {10, 11, 12, 13};
        for (int i = 0; i < cinIds.length; i++) {
            TextView tv = sheetView.findViewById(cinIds[i]);
            if (tv != null) {
                boolean isSel = (activeMode == cinModes[i]);
                tv.setBackgroundResource(isSel ? R.drawable.bg_oval_accent : R.drawable.bg_oval_802a);
                tv.setTextColor(isSel ? whiteColor : unselectedTextColor);
            }
        }
    }

    private void showRatioBottomSheet() {
        View sheetView = getLayoutInflater().inflate(R.layout.dialog_player_ratio, null);
        Dialog dialog = createPlayerSheetDialog(sheetView);

        sheetView.findViewById(R.id.iv_back).setOnClickListener(v -> dismissPlayerSheetDialog(dialog, sheetView));

        updateRatioDialogUI(sheetView, currentAspectRatioMode);

        sheetView.findViewById(R.id.ll_ratio_fit).setOnClickListener(v -> {
            applyAspectRatio(0);
            updateRatioDialogUI(sheetView, 0);
            dismissPlayerSheetDialog(dialog, sheetView);
        });
        sheetView.findViewById(R.id.ll_ratio_fill).setOnClickListener(v -> {
            applyAspectRatio(1);
            updateRatioDialogUI(sheetView, 1);
            dismissPlayerSheetDialog(dialog, sheetView);
        });
        sheetView.findViewById(R.id.ll_ratio_original).setOnClickListener(v -> {
            applyAspectRatio(2);
            updateRatioDialogUI(sheetView, 2);
            dismissPlayerSheetDialog(dialog, sheetView);
        });
        sheetView.findViewById(R.id.ll_ratio_stretch).setOnClickListener(v -> {
            applyAspectRatio(3);
            updateRatioDialogUI(sheetView, 3);
            dismissPlayerSheetDialog(dialog, sheetView);
        });

        int[] stdIds = {R.id.tv_ratio_16_9, R.id.tv_ratio_4_3, R.id.tv_ratio_18_9, R.id.tv_ratio_195_9, R.id.tv_ratio_20_9, R.id.tv_ratio_21_9};
        int[] stdModes = {4, 5, 6, 7, 8, 9};
        for (int i = 0; i < stdIds.length; i++) {
            final int mode = stdModes[i];
            View tv = sheetView.findViewById(stdIds[i]);
            if (tv != null) {
                tv.setOnClickListener(v -> {
                    applyAspectRatio(mode);
                    updateRatioDialogUI(sheetView, mode);
                    dismissPlayerSheetDialog(dialog, sheetView);
                });
            }
        }

        int[] cinIds = {R.id.tv_ratio_185, R.id.tv_ratio_221, R.id.tv_ratio_235, R.id.tv_ratio_239};
        int[] cinModes = {10, 11, 12, 13};
        for (int i = 0; i < cinIds.length; i++) {
            final int mode = cinModes[i];
            View tv = sheetView.findViewById(cinIds[i]);
            if (tv != null) {
                tv.setOnClickListener(v -> {
                    applyAspectRatio(mode);
                    updateRatioDialogUI(sheetView, mode);
                    dismissPlayerSheetDialog(dialog, sheetView);
                });
            }
        }

        androidx.appcompat.widget.SwitchCompat swDirect = sheetView.findViewById(R.id.sw_ratio_on_tap);
        if (swDirect != null) {
            swDirect.setChecked(preferences.isDirectRatioSwitchEnabled());
            swDirect.setOnCheckedChangeListener((btn, isChecked) -> {
                preferences.setDirectRatioSwitchEnabled(isChecked);
                isDirectRatioSwitchEnabled = isChecked;
            });
        }

        dialog.show();
    }

    private void showPlayerMenuBottomSheet() {
        View sheetView = getLayoutInflater().inflate(R.layout.dialog_player_menu, null);
        Dialog dialog = createPlayerSheetDialog(sheetView);

        // Audio Track
        sheetView.findViewById(R.id.menu_audio).setOnClickListener(v -> {
            dismissPlayerSheetDialog(dialog, sheetView);
            showAudioTrackBottomSheet();
        });

        // Subtitle
        sheetView.findViewById(R.id.menu_subtitle).setOnClickListener(v -> {
            dismissPlayerSheetDialog(dialog, sheetView);
            showSubtitleBottomSheet();
        });

        // Background Play
        sheetView.findViewById(R.id.btn_audio_mode).setOnClickListener(v -> {
            toggleBackgroundPlay();
            dismissPlayerSheetDialog(dialog, sheetView);
        });

        // Pop-up Play
        sheetView.findViewById(R.id.btn_pip_mode).setOnClickListener(v -> {
            dismissPlayerSheetDialog(dialog, sheetView);
            enterPipMode();
        });

        // Delete
        sheetView.findViewById(R.id.menu_delete).setOnClickListener(v -> {
            dismissPlayerSheetDialog(dialog, sheetView);
            confirmDeleteCurrentVideo();
        });

        // Properties
        sheetView.findViewById(R.id.menu_properties).setOnClickListener(v -> {
            dismissPlayerSheetDialog(dialog, sheetView);
            showVideoPropertiesDialog();
        });

        sheetView.findViewById(R.id.menu_bookmark).setOnClickListener(v -> {
            dismissPlayerSheetDialog(dialog, sheetView);
            showBookmarksSheet();
        });

        // AB Repeat
        sheetView.findViewById(R.id.btn_ab_repeat).setOnClickListener(v -> {
            dismissPlayerSheetDialog(dialog, sheetView);
            handleAbRepeat();
        });

        // Equalizer
        sheetView.findViewById(R.id.btn_equalizer).setOnClickListener(v -> {
            dismissPlayerSheetDialog(dialog, sheetView);
            showEqualizerDialog();
        });

        // Timer
        sheetView.findViewById(R.id.btn_timer).setOnClickListener(v -> {
            dismissPlayerSheetDialog(dialog, sheetView);
            showSleepTimerDialog();
        });

        // Visual Boost
        sheetView.findViewById(R.id.btn_visual_boost).setOnClickListener(v -> {
            dismissPlayerSheetDialog(dialog, sheetView);
            showVisualBoostDialog();
        });

        // Repeat Mode 5-icon Bar
        TextView tvRepeatMode = sheetView.findViewById(R.id.tv_current_repeat_mode);
        ImageView btnOrder = sheetView.findViewById(R.id.repeat_order);
        ImageView btnRepeat = sheetView.findViewById(R.id.repeat_repeat);
        ImageView btnShuffle = sheetView.findViewById(R.id.repeat_shuffle);
        ImageView btnLoop = sheetView.findViewById(R.id.repeat_loop);
        ImageView btnStopNext = sheetView.findViewById(R.id.repeat_not_play_next);

        setupRepeatBarUI(sheetView, tvRepeatMode, btnOrder, btnRepeat, btnShuffle, btnLoop, btnStopNext);

        // Brightness Slider
        SeekBar sbBrightness = sheetView.findViewById(R.id.sb_brightness);
        TextView tvBrightnessValue = sheetView.findViewById(R.id.tv_brightness_value);
        float currentB = getWindow().getAttributes().screenBrightness;
        int currentBPercent = Math.round((currentB < 0 ? 0.5f : currentB) * 100f);
        sbBrightness.setProgress(currentBPercent);
        tvBrightnessValue.setText(currentBPercent + "%");
        sbBrightness.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) {
                    setBrightnessLevel(progress / 100f);
                    tvBrightnessValue.setText(progress + "%");
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        // Volume Slider (0 - 30 with boost)
        SeekBar sbVolume = sheetView.findViewById(R.id.sb_volume);
        TextView tvVolumeValue = sheetView.findViewById(R.id.tv_volume_value);
        sbVolume.setMax(30);
        sbVolume.setProgress(currentVolumeBoostLevel);
        tvVolumeValue.setText(currentVolumeBoostLevel > 15 ? "15 (+" + (currentVolumeBoostLevel - 15) + ")" : String.valueOf(currentVolumeBoostLevel));
        sbVolume.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) {
                    setVolumeLevel(progress);
                    tvVolumeValue.setText(progress > 15 ? "15 (+" + (progress - 15) + ")" : String.valueOf(progress));
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        // Decoder Selector (HW / SW)
        TextView decoderHw = sheetView.findViewById(R.id.decoder_hw);
        TextView decoderSw = sheetView.findViewById(R.id.decoder_sw);
        boolean isSoftware = preferences.isSoftwareDecoder();
        updateDecoderUI(decoderHw, decoderSw, isSoftware);

        decoderHw.setOnClickListener(v -> {
            switchDecoderMode(false);
            updateDecoderUI(decoderHw, decoderSw, false);
            dismissPlayerSheetDialog(dialog, sheetView);
        });

        decoderSw.setOnClickListener(v -> {
            switchDecoderMode(true);
            updateDecoderUI(decoderHw, decoderSw, true);
            dismissPlayerSheetDialog(dialog, sheetView);
        });

        // Floating Screenshot Shortcut Toggle
        CheckBox cbScreenshot = sheetView.findViewById(R.id.screenshot_checkbox);
        cbScreenshot.setChecked(preferences.isScreenshotButtonEnabled());
        cbScreenshot.setOnCheckedChangeListener((buttonView, isChecked) -> {
            preferences.setScreenshotButtonEnabled(isChecked);
            if (screenshotContainer != null) {
                screenshotContainer.setVisibility(isChecked ? View.VISIBLE : View.GONE);
            }
        });

        dialog.show();
    }

    private void updateDecoderUI(TextView decoderHw, TextView decoderSw, boolean isSoftware) {
        if (decoderHw == null || decoderSw == null) return;
        if (!isSoftware) {
            decoderHw.setBackgroundResource(R.drawable.bg_accent_btn20);
            decoderHw.setTextColor(0xffffffff);
            decoderSw.setBackgroundResource(R.drawable.bg_2a2a2a_btn20);
            decoderSw.setTextColor(0xbbffffff);
        } else {
            decoderSw.setBackgroundResource(R.drawable.bg_accent_btn20);
            decoderSw.setTextColor(0xffffffff);
            decoderHw.setBackgroundResource(R.drawable.bg_2a2a2a_btn20);
            decoderHw.setTextColor(0xbbffffff);
        }
    }

    private void setupRepeatBarUI(View sheetView, TextView tvRepeatMode, ImageView btnOrder,
                                  ImageView btnRepeat, ImageView btnShuffle, ImageView btnLoop, ImageView btnStopNext) {
        Runnable updateUI = () -> {
            btnOrder.setBackgroundResource(0);
            btnRepeat.setBackgroundResource(0);
            btnShuffle.setBackgroundResource(0);
            btnLoop.setBackgroundResource(0);
            btnStopNext.setBackgroundResource(0);

            if (stopAfterCurrentVideo) {
                btnStopNext.setBackgroundResource(R.drawable.bg_accent_btn20);
                if (tvRepeatMode != null) tvRepeatMode.setText(R.string.repeat_stop);
            } else if (player != null && player.getShuffleModeEnabled()) {
                btnShuffle.setBackgroundResource(R.drawable.bg_accent_btn20);
                if (tvRepeatMode != null) tvRepeatMode.setText(R.string.repeat_shuffle);
            } else if (currentRepeatMode == Player.REPEAT_MODE_ONE) {
                btnRepeat.setBackgroundResource(R.drawable.bg_accent_btn20);
                if (tvRepeatMode != null) tvRepeatMode.setText(R.string.repeat_single);
            } else if (currentRepeatMode == Player.REPEAT_MODE_ALL) {
                btnLoop.setBackgroundResource(R.drawable.bg_accent_btn20);
                if (tvRepeatMode != null) tvRepeatMode.setText(R.string.repeat_order);
            } else {
                btnOrder.setBackgroundResource(R.drawable.bg_accent_btn20);
                if (tvRepeatMode != null) tvRepeatMode.setText(R.string.repeat_sequence);
            }
        };

        updateUI.run();

        btnOrder.setOnClickListener(v -> {
            stopAfterCurrentVideo = false;
            preferences.setShuffle(false);
            currentRepeatMode = Player.REPEAT_MODE_OFF;
            preferences.setRepeatMode(currentRepeatMode);
            if (player != null) {
                player.setRepeatMode(Player.REPEAT_MODE_OFF);
                player.setShuffleModeEnabled(false);
            }
            updateUI.run();
            Toast.makeText(this, "Repeat: Sequence", Toast.LENGTH_SHORT).show();
        });

        btnRepeat.setOnClickListener(v -> {
            stopAfterCurrentVideo = false;
            preferences.setShuffle(false);
            currentRepeatMode = Player.REPEAT_MODE_ONE;
            preferences.setRepeatMode(currentRepeatMode);
            if (player != null) {
                player.setRepeatMode(Player.REPEAT_MODE_OFF);
                player.setShuffleModeEnabled(false);
            }
            updateUI.run();
            Toast.makeText(this, "Repeat: Single", Toast.LENGTH_SHORT).show();
        });

        btnShuffle.setOnClickListener(v -> {
            stopAfterCurrentVideo = false;
            preferences.setShuffle(true);
            currentRepeatMode = Player.REPEAT_MODE_ALL;
            preferences.setRepeatMode(currentRepeatMode);
            if (player != null) {
                player.setRepeatMode(Player.REPEAT_MODE_OFF);
                player.setShuffleModeEnabled(true);
            }
            updateUI.run();
            Toast.makeText(this, "Repeat: Shuffle", Toast.LENGTH_SHORT).show();
        });

        btnLoop.setOnClickListener(v -> {
            stopAfterCurrentVideo = false;
            preferences.setShuffle(false);
            currentRepeatMode = Player.REPEAT_MODE_ALL;
            preferences.setRepeatMode(currentRepeatMode);
            if (player != null) {
                player.setRepeatMode(Player.REPEAT_MODE_OFF);
                player.setShuffleModeEnabled(false);
            }
            updateUI.run();
            Toast.makeText(this, "Repeat: Loop All", Toast.LENGTH_SHORT).show();
        });

        btnStopNext.setOnClickListener(v -> {
            stopAfterCurrentVideo = true;
            updateUI.run();
            Toast.makeText(this, "Stop After Current Video", Toast.LENGTH_SHORT).show();
        });
    }

    private void cycleRepeatMode() {
        preferences.setShuffle(false);
        if (currentRepeatMode == Player.REPEAT_MODE_ALL) {
            currentRepeatMode = Player.REPEAT_MODE_ONE;
            Toast.makeText(this, "Repeat: Loop Single", Toast.LENGTH_SHORT).show();
        } else if (currentRepeatMode == Player.REPEAT_MODE_ONE) {
            currentRepeatMode = Player.REPEAT_MODE_OFF;
            Toast.makeText(this, "Repeat: Sequence", Toast.LENGTH_SHORT).show();
        } else {
            currentRepeatMode = Player.REPEAT_MODE_ALL;
            Toast.makeText(this, "Repeat: Loop All", Toast.LENGTH_SHORT).show();
        }
        preferences.setRepeatMode(currentRepeatMode);
        if (player != null) {
            player.setRepeatMode(Player.REPEAT_MODE_OFF);
            player.setShuffleModeEnabled(false);
        }
    }

    private void updateRepeatModeDisplay(TextView tvRepeat, ImageView ivRepeat) {
        if (preferences.isShuffle()) {
            if (tvRepeat != null) tvRepeat.setText("Shuffle");
            if (ivRepeat != null) ivRepeat.setImageResource(R.drawable.ic_repeat_shuffle);
        } else if (currentRepeatMode == Player.REPEAT_MODE_ALL) {
            if (tvRepeat != null) tvRepeat.setText("Loop All");
            if (ivRepeat != null) ivRepeat.setImageResource(R.drawable.ic_repeat_loop);
        } else if (currentRepeatMode == Player.REPEAT_MODE_ONE) {
            if (tvRepeat != null) tvRepeat.setText("Loop Single");
            if (ivRepeat != null) ivRepeat.setImageResource(R.drawable.ic_repeat_repeat);
        } else {
            if (tvRepeat != null) tvRepeat.setText("Sequence");
            if (ivRepeat != null) ivRepeat.setImageResource(R.drawable.ic_repeat_order);
        }
    }

    private void confirmDeleteCurrentVideo() {
        if (currentVideo == null) return;
        final VideoItem video = currentVideo;
        boolean ownFile = com.app.zevix.data.PrivateVaultManager.isAppFile(this, video.getPath()); // private folder
        if (!ownFile && !com.app.zevix.utils.PermissionHelper.hasFullStorageAccess(this)) {
            com.app.zevix.utils.PermissionHelper.showFullStorageAccessDialog(this, null);
            return;
        }
        new AlertDialog.Builder(this, R.style.Theme_ZevixPro_Dialog)
                .setTitle("Delete permanently?")
                .setMessage("\"" + video.getTitle() + "\" will be deleted from your device. This can't be undone.")
                .setPositiveButton("Delete", (d, w) -> {
                    if (player != null) player.pause();
                    if (!TrashManager.deleteForever(this, video)) {
                        Toast.makeText(this, "Could not delete this video", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    Toast.makeText(this, "Deleted", Toast.LENGTH_SHORT).show();
                    int index = playlist.indexOf(video);
                    if (index >= 0) playlist.remove(index);
                    if (playlist.isEmpty()) {
                        finish();
                    } else {
                        playVideoAtIndex(Math.max(0, index) % playlist.size());
                    }
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private static class QueueAdapter extends RecyclerView.Adapter<QueueAdapter.QueueViewHolder> {
        private final List<VideoItem> items;
        private final int activeIndex;
        private final OnItemClickListener clickListener;
        private final OnItemRemoveListener removeListener;

        interface OnItemClickListener {
            void onItemClick(int position);
        }

        interface OnItemRemoveListener {
            void onItemRemove(int position);
        }

        QueueAdapter(List<VideoItem> items, int activeIndex, OnItemClickListener clickListener, OnItemRemoveListener removeListener) {
            this.items = items;
            this.activeIndex = activeIndex;
            this.clickListener = clickListener;
            this.removeListener = removeListener;
        }

        @NonNull
        @Override
        public QueueViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_player_queue, parent, false);
            return new QueueViewHolder(v);
        }

        @Override
        public void onBindViewHolder(@NonNull QueueViewHolder holder, int position) {
            VideoItem item = items.get(position);
            holder.tvTitle.setText(item.getTitle());
            holder.tvDuration.setText(FormatUtils.formatDuration(item.getDuration()));
            if (position == activeIndex) {
                holder.tvTitle.setTextColor(holder.itemView.getContext().getResources().getColor(R.color.accent_color, null));
            } else {
                holder.tvTitle.setTextColor(0xffffffff);
            }

            Glide.with(holder.itemView.getContext())
                    .load(item.getUri())
                    .placeholder(R.drawable.bg_btn_grey)
                    .centerCrop()
                    .into(holder.ivThumb);

            holder.itemView.setOnClickListener(v -> clickListener.onItemClick(position));
            holder.ivRemove.setOnClickListener(v -> removeListener.onItemRemove(position));
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        static class QueueViewHolder extends RecyclerView.ViewHolder {
            ImageView ivThumb;
            TextView tvDuration;
            TextView tvTitle;
            ImageView ivRemove;

            QueueViewHolder(@NonNull View itemView) {
                super(itemView);
                ivThumb = itemView.findViewById(R.id.iv_queue_thumb);
                tvDuration = itemView.findViewById(R.id.tv_queue_duration);
                tvTitle = itemView.findViewById(R.id.tv_queue_title);
                ivRemove = itemView.findViewById(R.id.iv_queue_remove);
            }
        }
    }

    private void showSleepTimerDialog() {
        String[] options = new String[]{"Turn Off", "15 Minutes", "30 Minutes", "60 Minutes", "At End of Video"};
        new AlertDialog.Builder(this, R.style.Theme_ZevixPro_Dialog)
                .setTitle(R.string.sleep_timer)
                .setItems(options, (dialog, which) -> {
                    sleepTimerHandler.removeCallbacksAndMessages(null);
                    stopAfterCurrentVideo = which == 4;
                    switch (which) {
                        case 0:
                            Toast.makeText(this, "Sleep timer turned off", Toast.LENGTH_SHORT).show();
                            break;
                        case 1:
                            sleepTimerHandler.postDelayed(this::finish, 15 * 60 * 1000);
                            Toast.makeText(this, "Sleep timer set: 15 minutes", Toast.LENGTH_SHORT).show();
                            break;
                        case 2:
                            sleepTimerHandler.postDelayed(this::finish, 30 * 60 * 1000);
                            Toast.makeText(this, "Sleep timer set: 30 minutes", Toast.LENGTH_SHORT).show();
                            break;
                        case 3:
                            sleepTimerHandler.postDelayed(this::finish, 60 * 60 * 1000);
                            Toast.makeText(this, "Sleep timer set: 60 minutes", Toast.LENGTH_SHORT).show();
                            break;
                        case 4:
                            Toast.makeText(this, "Will stop at end of current video", Toast.LENGTH_SHORT).show();
                            break;
                    }
                })
                .show();
    }

    // ------------------------------------------------------------------
    // Bookmarks: save positions in the current video and jump back to them
    // ------------------------------------------------------------------

    private void showBookmarksSheet() {
        if (currentVideo == null || player == null) return;
        View sheetView = getLayoutInflater().inflate(R.layout.dialog_player_bookmarks, null);
        Dialog dialog = createPlayerSheetDialog(sheetView);
        LinearLayout list = sheetView.findViewById(R.id.bookmark_list);
        TextView tvEmpty = sheetView.findViewById(R.id.tv_empty);
        TextView tvClear = sheetView.findViewById(R.id.tv_clear_all);
        String path = currentVideo.getPath();

        Runnable[] refresh = new Runnable[1];
        refresh[0] = () -> {
            list.removeAllViews();
            List<String[]> marks = preferences.getBookmarks(path);
            tvEmpty.setVisibility(marks.isEmpty() ? View.VISIBLE : View.GONE);
            tvClear.setVisibility(marks.isEmpty() ? View.GONE : View.VISIBLE);
            float d = getResources().getDisplayMetrics().density;
            for (int i = 0; i < marks.size(); i++) {
                final int index = i;
                final long posMs = parseLongSafe(marks.get(i)[0]);

                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(android.view.Gravity.CENTER_VERTICAL);
                row.setPadding(0, (int) (10 * d), 0, (int) (10 * d));
                TypedValue tv = new TypedValue();
                getTheme().resolveAttribute(android.R.attr.selectableItemBackground, tv, true);
                row.setBackgroundResource(tv.resourceId);

                LinearLayout texts = new LinearLayout(this);
                texts.setOrientation(LinearLayout.VERTICAL);
                TextView name = new TextView(this);
                name.setText(marks.get(i)[1]);
                name.setTextColor(Color.WHITE);
                name.setTextSize(15);
                TextView time = new TextView(this);
                time.setText(FormatUtils.formatDuration(posMs));
                time.setTextColor(getResources().getColor(R.color.accent_color, getTheme()));
                time.setTextSize(12);
                texts.addView(name);
                texts.addView(time);
                row.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                ImageView more = new ImageView(this);
                more.setImageResource(R.drawable.ic_more);
                more.setPadding((int) (8 * d), (int) (8 * d), (int) (8 * d), (int) (8 * d));
                row.addView(more, new LinearLayout.LayoutParams((int) (40 * d), (int) (40 * d)));

                row.setOnClickListener(v -> {
                    player.seekTo(posMs);
                    player.play();
                    dismissPlayerSheetDialog(dialog, sheetView);
                });
                more.setOnClickListener(v -> {
                    android.widget.PopupMenu pm = new android.widget.PopupMenu(this, more);
                    pm.getMenu().add(0, 1, 0, "Rename");
                    pm.getMenu().add(0, 2, 1, "Delete");
                    pm.setOnMenuItemClickListener(item -> {
                        List<String[]> cur = preferences.getBookmarks(path);
                        if (index >= cur.size()) return true;
                        if (item.getItemId() == 1) {
                            android.widget.EditText input = new android.widget.EditText(this);
                            input.setText(cur.get(index)[1]);
                            input.setSelectAllOnFocus(true);
                            new AlertDialog.Builder(this, R.style.Theme_ZevixPro_Dialog)
                                    .setTitle("Rename bookmark")
                                    .setView(input)
                                    .setPositiveButton("OK", (dd, w) -> {
                                        String n = input.getText().toString().trim();
                                        if (!n.isEmpty()) {
                                            cur.get(index)[1] = n;
                                            preferences.setBookmarks(path, cur);
                                            refresh[0].run();
                                        }
                                    })
                                    .setNegativeButton("Cancel", null)
                                    .show();
                        } else {
                            cur.remove(index);
                            preferences.setBookmarks(path, cur);
                            refresh[0].run();
                        }
                        return true;
                    });
                    pm.show();
                });
                list.addView(row);
            }
        };
        refresh[0].run();

        sheetView.findViewById(R.id.iv_back).setOnClickListener(v -> dismissPlayerSheetDialog(dialog, sheetView));
        tvClear.setOnClickListener(v -> new AlertDialog.Builder(this, R.style.Theme_ZevixPro_Dialog)
                .setTitle("Clear all bookmarks?")
                .setMessage("All bookmarks for this video will be removed.")
                .setPositiveButton("Clear", (d, w) -> {
                    preferences.setBookmarks(path, new ArrayList<>());
                    refresh[0].run();
                })
                .setNegativeButton("Cancel", null)
                .show());
        sheetView.findViewById(R.id.tv_add_mark).setOnClickListener(v -> {
            long pos = player.getCurrentPosition();
            List<String[]> cur = preferences.getBookmarks(path);
            cur.add(new String[]{String.valueOf(pos), "Bookmark at " + FormatUtils.formatDuration(pos)});
            // keep them in time order
            java.util.Collections.sort(cur, (x, y) -> Long.compare(parseLongSafe(x[0]), parseLongSafe(y[0])));
            preferences.setBookmarks(path, cur);
            refresh[0].run();
            Toast.makeText(this, "Bookmark added", Toast.LENGTH_SHORT).show();
        });

        dialog.show();
    }

    private static long parseLongSafe(String v) {
        try { return Long.parseLong(v); } catch (Exception e) { return 0; }
    }

    private void showVideoPropertiesDialog() {
        if (currentVideo == null) return;
        Dialog dialog = new Dialog(this, R.style.Theme_ZevixPro_Dialog);
        dialog.setContentView(R.layout.dialog_video_info);

        TextView tvTitle = dialog.findViewById(R.id.tv_info_title);
        TextView tvResolution = dialog.findViewById(R.id.tv_info_resolution);
        TextView tvDuration = dialog.findViewById(R.id.tv_info_duration);
        TextView tvSize = dialog.findViewById(R.id.tv_info_size);
        TextView tvDate = dialog.findViewById(R.id.tv_info_date);
        TextView tvPath = dialog.findViewById(R.id.tv_info_path);
        View btnClose = dialog.findViewById(R.id.btn_close_info);

        tvTitle.setText(currentVideo.getTitle());
        String res = (currentVideo.getWidth() > 0 && currentVideo.getHeight() > 0)
                ? (currentVideo.getWidth() + " x " + currentVideo.getHeight())
                : "Unknown";
        tvResolution.setText(res);
        tvDuration.setText(FormatUtils.formatDuration(player != null && player.getDuration() > 0 ? player.getDuration() : currentVideo.getDuration()));
        tvSize.setText(FormatUtils.formatFileSize(currentVideo.getSize()));
        tvDate.setText(FormatUtils.formatDate(currentVideo.getDateAdded()));
        tvPath.setText(currentVideo.getPath());

        btnClose.setOnClickListener(v -> dialog.dismiss());
        dialog.show();

        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            DisplayMetrics dm = getResources().getDisplayMetrics();
            int width = Math.min((int) (dm.widthPixels * 0.88f), (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 460, dm));
            dialog.getWindow().setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT);
        }
    }

    private void showEqualizerDialog() {
        if (player == null) return;
        int audioSessionId = player.getAudioSessionId();
        if (audioEqualizer == null) {
            try {
                audioEqualizer = new Equalizer(0, audioSessionId != 0 ? audioSessionId : 0);
                bassBoost = new BassBoost(0, audioSessionId != 0 ? audioSessionId : 0);
                virtualizer = new Virtualizer(0, audioSessionId != 0 ? audioSessionId : 0);
                presetReverb = new PresetReverb(0, audioSessionId != 0 ? audioSessionId : 0);
            } catch (Exception ignored) {}
        }
        if (audioEqualizer == null) {
            Toast.makeText(this, "Equalizer initializing...", Toast.LENGTH_SHORT).show();
            return;
        }

        View sheetView = getLayoutInflater().inflate(R.layout.dialog_player_equalizer, null);
        Dialog dialog = createPlayerSheetDialog(sheetView);

        ImageView ivBack = sheetView.findViewById(R.id.iv_back);
        if (ivBack != null) {
            ivBack.setOnClickListener(v -> dismissPlayerSheetDialog(dialog, sheetView));
        }

        SwitchCompat swEq = sheetView.findViewById(R.id.sw_eq_enable);
        View vCover = sheetView.findViewById(R.id.v_eq_cover);
        boolean isEqEnabled = preferences.isEqualizerEnabled();
        swEq.setChecked(isEqEnabled);
        vCover.setVisibility(isEqEnabled ? View.GONE : View.VISIBLE);

        swEq.setOnCheckedChangeListener((buttonView, isChecked) -> {
            preferences.setEqualizerEnabled(isChecked);
            if (audioEqualizer != null) audioEqualizer.setEnabled(isChecked);
            if (bassBoost != null) bassBoost.setEnabled(isChecked);
            if (virtualizer != null) virtualizer.setEnabled(isChecked);
            if (presetReverb != null) presetReverb.setEnabled(isChecked);
            vCover.setVisibility(isChecked ? View.GONE : View.VISIBLE);
        });

        // Setup EqualizerView
        EqualizerView equalizerView = sheetView.findViewById(R.id.equalizer_view);
        short numBands = audioEqualizer.getNumberOfBands();
        short[] bandRange = audioEqualizer.getBandLevelRange();

        String[] freqLabels = new String[numBands];
        for (short b = 0; b < numBands; b++) {
            int freqHz = audioEqualizer.getCenterFreq(b) / 1000;
            if (freqHz >= 1000) {
                float khz = freqHz / 1000f;
                if (khz == (int) khz) {
                    freqLabels[b] = ((int) khz) + "kHz";
                } else {
                    freqLabels[b] = String.format(java.util.Locale.US, "%.1fkHz", khz);
                }
            } else {
                freqLabels[b] = freqHz + "Hz";
            }
        }
        equalizerView.setFreqLabels(freqLabels);

        int[] currentBands = preferences.getEqualizerBands();
        if (currentBands != null && currentBands.length == numBands) {
            equalizerView.setProgress(currentBands);
        } else {
            int[] initial = new int[numBands];
            for (short b = 0; b < numBands; b++) {
                short lvl = audioEqualizer.getBandLevel(b);
                initial[b] = (int) (((lvl - bandRange[0]) / (float) (bandRange[1] - bandRange[0])) * 3000);
            }
            equalizerView.setProgress(initial);
        }

        // Setup Presets Horizontal Scroll
        LinearLayout layoutPresets = sheetView.findViewById(R.id.layout_presets);
        layoutPresets.removeAllViews();

        java.util.List<String> presetNames = new java.util.ArrayList<>();
        presetNames.add("Custom");
        short numPresets = audioEqualizer.getNumberOfPresets();
        for (short i = 0; i < numPresets; i++) {
            presetNames.add(audioEqualizer.getPresetName(i));
        }
        String[] standardPresets = {"Normal", "Classical", "Dance", "Flat", "Folk", "Heavy Metal", "Hip Hop", "Jazz", "Pop", "Rock", "Techno"};
        for (String sp : standardPresets) {
            boolean exists = false;
            for (String pn : presetNames) {
                if (pn.equalsIgnoreCase(sp)) { exists = true; break; }
            }
            if (!exists) presetNames.add(sp);
        }

        int activePresetPref = preferences.getEqualizerPreset();
        int selectedPresetIndex = activePresetPref >= 0 ? (activePresetPref + 1) : 0;
        if (selectedPresetIndex >= presetNames.size()) selectedPresetIndex = 0;

        final TextView[] presetViews = new TextView[presetNames.size()];
        final int[] currentSelectedPreset = new int[]{selectedPresetIndex};

        Runnable updatePresetPillStyles = () -> {
            for (int i = 0; i < presetViews.length; i++) {
                if (presetViews[i] == null) continue;
                boolean isSel = (i == currentSelectedPreset[0]);
                presetViews[i].setBackgroundResource(isSel ? R.drawable.bg_eq_pill_selected : R.drawable.bg_eq_pill_normal);
                presetViews[i].setTextColor(isSel ? Color.WHITE : Color.parseColor("#99ffffff"));
            }
        };

        for (int i = 0; i < presetNames.size(); i++) {
            final int pIndex = i;
            TextView pill = new TextView(this);
            pill.setText(presetNames.get(i));
            pill.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            pill.setSingleLine(true);
            int padH = (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 16, getResources().getDisplayMetrics());
            int padV = (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 8, getResources().getDisplayMetrics());
            pill.setPadding(padH, padV, padH, padV);

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 8, getResources().getDisplayMetrics());
            pill.setLayoutParams(lp);

            presetViews[i] = pill;

            pill.setOnClickListener(v -> {
                currentSelectedPreset[0] = pIndex;
                updatePresetPillStyles.run();

                if (pIndex == 0) {
                    preferences.setEqualizerPreset(-1);
                } else {
                    int nativePresetIdx = pIndex - 1;
                    if (nativePresetIdx < numPresets) {
                        try {
                            audioEqualizer.usePreset((short) nativePresetIdx);
                        } catch (Exception ignored) {}
                        int[] progresses = new int[numBands];
                        for (short b = 0; b < numBands; b++) {
                            short lvl = audioEqualizer.getBandLevel(b);
                            progresses[b] = (int) (((lvl - bandRange[0]) / (float) (bandRange[1] - bandRange[0])) * 3000);
                        }
                        equalizerView.setProgressWithAnim(progresses);
                        preferences.setEqualizerBands(progresses);
                    } else {
                        int[] progresses = new int[numBands];
                        for (int b = 0; b < numBands; b++) progresses[b] = 1500;
                        if ("Techno".equalsIgnoreCase(presetNames.get(pIndex)) && numBands == 5) {
                            progresses[0] = 2200; progresses[1] = 1700; progresses[2] = 1400; progresses[3] = 1800; progresses[4] = 2300;
                        }
                        for (short b = 0; b < numBands; b++) {
                            float ratio = (float) progresses[b] / 3000f;
                            short lvl = (short) (bandRange[0] + ratio * (bandRange[1] - bandRange[0]));
                            try { audioEqualizer.setBandLevel(b, lvl); } catch (Exception ignored) {}
                        }
                        equalizerView.setProgressWithAnim(progresses);
                        preferences.setEqualizerBands(progresses);
                    }
                    preferences.setEqualizerPreset(nativePresetIdx);
                }
            });

            layoutPresets.addView(pill);
        }
        updatePresetPillStyles.run();

        equalizerView.setOnEqualizerChangeListener(new EqualizerView.OnEqualizerChangeListener() {
            @Override
            public void onProgressChanged(EqualizerView view, int[] progress, int bandIndex) {
                if (audioEqualizer != null && bandIndex >= 0 && bandIndex < numBands) {
                    float ratio = (float) progress[bandIndex] / 3000f;
                    short level = (short) (bandRange[0] + ratio * (bandRange[1] - bandRange[0]));
                    try {
                        audioEqualizer.setBandLevel((short) bandIndex, level);
                    } catch (Exception ignored) {}
                }
            }

            @Override
            public void onStartTrackingTouch(EqualizerView view, int[] progress, int bandIndex) {
                if (currentSelectedPreset[0] != 0) {
                    currentSelectedPreset[0] = 0;
                    updatePresetPillStyles.run();
                    preferences.setEqualizerPreset(-1);
                }
            }

            @Override
            public void onStopTrackingTouch(EqualizerView view, int[] progress, int bandIndex) {
                preferences.setEqualizerBands(progress);
            }
        });

        ImageView btnAddPreset = sheetView.findViewById(R.id.btn_add_preset);
        if (btnAddPreset != null) {
            btnAddPreset.setOnClickListener(v -> {
                int[] flatBands = new int[numBands];
                for (short b = 0; b < numBands; b++) {
                    flatBands[b] = 1500;
                    try {
                        audioEqualizer.setBandLevel(b, (short) 0);
                    } catch (Exception ignored) {}
                }
                equalizerView.setProgressWithAnim(flatBands);
                preferences.setEqualizerBands(flatBands);
                currentSelectedPreset[0] = 0;
                updatePresetPillStyles.run();
                preferences.setEqualizerPreset(-1);
                Toast.makeText(this, "Reset to Flat", Toast.LENGTH_SHORT).show();
            });
        }

        // Setup Reverb Pills
        LinearLayout layoutReverb = sheetView.findViewById(R.id.layout_reverb);
        layoutReverb.removeAllViews();
        String[] reverbNames = {"None", "Small Room", "Medium Room", "Large Room", "Medium Hall", "Large Hall", "Plate"};
        final TextView[] reverbViews = new TextView[reverbNames.length];
        int savedRev = preferences.getReverbPreset();
        final int[] currentSelectedReverb = new int[]{Math.max(0, Math.min(reverbNames.length - 1, savedRev))};

        Runnable updateReverbPillStyles = () -> {
            for (int i = 0; i < reverbViews.length; i++) {
                if (reverbViews[i] == null) continue;
                boolean isSel = (i == currentSelectedReverb[0]);
                reverbViews[i].setBackgroundResource(isSel ? R.drawable.bg_eq_pill_selected : R.drawable.bg_eq_pill_normal);
                reverbViews[i].setTextColor(isSel ? Color.WHITE : Color.parseColor("#99ffffff"));
            }
        };

        for (int i = 0; i < reverbNames.length; i++) {
            final int rIndex = i;
            TextView pill = new TextView(this);
            pill.setText(reverbNames[i]);
            pill.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            pill.setSingleLine(true);
            int padH = (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 16, getResources().getDisplayMetrics());
            int padV = (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 8, getResources().getDisplayMetrics());
            pill.setPadding(padH, padV, padH, padV);

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 8, getResources().getDisplayMetrics());
            pill.setLayoutParams(lp);

            reverbViews[i] = pill;

            pill.setOnClickListener(v -> {
                currentSelectedReverb[0] = rIndex;
                updateReverbPillStyles.run();
                if (presetReverb != null) {
                    try {
                        presetReverb.setPreset((short) rIndex);
                    } catch (Exception ignored) {}
                }
                preferences.setReverbPreset(rIndex);
            });

            layoutReverb.addView(pill);
        }
        updateReverbPillStyles.run();

        // Setup Bass Boost
        SeekBar sbBass = sheetView.findViewById(R.id.sb_bass_boost);
        TextView tvBassPercent = sheetView.findViewById(R.id.tv_bass_percent);
        int currentBass = preferences.getBassBoostStrength();
        int bassPercent = Math.max(0, Math.min(100, currentBass / 10));
        sbBass.setProgress(bassPercent);
        tvBassPercent.setText(bassPercent + "%");
        sbBass.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) {
                    tvBassPercent.setText(progress + "%");
                    if (bassBoost != null && bassBoost.getStrengthSupported()) {
                        try {
                            bassBoost.setStrength((short) (progress * 10));
                        } catch (Exception ignored) {}
                    }
                    preferences.setBassBoostStrength(progress * 10);
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        // Setup Virtualizer
        SeekBar sbVir = sheetView.findViewById(R.id.sb_virtualizer);
        TextView tvVirPercent = sheetView.findViewById(R.id.tv_vir_percent);
        int currentVir = preferences.getVirtualizerStrength();
        int virPercent = Math.max(0, Math.min(100, currentVir / 10));
        sbVir.setProgress(virPercent);
        tvVirPercent.setText(virPercent + "%");
        sbVir.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) {
                    tvVirPercent.setText(progress + "%");
                    if (virtualizer != null && virtualizer.getStrengthSupported()) {
                        try {
                            virtualizer.setStrength((short) (progress * 10));
                        } catch (Exception ignored) {}
                    }
                    preferences.setVirtualizerStrength(progress * 10);
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        dialog.show();
    }

    private void enterPipMode() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                Rational rational = new Rational(playerView.getWidth() > 0 ? playerView.getWidth() : 16,
                        playerView.getHeight() > 0 ? playerView.getHeight() : 9);
                PictureInPictureParams params = new PictureInPictureParams.Builder()
                        .setAspectRatio(rational)
                        .build();
                enterPictureInPictureMode(params);
            } catch (Exception e) {
                enterPictureInPictureMode();
            }
        } else {
            Toast.makeText(this, "Picture-in-Picture requires Android 8.0+", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public void onPictureInPictureModeChanged(boolean isInPictureInPictureMode, Configuration newConfig) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig);
        if (isInPictureInPictureMode) {
            zoomBeforePip = zoom;
            resetZoom();
        } else {
            zoom = zoomBeforePip;
            playerView.post(this::applyZoom);
        }
        appVideoBox.setVisibility(isInPictureInPictureMode ? View.GONE : View.VISIBLE);
        if (isInPictureInPictureMode) {
            appVideoLockedLeft.setVisibility(View.GONE);
        }
    }

    private void captureScreenshot() {
        try {
            View surface = playerView.getVideoSurfaceView();
            if (surface instanceof TextureView) {
                Bitmap bitmap = ((TextureView) surface).getBitmap();
                if (bitmap != null) {
                    File picturesDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES);
                    File zevixDir = new File(picturesDir, "Zevix");
                    if (!zevixDir.exists()) zevixDir.mkdirs();

                    File snapFile = new File(zevixDir, "Snap_" + System.currentTimeMillis() + ".jpg");
                    try (FileOutputStream out = new FileOutputStream(snapFile)) {
                        bitmap.compress(Bitmap.CompressFormat.JPEG, 95, out);
                    }
                    android.media.MediaScannerConnection.scanFile(this, new String[]{snapFile.getAbsolutePath()}, null, null);
                    Toast.makeText(this, R.string.screenshot_saved, Toast.LENGTH_SHORT).show();
                    return;
                }
            }
            Toast.makeText(this, "Failed to capture screenshot", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, "Failed to capture screenshot", Toast.LENGTH_SHORT).show();
        }
    }

    private void togglePlayPause() {
        if (player == null) return;
        if (player.isPlaying()) {
            player.pause();
        } else {
            reviveStoppedPlayer();
            player.play();
        }
        boolean playWhenReady = player.getPlayWhenReady();
        if (appVideoPlay != null) {
            appVideoPlay.setImageResource(playWhenReady ? R.drawable.ic_pause : R.drawable.ic_play);
        }
    }

    // Touch Gestures
    // ------------------------------------------------------------------
    // Touch gestures
    // ------------------------------------------------------------------

    private static final long TAP_SEEK_WINDOW_MS = 650;
    private long lastTapSeekTime = 0;
    private int tapSeekDirection = 0;
    private long tapSeekTotal = 0;
    private boolean skipNextDown = false;
    private boolean swallowSingleTap = false;

    /** -1 = left part of the screen, 1 = right part, 0 = middle. */
    private int tapSide(float x) {
        float width = playerView.getWidth();
        if (x < width * 0.35f) return -1;
        return x > width * 0.65f ? 1 : 0;
    }

    /** Jump one step back or forward. Quick repeated taps add up: 10s, 20s, 30s... */
    private void tapSeek(int direction) {
        long duration = player.getDuration();
        if (duration <= 0) return;
        long now = android.os.SystemClock.uptimeMillis();
        if (direction != tapSeekDirection || now - lastTapSeekTime > TAP_SEEK_WINDOW_MS) tapSeekTotal = 0;
        long from = player.getCurrentPosition();
        long target = Math.max(0, Math.min(duration, from + direction * seekIntervalMs()));
        tapSeekDirection = direction;
        lastTapSeekTime = now;
        tapSeekTotal += target - from;

        player.seekTo(target);
        appVideoCurrentTime.setText(FormatUtils.formatDuration(target));
        setSeekBarPosition(target, duration);
        showSeekHUD(tapSeekTotal == 0 ? direction : tapSeekTotal, target);
        hideHUDWithDelay(appVideoFastForwardBox);
    }

    private void setupGestureDetector() {
        gestureDetector = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onDown(MotionEvent e) {
                if (skipNextDown) { // second tap of a double tap, already handled
                    skipNextDown = false;
                    return true;
                }
                swallowSingleTap = false;
                // Third, fifth... tap of a quick series keeps seeking the same way
                if (!isLocked && player != null && tapSeekDirection != 0 && tapSide(e.getX()) == tapSeekDirection
                        && android.os.SystemClock.uptimeMillis() - lastTapSeekTime < TAP_SEEK_WINDOW_MS) {
                    swallowSingleTap = true;
                    tapSeek(tapSeekDirection);
                }
                return true;
            }

            @Override
            public boolean onSingleTapConfirmed(MotionEvent e) {
                if (isLocked || swallowSingleTap || isHorizontalScrubbing
                        || System.currentTimeMillis() - lastScrubEndTime < 300) return false;
                toggleControls();
                return true;
            }

            @Override
            public boolean onDoubleTap(MotionEvent e) {
                skipNextDown = true;
                if (isLocked || isHorizontalScrubbing || player == null) return false;
                int side = tapSide(e.getX());
                if (side != 0 && preferences.isDoubleTapSeek()) {
                    tapSeek(side);
                } else {
                    togglePlayPause();
                }
                return true;
            }

            @Override
            public void onLongPress(MotionEvent e) {
                if (isLocked || multiTouchGesture || isHorizontalScrubbing || isVerticalAdjusting
                        || player == null || !player.isPlaying()) return;
                if (!preferences.isLongPressSpeedUp()) return;
                isLongPressSpeedBoost = true;
                float boost = preferences.getLongPressSpeed();
                player.setPlaybackParameters(new PlaybackParameters(boost));
                if (speed2xLayout != null) {
                    TextView label = speed2xLayout.findViewById(R.id.speed2xText);
                    if (label != null) label.setText(String.format(java.util.Locale.US, "%.1fX", boost));
                    speed2xLayout.setVisibility(View.VISIBLE);
                }
                if (preferences.isLongPressVibration()) {
                    playerView.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS,
                            android.view.HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING);
                }
            }
        });
    }

    private void stopLongPressBoost() {
        if (!isLongPressSpeedBoost) return;
        isLongPressSpeedBoost = false;
        if (player != null) player.setPlaybackParameters(new PlaybackParameters(currentSpeed));
        if (speed2xLayout != null) speed2xLayout.setVisibility(View.GONE);
    }

    // ---- Pinch to zoom ----

    private static final float MIN_ZOOM = 0.5f;
    private static final float MAX_ZOOM = 5f;
    private float zoom = 1f;
    private float zoomBeforePip = 1f;
    private float panX = 0f;
    private float panY = 0f;
    private boolean multiTouchGesture = false; // stays on until every finger is lifted
    private boolean isPinching = false;
    private float pinchDistance = -1f;         // -1: take a new reference on the next move
    private float pinchFocusX, pinchFocusY;

    /** Puts zoom, position and mirroring on the picture itself, so touches and subtitles are unaffected. */
    private void applyZoom() {
        View surface = playerView.getVideoSurfaceView();
        if (surface == null) return;
        // The picture can be moved only as far as its own edges
        float maxX = zoom <= 1f ? 0f : Math.max(0f, (surface.getWidth() * zoom - playerView.getWidth()) / 2f);
        float maxY = zoom <= 1f ? 0f : Math.max(0f, (surface.getHeight() * zoom - playerView.getHeight()) / 2f);
        panX = Math.max(-maxX, Math.min(maxX, panX));
        panY = Math.max(-maxY, Math.min(maxY, panY));
        surface.setScaleX(isMirrored ? -zoom : zoom);
        surface.setScaleY(zoom);
        surface.setTranslationX(panX);
        surface.setTranslationY(panY);
    }

    private void resetZoom() {
        zoom = 1f;
        panX = 0f;
        panY = 0f;
        applyZoom();
    }

    private void handlePinch(MotionEvent event) {
        if (event.getActionMasked() != MotionEvent.ACTION_MOVE || event.getPointerCount() < 2) {
            pinchDistance = -1f; // a finger was added or lifted
            return;
        }
        float dx = event.getX(1) - event.getX(0);
        float dy = event.getY(1) - event.getY(0);
        float distance = Math.max(1f, (float) Math.hypot(dx, dy));
        // Measured from the middle of the screen, where the picture is centred
        float focusX = (event.getX(0) + event.getX(1)) / 2f - playerView.getWidth() / 2f;
        float focusY = (event.getY(0) + event.getY(1)) / 2f - playerView.getHeight() / 2f;
        if (pinchDistance > 0) {
            float newZoom = Math.max(MIN_ZOOM, Math.min(MAX_ZOOM, zoom * distance / pinchDistance));
            float factor = newZoom / zoom;
            // Keep the point between the fingers under the fingers
            panX = focusX - (pinchFocusX - panX) * factor;
            panY = focusY - (pinchFocusY - panY) * factor;
            zoom = newZoom;
            applyZoom();
            showZoomHUD();
        }
        pinchDistance = distance;
        pinchFocusX = focusX;
        pinchFocusY = focusY;
    }

    private void showZoomHUD() {
        TextView label = findViewById(R.id.zoom_text);
        if (label == null) return;
        hudHideHandler.removeCallbacksAndMessages(label);
        label.setText(Math.round(zoom * 100) + "%");
        label.setVisibility(View.VISIBLE);
    }

    private void endPinch() {
        isPinching = false;
        pinchDistance = -1f;
        if (Math.abs(zoom - 1f) < 0.06f) { // close enough: snap back to normal size
            resetZoom();
            showZoomHUD();
        }
        hideHUDWithDelay(findViewById(R.id.zoom_text));
    }

    // ---- Scrubbing (swipe or seek bar) ----

    private void setSeekBarPosition(long position, long duration) {
        if (duration <= 0) return;
        int max = (int) Math.min(Integer.MAX_VALUE, duration); // one step per millisecond
        if (appVideoSeekBar.getMax() != max) appVideoSeekBar.setMax(max);
        appVideoSeekBar.setProgress((int) Math.min(max, position));
    }

    /** The video keeps playing while the finger moves; it jumps once, on release. */
    private void beginScrub() {
        controlsHideHandler.removeCallbacksAndMessages(null);
    }

    /** Seeks to target (or stays put if negative), restores the controls and playback. */
    private void endScrub(long target) {
        lastScrubEndTime = System.currentTimeMillis();
        hideThumbSeekHUD();
        hideHUDWithDelay(appVideoFastForwardBox);
        if (player != null) {
            if (target >= 0) {
                player.seekTo(target);
                setSeekBarPosition(target, player.getDuration());
                appVideoCurrentTime.setText(FormatUtils.formatDuration(target));
                if (currentVideo != null) {
                    preferences.savePlaybackPosition(currentVideo.getPath(), currentVideo.getId(), target);
                }
            } else {
                if (player.getPlaybackState() == Player.STATE_ENDED) player.seekTo(player.getCurrentPosition());
                setSeekBarPosition(player.getCurrentPosition(), player.getDuration());
                appVideoCurrentTime.setText(FormatUtils.formatDuration(player.getCurrentPosition()));
            }
        }
        if (isControlsShowing) showControls(); else hideControls();
    }

    private int activePointerId = MotionEvent.INVALID_POINTER_ID;
    private long swipeRangeMs = 0; // how much time a swipe across the whole screen covers

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        int action = event.getActionMasked();

        if (action == MotionEvent.ACTION_DOWN) {
            multiTouchGesture = false;
            isPinching = false;
            activePointerId = event.getPointerId(0);
        } else if (action == MotionEvent.ACTION_POINTER_DOWN && !isHorizontalScrubbing && !isVerticalAdjusting) {
            if (!multiTouchGesture) {
                // Second finger: this is no longer a tap, long press or swipe
                multiTouchGesture = true;
                stopLongPressBoost();
                MotionEvent cancel = MotionEvent.obtain(event);
                cancel.setAction(MotionEvent.ACTION_CANCEL);
                gestureDetector.onTouchEvent(cancel);
                cancel.recycle();
                isPinching = !isLocked && preferences.isGestureZoom();
            }
        }

        boolean finished = action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL;
        if (finished) stopLongPressBoost();

        if (multiTouchGesture) {
            if (isPinching) {
                if (finished) endPinch(); else handlePinch(event);
            }
            if (!isLocked && isControlsShowing) scheduleHideControls();
            if (finished) multiTouchGesture = false;
            return true;
        }

        if (!isHorizontalScrubbing && gestureDetector != null) {
            gestureDetector.onTouchEvent(event);
        }
        if (isLocked) return true;
        if (isControlsShowing && !isHorizontalScrubbing) scheduleHideControls();

        switch (action) {
            case MotionEvent.ACTION_DOWN:
                initialTouchX = event.getX();
                initialTouchY = event.getY();
                isHorizontalScrubbing = false;
                isVerticalAdjusting = false;
                gestureStartVolume = -1;
                gestureStartBrightness = -1f;
                break;

            case MotionEvent.ACTION_MOVE:
                int index = event.findPointerIndex(activePointerId);
                if (index >= 0 && !isLongPressSpeedBoost) onSwipe(event.getX(index), event.getY(index));
                break;

            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                boolean wasScrubbing = isHorizontalScrubbing;
                if (isVerticalAdjusting) {
                    hideHUDWithDelay(soundProgressLayout, appVideoVolumeBox, brightnessProgressLayout, appVideoBrightnessBox);
                }
                isHorizontalScrubbing = false;
                isVerticalAdjusting = false;
                gestureStartVolume = -1;
                gestureStartBrightness = -1f;
                if (wasScrubbing) endScrub(action == MotionEvent.ACTION_UP ? scrubTargetPosition : -1);
                break;
        }
        return true;
    }

    /** One-finger swipe: sideways seeks, up/down changes volume or brightness. */
    private void onSwipe(float x, float y) {
        int width = Math.max(1, playerView.getWidth());
        int height = Math.max(1, playerView.getHeight());

        if (!isHorizontalScrubbing && !isVerticalAdjusting) {
            float dx = Math.abs(x - initialTouchX);
            float dy = Math.abs(y - initialTouchY);
            float slop = android.view.ViewConfiguration.get(this).getScaledTouchSlop() * 1.5f;
            if (Math.max(dx, dy) < slop) return;

            if (dx > dy) {
                if (!preferences.isGestureSeek() || player == null || player.getDuration() <= 0) return;
                long duration = player.getDuration();
                float inches = width / getResources().getDisplayMetrics().xdpi;
                swipeRangeMs = Math.min(duration, (long) (inches * 22000f));
                scrubStartPosition = player.getCurrentPosition();
                scrubTargetPosition = scrubStartPosition;
                isHorizontalScrubbing = true;
                beginScrub();
                // Ends any pending tap or long press
                long now = android.os.SystemClock.uptimeMillis();
                MotionEvent cancel = MotionEvent.obtain(now, now, MotionEvent.ACTION_CANCEL, x, y, 0);
                gestureDetector.onTouchEvent(cancel);
                cancel.recycle();
            } else {
                // Left half = brightness, right half = volume. Each bar shows on the opposite edge,
                // where the finger doesn't cover it.
                boolean leftSide = initialTouchX < width / 2f;
                if (!(leftSide ? preferences.isGestureBrightness() : preferences.isGestureVolume())) return;
                isVerticalAdjusting = true;
                isAdjustingBrightness = leftSide;
                if (leftSide) {
                    float brightness = getWindow().getAttributes().screenBrightness;
                    gestureStartBrightness = brightness < 0 ? 0.5f : brightness;
                } else {
                    gestureStartVolume = currentVolumeBoostLevel;
                }
            }
            // Start counting from here, so nothing jumps
            initialTouchX = x;
            initialTouchY = y;
        }

        if (isHorizontalScrubbing) {
            if (player == null) return;
            long duration = player.getDuration();
            if (duration <= 0) return;
            long delta = (long) ((x - initialTouchX) / width * swipeRangeMs);
            scrubTargetPosition = Math.max(0, Math.min(duration, scrubStartPosition + delta));
            setSeekBarPosition(scrubTargetPosition, duration);
            showThumbSeekHUD(scrubTargetPosition - scrubStartPosition, scrubTargetPosition, duration);
        } else {
            float fraction = (initialTouchY - y) / (height * 0.35f);
            if (isAdjustingBrightness) {
                setBrightnessLevel(Math.max(0.01f, Math.min(1f, gestureStartBrightness + fraction)));
            } else {
                setVolumeLevel(Math.max(0, Math.min(30, Math.round(gestureStartVolume + fraction * 30f))));
            }
        }
    }

    /** Mini preview above the seek bar, following the position being sought. */
    private void showThumbSeekHUD(long seekDelta, long targetPos, long duration) {
        if (duration <= 0) return;

        // Controls that are showing stay. If they were hidden, only the seek bar appears.
        if (!isControlsShowing) {
            if (appVideoTopBox != null) appVideoTopBox.setVisibility(View.INVISIBLE);
            if (bottomBar != null) bottomBar.setVisibility(View.INVISIBLE);
        }
        if (llBottomBar != null) llBottomBar.setVisibility(View.VISIBLE);
        if (appVideoProcessPanl != null) appVideoProcessPanl.setVisibility(View.VISIBLE);

        if (thumbLayout == null || thumbImageView == null) {
            showSeekHUD(seekDelta, targetPos);
            return;
        }

        previewActive = true;
        if (thumbLayout.getVisibility() != View.VISIBLE) {
            thumbReleaseHandler.removeCallbacks(releaseThumbRetriever);
            preparePreview();
            thumbLayout.clearAnimation();
            thumbLayout.setAlpha(1f);
            thumbLayout.setVisibility(View.VISIBLE);
        }

        if (textProgress != null) {
            textProgress.setText(String.format(java.util.Locale.ENGLISH, "%s [%s%s]",
                    FormatUtils.formatDuration(targetPos), seekDelta >= 0 ? "+" : "-",
                    FormatUtils.formatDuration(Math.abs(seekDelta))));
        }

        float density = getResources().getDisplayMetrics().density;
        int screenWidth = playerView.getWidth();
        int barLeft = appVideoSeekBar.getLeft() + appVideoSeekBar.getPaddingLeft();
        int barWidth = appVideoSeekBar.getWidth() - appVideoSeekBar.getPaddingLeft() - appVideoSeekBar.getPaddingRight();
        if (barWidth <= 0) { // controls were hidden and aren't laid out yet
            barLeft = (int) (73 * density);
            barWidth = screenWidth - 2 * barLeft;
        }
        float thumbX = barLeft + barWidth * (targetPos / (float) duration);

        int bubbleWidth = thumbLayout.getLayoutParams().width;
        float margin = 8 * density;
        float bubbleX = Math.max(margin, Math.min(screenWidth - bubbleWidth - margin, thumbX - bubbleWidth / 2f));
        thumbLayout.setTranslationX(bubbleX);

        if (arrowDown != null) {
            float arrowWidth = arrowDown.getWidth() > 0 ? arrowDown.getWidth() : 14 * density;
            arrowDown.setTranslationX(Math.max(margin,
                    Math.min(bubbleWidth - arrowWidth - margin, thumbX - bubbleX - arrowWidth / 2f)));
        }

        requestSeekThumbnail(targetPos);
    }

    /** Shapes the preview like the video and fills it with the frame on screen until the first one is decoded. */
    private void preparePreview() {
        float density = getResources().getDisplayMetrics().density;
        float ratio = 16f / 9f;
        androidx.media3.common.VideoSize size = player != null ? player.getVideoSize() : null;
        if (size != null && size.width > 0 && size.height > 0) {
            ratio = size.width * size.pixelWidthHeightRatio / size.height;
        }
        float w = 168 * density;
        float h = w / ratio;
        float maxHeight = Math.min(150 * density, playerView.getHeight() * 0.35f);
        if (h > maxHeight) {
            h = maxHeight;
            w = h * ratio;
        }
        ViewGroup.LayoutParams image = thumbImageView.getLayoutParams();
        image.width = Math.max(1, Math.round(w));
        image.height = Math.max(1, Math.round(h));
        thumbImageView.setLayoutParams(image);
        ViewGroup.LayoutParams bubble = thumbLayout.getLayoutParams();
        bubble.width = Math.round(Math.max(168 * density, w + 16 * density)); // room for the time text
        thumbLayout.setLayoutParams(bubble);

        Bitmap now = null;
        View surface = playerView.getVideoSurfaceView();
        if (surface instanceof TextureView && ((TextureView) surface).isAvailable()) {
            try { now = ((TextureView) surface).getBitmap(image.width, image.height); } catch (Exception ignored) {}
        }
        thumbImageView.setImageBitmap(now);
    }

    private void hideThumbSeekHUD() {
        previewActive = false;
        thumbReleaseHandler.removeCallbacks(releaseThumbRetriever);
        thumbReleaseHandler.postDelayed(releaseThumbRetriever, 5000);
        if (thumbLayout != null) thumbLayout.setVisibility(View.GONE);
    }

    private static long thumbBucket(long positionMs) {
        return positionMs / 250L;
    }

    /** Asks for the frame at this position. Only the newest request matters; older ones are skipped. */
    private void requestSeekThumbnail(long positionMs) {
        latestThumbTargetTimeMs = positionMs;
        Bitmap cached = thumbCache.get(thumbBucket(positionMs));
        if (cached != null) {
            thumbImageView.setImageBitmap(cached);
            return;
        }
        if (!thumbExecutor.isShutdown() && thumbWorkerBusy.compareAndSet(false, true)) {
            thumbExecutor.execute(this::decodeThumbnails);
        }
    }

    /** Runs until the preview has caught up with the finger. */
    private void decodeThumbnails() {
        long done = -1;
        try {
            while (previewActive) {
                final VideoItem video = currentVideo;
                final long position = latestThumbTargetTimeMs;
                if (video == null || position < 0 || position == done) break;
                if (thumbCache.get(thumbBucket(position)) != null) {
                    done = position;
                    continue;
                }
                if (!openThumbRetriever(video)) {
                    done = position;
                    break;
                }

                // Videos that are slow to decode (4K, few key frames) show the nearest key frame while
                // the finger moves, and the exact frame once it rests.
                if (exactDecodeMs > 150) {
                    showThumbnail(decodeFrame(position, MediaMetadataRetriever.OPTION_CLOSEST_SYNC), video, position, false);
                    Thread.sleep(60);
                    if (latestThumbTargetTimeMs != position) continue;
                }
                long started = android.os.SystemClock.uptimeMillis();
                Bitmap exact = decodeFrame(position, MediaMetadataRetriever.OPTION_CLOSEST);
                if (exact == null) exact = decodeFrame(position, MediaMetadataRetriever.OPTION_CLOSEST_SYNC);
                exactDecodeMs = android.os.SystemClock.uptimeMillis() - started;
                showThumbnail(exact, video, position, true);
                done = position;
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            thumbWorkerBusy.set(false);
            final long finished = done;
            runOnUiThread(() -> { // a request may have come in just as the loop ended
                if (previewActive && latestThumbTargetTimeMs != finished) requestSeekThumbnail(latestThumbTargetTimeMs);
            });
        }
    }

    private boolean openThumbRetriever(VideoItem video) {
        String key = video.getPath() != null ? video.getPath() : String.valueOf(video.getId());
        if (thumbRetriever != null && key.equals(currentRetrieverVideoKey)) return true;
        releaseThumbRetrieverNow();
        MediaMetadataRetriever retriever = new MediaMetadataRetriever();
        try {
            if (video.getUri() != null) {
                retriever.setDataSource(this, video.getUri());
            } else {
                retriever.setDataSource(video.getPath());
            }
        } catch (Exception e) {
            try { retriever.release(); } catch (Exception ignored) {}
            return false;
        }
        thumbRetriever = retriever;
        currentRetrieverVideoKey = key;
        return true;
    }

    private Bitmap decodeFrame(long positionMs, int option) {
        try {
            long timeUs = positionMs * 1000L;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                return thumbRetriever.getScaledFrameAtTime(timeUs, option, 400, 400);
            }
            Bitmap frame = thumbRetriever.getFrameAtTime(timeUs, option);
            int longest = frame == null ? 0 : Math.max(frame.getWidth(), frame.getHeight());
            if (longest <= 400) return frame;
            // Full-size frames are 8 MB at 1080p: keep a small copy only
            Bitmap small = Bitmap.createScaledBitmap(frame, Math.max(1, frame.getWidth() * 400 / longest),
                    Math.max(1, frame.getHeight() * 400 / longest), true);
            if (small != frame) frame.recycle();
            return small;
        } catch (Exception | OutOfMemoryError e) {
            return null;
        }
    }

    private void showThumbnail(Bitmap frame, VideoItem video, long positionMs, boolean exact) {
        if (frame == null || currentVideo != video) return;
        if (exact) thumbCache.put(thumbBucket(positionMs), frame);
        runOnUiThread(() -> {
            if (!previewActive || currentVideo != video) return;
            // Don't cover a frame that fits the current position better
            if (latestThumbTargetTimeMs != positionMs
                    && thumbCache.get(thumbBucket(latestThumbTargetTimeMs)) != null) return;
            thumbImageView.setImageBitmap(frame);
        });
    }

    private void adjustVolume(float delta) {
        int change = Math.round(delta * 30f);
        setVolumeLevel(currentVolumeBoostLevel + change);
    }

    private void setVolumeLevel(int targetLevel) {
        setVolumeLevel(targetLevel, true);
    }

    private void setVolumeLevel(int targetLevel, boolean showHUD) {
        currentVolumeBoostLevel = Math.max(0, Math.min(30, targetLevel));
        if (preferences != null) {
            preferences.savePlayerVolume(currentVolumeBoostLevel);
        }

        int streamMax = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
        if (currentVolumeBoostLevel <= 15) {
            int streamTarget = streamMax > 0 ? Math.round((currentVolumeBoostLevel / 15.0f) * streamMax) : currentVolumeBoostLevel;
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, streamTarget, 0);
            if (player != null) player.setVolume(1.0f);
            if (loudnessEnhancer != null) {
                try { loudnessEnhancer.setTargetGain(0); } catch (Exception ignored) {}
            }
        } else {
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, streamMax, 0);
            int boost = currentVolumeBoostLevel - 15;
            if (player != null) player.setVolume(1.0f);
            if (loudnessEnhancer != null) {
                try { loudnessEnhancer.setTargetGain(boost * 30); } catch (Exception ignored) {}
            }
        }

        if (showHUD) {
            // Side Progress Bar
            showHUD(soundProgressLayout);
            soundProgress.setMax(30);
            soundProgress.setProgress(Math.min(currentVolumeBoostLevel, 15));
            soundProgress.setSecondaryProgress(currentVolumeBoostLevel);
            if (appVideoVolumeIcon != null) {
                appVideoVolumeIcon.setImageResource(currentVolumeBoostLevel == 0 ? R.drawable.ic_mute : R.drawable.ic_sound);
            }

            // Center Volume Box (authentic Zevix UX)
            if (appVideoVolumeBox != null) {
                showHUD(appVideoVolumeBox);
                if (appVideoVolumeText != null) {
                    appVideoVolumeText.setText(currentVolumeBoostLevel > 15 ? R.string.volume_boost : R.string.volume);
                    appVideoVolumeText.append(" :");
                }
                if (currentVolumeBoostLevel == 0) {
                    appVideoVolume.setText(R.string.off);
                    if (appVideoVolumeBoost != null) appVideoVolumeBoost.setVisibility(View.GONE);
                } else if (currentVolumeBoostLevel > 15) {
                    appVideoVolume.setText("15");
                    if (appVideoVolumeBoost != null) {
                        appVideoVolumeBoost.setVisibility(View.VISIBLE);
                        appVideoVolumeBoost.setText(" (+" + (currentVolumeBoostLevel - 15) + ")");
                    }
                } else {
                    appVideoVolume.setText(String.valueOf(currentVolumeBoostLevel));
                    if (appVideoVolumeBoost != null) appVideoVolumeBoost.setVisibility(View.GONE);
                }
            }
        }
    }

    private void adjustBrightness(float delta) {
        WindowManager.LayoutParams lp = getWindow().getAttributes();
        float current = lp.screenBrightness < 0 ? (preferences != null && preferences.getPlayerBrightness() >= 0 ? preferences.getPlayerBrightness() : 0.5f) : lp.screenBrightness;
        float target = Math.max(0.01f, Math.min(1.0f, current + delta));
        setBrightnessLevel(target, true);
    }

    private void setBrightnessLevel(float brightness) {
        setBrightnessLevel(brightness, true);
    }

    private void setBrightnessLevel(float brightness, boolean showHUD) {
        WindowManager.LayoutParams lp = getWindow().getAttributes();
        lp.screenBrightness = brightness;
        getWindow().setAttributes(lp);

        if (preferences != null) {
            preferences.savePlayerBrightness(brightness);
        }

        if (showHUD) {
            int percent = Math.round(brightness * 100f);

            // Side Progress Bar
            showHUD(brightnessProgressLayout);
            brightnessProgress.setMax(100);
            brightnessProgress.setProgress(percent);

            // Center Brightness Box
            if (appVideoBrightnessBox != null) {
                showHUD(appVideoBrightnessBox);
                if (appVideoBrightness != null) {
                    appVideoBrightness.setText(percent + "%");
                }
            }
        }
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_VOLUME_UP) {
            adjustVolume(1 / 30f);
            hideHUDWithDelay(appVideoVolumeBox);
            hideHUDWithDelay(soundProgressLayout);
            return true;
        } else if (keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) {
            adjustVolume(-1 / 30f);
            hideHUDWithDelay(appVideoVolumeBox);
            hideHUDWithDelay(soundProgressLayout);
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    private void showSeekHUD(long deltaMillis, long targetPos) {
        showHUD(appVideoFastForwardBox);
        String prefix = deltaMillis >= 0 ? "+" : "-";
        appVideoFastForward.setText("[" + prefix + FormatUtils.formatDuration(Math.abs(deltaMillis)) + "]");
        appVideoFastForwardAll.setText(FormatUtils.formatDuration(targetPos) + " / " + FormatUtils.formatDuration(player.getDuration()));
    }

    private void hideHUDWithDelay(View... views) {
        if (views == null) return;
        for (View hud : views) {
            if (hud == null) continue;
            hudHideHandler.removeCallbacksAndMessages(hud);
            hudHideHandler.postAtTime(() -> hud.setVisibility(View.GONE), hud,
                    android.os.SystemClock.uptimeMillis() + 800);
        }
    }

    /** Shows an on-screen indicator and cancels any hide left over from the previous gesture. */
    private void showHUD(View hud) {
        hudHideHandler.removeCallbacksAndMessages(hud);
        hud.setVisibility(View.VISIBLE);
    }

    private void toggleControls() {
        if (isControlsShowing) {
            hideControls();
        } else {
            showControls();
        }
    }

    private void showControls() {
        isControlsShowing = true;
        hideSystemBars();
        if (appVideoBox != null) appVideoBox.setVisibility(View.VISIBLE);
        if (appVideoTopBox != null) appVideoTopBox.setVisibility(View.VISIBLE);
        if (llBottomBar != null) llBottomBar.setVisibility(View.VISIBLE);
        if (appVideoProcessPanl != null) appVideoProcessPanl.setVisibility(View.VISIBLE);
        if (bottomBar != null) bottomBar.setVisibility(View.VISIBLE);
        if (screenshotContainer != null) {
            screenshotContainer.setVisibility(preferences.isScreenshotButtonEnabled() ? View.VISIBLE : View.GONE);
        }
        scheduleHideControls();
    }

    private void hideControls() {
        isControlsShowing = false;
        hideSystemBars();
        if (appVideoTopBox != null) appVideoTopBox.setVisibility(View.GONE);
        if (llBottomBar != null) llBottomBar.setVisibility(View.GONE);
        if (screenshotContainer != null) screenshotContainer.setVisibility(View.GONE);
        setQuickRowExpanded(false);
        hideThumbSeekHUD();
        controlsHideHandler.removeCallbacksAndMessages(null);
    }

    private void scheduleHideControls() {
        controlsHideHandler.removeCallbacksAndMessages(null);
        controlsHideHandler.postDelayed(this::hideControls, 3500);
    }

    private void updateDurationDisplay() {
        if (player == null) return;
        long duration = player.getDuration();
        long current = player.getCurrentPosition();
        if (isShowingRemainingTime && duration > 0) {
            long remaining = Math.max(0, duration - current);
            appVideoEndTime.setText("-" + FormatUtils.formatDuration(remaining));
        } else {
            appVideoEndTime.setText(FormatUtils.formatDuration(duration));
        }
    }

    private void startProgressTracker() {
        progressHandler.post(progressRunnable);
    }

    private void stopProgressTracker() {
        progressHandler.removeCallbacks(progressRunnable);
    }

    private final Runnable progressRunnable = new Runnable() {
        @Override
        public void run() {
            if (player != null && (isUserSeeking || isHorizontalScrubbing)) {
                // The video is still playing under the finger: only its clock moves
                appVideoCurrentTime.setText(FormatUtils.formatDuration(player.getCurrentPosition()));
            } else if (player != null) {
                long pos = player.getCurrentPosition();
                long duration = player.getDuration();
                appVideoCurrentTime.setText(FormatUtils.formatDuration(pos));
                updateDurationDisplay();

                // Check A-B repeat
                if (repeatPointA != -1 && repeatPointB != -1 && pos >= repeatPointB) {
                    player.seekTo(repeatPointA);
                }

                if (duration > 0) {
                    setSeekBarPosition(pos, duration);
                    appVideoSeekBar.setSecondaryProgress((int) player.getBufferedPosition());

                    // Periodically save playback position
                    if (pos > 0 && currentVideo != null && (Math.abs(pos - lastSavedPosition) >= 2000 || lastSavedPosition == 0)) {
                        lastSavedPosition = pos;
                        preferences.savePlaybackPosition(currentVideo.getPath(), currentVideo.getId(), pos);
                    }
                }
            }
            progressHandler.postDelayed(this, 500);
        }
    };

    @Override
    protected void onUserLeaveHint() {
        super.onUserLeaveHint();
        // Settings → Auto miniplayer: keep playing in a floating window when leaving the app
        if (preferences != null && preferences.isAutoMiniplayer() && !isBackgroundPlayEnabled && !pickingSubtitle
                && player != null && player.isPlaying()
                && !isInPictureInPictureMode()) {
            enterPipMode();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (player != null && currentVideo != null) {
            preferences.savePlaybackPosition(currentVideo.getPath(), currentVideo.getId(), player.getCurrentPosition());
            if (pickingSubtitle) {
                player.pause();
            } else if (!isBackgroundPlayEnabled && !isInPictureInPictureMode()) {
                player.pause();
            } else if (isBackgroundPlayEnabled && !isInPictureInPictureMode() && !isFinishing() && player.getPlayWhenReady()) {
                PlaybackService.start(this, player, backgroundTitle());
            }
        }
    }

    /** Private videos are not named in the notification. */
    private String backgroundTitle() {
        return isPrivateVideo() ? getString(R.string.app_name) : currentVideo.getTitle();
    }

    private boolean isPrivateVideo() {
        return com.app.zevix.data.PrivateVaultManager.isAppFile(this, currentVideo.getPath());
    }

    @Override
    protected void onPostResume() {
        super.onPostResume();
        PlaybackService.stop(this);
        if (pickingSubtitle) {
            // Back from the file picker: the picture is on screen again, so playing can go on
            pickingSubtitle = false;
            if (playAfterPicking && player != null) player.play();
        }
    }


    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        updateLandscapeButtons();
        // Rotating keeps the chosen ratio and pinch zoom
        applyAspectRatio(currentAspectRatioMode);
        playerView.post(this::applyZoom);
        if (activeSheetDialog != null && activeSheetDialog.isShowing()) {
            activeSheetDialog.dismiss();
            activeSheetDialog = null;
        }
    }
    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (resumeDialog != null) resumeDialog.dismiss();
        PlaybackService.stop(this); // before the player is released
        stopProgressTracker();
        controlsHideHandler.removeCallbacksAndMessages(null);
        hudHideHandler.removeCallbacksAndMessages(null);
        sleepTimerHandler.removeCallbacksAndMessages(null);
        subtitleSyncHandler.removeCallbacksAndMessages(null);
        thumbReleaseHandler.removeCallbacksAndMessages(null);

        if (audioEqualizer != null) audioEqualizer.release();
        if (bassBoost != null) bassBoost.release();
        if (virtualizer != null) {
            try { virtualizer.release(); } catch (Exception ignored) {}
            virtualizer = null;
        }
        if (presetReverb != null) {
            try { presetReverb.release(); } catch (Exception ignored) {}
            presetReverb = null;
        }
        if (loudnessEnhancer != null) {
            try { loudnessEnhancer.release(); } catch (Exception ignored) {}
            loudnessEnhancer = null;
        }
        if (player != null) {
            player.release();
            player = null;
        }
        previewActive = false;
        thumbExecutor.execute(this::releaseThumbRetrieverNow);
        thumbExecutor.shutdown();
    }
}
