import 'package:flutter/material.dart';
import '../../models/video_item.dart';
import '../../theme/app_theme.dart';
import 'video_card.dart';
import 'video_thumbnail_box.dart';

/// A video as a picture with its name below, like File Explorer's icon views.
class VideoTile extends StatefulWidget {
  final VideoItem video;
  final VoidCallback onTap;
  final int imageSize;
  const VideoTile({super.key, required this.video, required this.onTap, this.imageSize = 256});

  /// Height of the tile below its 16:9 picture.
  static const double textHeight = 62;

  @override
  State<VideoTile> createState() => _VideoTileState();
}

class _VideoTileState extends State<VideoTile> {
  bool _hovered = false;

  Future<void> _showMenu(Offset at) async {
    final overlay = Overlay.of(context).context.findRenderObject()! as RenderBox;
    final action = await showMenu<String>(
      context: context,
      position: RelativeRect.fromRect(at & Size.zero, Offset.zero & overlay.size),
      color: AppTheme.bgPopup,
      items: videoMenuItems(),
    );
    if (action != null) runVideoMenuAction(action, widget.video, onPlay: widget.onTap);
  }

  @override
  Widget build(BuildContext context) {
    return Tooltip(
      message: '${widget.video.displayName}\n${widget.video.formattedSize}',
      waitDuration: const Duration(milliseconds: 700),
      child: InkWell(
        onTap: widget.onTap,
        onSecondaryTapUp: (d) => _showMenu(d.globalPosition),
        onHover: (h) => setState(() => _hovered = h),
        borderRadius: BorderRadius.circular(10),
        child: Ink(
          decoration: BoxDecoration(
            color: _hovered ? AppTheme.bgCardSelected : AppTheme.bgCard,
            borderRadius: BorderRadius.circular(10),
            border: Border.all(color: _hovered ? AppTheme.accentColor.withValues(alpha: 0.5) : AppTheme.dividerLine),
          ),
          padding: const EdgeInsets.all(8),
          child: Column(
            children: [
              Expanded(child: VideoThumbnailBox(video: widget.video, imageSize: widget.imageSize)),
              SizedBox(
                height: VideoTile.textHeight - 16,
                child: Center(
                  child: Text(
                    widget.video.title,
                    maxLines: 2,
                    overflow: TextOverflow.ellipsis,
                    textAlign: TextAlign.center,
                    style: const TextStyle(color: AppTheme.textPrimary, fontSize: 12, height: 1.25),
                  ),
                ),
              ),
            ],
          ),
        ),
      ),
    );
  }
}
