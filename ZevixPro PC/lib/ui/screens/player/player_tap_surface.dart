import 'package:flutter/material.dart';

/// Click area behind the player controls.
///
/// A normal [GestureDetector] with both onTap and onDoubleTap waits 300 ms after
/// every click to see whether a second one follows, and that wait also hits every
/// button placed inside it. This reacts to the first click at once instead, and
/// reports a double click when the second one lands. Keep the controls next to
/// this widget in a Stack, never inside it.
class PlayerTapSurface extends StatefulWidget {
  final VoidCallback onTap;

  /// Called on the second click. [onTap] has already run for the first one.
  final VoidCallback onDoubleTap;

  const PlayerTapSurface({super.key, required this.onTap, required this.onDoubleTap});

  @override
  State<PlayerTapSurface> createState() => _PlayerTapSurfaceState();
}

class _PlayerTapSurfaceState extends State<PlayerTapSurface> {
  static const _doubleTapWindow = Duration(milliseconds: 300);
  final Stopwatch _sinceTap = Stopwatch();

  void _handleTap() {
    if (_sinceTap.isRunning && _sinceTap.elapsed < _doubleTapWindow) {
      _sinceTap
        ..stop()
        ..reset();
      widget.onDoubleTap();
      return;
    }
    _sinceTap
      ..reset()
      ..start();
    widget.onTap();
  }

  @override
  Widget build(BuildContext context) =>
      GestureDetector(behavior: HitTestBehavior.opaque, onTap: _handleTap);
}
