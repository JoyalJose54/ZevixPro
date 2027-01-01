import 'dart:async';
import 'dart:io';
import 'dart:math' as math;
import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:flutter/gestures.dart';
import 'package:file_picker/file_picker.dart';
import 'package:media_kit/media_kit.dart';
import 'package:media_kit_video/media_kit_video.dart';
import 'package:path/path.dart' as p;
import 'package:path_provider/path_provider.dart';
import 'package:window_manager/legacy.dart';
import '../../../models/player_control.dart';
import '../../../models/subtitle_style.dart';
import '../../../models/video_item.dart';
import '../../../services/playback_preferences.dart';
import '../../widgets/window_title_bar.dart';
import 'color_filter_utils.dart';
import 'pip_overlay.dart';
import 'player_controls_menu.dart';
import 'player_seek_bar.dart';
import 'player_tap_surface.dart';
import 'seek_preview.dart';

enum VideoAspectRatioMode {
  fit,
  stretch,
  sixteenNine,
  fourThree,
  zoomCrop,
  original,
}

class DesktopPlayerScreen extends StatefulWidget {
  final VideoItem video;
  final List<VideoItem> playlist;
  final PlaybackPreferences preferences;

  const DesktopPlayerScreen({
    super.key,
    required this.video,
    required this.playlist,
    required this.preferences,
  });

  @override
  State<DesktopPlayerScreen> createState() => _DesktopPlayerScreenState();
}

class _DesktopPlayerScreenState extends State<DesktopPlayerScreen> with WindowListener {
  late final Player _player;
  late final VideoController _videoController;

  late VideoItem _currentVideo;
  late int _currentIndex;

  bool _isFullscreen = false;
  bool _showControls = true;
  Timer? _hideControlsTimer;

  Duration _position = Duration.zero;
  final ValueNotifier<Duration> _positionNotifier = ValueNotifier<Duration>(Duration.zero);
  final ValueNotifier<Duration> _bufferNotifier = ValueNotifier<Duration>(Duration.zero);
  Duration _duration = Duration.zero;
  bool _isPlaying = false;
  double _volume = 100.0;
  bool _isMuted = false;
  double _playbackSpeed = 1.0;
  VideoAspectRatioMode _aspectRatioMode = VideoAspectRatioMode.fit;
  String _zoomMode = "Original";

  // End time & duration toggle
  bool _showRemainingTime = false;

  // Floating Menu Drawer State (matching screen recording)
  bool _isMenuOpen = false;
  PlayerMenuPage _menuPage = PlayerMenuPage.main;

  // Volume Boost (100% to 600%)
  double _volumeBoost = 100.0;

  // Color modifications (Brightness, Contrast, Saturation, Hue)
  double _quickBrightness = 100.0;
  double _brightness = 100.0; // 50% - 200%
  double _contrast = 100.0; // 50% - 200%
  double _saturation = 100.0; // 0% - 200%
  double _hue = 0.0; // 0° - 360°

  // Subtitles
  bool _subtitlesEnabled = true;
  SubtitleTrack _selectedSubtitle = SubtitleTrack.no();
  bool _useNativeSubtitles = false;
  bool _pastelMode = false;
  double _subtitleDelay = 0.0;
  String _subtitleFont = 'Segoe UI';
  double _subtitleSize = 100.0;
  double _subtitlePosition = 100.0;
  bool _subtitleBackground = true;
  Color _subtitleColor = Colors.white;

  // Audio Tracks
  AudioTrack _selectedAudio = AudioTrack.auto();

  // Sleep Timer
  Timer? _sleepTimer;
  int _sleepMinutesRemaining = 0;
  bool _sleepAtEndOfShow = false;

  // Seeking: where the last seek is heading until mpv gets there, and the time
  // under the handle while the seek bar is dragged.
  Duration? _seekTarget;
  Duration _seekOrigin = Duration.zero;
  Timer? _seekTimeout;
  bool _isScrubbing = false;
  int _lastSavedMs = 0;
  int _loadId = 0;
  bool _isOpening = false; // the old video can still report its time meanwhile

  /// Time shown in the control bar. Changes once a second, not on every frame.
  final ValueNotifier<Duration> _clockNotifier = ValueNotifier<Duration>(Duration.zero);

  final SeekPreview _seekPreview = SeekPreview();
  late bool _canPreview;
  bool _isVolumeHovered = false;
  bool _isVolumeDragging = false;
  bool _lastTapToggledPlayback = false;

  // Picture-in-picture: the app window itself shrinks and stays on top
  bool _isPip = false;
  bool _isPipBusy = false;
  Rect? _boundsBeforePip;
  bool _wasMaximizedBeforePip = false;
  bool _wasFullscreenBeforePip = false;
  static const Size _normalMinimumSize = Size(960, 600);

  /// Settings written shortly after the last change, so dragging a slider does
  /// not rewrite the settings file on every step.
  final Map<String, Future<void> Function()> _pendingSaves = {};
  Timer? _saveTimer;

  // User-customisable control bar & seek time (from Settings)
  late PlayerControlLayout _controlLayout;
  late int _seekSeconds;

  // Focus node for keyboard shortcuts
  final FocusNode _focusNode = FocusNode();

  // Keeps the video surface alive when a colour filter is added or removed around it
  final GlobalKey _videoKey = GlobalKey();

  StreamSubscription? _posSub;
  StreamSubscription? _durSub;
  StreamSubscription? _bufSub;
  StreamSubscription? _playSub;
  StreamSubscription? _compSub;
  StreamSubscription? _tracksSub;
  StreamSubscription? _trackSub;
  StreamSubscription? _videoParamsSub;

  // Press-and-hold Shift for 2x playback boost
  bool _isShiftBoostActive = false;
  double _preShiftRate = 1.0;

  // Bright Lime Green (#95FF50, RGB: 149, 255, 80)
  static const Color accentLimeGreen = Color(0xFF95FF50);

  @override
  void initState() {
    super.initState();
    windowManager.addListener(this);

    _controlLayout = widget.preferences.controlLayout;
    _seekSeconds = widget.preferences.seekSeconds;
    _volume = widget.preferences.playerVolume;
    _subtitleFont = widget.preferences.subtitleFont;
    _subtitleSize = widget.preferences.subtitleSize;
    _subtitleColor = widget.preferences.subtitleColor;
    _subtitleBackground = widget.preferences.subtitleBackground;
    _subtitlePosition = widget.preferences.subtitlePosition;
    _useNativeSubtitles = widget.preferences.nativeSubtitles;
    _pastelMode = widget.preferences.pastelSubtitles;

    _currentVideo = widget.video;
    _currentIndex = widget.playlist.indexWhere((v) => v.path == _currentVideo.path);
    if (_currentIndex == -1) _currentIndex = 0;

    // Direct3D 11 GPU Hardware Acceleration Engine on Windows
    // media_kit turns mpv's cache on and uses bufferSize for BOTH the read-ahead and the
    // already-played (back) buffer. 150 MB here meant up to 300 MB of the file held in RAM.
    // Local files read instantly, so a small cache is plenty (VLC keeps well under a second).
    _player = Player(
      configuration: const PlayerConfiguration(
        title: "Zevix Pro Cinema Engine",
        bufferSize: 32 * 1024 * 1024,
      ),
    );
    _setMpvProperty('demuxer-max-back-bytes', '${8 * 1024 * 1024}');
    _setMpvProperty('cache-secs', '10');
    // media_kit defaults to copying the file into a disk cache and decoding every
    // skipped frame on a seek. Neither helps local files and both slow seeking down.
    _setMpvProperty('cache-on-disk', 'no');
    _setMpvProperty('hr-seek-framedrop', 'yes');

    _videoController = VideoController(
      _player,
      configuration: const VideoControllerConfiguration(
        enableHardwareAcceleration: true,
      ),
    );

    _initPlayerListeners();
    _loadVideo(_currentVideo);
    _resetHideControlsTimer();
  }

