import 'dart:convert';
import 'package:shared_preferences/shared_preferences.dart';
import 'package:flutter/painting.dart';
import '../models/library_view.dart';
import '../models/player_control.dart';
import '../models/subtitle_style.dart';

class PlaybackPreferences {
  static const String _keyResumePrefix = "resume_pos_";
  static const String _keySortOrder = "sort_order";
  static const String _keyFolderSortOrder = "folder_sort_order";
  static const String _keyAspectRatio = "aspect_ratio";
  static const String _keyHwDec = "hw_acceleration";
  static const String _keyEqEnabled = "eq_enabled";
  static const String _keyEqPreset = "eq_preset";
  static const String _keyBassBoost = "bass_boost";
  static const String _keyVirtualizer = "virtualizer_strength";
  static const String _keyEqBands = "eq_custom_bands";
  static const String _keyFavorites = "favorite_paths";
  static const String _keyWatchedFolders = "watched_folders";
  static const String _keyResumePlayback = "resume_playback";
  static const String _keyAutoPlayNext = "auto_play_next";
  static const String _keyNightMode = "night_mode";
  static const String _keyPlayerVolume = "player_volume";
  static const String _keyControlsLeft = "player_controls_left";
  static const String _keyControlsRight = "player_controls_right";
  static const String _keySeekSeconds = "seek_seconds";
  static const String _keySubFont = "subtitle_font";
  static const String _keySubSize = "subtitle_size";
  static const String _keySubColor = "subtitle_color";
  static const String _keySubBackground = "subtitle_background";
  static const String _keySubPosition = "subtitle_position";
  static const String _keySubNative = "subtitle_native";
  static const String _keySubPastel = "subtitle_pastel";
  static const String _keyAutoSubtitles = "auto_subtitles";

  final SharedPreferences _prefs;

  PlaybackPreferences(this._prefs);

  static Future<PlaybackPreferences> create() async {
    final sp = await SharedPreferences.getInstance();
    return PlaybackPreferences(sp);
  }

  // Resume positions
  int getSavedPosition(String path) {
    final key = _keyResumePrefix + path.hashCode.toString();
    return _prefs.getInt(key) ?? 0;
  }

  Future<void> savePosition(String path, int positionMs) async {
    final key = _keyResumePrefix + path.hashCode.toString();
    await _prefs.setInt(key, positionMs);
  }

  Future<void> clearPosition(String path) async {
    final key = _keyResumePrefix + path.hashCode.toString();
    await _prefs.remove(key);
  }

  // Sort orders (0: Date Desc, 1: Date Asc, 2: Name Asc, 3: Name Desc, 4: Size Desc, 5: Duration Desc)
  int get sortOrder => _prefs.getInt(_keySortOrder) ?? 0;
  Future<void> setSortOrder(int order) async => await _prefs.setInt(_keySortOrder, order);

  LibraryView get libraryView {
    final i = _prefs.getInt('library_view') ?? LibraryView.medium.index;
    return i >= 0 && i < LibraryView.values.length ? LibraryView.values[i] : LibraryView.medium;
  }

  Future<void> setLibraryView(LibraryView view) => _prefs.setInt('library_view', view.index);

  int get folderSortOrder => _prefs.getInt(_keyFolderSortOrder) ?? 2;
  Future<void> setFolderSortOrder(int order) async => await _prefs.setInt(_keyFolderSortOrder, order);

  // Aspect ratio (0: Fit, 1: Stretch, 2: 16:9, 3: 4:3, 4: Zoom/Crop, 5: Original)
  int get aspectRatio => _prefs.getInt(_keyAspectRatio) ?? 0;
  Future<void> setAspectRatio(int ratio) async => await _prefs.setInt(_keyAspectRatio, ratio);

  // Hardware acceleration: "d3d11va" (Direct3D 11 GPU), "auto-safe", "no"
  String get hwDecMode => _prefs.getString(_keyHwDec) ?? "d3d11va";
  Future<void> setHwDecMode(String mode) async => await _prefs.setString(_keyHwDec, mode);

