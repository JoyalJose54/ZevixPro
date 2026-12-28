package com.app.zevix.ui;

import android.media.audiofx.BassBoost;
import android.media.audiofx.Equalizer;
import android.media.audiofx.PresetReverb;
import android.media.audiofx.Virtualizer;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SwitchCompat;

import com.app.zevix.R;
import com.app.zevix.data.MusicPlayerManager;
import com.app.zevix.data.PlaybackPreferences;
import com.app.zevix.widget.EqualizerView;
import com.app.zevix.widget.KnobView;
import com.app.zevix.widget.SoundTileView;

import java.util.Locale;

/**
 * Sound settings shared by the video and music players. Changes are saved in PlaybackPreferences,
 * where both players read them, and are heard at once when music is playing.
 */
public class EqualizerActivity extends AppCompatActivity {

    private static final String[] PRESET_NAMES = {
            "Flat", "Bass", "Rock", "Pop", "Hip Hop", "Dance", "Jazz", "Classical", "Metal", "Folk", "Voice", "Treble"
    };
    /** dB at 60 Hz, 230 Hz, 910 Hz, 3.6 kHz and 14 kHz. */
    private static final int[][] PRESET_GAINS = {
            {0, 0, 0, 0, 0},
            {8, 5, 0, 0, 0},
            {5, 3, -1, 3, 5},
            {-1, 2, 5, 1, -2},
            {5, 3, 0, 1, 3},
            {6, 1, 2, 4, 1},
            {4, 2, -2, 2, 5},
            {5, 3, -2, 4, 4},
            {4, 1, 9, 3, 0},
            {3, 0, 0, 2, -1},
            {-4, 0, 5, 4, -1},
            {0, 0, 1, 5, 8}
    };
    /** Same order as the PresetReverb constants. */
    private static final String[] ROOM_NAMES = {
            "Off", "Small room", "Medium room", "Large room", "Medium hall", "Large hall", "Plate"
    };
    private static final int[] ROOM_SIZES = {0, 1, 2, 3, 4, 5, 2};

    private PlaybackPreferences preferences;
    private EqualizerView equalizerView;
    private TextView tvPresetName;
    private View content;
    private KnobView knobBass;
    private KnobView knobSurround;
    private final SoundTileView[] presetTiles = new SoundTileView[PRESET_NAMES.length];
    private final SoundTileView[] roomTiles = new SoundTileView[ROOM_NAMES.length];