  void _initPlayerListeners() {
    _posSub = _player.stream.position.listen((pos) {
      if (!mounted || _isOpening) return;
      final target = _seekTarget;
      if (target != null) {
        // Until the seek lands mpv still reports the old time; showing it would
        // make the bar jump back.
        final fromOrigin = (pos - _seekOrigin).inMilliseconds.abs();
        if (fromOrigin < (pos - target).inMilliseconds.abs()) return;
        _clearSeekTarget();
      }
      _setPosition(pos);
      _savePositionIfMoved();
    });

    _durSub = _player.stream.duration.listen((dur) {
      if (mounted) setState(() => _duration = dur);
    });

    _bufSub = _player.stream.buffer.listen((buf) {
      if (mounted) {
        // Only ever a few seconds ahead for local files, so a coarse step is enough
        if ((buf - _bufferNotifier.value).inMilliseconds.abs() >= 500) _bufferNotifier.value = buf;
      }
    });

    _playSub = _player.stream.playing.listen((playing) {
      if (mounted && playing != _isPlaying) setState(() => _isPlaying = playing);
    });

    _tracksSub = _player.stream.tracks.listen((tracks) {
      if (mounted) setState(() {});
    });

    _videoParamsSub = _player.stream.videoParams.listen((params) {
      if (mounted) setState(() {});
    });

    _trackSub = _player.stream.track.listen((track) {
      if (mounted) {
        setState(() {
          _selectedSubtitle = track.subtitle;
          _selectedAudio = track.audio;
        });
      }
    });

    _compSub = _player.stream.completed.listen((completed) {
      if (completed && mounted) {
        if (_sleepAtEndOfShow) {
          _player.pause();
          _showHud(Icons.bedtime, "Playback stopped (Sleep Timer: End of Show)");
          return;
        }
        widget.preferences.clearPosition(_currentVideo.path);
        if (widget.preferences.autoPlayNext) {
          _playNext();
        }
      }
    });
  }

  Future<void> _loadVideo(VideoItem video) async {
    final loadId = ++_loadId;
    _saveResumePosition();
    _currentVideo = video;
    _currentIndex = widget.playlist.indexWhere((v) => v.path == _currentVideo.path);
    _canPreview = SeekPreview.supports(video.path);
    _seekPreview.close();
    _clearSeekTarget();

    // Open straight at the resume point instead of showing the start and jumping
    var start = Duration.zero;
    if (widget.preferences.resumePlayback) {
      final savedMs = widget.preferences.getSavedPosition(video.path);
      if (savedMs > 3000) start = Duration(milliseconds: savedMs);
    }
    _lastSavedMs = start.inMilliseconds;
    _setPosition(start);

    _applyColors();
    _applyVolume();
    _isOpening = true;
    await _player.open(Media(video.path, start: start > Duration.zero ? start : null));
    if (!mounted || loadId != _loadId) return;
    _isOpening = false;

    await _autoLoadSubtitle(video, loadId);
    if (!mounted || loadId != _loadId) return;
    _applyMpvSubtitles();
  }

  void _setPosition(Duration pos) {
    _position = pos;
    if ((pos - _positionNotifier.value).inMilliseconds.abs() >= 100) _positionNotifier.value = pos;
    if (!_isScrubbing && pos.inSeconds != _clockNotifier.value.inSeconds) _clockNotifier.value = pos;
  }

  void _clearSeekTarget() {
    _seekTimeout?.cancel();
    _seekTarget = null;
  }

  /// Moves the bar right away and tells mpv to follow. [exact] lands on the precise
  /// frame; otherwise it jumps to the nearest keyframe, which is many times faster.
  void _seekTo(Duration target, {bool exact = true}) {
    final end = _duration > Duration.zero ? _duration : target;
    final clamped = target < Duration.zero ? Duration.zero : (target > end ? end : target);
    _seekOrigin = _seekTarget ?? _position;
    _setPosition(clamped);
    _seekTarget = clamped;
    _seekTimeout?.cancel();
    _seekTimeout = Timer(const Duration(milliseconds: 1500), _clearSeekTarget);

    final platform = _player.platform;
    if (exact || _player.state.completed || platform is! NativePlayer) {
      _player.seek(clamped);
    } else {
      platform.command(['seek', (clamped.inMilliseconds / 1000).toStringAsFixed(3), 'absolute+keyframes']);
    }
    _resetHideControlsTimer();
  }

  void _savePositionIfMoved() {
    if ((_position.inMilliseconds - _lastSavedMs).abs() >= 5000) _saveResumePosition();
  }

  /// Remembers where this video stopped. A video watched to the end starts over.
  void _saveResumePosition() {
    final ms = _position.inMilliseconds;
    if (ms <= 0 || ms == _lastSavedMs) return;
    _lastSavedMs = ms;
    if (_duration > Duration.zero && ms > _duration.inMilliseconds - 3000) {
      widget.preferences.clearPosition(_currentVideo.path);
    } else {
      widget.preferences.savePosition(_currentVideo.path, ms);
    }
  }

  void _saveLater(String key, Future<void> Function() save) {
    _pendingSaves[key] = save;
    _saveTimer?.cancel();
    _saveTimer = Timer(const Duration(milliseconds: 400), _flushSaves);
  }

  void _flushSaves() {
    _saveTimer?.cancel();
    final saves = _pendingSaves.values.toList();
    _pendingSaves.clear();
    for (final save in saves) {
      save();
    }
  }

  void _setMpvProperty(String property, String value) {
    try {
      (_player.platform as dynamic).setProperty(property, value);
    } catch (_) {}
  }

  void _applyVolume() {
    final boosted = (_volume * (_volumeBoost / 100.0)).clamp(0.0, 600.0);
    _player.setVolume(_isMuted ? 0 : boosted);
  }

  /// Null while colours are at their defaults, so normal playback skips the extra
  /// full-screen GPU pass.
  ColorFilter? _colorFilter;

  void _applyColors() {
    final brightness = _brightness * _quickBrightness / 100.0;
    final isDefault = (brightness - 100).abs() < 0.1 &&
        (_contrast - 100).abs() < 0.1 &&
        (_saturation - 100).abs() < 0.1 &&
        _hue.abs() < 0.1;
    _colorFilter = isDefault
        ? null
        : ColorFilter.matrix(ColorFilterUtils.calculateColorMatrix(
            brightness: brightness,
            contrast: _contrast,
            saturation: _saturation,
            hueDegrees: _hue,
          ));
  }

