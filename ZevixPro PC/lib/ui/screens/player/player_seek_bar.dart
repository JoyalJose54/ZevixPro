import 'package:flutter/foundation.dart';
import 'package:flutter/material.dart';
import 'package:media_kit_video/media_kit_video.dart';
import 'seek_preview.dart';

String formatPlayerTime(Duration d) {
  final h = d.inHours;
  final m = d.inMinutes.remainder(60);
  final s = d.inSeconds.remainder(60).toString().padLeft(2, '0');
  return h > 0 ? "$h:${m.toString().padLeft(2, '0')}:$s" : "$m:$s";
}

/// Seek bar: a thin line that thickens and shows its handle on hover, with a
/// preview frame and time above the mouse.
///
/// Playback only repaints the line; no widgets are rebuilt as the video plays.
class PlayerSeekBar extends StatefulWidget {
  final ValueListenable<Duration> position;
  final ValueListenable<Duration> buffer;
  final Duration duration;
  final ValueChanged<Duration> onSeek;

  /// The time under the handle while dragging, then null when the drag ends.
  final ValueChanged<Duration?>? onScrub;

  /// Preview source. Null shows only the time label.
  final SeekPreview? preview;
  final ValueChanged<Duration>? onPreviewRequest;

  const PlayerSeekBar({
    super.key,
    required this.position,
    required this.buffer,
    required this.duration,
    required this.onSeek,
    this.onScrub,
    this.preview,
    this.onPreviewRequest,
  });

  @override
  State<PlayerSeekBar> createState() => _PlayerSeekBarState();
}

class _PlayerSeekBarState extends State<PlayerSeekBar> with SingleTickerProviderStateMixin {
  late final AnimationController _grow =
      AnimationController(vsync: this, duration: const Duration(milliseconds: 120));

  /// Mouse position along the bar (0..1), or null when it is elsewhere.
  final ValueNotifier<double?> _pointer = ValueNotifier(null);
  final ValueNotifier<double?> _drag = ValueNotifier(null);

  Duration _at(double f) => widget.duration * f;

  void _point(double dx, double width) {
    if (widget.duration <= Duration.zero) return;
    final f = (dx / width).clamp(0.0, 1.0);
    _pointer.value = f;
    widget.onPreviewRequest?.call(_at(f));
  }

  void _dragTo(double dx, double width) {
    _point(dx, width);
    _drag.value = _pointer.value;
    if (_drag.value != null) widget.onScrub?.call(_at(_drag.value!));
  }

  void _endDrag({required bool seek}) {
    final f = _drag.value;
    if (f == null) return;
    if (seek) widget.onSeek(_at(f));
    _drag.value = null;
    widget.onScrub?.call(null);
  }

  @override
  void dispose() {
    _grow.dispose();
    _pointer.dispose();
    _drag.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    return LayoutBuilder(builder: (context, constraints) {
      final width = constraints.maxWidth;
      return Stack(
        clipBehavior: Clip.none,
        children: [
          MouseRegion(
            cursor: SystemMouseCursors.click,
            onEnter: (_) => _grow.forward(),
            onHover: (e) => _point(e.localPosition.dx, width),
            onExit: (_) {
              _pointer.value = null;
              if (_drag.value == null) _grow.reverse();
            },
            // Raw pointer events: no gesture has to be recognised first.
            child: Listener(
              behavior: HitTestBehavior.opaque,
              onPointerDown: (e) => _dragTo(e.localPosition.dx, width),
              onPointerMove: (e) {
                if (_drag.value != null) _dragTo(e.localPosition.dx, width);
              },
              onPointerUp: (e) {
                _endDrag(seek: true);
                if (e.localPosition.dy < 0 || e.localPosition.dy > 18) {
                  _pointer.value = null;
                  _grow.reverse();
                }
              },
              onPointerCancel: (_) => _endDrag(seek: false),
              child: RepaintBoundary(
                child: CustomPaint(
                  size: Size(width, 18),
                  painter: _SeekBarPainter(
                    position: widget.position,
                    buffer: widget.buffer,
                    duration: widget.duration,
                    grow: _grow,
                    drag: _drag,
                  ),
                ),
              ),
            ),
          ),
          ValueListenableBuilder<double?>(
            valueListenable: _pointer,
            builder: (context, f, _) {
              if (f == null) return const SizedBox.shrink();
              final half = SeekPreview.width / 2;
              final left = width <= SeekPreview.width
                  ? (width - SeekPreview.width) / 2
                  : (f * width - half).clamp(0.0, width - SeekPreview.width);
              return Positioned(
                left: left,
                bottom: 24,
                width: SeekPreview.width,
                child: IgnorePointer(child: _buildBubble(_at(f))),
              );
            },
          ),
        ],
      );
    });
  }