    private Equalizer equalizer;
    private BassBoost bassBoost;
    private Virtualizer virtualizer;
    private PresetReverb reverb;
    private int[] bands; // 0..3000 per band, 1500 = 0 dB

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_equalizer);
        preferences = new PlaybackPreferences(this);

        content = findViewById(R.id.eq_content);
        equalizerView = findViewById(R.id.equalizer_view);
        tvPresetName = findViewById(R.id.tv_preset_name);
        knobBass = findViewById(R.id.knob_bass);
        knobSurround = findViewById(R.id.knob_surround);
        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        findViewById(R.id.btn_reset).setOnClickListener(v -> resetAll());

        openEffects();
        setupBands();
        setupPresets();
        setupKnobs();
        setupRooms();

        SwitchCompat power = findViewById(R.id.switch_eq_enable);
        power.setChecked(preferences.isEqualizerEnabled());
        power.setOnCheckedChangeListener((button, on) -> {
            preferences.setEqualizerEnabled(on);
            showEnabled(on);
        });
        applyToEffects();
        showEnabled(power.isChecked());
    }

    /** Effects for the music that may be playing now; the video player opens its own from the saved values. */
    private void openEffects() {
        int session = MusicPlayerManager.getInstance(this).getAudioSessionId();
        if (session == 0) return;
        // Phones may support only some of these
        try { equalizer = new Equalizer(0, session); } catch (Exception ignored) {}
        try { bassBoost = new BassBoost(0, session); } catch (Exception ignored) {}
        try { virtualizer = new Virtualizer(0, session); } catch (Exception ignored) {}
        try { reverb = new PresetReverb(0, session); } catch (Exception ignored) {}
    }

    private void setupBands() {
        int count = 5;
        String[] labels = {"60Hz", "230Hz", "910Hz", "3.6kHz", "14kHz"};
        if (equalizer != null) {
            try {
                int found = equalizer.getNumberOfBands();
                String[] names = new String[found];
                for (short b = 0; b < found; b++) names[b] = frequencyLabel(equalizer.getCenterFreq(b) / 1000);
                if (found > 0) {
                    count = found;
                    labels = names;
                }
            } catch (Exception ignored) {}
        }
        bands = preferences.getEqualizerBands();
        if (bands.length != count) bands = levelsFor(PRESET_GAINS[0], count);

        equalizerView.setFreqLabels(labels);
        equalizerView.setProgress(bands);
        equalizerView.setOnEqualizerChangeListener(new EqualizerView.OnEqualizerChangeListener() {
            @Override
            public void onProgressChanged(EqualizerView view, int[] progress, int bandIndex) {
                bands = progress.clone();
                applyBand(bandIndex);
                showSelectedPreset();
            }

            @Override
            public void onStartTrackingTouch(EqualizerView view, int[] progress, int bandIndex) {}

            @Override
            public void onStopTrackingTouch(EqualizerView view, int[] progress, int bandIndex) {
                bands = progress.clone();
                saveBands();
            }
        });
    }

    private static String frequencyLabel(int hz) {
        if (hz < 1000) return hz + "Hz";
        return hz % 1000 == 0 ? hz / 1000 + "kHz" : String.format(Locale.US, "%.1fkHz", hz / 1000f);
    }

    /** Preset gains as slider levels, stretched over phones with more or fewer than five bands. */
    private static int[] levelsFor(int[] gains, int count) {
        int[] levels = new int[count];
        for (int i = 0; i < count; i++) {
            float at = count == 1 ? 0 : i * (gains.length - 1) / (float) (count - 1);
            int low = (int) at;
            int high = Math.min(gains.length - 1, low + 1);
            levels[i] = 1500 + Math.round((gains[low] + (gains[high] - gains[low]) * (at - low)) * 100);
        }
        return levels;
    }

    private void saveBands() {
        preferences.setEqualizerBands(bands);
        preferences.setEqualizerPreset(-1); // the in-video equalizer shows these levels as "Custom"
    }

    private void setupPresets() {
        LinearLayout row = findViewById(R.id.layout_presets);
        for (int i = 0; i < PRESET_NAMES.length; i++) {
            int index = i;
            SoundTileView tile = SoundTileView.preset(this, PRESET_NAMES[i],
                    EqualizerView.BAND_COLORS[i % EqualizerView.BAND_COLORS.length], PRESET_GAINS[i]);
            tile.setOnClickListener(v -> selectPreset(index));
            presetTiles[i] = tile;
            row.addView(tile, tileSize(84, 92));
        }
        showSelectedPreset();
    }

    private void selectPreset(int index) {
        bands = levelsFor(PRESET_GAINS[index], bands.length);
        equalizerView.setProgressWithAnim(bands);
        for (int b = 0; b < bands.length; b++) applyBand(b);
        saveBands();
        showSelectedPreset();
    }

    /** The preset is recognised from the levels, so it is right even after changes made in the video player. */
    private void showSelectedPreset() {
        String name = "Custom";
        for (int i = 0; i < presetTiles.length; i++) {
            boolean same = java.util.Arrays.equals(bands, levelsFor(PRESET_GAINS[i], bands.length));
            if (same) name = PRESET_NAMES[i];
            if (presetTiles[i] != null) presetTiles[i].setSelected(same);
        }
        tvPresetName.setText(name);
    }

    private void setupKnobs() {
        knobBass.setColor(EqualizerView.BAND_COLORS[0]);
        knobBass.setPercent(preferences.getBassBoostStrength() / 10);
        knobBass.setOnKnobChangeListener(percent -> {
            preferences.setBassBoostStrength(percent * 10);
            applyBass();
        });
        knobSurround.setColor(EqualizerView.BAND_COLORS[3]);
        knobSurround.setPercent(preferences.getVirtualizerStrength() / 10);
        knobSurround.setOnKnobChangeListener(percent -> {
            preferences.setVirtualizerStrength(percent * 10);
            applySurround();
        });
    }

    private void setupRooms() {
        LinearLayout row = findViewById(R.id.layout_reverbs);
        for (int i = 0; i < ROOM_NAMES.length; i++) {
            int index = i;
            SoundTileView tile = SoundTileView.room(this, ROOM_NAMES[i], EqualizerView.BAND_COLORS[4], ROOM_SIZES[i]);
            tile.setOnClickListener(v -> selectRoom(index));
            roomTiles[i] = tile;
            row.addView(tile, tileSize(108, 84));
        }
        selectRoom(Math.max(0, Math.min(ROOM_NAMES.length - 1, preferences.getReverbPreset())));
    }

    private void selectRoom(int index) {
        preferences.setReverbPreset(index);
        for (int i = 0; i < roomTiles.length; i++) roomTiles[i].setSelected(i == index);
        applyRoom();
    }

    private LinearLayout.LayoutParams tileSize(int widthDp, int heightDp) {
        float density = getResources().getDisplayMetrics().density;
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                Math.round(widthDp * density), Math.round(heightDp * density));
        lp.setMarginEnd(Math.round(8 * density));
        return lp;
    }

    private void resetAll() {
        selectPreset(0);
        selectRoom(0);
        knobBass.setPercent(0);
        knobSurround.setPercent(0);
        preferences.setBassBoostStrength(0);
        preferences.setVirtualizerStrength(0);
        applyBass();
        applySurround();
    }

    // ---- Live sound ----

    private void applyToEffects() {
        for (int b = 0; b < bands.length; b++) applyBand(b);
        applyBass();
        applySurround();
        applyRoom();
    }

    private void applyBand(int band) {
        if (equalizer == null || band < 0 || band >= bands.length) return;
        try {
            short[] range = equalizer.getBandLevelRange();
            equalizer.setBandLevel((short) band, (short) (range[0] + bands[band] / 3000f * (range[1] - range[0])));
        } catch (Exception ignored) {}
    }

    private void applyBass() {
        try {
            if (bassBoost != null) bassBoost.setStrength((short) preferences.getBassBoostStrength());
        } catch (Exception ignored) {}
    }

    private void applySurround() {
        try {
            if (virtualizer != null) virtualizer.setStrength((short) preferences.getVirtualizerStrength());
        } catch (Exception ignored) {}
    }

    private void applyRoom() {
        try {
            if (reverb != null) reverb.setPreset((short) preferences.getReverbPreset());
        } catch (Exception ignored) {}
    }

    private void showEnabled(boolean on) {
        content.setAlpha(on ? 1f : 0.35f);
        findViewById(R.id.eq_off_cover).setVisibility(on ? View.GONE : View.VISIBLE);
        findViewById(R.id.btn_reset).setEnabled(on);
        equalizerView.setEnabled(on);
        knobBass.setEnabled(on);
        knobSurround.setEnabled(on);
        for (SoundTileView tile : presetTiles) tile.setEnabled(on);
        for (SoundTileView tile : roomTiles) tile.setEnabled(on);
        try { if (equalizer != null) equalizer.setEnabled(on); } catch (Exception ignored) {}
        try { if (bassBoost != null) bassBoost.setEnabled(on); } catch (Exception ignored) {}
        try { if (virtualizer != null) virtualizer.setEnabled(on); } catch (Exception ignored) {}
        try { if (reverb != null) reverb.setEnabled(on); } catch (Exception ignored) {}
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (equalizer != null) equalizer.release();
        if (bassBoost != null) bassBoost.release();
        if (virtualizer != null) virtualizer.release();
        if (reverb != null) reverb.release();
    }
}