  void _applyMpvSubtitles() {
    _setMpvProperty('sub-visibility', _subtitlesEnabled ? 'yes' : 'no');
    _setMpvProperty('sub-delay', _subtitleDelay.toStringAsFixed(2));
    _setMpvProperty('sub-pos', (100 - _subtitlePosition * 0.2).toInt().toString());

    if (_useNativeSubtitles) {
      // Native: keep the subtitle file's own styling (ASS/SSA) and mpv's
      // defaults for plain text subs. Zevix's font/size/colour are ignored.
      _setMpvProperty('sub-ass-override', 'yes');
      _setMpvProperty('sub-font', 'sans-serif');
      _setMpvProperty('sub-font-size', '55');
      _setMpvProperty('sub-color', '#FFFFFFFF');
      _setMpvProperty('sub-border-style', 'outline-and-shadow');
      _setMpvProperty('sub-back-color', '#00000000');
      return;
    }

    // Custom: force Zevix's style onto every subtitle, including ASS files
    _setMpvProperty('sub-ass-override', 'force');
    _setMpvProperty('sub-font-size', (_subtitleSize * 0.55).toInt().toString());
    _setMpvProperty('sub-font', _subtitleFont);

    final color = _pastelMode ? SubtitleStyleOptions.pastel(_subtitleColor) : _subtitleColor;
    final hex = '#${color.toARGB32().toRadixString(16).padLeft(8, '0')}';
    _setMpvProperty('sub-color', hex);
    // mpv only draws sub-back-color when the border style is a background box
    if (_subtitleBackground) {
      _setMpvProperty('sub-border-style', 'background-box');
      _setMpvProperty('sub-back-color', '#B0000000');
    } else {
      _setMpvProperty('sub-border-style', 'outline-and-shadow');
      _setMpvProperty('sub-back-color', '#00000000');
    }
  }

  /// Finds a subtitle file next to the video with the same name,
  /// e.g. "Movie.srt" or "Movie.en.srt" for "Movie.mkv".
  Future<File?> _findMatchingSubtitle(String videoPath) async {
    try {
      final dir = Directory(p.dirname(videoPath));
      final base = p.basenameWithoutExtension(videoPath).toLowerCase();
      const exts = {'.srt', '.ass', '.ssa', '.vtt', '.sub'};
      File? best;
      await for (final e in dir.list(followLinks: false)) {
        if (e is! File) continue;
        final ext = p.extension(e.path).toLowerCase();
        if (!exts.contains(ext)) continue;
        final name = p.basenameWithoutExtension(e.path).toLowerCase();
        if (name == base) return e; // exact match wins
        if (name.startsWith('$base.')) best ??= e;
      }
      return best;
    } catch (_) {
      return null;
    }
  }

  Future<void> _autoLoadSubtitle(VideoItem video, int loadId) async {
    if (!widget.preferences.autoSubtitles) return;
    final file = await _findMatchingSubtitle(video.path);
    if (file == null || !mounted || loadId != _loadId) return;
    final track = SubtitleTrack.uri(file.path, title: p.basename(file.path));
    await _player.setSubtitleTrack(track);
    if (!mounted) return;
    setState(() {
      _subtitlesEnabled = true;
      _selectedSubtitle = track;
    });
  }

  void _showHud(IconData icon, String message) {
    // Disabled as requested: no notifications or HUD in the middle of the screen
  }

  void _resetHideControlsTimer() {
    _hideControlsTimer?.cancel();
    if (!_showControls) {
      setState(() => _showControls = true);
    }
    // Do not auto-hide while the options drawer is open!
    if (_isMenuOpen) return;

    _hideControlsTimer = Timer(const Duration(seconds: 4), () {
      if (mounted && _isPlaying && !_isScrubbing && !_isMenuOpen && !_isVolumeDragging) {
        setState(() => _showControls = false);
      }
    });
  }

  void _togglePlayPause() {
    // Show the new state now; mpv confirms it a moment later
    setState(() => _isPlaying = !_isPlaying);
    _player.playOrPause();
    _showHud(
      !_isPlaying ? Icons.pause_circle_filled : Icons.play_circle_filled,
      !_isPlaying ? "Paused" : "Playing",
    );
    _resetHideControlsTimer();
  }

  void _seekRelative(int seconds) {
    _seekTo(_position + Duration(seconds: seconds));
  }

  void _handleVideoTap() {
    _lastTapToggledPlayback = !_isMenuOpen;
    if (_isMenuOpen) {
      _closeMenu();
    } else {
      _togglePlayPause();
    }
  }

  void _handleVideoDoubleTap() {
    // The first click already paused or resumed, so undo that
    if (_lastTapToggledPlayback) _togglePlayPause();
    _toggleFullscreen();
  }

  void _closeMenu() {
    setState(() => _isMenuOpen = false);
    // The menu may have held focus (subtitle search); give the shortcuts it back
    _focusNode.requestFocus();
    _resetHideControlsTimer();
  }

  void _adjustVolume(double delta) {
    double newVol = (_volume + delta).clamp(0.0, 100.0);
    setState(() {
      _volume = newVol;
      _isMuted = false;
    });
    _applyVolume();
    _saveLater('volume', () => widget.preferences.setPlayerVolume(_volume));
    _showHud(
      _volume > 100 ? Icons.volume_up_outlined : (_volume > 0 ? Icons.volume_up : Icons.volume_off),
      "Volume: ${_volume.toInt()}%${_volumeBoost > 100 ? ' (Boost ${_volumeBoost.toInt()}%)' : ''}",
    );
    _resetHideControlsTimer();
  }

  void _toggleMute() {
    setState(() => _isMuted = !_isMuted);
    _applyVolume();
    _showHud(_isMuted ? Icons.volume_off : Icons.volume_up, _isMuted ? "Muted" : "Unmuted");
    _resetHideControlsTimer();
  }

  Future<void> _toggleFullscreen() async {
    if (_isPip) return _exitPip();
    final full = !_isFullscreen;
    setState(() => _isFullscreen = full);
    await windowManager.setFullScreen(full);
  }

  void _togglePip() => _isPip ? _exitPip() : _enterPip();

  Future<void> _enterPip() async {
    if (_isPip || _isPipBusy) return;
    _isPipBusy = true;
    try {
      _wasFullscreenBeforePip = _isFullscreen;
      if (_isFullscreen) await windowManager.setFullScreen(false);
      _wasMaximizedBeforePip = await windowManager.isMaximized();
      if (_wasMaximizedBeforePip) await windowManager.unmaximize();
      _boundsBeforePip = await windowManager.getBounds();
      if (!mounted) return;
      _seekPreview.close();
      setState(() {
        _isPip = true;
        _isFullscreen = false;
        _isMenuOpen = false;
        _showControls = false;
      });

      // Match the video's shape so there are no black bars
      final params = _player.state.videoParams;
      final w = params.dw ?? 0, h = params.dh ?? 0;
      final ratio = w > 0 && h > 0 ? (w / h).clamp(0.6, 2.4) : 16 / 9;
      final size = ratio >= 1 ? Size(420, (420 / ratio).roundToDouble()) : Size((420 * ratio).roundToDouble(), 420);
      await windowManager.setMinimumSize(const Size(240, 135));
      await windowManager.setSize(size);
      await windowManager.setAlignment(Alignment.bottomRight);
      final corner = await windowManager.getPosition();
      await windowManager.setPosition(corner - const Offset(20, 20));
      await windowManager.setAlwaysOnTop(true);
      _focusNode.requestFocus();
    } finally {
      _isPipBusy = false;
    }
  }

