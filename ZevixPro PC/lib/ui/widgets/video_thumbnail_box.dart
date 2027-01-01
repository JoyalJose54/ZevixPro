import 'dart:ui' as ui;
import 'package:flutter/material.dart';
import '../../models/video_item.dart';
import '../../services/video_thumbnails.dart';
import '../../theme/app_theme.dart';

/// A video's preview picture with its length and resolution, filling its parent.
/// Shows a play icon until the picture is ready, or when Windows has none.
class VideoThumbnailBox extends StatefulWidget {
  final VideoItem video;
  final int imageSize;
  const VideoThumbnailBox({super.key, required this.video, this.imageSize = 256});

  @override
  State<VideoThumbnailBox> createState() => _VideoThumbnailBoxState();
}

class _VideoThumbnailBoxState extends State<VideoThumbnailBox> {
  ui.Image? _image;
  late VideoItem _video;
  void Function()? _cancel;

  @override
  void initState() {
    super.initState();
    _load();
  }

  @override
  void didUpdateWidget(VideoThumbnailBox old) {
    super.didUpdateWidget(old);
    final a = old.video, b = widget.video;
    if (a.path != b.path || a.size != b.size || a.dateModified != b.dateModified || old.imageSize != widget.imageSize) {
      _release();
      _load();
    }
  }

  void _load() {
    _video = widget.video;
    final thumbnails = VideoThumbnails.instance;
    final ready = thumbnails.cached(widget.video, widget.imageSize);
    if (ready != null) {
      _use(ready);
    } else {
      _cancel = thumbnails.request(widget.video, widget.imageSize, (t) {
        if (mounted) setState(() => _use(t));
      });
    }
  }

  void _use(VideoThumbnail t) {
    _image = t.image?.clone();
    _video = widget.video.withDetails(duration: t.duration, width: t.width, height: t.height);
  }

  void _release() {
    _cancel?.call();
    _cancel = null;
    _image?.dispose();
    _image = null;
  }

  @override
  void dispose() {
    _release();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final badge = _video.resolutionBadge;
    final showLength = _video.duration > Duration.zero;
    return ClipRRect(
      borderRadius: BorderRadius.circular(8),
      child: ColoredBox(
        color: const Color(0xFF14171F),
        child: Stack(
          fit: StackFit.expand,
          children: [
            if (_image != null)
              RawImage(image: _image, fit: BoxFit.contain, filterQuality: FilterQuality.medium)
            else
              Icon(Icons.play_arrow_rounded, color: AppTheme.accentColor.withValues(alpha: 0.9), size: 38),
            if (badge.isNotEmpty)
              Positioned(
                top: 6,
                left: 6,
                child: _pill(badge, badge == "4K" ? AppTheme.yellowBoost : AppTheme.accentColor, Colors.black,
                    FontWeight.w900, 9),
              ),
            if (showLength)
              Positioned(
                bottom: 6,
                right: 6,
                child: _pill(_video.formattedDuration, Colors.black.withValues(alpha: 0.85), Colors.white,
                    FontWeight.w500, 10),
              ),
          ],
        ),
      ),
    );
  }

  Widget _pill(String text, Color background, Color color, FontWeight weight, double size) => Container(
        padding: const EdgeInsets.symmetric(horizontal: 5, vertical: 2),
        decoration: BoxDecoration(color: background, borderRadius: BorderRadius.circular(4)),
        child: Text(text, style: TextStyle(color: color, fontSize: size, fontWeight: weight)),
      );
}