  Widget _buildBubble(Duration time) {
    final preview = widget.preview;
    return Column(
      mainAxisSize: MainAxisSize.min,
      children: [
        if (preview != null)
          ValueListenableBuilder<VideoController?>(
            valueListenable: preview.controller,
            builder: (context, video, _) => Container(
              width: SeekPreview.width,
              height: SeekPreview.width * 9 / 16,
              clipBehavior: Clip.antiAlias,
              decoration: BoxDecoration(color: Colors.black, borderRadius: BorderRadius.circular(8)),
              foregroundDecoration: BoxDecoration(
                borderRadius: BorderRadius.circular(8),
                border: Border.all(color: Colors.white24),
              ),
              child: video == null
                  ? null
                  : Video(
                      controller: video,
                      controls: NoVideoControls,
                      wakelock: false,
                      subtitleViewConfiguration: const SubtitleViewConfiguration(visible: false),
                    ),
            ),
          ),
        const SizedBox(height: 6),
        Container(
          padding: const EdgeInsets.symmetric(horizontal: 9, vertical: 4),
          decoration: BoxDecoration(color: const Color(0xE6101012), borderRadius: BorderRadius.circular(12)),
          child: Text(
            formatPlayerTime(time),
            style: const TextStyle(color: Colors.white, fontSize: 12, fontWeight: FontWeight.w600),
          ),
        ),
      ],
    );
  }
}

class _SeekBarPainter extends CustomPainter {
  final ValueListenable<Duration> position;
  final ValueListenable<Duration> buffer;
  final Duration duration;
  final Animation<double> grow;
  final ValueListenable<double?> drag;

  _SeekBarPainter({
    required this.position,
    required this.buffer,
    required this.duration,
    required this.grow,
    required this.drag,
  }) : super(repaint: Listenable.merge([position, buffer, grow, drag]));

  static const _played = Color(0xFF95FF50);

  double _fraction(Duration d) =>
      duration <= Duration.zero ? 0 : (d.inMilliseconds / duration.inMilliseconds).clamp(0.0, 1.0);

  @override
  void paint(Canvas canvas, Size size) {
    final cy = size.height / 2;
    final thickness = 3.0 + 2.0 * grow.value;
    final paint = Paint();
    void line(double f, Color color) {
      if (f <= 0) return;
      paint.color = color;
      canvas.drawRRect(
        RRect.fromLTRBR(0, cy - thickness / 2, size.width * f, cy + thickness / 2, Radius.circular(thickness / 2)),
        paint,
      );
    }

    final played = drag.value ?? _fraction(position.value);
    line(1, const Color(0x40FFFFFF));
    line(_fraction(buffer.value), const Color(0x55FFFFFF));
    line(played, _played);
    if (grow.value > 0) {
      paint.color = _played;
      canvas.drawCircle(Offset(size.width * played, cy), 6.5 * grow.value, paint);
    }
  }

  @override
  bool shouldRepaint(_SeekBarPainter old) =>
      old.duration != duration || old.position != position || old.buffer != buffer;
}