  Future<void> _exitPip() async {
    if (!_isPip || _isPipBusy) return;
    _isPipBusy = true;
    try {
      await windowManager.setAlwaysOnTop(false);
      await windowManager.setMinimumSize(_normalMinimumSize);
      final bounds = _boundsBeforePip;
      if (bounds != null) await windowManager.setBounds(bounds);
      if (_wasMaximizedBeforePip) await windowManager.maximize();
      if (_wasFullscreenBeforePip) await windowManager.setFullScreen(true);
      if (!mounted) return;
      setState(() {
        _isPip = false;
        _isFullscreen = _wasFullscreenBeforePip;
      });
      _resetHideControlsTimer();
    } finally {
      _isPipBusy = false;
    }
  }

  Future<void> _takeScreenshot() async {
    try {
      final picturesDir = await getApplicationDocumentsDirectory();
      final zevixDir = Directory(p.join(picturesDir.parent.path, "Pictures", "ZevixPro"));
      if (!zevixDir.existsSync()) zevixDir.createSync(recursive: true);

      final timestamp = DateTime.now().millisecondsSinceEpoch;
      final screenshotFile = File(p.join(zevixDir.path, "Zevix_${_currentVideo.id}_$timestamp.jpg"));

      final bytes = await _player.screenshot();
      if (bytes != null) {
        await screenshotFile.writeAsBytes(bytes);
        _showHud(Icons.camera_alt, "Screenshot saved to Pictures/ZevixPro");
      }
    } catch (_) {
      _showHud(Icons.error_outline, "Screenshot failed");
    }
  }

  void _cycleAspectRatio() {
    final nextIndex = (_aspectRatioMode.index + 1) % VideoAspectRatioMode.values.length;
    setState(() {
      _aspectRatioMode = VideoAspectRatioMode.values[nextIndex];
      if (_aspectRatioMode == VideoAspectRatioMode.fit || _aspectRatioMode == VideoAspectRatioMode.original) {
        _zoomMode = "Original";
      } else if (_aspectRatioMode == VideoAspectRatioMode.zoomCrop) {
        _zoomMode = "Fill";
      } else if (_aspectRatioMode == VideoAspectRatioMode.stretch) {
        _zoomMode = "Stretch";
      }
    });

    final names = {
      VideoAspectRatioMode.fit: "Fit to Screen",
      VideoAspectRatioMode.stretch: "Stretch",
      VideoAspectRatioMode.sixteenNine: "16:9 Cinema",
      VideoAspectRatioMode.fourThree: "4:3 Classic",
      VideoAspectRatioMode.zoomCrop: "Fill (Center Crop)",
      VideoAspectRatioMode.original: "Original",
    };

    _showHud(Icons.aspect_ratio, names[_aspectRatioMode] ?? "Aspect Ratio");
  }

  void _setZoomMode(String mode) {
    setState(() {
      _zoomMode = mode;
      if (mode == "Original") {
        _aspectRatioMode = VideoAspectRatioMode.fit;
      } else if (mode == "Fill") {
        _aspectRatioMode = VideoAspectRatioMode.zoomCrop;
      } else if (mode == "Stretch") {
        _aspectRatioMode = VideoAspectRatioMode.stretch;
      }
    });
    _showHud(Icons.aspect_ratio, "Zoom: $mode");
  }

  void _playNext() {
    if (widget.playlist.isEmpty) return;
    final nextIdx = (_currentIndex + 1) % widget.playlist.length;
    _loadVideo(widget.playlist[nextIdx]);
    _showHud(Icons.skip_next, "Next: ${_currentVideo.title}");
  }

  void _playPrevious() {
    if (widget.playlist.isEmpty) return;
    if (_position.inSeconds > 3) {
      _seekTo(Duration.zero);
      return;
    }
    final prevIdx = (_currentIndex - 1 + widget.playlist.length) % widget.playlist.length;
    _loadVideo(widget.playlist[prevIdx]);
    _showHud(Icons.skip_previous, "Previous: ${_currentVideo.title}");
  }

  void _toggleMenu(PlayerMenuPage page) {
    setState(() {
      if (_isMenuOpen && _menuPage == page) {
        _isMenuOpen = false;
      } else {
        _isMenuOpen = true;
        _menuPage = page;
      }
    });
    if (!_isMenuOpen) _focusNode.requestFocus();
    _resetHideControlsTimer();
  }

  Future<void> _pickAndLoadSubtitle() async {
    final files = await FilePicker.pickFiles(
      type: FileType.custom,
      allowedExtensions: ['srt', 'vtt', 'ass', 'ssa', 'sub'],
    );
    if (files.isNotEmpty && files.first.path != null) {
      final track = SubtitleTrack.uri(files.first.path!, title: p.basename(files.first.path!));
      await _player.setSubtitleTrack(track);
      setState(() {
        _subtitlesEnabled = true;
        _selectedSubtitle = track;
      });
      _applyMpvSubtitles();
      _showHud(Icons.subtitles, "Loaded: ${p.basename(files.first.path!)}");
    }
  }

  void _setSleepTimer(int minutes, bool endOfShow) {
    _sleepTimer?.cancel();
    setState(() {
      _sleepMinutesRemaining = minutes;
      _sleepAtEndOfShow = endOfShow;
    });

    if (endOfShow) {
      _showHud(Icons.movie_outlined, "Sleep Timer: Stop at End of Show");
    } else if (minutes > 0) {
      _sleepTimer = Timer.periodic(const Duration(minutes: 1), (t) {
        if (!mounted) {
          t.cancel();
          return;
        }
        setState(() {
          _sleepMinutesRemaining--;
          if (_sleepMinutesRemaining <= 0) {
            t.cancel();
            _player.pause();
            _showHud(Icons.bedtime, "Sleep timer paused playback");
          }
        });
      });
      _showHud(Icons.timer, "Sleep timer set for $minutes minutes");
    } else {
      _showHud(Icons.timer_off, "Sleep timer disabled");
    }
  }

  String get _qualityLabel {
    final w = _player.state.videoParams.w ?? 0;
    final h = _player.state.videoParams.h ?? 0;
    if (w > 0 && h > 0) {
      final minDim = math.min(w, h);
      final maxDim = math.max(w, h);
      if (minDim >= 2100 || maxDim >= 3800) return "4K";
      if (minDim >= 1400 || maxDim >= 2500) return "1440p";
      if (minDim >= 1000 || maxDim >= 1900) return "1080p";
      if (minDim >= 700 || maxDim >= 1200) return "720p";
      if (minDim >= 450 || maxDim >= 800) return "480p";
      return "${minDim}p";
    }

    // Fallback based on video filename
    final lower = "${_currentVideo.title} ${_currentVideo.path}".toLowerCase();
    if (lower.contains("1080p") || lower.contains("fhd")) return "1080p";
    if (lower.contains("2160p") || lower.contains("4k") || lower.contains("uhd")) return "4K";
    if (lower.contains("1440p") || lower.contains("2k")) return "1440p";
    if (lower.contains("720p") || lower.contains("hd")) return "720p";
    if (lower.contains("480p") || lower.contains("sd")) return "480p";

    return "1080p";
  }

