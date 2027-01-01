import 'dart:async';
import 'dart:io';
import 'dart:math' as math;
import 'package:flutter/material.dart';
import 'package:media_kit/media_kit.dart';
import 'package:media_kit_video/media_kit_video.dart';

/// Shows the frame under the mouse while hovering the seek bar.
///
/// Uses a second, silent mpv instance that only decodes keyframes. It is created
/// on the first hover and freed after a minute without use, so it costs no memory
/// during normal playback.
class SeekPreview {
  static const double width = 200;
  static const _idleTimeout = Duration(seconds: 60);

  /// The live preview, or null until its first frame is ready.
  final ValueNotifier<VideoController?> controller = ValueNotifier(null);

  Player? _player;
  String? _path;
  double? _wanted;
  double? _shown;
  bool _seeking = false;
  int _generation = 0;
  Timer? _idle;

  static bool supports(String path) => !path.contains('://') && File(path).existsSync();

  /// Asks for the frame at [position]. While a seek is running only the newest
  /// request is kept, so quick mouse moves never pile up.
  void request(String path, Duration position) {
    _wanted = position.inMilliseconds / 1000;
    _idle?.cancel();
    _idle = Timer(_idleTimeout, close);
    if (_path != path) {
      close();
      _path = path;
      _open(path, position);
    } else {
      _pump();
    }
  }

  Future<void> _open(String path, Duration position) async {
    final generation = _generation;
    final player = Player(configuration: const PlayerConfiguration(bufferSize: 4 * 1024 * 1024, muted: true));
    _player = player;
    try {
      final video = VideoController(player);
      final native = player.platform as NativePlayer;
      for (final e in const {
        'aid': 'no',
        'sid': 'no',
        'sub-auto': 'no',
        'cache': 'no',
        'cache-on-disk': 'no',
        'hr-seek': 'no',
        'demuxer-readahead-secs': '0',
        'demuxer-max-back-bytes': '0',
        'vd-lavc-skiploopfilter': 'all',
        'vd-lavc-threads': '2',
      }.entries) {
        await native.setProperty(e.key, e.value);
      }
      if (generation != _generation) return;
      await player.open(Media(path, start: position), play: false);
      await video.waitUntilFirstFrameRendered;
      if (generation != _generation) return;

      // Render small: the source may be 4K but the preview is only 200 px wide.
      final rect = video.rect.value;
      if (rect != null && rect.width > 0) {
        const w = 400;
        await video.setSize(width: w, height: math.max(2, (w * rect.height / rect.width).round()));
      }
      if (generation != _generation) return;
      _shown = position.inMilliseconds / 1000;
      controller.value = video;
      _pump();
    } catch (_) {
      // No preview for this file; the time label still shows.
    }
  }

  Future<void> _pump() async {
    if (_seeking || controller.value == null) return;
    final player = _player;
    if (player == null) return;
    _seeking = true;
    final generation = _generation;
    try {
      while (generation == _generation && _wanted != null && _wanted != _shown) {
        final target = _wanted!;
        await (player.platform as NativePlayer).command(['seek', target.toStringAsFixed(3), 'absolute+keyframes']);
        _shown = target;
        await Future<void>.delayed(const Duration(milliseconds: 40));
      }
    } catch (_) {
      // The player was closed mid-seek.
    } finally {
      if (generation == _generation) _seeking = false;
    }
  }

  /// Frees the preview player. The next hover opens it again.
  void close() {
    _generation++;
    _idle?.cancel();
    _seeking = false;
    _path = null;
    _shown = null;
    controller.value = null;
    final old = _player;
    _player = null;
    if (old != null) unawaited(old.dispose());
  }

  void dispose() {
    close();
    controller.dispose();
  }
}