  // Audio Equalizer
  bool get isEqEnabled => _prefs.getBool(_keyEqEnabled) ?? false;
  Future<void> setEqEnabled(bool enabled) async => await _prefs.setBool(_keyEqEnabled, enabled);

  int get eqPreset => _prefs.getInt(_keyEqPreset) ?? 0;
  Future<void> setEqPreset(int preset) async => await _prefs.setInt(_keyEqPreset, preset);

  int get bassBoost => _prefs.getInt(_keyBassBoost) ?? 0;
  Future<void> setBassBoost(int strength) async => await _prefs.setInt(_keyBassBoost, strength);

  int get virtualizer => _prefs.getInt(_keyVirtualizer) ?? 0;
  Future<void> setVirtualizer(int strength) async => await _prefs.setInt(_keyVirtualizer, strength);

  List<double> get eqBands {
    final raw = _prefs.getString(_keyEqBands);
    if (raw != null) {
      try {
        final list = (jsonDecode(raw) as List).map((e) => (e as num).toDouble()).toList();
        if (list.length == 10) return list;
      } catch (_) {}
    }
    return List.filled(10, 0.0); // 0 dB flat
  }

  Future<void> setEqBands(List<double> bands) async {
    await _prefs.setString(_keyEqBands, jsonEncode(bands));
  }

  // Favorites
  List<String> get favorites => _prefs.getStringList(_keyFavorites) ?? [];

  bool isFavorite(String path) => favorites.contains(path);

  Future<bool> toggleFavorite(String path) async {
    final current = List<String>.from(favorites);
    bool added;
    if (current.contains(path)) {
      current.remove(path);
      added = false;
    } else {
      current.add(path);
      added = true;
    }
    await _prefs.setStringList(_keyFavorites, current);
    return added;
  }

  // Scan every drive on the PC for videos and music (default on)
  bool get scanAllDrives => _prefs.getBool('scan_all_drives') ?? true;
  Future<void> setScanAllDrives(bool v) => _prefs.setBool('scan_all_drives', v);

  // Watched Folders for scanner
  List<String> get watchedFolders => _prefs.getStringList(_keyWatchedFolders) ?? [];

  Future<void> addWatchedFolder(String path) async {
    final current = List<String>.from(watchedFolders);
    if (!current.contains(path)) {
      current.add(path);
      await _prefs.setStringList(_keyWatchedFolders, current);
    }
  }

  Future<void> removeWatchedFolder(String path) async {
    final current = List<String>.from(watchedFolders);
    current.remove(path);
    await _prefs.setStringList(_keyWatchedFolders, current);
  }

  // General Player Settings
  bool get resumePlayback => _prefs.getBool(_keyResumePlayback) ?? true;
  Future<void> setResumePlayback(bool resume) async => await _prefs.setBool(_keyResumePlayback, resume);

  bool get autoPlayNext => _prefs.getBool(_keyAutoPlayNext) ?? true;
  Future<void> setAutoPlayNext(bool next) async => await _prefs.setBool(_keyAutoPlayNext, next);

  bool get isNightMode => _prefs.getBool(_keyNightMode) ?? false;
  Future<void> setNightMode(bool night) async => await _prefs.setBool(_keyNightMode, night);

  double get playerVolume => _prefs.getDouble(_keyPlayerVolume) ?? 100.0;
  Future<void> setPlayerVolume(double volume) async => await _prefs.setDouble(_keyPlayerVolume, volume);

  // Seek time for rewind/forward buttons and arrow keys (5, 10 or 30 seconds)
  static const List<int> seekOptions = [5, 10, 30];
  int get seekSeconds {
    final v = _prefs.getInt(_keySeekSeconds) ?? 10;
    return seekOptions.contains(v) ? v : 10;
  }
  Future<void> setSeekSeconds(int seconds) async => await _prefs.setInt(_keySeekSeconds, seconds);