  String _formatEndTime(Duration position, Duration duration, double speed) {
    if (duration == Duration.zero) return "";
    final remaining = duration - position;
    if (remaining.isNegative) return "";
    final effectiveSpeed = speed > 0 ? speed : 1.0;
    final effectiveRemainingMs = (remaining.inMilliseconds / effectiveSpeed).round();
    final endTime = DateTime.now().add(Duration(milliseconds: effectiveRemainingMs));
    final hour = endTime.hour % 12 == 0 ? 12 : endTime.hour % 12;
    final minute = endTime.minute.toString().padLeft(2, '0');
    final ampm = endTime.hour >= 12 ? 'PM' : 'AM';
    return "$hour:$minute $ampm";
  }

  KeyEventResult _handleKeyEvent(FocusNode node, KeyEvent event) {
    final key = event.logicalKey;

    // Typing in the subtitle search box must not trigger player shortcuts
    final focused = FocusManager.instance.primaryFocus?.context;
    if (focused != null && focused.findAncestorWidgetOfExactType<EditableText>() != null) {
      return KeyEventResult.ignored;
    }

    // Shift Key Hold: Instant 2x Fast-Forward Playback; release restores normal rate
    if (key == LogicalKeyboardKey.shiftLeft || key == LogicalKeyboardKey.shiftRight) {
      if (event is KeyDownEvent && !_isShiftBoostActive) {
        _isShiftBoostActive = true;
        _preShiftRate = _playbackSpeed;
        _player.setRate(2.0);
        setState(() => _playbackSpeed = 2.0);
        return KeyEventResult.handled;
      } else if (event is KeyUpEvent && _isShiftBoostActive) {
        _isShiftBoostActive = false;
        final targetRate = _preShiftRate > 0 ? _preShiftRate : 1.0;
        _player.setRate(targetRate);
        setState(() => _playbackSpeed = targetRate);
        return KeyEventResult.handled;
      }
    }

    if (event is KeyUpEvent) return KeyEventResult.ignored;
    // Holding a key repeats only skipping and volume
    if (event is KeyRepeatEvent &&
        key != LogicalKeyboardKey.arrowLeft &&
        key != LogicalKeyboardKey.arrowRight &&
        key != LogicalKeyboardKey.arrowUp &&
        key != LogicalKeyboardKey.arrowDown) {
      return KeyEventResult.ignored;
    }

    final isShift = HardwareKeyboard.instance.isShiftPressed;

    if (key == LogicalKeyboardKey.space || key == LogicalKeyboardKey.keyK) {
      _togglePlayPause();
      return KeyEventResult.handled;
    } else if (key == LogicalKeyboardKey.arrowRight || key == LogicalKeyboardKey.keyL) {
      _seekRelative(isShift ? _seekSeconds * 2 : _seekSeconds);
      return KeyEventResult.handled;
    } else if (key == LogicalKeyboardKey.arrowLeft || key == LogicalKeyboardKey.keyJ) {
      _seekRelative(isShift ? -_seekSeconds * 2 : -_seekSeconds);
      return KeyEventResult.handled;
    } else if (key == LogicalKeyboardKey.arrowUp) {
      _adjustVolume(5);
      return KeyEventResult.handled;
    } else if (key == LogicalKeyboardKey.arrowDown) {
      _adjustVolume(-5);
      return KeyEventResult.handled;
    } else if (key == LogicalKeyboardKey.keyM) {
      _toggleMute();
      return KeyEventResult.handled;
    } else if (key == LogicalKeyboardKey.keyF) {
      _toggleFullscreen();
      return KeyEventResult.handled;
    } else if (key == LogicalKeyboardKey.keyS) {
      _takeScreenshot();
      return KeyEventResult.handled;
    } else if (key == LogicalKeyboardKey.keyB) {
      _cycleAspectRatio();
      return KeyEventResult.handled;
    } else if (key == LogicalKeyboardKey.keyN) {
      _playNext();
      return KeyEventResult.handled;
    } else if (key == LogicalKeyboardKey.keyP) {
      _playPrevious();
      return KeyEventResult.handled;
    } else if (key == LogicalKeyboardKey.keyI) {
      _togglePip();
      return KeyEventResult.handled;
    } else if (key == LogicalKeyboardKey.keyC) {
      _setSubtitlesEnabled(!_subtitlesEnabled);
      return KeyEventResult.handled;
    } else if (key == LogicalKeyboardKey.escape) {
      if (_isPip) {
        _exitPip();
        return KeyEventResult.handled;
      }
      if (_isMenuOpen) {
        _closeMenu();
        return KeyEventResult.handled;
      }
      if (_isFullscreen) {
        _toggleFullscreen();
      } else {
        _onExitPlayer();
      }
      return KeyEventResult.handled;
    }

    return KeyEventResult.ignored;
  }

  Future<void> _onExitPlayer() async {
    if (_isPip) {
      // Back to the normal window size, but not to fullscreen: the library is next
      _wasFullscreenBeforePip = false;
      await _exitPip();
    } else if (_isFullscreen) {
      windowManager.setFullScreen(false);
    }
    _saveResumePosition();
    if (mounted) Navigator.of(context).pop();
  }

  /// Hides or shows subtitles without unloading the track, so it is instant and
  /// the chosen track is kept.
  void _setSubtitlesEnabled(bool enabled) {
    setState(() => _subtitlesEnabled = enabled);
    if (enabled && _selectedSubtitle.id == 'no') {
      final available = _player.state.tracks.subtitle.where((t) => t.id != 'no' && t.id != 'auto');
      final track = available.isNotEmpty ? available.first : SubtitleTrack.auto();
      _selectedSubtitle = track;
      _player.setSubtitleTrack(track);
    }
    _applyMpvSubtitles();
  }

