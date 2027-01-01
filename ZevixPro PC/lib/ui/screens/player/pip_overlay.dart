import 'package:flutter/foundation.dart';
import 'package:flutter/material.dart';
import 'player_seek_bar.dart';

/// Compact controls for the small always-on-top window. They appear while the
/// mouse is over it; drag anywhere else to move the window.
class PipOverlay extends StatelessWidget {
  final bool visible;
  final bool isPlaying;
  final ValueListenable<Duration> position;
  final ValueListenable<Duration> buffer;
  final Duration duration;
  final IconData rewindIcon;
  final IconData forwardIcon;
  final VoidCallback onRewind;
  final VoidCallback onForward;
  final VoidCallback onPlayPause;
  final VoidCallback onRestore;
  final VoidCallback onClose;
  final VoidCallback onDragWindow;
  final ValueChanged<Duration> onSeek;

  const PipOverlay({
    super.key,
    required this.visible,
    required this.isPlaying,
    required this.position,
    required this.buffer,
    required this.duration,
    required this.rewindIcon,
    required this.forwardIcon,
    required this.onRewind,
    required this.onForward,
    required this.onPlayPause,
    required this.onRestore,
    required this.onClose,
    required this.onDragWindow,
    required this.onSeek,
  });

  Widget _button(IconData icon, String tooltip, VoidCallback onPressed, {double size = 22}) => IconButton(
        icon: Icon(icon, color: Colors.white, size: size),
        tooltip: tooltip,
        visualDensity: VisualDensity.compact,
        onPressed: onPressed,
      );

  @override
  Widget build(BuildContext context) {
    return Stack(
      fit: StackFit.expand,
      children: [
        GestureDetector(behavior: HitTestBehavior.opaque, onPanStart: (_) => onDragWindow()),
        IgnorePointer(
          ignoring: !visible,
          child: AnimatedOpacity(
            opacity: visible ? 1 : 0,
            duration: const Duration(milliseconds: 120),
            child: Stack(
              children: [
                const Positioned.fill(child: IgnorePointer(child: ColoredBox(color: Color(0x80000000)))),
                Positioned(
                  top: 2,
                  right: 2,
                  child: Row(children: [
                    _button(Icons.open_in_full, "Back to full window (I)", onRestore, size: 16),
                    _button(Icons.close, "Close video", onClose, size: 18),
                  ]),
                ),
                Center(
                  child: Row(
                    mainAxisSize: MainAxisSize.min,
                    children: [
                      _button(rewindIcon, "Rewind", onRewind, size: 24),
                      const SizedBox(width: 8),
                      _button(isPlaying ? Icons.pause : Icons.play_arrow, "Play / Pause", onPlayPause, size: 34),
                      const SizedBox(width: 8),
                      _button(forwardIcon, "Forward", onForward, size: 24),
                    ],
                  ),
                ),
                Positioned(
                  left: 12,
                  right: 12,
                  bottom: 4,
                  child: PlayerSeekBar(position: position, buffer: buffer, duration: duration, onSeek: onSeek),
                ),
              ],
            ),
          ),
        ),
      ],
    );
  }
}