  // Player control bar layout (which buttons show, and in what order)
  PlayerControlLayout get controlLayout {
    final left = _prefs.getStringList(_keyControlsLeft);
    final right = _prefs.getStringList(_keyControlsRight);
    if (left == null && right == null) return PlayerControlLayout.defaults;
    return PlayerControlLayout(
      left: PlayerControlLayout.parse(left),
      right: PlayerControlLayout.parse(right),
    ).normalized();
  }

  Future<void> setControlLayout(PlayerControlLayout layout) async {
    final n = layout.normalized();
    await _prefs.setStringList(_keyControlsLeft, n.left.map((c) => c.name).toList());
    await _prefs.setStringList(_keyControlsRight, n.right.map((c) => c.name).toList());
  }

  /// Control bars saved before picture-in-picture existed don't list it. Add the
  /// button once; after that the user's own choice stands.
  Future<void> addPipControlOnce() async {
    const key = 'pip_control_added';
    if (_prefs.getBool(key) ?? false) return;
    await _prefs.setBool(key, true);
    if (_prefs.getStringList(_keyControlsLeft) == null && _prefs.getStringList(_keyControlsRight) == null) return;
    final layout = controlLayout;
    if (layout.left.contains(PlayerControl.pip) || layout.right.contains(PlayerControl.pip)) return;
    await setControlLayout(PlayerControlLayout(left: layout.left, right: [PlayerControl.pip, ...layout.right]));
  }

  Future<void> resetControlLayout() async {
    await _prefs.remove(_keyControlsLeft);
    await _prefs.remove(_keyControlsRight);
  }

  // Subtitle style (Settings → Subtitles, also changed from the in-player menu)
  String get subtitleFont => SubtitleStyleOptions.normalizeFont(_prefs.getString(_keySubFont));
  Future<void> setSubtitleFont(String font) async => await _prefs.setString(_keySubFont, font);

  double get subtitleSize => (_prefs.getDouble(_keySubSize) ?? SubtitleStyleOptions.defaultSize)
      .clamp(SubtitleStyleOptions.minSize, SubtitleStyleOptions.maxSize);
  Future<void> setSubtitleSize(double size) async => await _prefs.setDouble(_keySubSize, size);

  Color get subtitleColor => Color(_prefs.getInt(_keySubColor) ?? 0xFFFFFFFF);
  Future<void> setSubtitleColor(Color color) async => await _prefs.setInt(_keySubColor, color.toARGB32());

  bool get subtitleBackground => _prefs.getBool(_keySubBackground) ?? true;
  Future<void> setSubtitleBackground(bool on) async => await _prefs.setBool(_keySubBackground, on);

  double get subtitlePosition => (_prefs.getDouble(_keySubPosition) ?? SubtitleStyleOptions.defaultPosition).clamp(0.0, 100.0);
  Future<void> setSubtitlePosition(double pos) async => await _prefs.setDouble(_keySubPosition, pos);

  /// Keep the subtitle file's own styling (ASS/SSA) instead of Zevix's style.
  bool get nativeSubtitles => _prefs.getBool(_keySubNative) ?? false;
  Future<void> setNativeSubtitles(bool on) async => await _prefs.setBool(_keySubNative, on);

  /// Soften the subtitle colour into a pastel tone.
  bool get pastelSubtitles => _prefs.getBool(_keySubPastel) ?? false;
  Future<void> setPastelSubtitles(bool on) async => await _prefs.setBool(_keySubPastel, on);

  /// Load a subtitle file with the same name as the video automatically.
  bool get autoSubtitles => _prefs.getBool(_keyAutoSubtitles) ?? true;
  Future<void> setAutoSubtitles(bool on) async => await _prefs.setBool(_keyAutoSubtitles, on);

  Future<void> resetSubtitleStyle() async {
    await _prefs.remove(_keySubNative);
    await _prefs.remove(_keySubPastel);
    await _prefs.remove(_keySubFont);
    await _prefs.remove(_keySubSize);
    await _prefs.remove(_keySubColor);
    await _prefs.remove(_keySubBackground);
    await _prefs.remove(_keySubPosition);
  }
}