  @override
  void dispose() {
    windowManager.removeListener(this);
    _flushSaves();
    _hideControlsTimer?.cancel();
    _seekTimeout?.cancel();
    _sleepTimer?.cancel();
    _posSub?.cancel();
    _durSub?.cancel();
    _bufSub?.cancel();
    _playSub?.cancel();
    _compSub?.cancel();
    _tracksSub?.cancel();
    _trackSub?.cancel();
    _videoParamsSub?.cancel();
    _positionNotifier.dispose();
    _bufferNotifier.dispose();
    _clockNotifier.dispose();
    _seekPreview.dispose();
    _player.dispose();
    _focusNode.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    return Focus(
      focusNode: _focusNode,
      autofocus: true,
      onKeyEvent: _handleKeyEvent,
      child: Scaffold(
        backgroundColor: Colors.black,
        body: Column(
          children: [
            // Top Green Banner: Shows only "Zevix Pro" without film title
            if (!_isFullscreen && !_isPip)
              const WindowTitleBar(
                title: "Zevix Pro",
                isGreenBanner: true,
              ),

            // Video Player Area
            Expanded(
              child: MouseRegion(
                // Hide the mouse pointer together with the controls
                cursor: _showControls || _isMenuOpen || _isPip ? MouseCursor.defer : SystemMouseCursors.none,
                onHover: (_) => _resetHideControlsTimer(),
                onExit: (_) {
                  if ((_isPlaying || _isPip) && mounted && !_isMenuOpen && !_isScrubbing) {
                    setState(() => _showControls = false);
                  }
                },
                child: Listener(
                  onPointerSignal: (pointerSignal) {
                    // The settings drawer scrolls instead while it is open
                    if (pointerSignal is! PointerScrollEvent || _isMenuOpen) return;
                    if (pointerSignal.scrollDelta.dy < 0) {
                      _adjustVolume(3);
                    } else if (pointerSignal.scrollDelta.dy > 0) {
                      _adjustVolume(-3);
                    }
                  },
                  child: Stack(
                    fit: StackFit.expand,
                    children: [
                      Center(child: _buildVideoViewport()),
                      if (_isPip)
                        PipOverlay(
                          visible: _showControls,
                          isPlaying: _isPlaying,
                          position: _positionNotifier,
                          buffer: _bufferNotifier,
                          duration: _duration,
                          rewindIcon: _rewindIcon,
                          forwardIcon: _forwardIcon,
                          onRewind: () => _seekRelative(-_seekSeconds),
                          onForward: () => _seekRelative(_seekSeconds),
                          onPlayPause: _togglePlayPause,
                          onRestore: _exitPip,
                          onClose: _onExitPlayer,
                          onDragWindow: () => windowManager.startDragging(),
                          onSeek: (d) => _seekTo(d, exact: false),
                        )
                      else ...[
                        // Sits beside the controls, not around them, so buttons
                        // never wait for a possible double click.
                        PlayerTapSurface(onTap: _handleVideoTap, onDoubleTap: _handleVideoDoubleTap),
                        _buildControls(),
                      ],
                    ],
                  ),
                ),
              ),
            ),
          ],
        ),
      ),
    );
  }

  Widget _buildControls() {
    final visible = _showControls || _isMenuOpen;
    return AnimatedOpacity(
      opacity: visible ? 1.0 : 0.0,
      duration: const Duration(milliseconds: 150),
      child: IgnorePointer(
        ignoring: !visible,
        child: Stack(
          children: [
            Positioned(top: 0, left: 0, right: 0, child: _buildTopOverlay()),
            Positioned(
              bottom: 0,
              left: 0,
              right: 0,
              child: MouseRegion(
                // Get the seek preview ready before the mouse reaches the bar
                onEnter: (_) {
                  if (_canPreview) _seekPreview.request(_currentVideo.path, _position);
                },
                child: _buildBottomOverlay(),
              ),
            ),
            // Floating options drawer
            Positioned(
              top: 12,
              right: 16,
              bottom: 76,
              child: AnimatedSwitcher(
                duration: const Duration(milliseconds: 160),
                reverseDuration: const Duration(milliseconds: 100),
                switchInCurve: Curves.easeOutCubic,
                layoutBuilder: (current, previous) =>
                    Stack(alignment: Alignment.bottomRight, children: [...previous, ?current]),
                transitionBuilder: (child, animation) => FadeTransition(
                  opacity: animation,
                  child: SlideTransition(
                    position: Tween<Offset>(begin: const Offset(0, 0.04), end: Offset.zero).animate(animation),
                    child: child,
                  ),
                ),
                child: _isMenuOpen
                    ? RepaintBoundary(key: ValueKey(_menuPage), child: _buildMenu())
                    : const SizedBox.shrink(),
              ),
            ),
          ],
        ),
      ),
    );
  }

  Widget _buildMenu() {
    return PlayerControlsMenu(
                                        player: _player,
                                      initialPage: _menuPage,
                                      qualityLabel: _qualityLabel,
                                      onClose: _closeMenu,
                                      onUploadSubtitle: _pickAndLoadSubtitle,
                                      // Playback Speed
                                      playbackSpeed: _playbackSpeed,
                                      onSpeedChanged: (speed) {
                                        setState(() => _playbackSpeed = speed);
                                        _player.setRate(speed);
                                        _showHud(Icons.speed, "Speed: ${speed}x");
                                      },
                                      // Zoom
                                      zoomMode: _zoomMode,
                                      onZoomChanged: _setZoomMode,
                                      // Volume Boost
                                      volumeBoost: _volumeBoost,
                                      onVolumeBoostChanged: (boost) {
        setState(() => _volumeBoost = boost);
        _setMpvProperty('volume-max', '600');
        _applyVolume();
      },
                                      // Quick Brightness
                                      quickBrightness: _quickBrightness,
                                      onQuickBrightnessChanged: (val) {
                                        setState(() {
          _quickBrightness = val;
          _applyColors();
        });
                                      },
                                      // Colors
                                      brightness: _brightness,
                                      onBrightnessChanged: (val) {
                                        setState(() {
          _brightness = val;
          _applyColors();
        });
                                      },
                                      contrast: _contrast,
                                      onContrastChanged: (val) {
                                        setState(() {
          _contrast = val;
          _applyColors();
        });
                                      },
                                      saturation: _saturation,
                                      onSaturationChanged: (val) {
                                        setState(() {
          _saturation = val;
          _applyColors();
        });
                                      },
                                      hue: _hue,
                                      onHueChanged: (val) {
                                        setState(() {
          _hue = val;
          _applyColors();
        });
                                      },
                                      onResetColors: () {
                                        setState(() {
                                          _brightness = 100.0;
                                          _contrast = 100.0;
                                          _saturation = 100.0;
                                          _hue = 0.0;
                                          _quickBrightness = 100.0;
                                          _applyColors();
                                        });
                                        _showHud(Icons.restart_alt, "Colors reset to defaults");
                                      },
                                      // Subtitles
                                      subtitlesEnabled: _subtitlesEnabled,
                                      onToggleSubtitles: _setSubtitlesEnabled,
      subtitleTracks: _player.state.tracks.subtitle,
                                      selectedSubtitleTrack: _selectedSubtitle,
                                      onSelectSubtitleTrack: (track) {
                                        _player.setSubtitleTrack(track);
                                        setState(() {
                                          _selectedSubtitle = track;
                                          _subtitlesEnabled = track.id != 'no';
                                        });
                                        _applyMpvSubtitles();
                                        _showHud(Icons.subtitles, "Subtitle: ${track.title ?? track.language ?? track.id}");
                                      },
                                      useNativeSubtitles: _useNativeSubtitles,
                                      onToggleNativeSubtitles: (val) {
                                        setState(() => _useNativeSubtitles = val);
                                        widget.preferences.setNativeSubtitles(val);
                                        _applyMpvSubtitles();
                                        _showHud(Icons.subtitles, val ? "Native subtitles engine" : "Custom subtitle renderer");
                                      },
                                      pastelMode: _pastelMode,
                                      onTogglePastelMode: (val) {
                                        setState(() => _pastelMode = val);
                                        widget.preferences.setPastelSubtitles(val);
                                        _applyMpvSubtitles();
                                      },
                                      subtitleDelay: _subtitleDelay,
                                      onSubtitleDelayChanged: (val) {
                                        setState(() => _subtitleDelay = val);
                                        _applyMpvSubtitles();
                                        _showHud(Icons.timer, "Subtitle delay: ${val >= 0 ? '+' : ''}${val.toStringAsFixed(1)}s");
                                      },
                                      subtitleFont: _subtitleFont,
                                      onSubtitleFontChanged: (font) {
                                        setState(() => _subtitleFont = font);
                                        widget.preferences.setSubtitleFont(font);
                                        _applyMpvSubtitles();
                                      },
                                      subtitleSize: _subtitleSize,
                                      onSubtitleSizeChanged: (size) {
                                        setState(() => _subtitleSize = size);
                                        _saveLater('subSize', () => widget.preferences.setSubtitleSize(size));
                                        _applyMpvSubtitles();
                                      },
                                      subtitlePosition: _subtitlePosition,
                                      onSubtitlePositionChanged: (pos) {
                                        setState(() => _subtitlePosition = pos);
                                        _saveLater('subPosition', () => widget.preferences.setSubtitlePosition(pos));
                                        _applyMpvSubtitles();
                                      },
                                      subtitleBackground: _subtitleBackground,
                                      onToggleSubtitleBackground: (bg) {
                                        setState(() => _subtitleBackground = bg);
                                        widget.preferences.setSubtitleBackground(bg);
                                        _applyMpvSubtitles();
                                      },
                                      subtitleColor: _subtitleColor,
                                      onSubtitleColorChanged: (c) {
                                        setState(() => _subtitleColor = c);
                                        _saveLater('subColor', () => widget.preferences.setSubtitleColor(c));
                                        _applyMpvSubtitles();
                                      },
                                      // Audio Tracks
                                      audioTracks: _player.state.tracks.audio,
                                      selectedAudioTrack: _selectedAudio,
                                      onSelectAudioTrack: (t) {
                                        _player.setAudioTrack(t);
                                        setState(() => _selectedAudio = t);
                                        _showHud(Icons.audiotrack, "Audio: ${t.title ?? t.language ?? t.id}");
                                      },
                                      // Sleep Timer
                                      sleepMinutesRemaining: _sleepMinutesRemaining,
                                      sleepAtEndOfShow: _sleepAtEndOfShow,
                                      onSetSleepTimer: _setSleepTimer,
    );
  }

  // Passing controls: NoVideoControls prevents media_kit from injecting its default seekbar!
  // Disabling subtitleViewConfiguration removes duplicate Flutter subtitle overlay (MPV renders subtitles directly).
  Widget _buildVideoViewport() {
    BoxFit fit = BoxFit.contain;
    switch (_aspectRatioMode) {
      case VideoAspectRatioMode.fit:
        fit = BoxFit.contain;
        break;
      case VideoAspectRatioMode.stretch:
        fit = BoxFit.fill;
        break;
      case VideoAspectRatioMode.sixteenNine:
      case VideoAspectRatioMode.fourThree:
      case VideoAspectRatioMode.zoomCrop:
        fit = BoxFit.cover;
        break;
      case VideoAspectRatioMode.original:
        fit = BoxFit.none;
        break;
    }

    Widget videoWidget = Video(
      key: _videoKey,
      controller: _videoController,
      fit: fit,
      controls: NoVideoControls,
      subtitleViewConfiguration: const SubtitleViewConfiguration(visible: false),
    );

    if (_aspectRatioMode == VideoAspectRatioMode.sixteenNine) {
      videoWidget = AspectRatio(aspectRatio: 16 / 9, child: videoWidget);
    } else if (_aspectRatioMode == VideoAspectRatioMode.fourThree) {
      videoWidget = AspectRatio(aspectRatio: 4 / 3, child: videoWidget);
    }

    videoWidget = RepaintBoundary(child: videoWidget);
    final filter = _colorFilter;
    return filter == null ? videoWidget : ColorFiltered(colorFilter: filter, child: videoWidget);
  }

  Widget _buildTopOverlay() {
    return Stack(
      children: [
        // The shade lets clicks through to the video
        const IgnorePointer(
          child: SizedBox(
            height: 64,
            width: double.infinity,
            child: DecoratedBox(
              decoration: BoxDecoration(
                gradient: LinearGradient(
                  begin: Alignment.topCenter,
                  end: Alignment.bottomCenter,
                  colors: [Colors.black87, Colors.transparent],
                ),
              ),
            ),
          ),
        ),
        Positioned(
          left: 16,
          top: 12,
          child: IconButton(
            icon: const Icon(Icons.arrow_back, color: Colors.white, size: 24),
            tooltip: "Back (Esc)",
            onPressed: _onExitPlayer,
          ),
        ),
      ],
    );
  }

  // Seek bar on top, the user's row of controls below it
  Widget _buildBottomOverlay() {
    return Container(
      padding: const EdgeInsets.fromLTRB(16, 12, 16, 12),
      decoration: const BoxDecoration(
        gradient: LinearGradient(
          begin: Alignment.bottomCenter,
          end: Alignment.topCenter,
          colors: [Colors.black87, Colors.transparent],
        ),
      ),
      child: Column(
        mainAxisSize: MainAxisSize.min,
        children: [
          PlayerSeekBar(
            position: _positionNotifier,
            buffer: _bufferNotifier,
            duration: _duration,
            onSeek: (d) => _seekTo(d, exact: false),
            onScrub: (d) {
              _isScrubbing = d != null;
              _clockNotifier.value = d ?? _position;
              _resetHideControlsTimer();
            },
            preview: _canPreview ? _seekPreview : null,
            onPreviewRequest: _canPreview ? (d) => _seekPreview.request(_currentVideo.path, d) : null,
          ),
          const SizedBox(height: 4),
          // Built from the user's saved layout (Settings → Player Controls → Customize)
          Row(
            children: [
              for (final c in _controlLayout.left) ..._buildControl(c),
              const Spacer(),
              for (final c in _controlLayout.right) ..._buildControl(c),
            ],
          ),
        ],
      ),
    );
  }

  IconData get _rewindIcon {
    switch (_seekSeconds) {
      case 5:
        return Icons.replay_5;
      case 30:
        return Icons.replay_30;
      default:
        return Icons.replay_10;
    }
  }

  IconData get _forwardIcon {
    switch (_seekSeconds) {
      case 5:
        return Icons.forward_5;
      case 30:
        return Icons.forward_30;
      default:
        return Icons.forward_10;
    }
  }

  Widget _barButton({
    required IconData icon,
    required String tooltip,
    required VoidCallback onPressed,
    double size = 22,
    bool active = false,
  }) {
    return IconButton(
      icon: Icon(icon, color: active ? accentLimeGreen : Colors.white, size: size),
      tooltip: tooltip,
      onPressed: onPressed,
    );
  }

  /// Speaker button whose slider slides out while the mouse is over it.
  Widget _buildVolumeControl() {
    final open = _isVolumeHovered || _isVolumeDragging;
    return MouseRegion(
      onEnter: (_) => setState(() => _isVolumeHovered = true),
      onExit: (_) => setState(() => _isVolumeHovered = false),
      child: Row(
        mainAxisSize: MainAxisSize.min,
        children: [
          _barButton(
            icon: _isMuted || _volume == 0
                ? Icons.volume_off
                : (_volume < 50 ? Icons.volume_down : Icons.volume_up),
            tooltip: "Mute / Unmute (M)",
            onPressed: _toggleMute,
          ),
          ClipRect(
            child: AnimatedAlign(
              duration: const Duration(milliseconds: 150),
              curve: Curves.easeOutCubic,
              alignment: Alignment.centerLeft,
              widthFactor: open ? 1 : 0,
              child: SizedBox(
                width: 84,
                child: SliderTheme(
                  data: SliderTheme.of(context).copyWith(
                    trackHeight: 3,
                    thumbShape: const RoundSliderThumbShape(enabledThumbRadius: 5),
                    overlayShape: const RoundSliderOverlayShape(overlayRadius: 10),
                  ),
                  child: Slider(
                    value: _isMuted ? 0 : _volume.clamp(0.0, 100.0),
                    max: 100,
                    activeColor: Colors.white,
                    inactiveColor: Colors.white24,
                    onChangeStart: (_) => _isVolumeDragging = true,
                    onChangeEnd: (_) {
                      setState(() => _isVolumeDragging = false);
                      _resetHideControlsTimer();
                    },
                    onChanged: (val) {
                      setState(() {
                        _volume = val;
                        _isMuted = false;
                      });
                      _applyVolume();
                      _saveLater('volume', () => widget.preferences.setPlayerVolume(_volume));
                    },
                  ),
                ),
              ),
            ),
          ),
        ],
      ),
    );
  }

  /// Returns the widget(s) for one control in the bottom bar.
  List<Widget> _buildControl(PlayerControl control) {
    switch (control) {
      case PlayerControl.playPause:
        return [
          _barButton(
            icon: _isPlaying ? Icons.pause : Icons.play_arrow,
            tooltip: "Play / Pause (Space)",
            onPressed: _togglePlayPause,
            size: 28,
          ),
        ];
      case PlayerControl.previous:
        return [_barButton(icon: Icons.skip_previous, tooltip: "Previous (P)", onPressed: _playPrevious, size: 24)];
      case PlayerControl.next:
        return [_barButton(icon: Icons.skip_next, tooltip: "Next (N)", onPressed: _playNext, size: 24)];
      case PlayerControl.rewind:
        return [
          _barButton(
            icon: _rewindIcon,
            tooltip: "Rewind ${_seekSeconds}s (Left Arrow)",
            onPressed: () => _seekRelative(-_seekSeconds),
            size: 23,
          ),
        ];
      case PlayerControl.forward:
        return [
          _barButton(
            icon: _forwardIcon,
            tooltip: "Forward ${_seekSeconds}s (Right Arrow)",
            onPressed: () => _seekRelative(_seekSeconds),
            size: 23,
          ),
        ];
      case PlayerControl.volume:
        return [
          _buildVolumeControl(),
        ];
      case PlayerControl.time:
        return [
          const SizedBox(width: 6),
          InkWell(
            onTap: () => setState(() => _showRemainingTime = !_showRemainingTime),
            borderRadius: BorderRadius.circular(4),
            child: Padding(
              padding: const EdgeInsets.symmetric(horizontal: 4, vertical: 2),
              child: ValueListenableBuilder<Duration>(
                valueListenable: _clockNotifier,
                builder: (context, pos, _) {
                  final remaining = _duration > pos ? _duration - pos : Duration.zero;
                  return Text(
                    _showRemainingTime
                        ? "${formatPlayerTime(pos)} / -${formatPlayerTime(remaining)}"
                        : "${formatPlayerTime(pos)} / ${formatPlayerTime(_duration)}",
                    style: const TextStyle(
                      color: Colors.white,
                      fontSize: 13,
                      fontWeight: FontWeight.w500,
                      fontFeatures: [FontFeature.tabularFigures()],
                    ),
                  );
                },
              ),
            ),
          ),
        ];
      case PlayerControl.endTime:
        if (_duration.inSeconds <= 0) return const [];
        return [
          const SizedBox(width: 8),
          Tooltip(
            message: "Estimated end time of show (calculated with current playback speed)",
            child: Container(
              padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 3),
              decoration: BoxDecoration(
                color: Colors.white.withValues(alpha: 0.08),
                borderRadius: BorderRadius.circular(12),
                border: Border.all(color: Colors.white.withValues(alpha: 0.12), width: 0.8),
              ),
              child: Row(
                mainAxisSize: MainAxisSize.min,
                children: [
                  const Icon(Icons.schedule, size: 12, color: accentLimeGreen),
                  const SizedBox(width: 4),
                  ValueListenableBuilder<Duration>(
                    valueListenable: _clockNotifier,
                    builder: (context, pos, _) => Text(
                      "Ends at ${_formatEndTime(pos, _duration, _playbackSpeed)}",
                      style: TextStyle(
                        color: Colors.white.withValues(alpha: 0.85),
                        fontSize: 11,
                        fontWeight: FontWeight.w600,
                      ),
                    ),
                  ),
                ],
              ),
            ),
          ),
        ];
      case PlayerControl.pip:
        return [
          _barButton(
            icon: Icons.picture_in_picture_alt,
            tooltip: "Picture in picture (I)",
            onPressed: _togglePip,
            size: 21,
          ),
        ];
      case PlayerControl.subtitles:
        return [
          _barButton(
            icon: Icons.subtitles_outlined,
            tooltip: "Subtitles",
            onPressed: () => _toggleMenu(PlayerMenuPage.subtitles),
            active: _isMenuOpen && _menuPage == PlayerMenuPage.subtitles,
          ),
        ];
      case PlayerControl.audioTrack:
        return [
          _barButton(
            icon: Icons.audiotrack_outlined,
            tooltip: "Audio track",
            onPressed: () => _toggleMenu(PlayerMenuPage.audio),
            active: _isMenuOpen && _menuPage == PlayerMenuPage.audio,
          ),
        ];
      case PlayerControl.speed:
        return [
          _barButton(
            icon: Icons.speed,
            tooltip: "Speed (${_playbackSpeed}x)",
            onPressed: () => _toggleMenu(PlayerMenuPage.playback),
            active: _isMenuOpen && _menuPage == PlayerMenuPage.playback,
          ),
        ];
      case PlayerControl.aspectRatio:
        return [_barButton(icon: Icons.aspect_ratio, tooltip: "Aspect ratio (B)", onPressed: _cycleAspectRatio, size: 21)];
      case PlayerControl.screenshot:
        return [_barButton(icon: Icons.camera_alt_outlined, tooltip: "Screenshot (S)", onPressed: _takeScreenshot, size: 21)];
      case PlayerControl.sleepTimer:
        return [
          _barButton(
            icon: Icons.bedtime_outlined,
            tooltip: "Sleep timer",
            onPressed: () => _toggleMenu(PlayerMenuPage.sleepTimer),
            active: (_isMenuOpen && _menuPage == PlayerMenuPage.sleepTimer) ||
                _sleepMinutesRemaining > 0 ||
                _sleepAtEndOfShow,
            size: 21,
          ),
        ];
      case PlayerControl.settings:
        return [
          _barButton(
            icon: Icons.settings,
            tooltip: "Playback Settings",
            onPressed: () => _toggleMenu(PlayerMenuPage.main),
            active: _isMenuOpen && _menuPage == PlayerMenuPage.main,
            size: 21,
          ),
        ];
      case PlayerControl.fullscreen:
        return [
          _barButton(
            icon: _isFullscreen ? Icons.fullscreen_exit : Icons.fullscreen,
            tooltip: "Fullscreen (F)",
            onPressed: _toggleFullscreen,
            size: 24,
          ),
        ];
    }
  }
}
