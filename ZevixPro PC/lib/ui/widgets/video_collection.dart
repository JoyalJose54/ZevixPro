import 'package:flutter/material.dart';
import '../../models/library_view.dart';
import '../../models/video_item.dart';
import '../../theme/app_theme.dart';
import 'video_card.dart';
import 'video_tile.dart';

/// Videos in the chosen [view]: rows, or a grid of pictures.
class VideoCollection extends StatelessWidget {
  final List<VideoItem> videos;
  final LibraryView view;
  final ValueChanged<VideoItem> onOpen;
  const VideoCollection({super.key, required this.videos, required this.view, required this.onOpen});

  @override
  Widget build(BuildContext context) {
    if (view == LibraryView.list) {
      return ListView.builder(
        padding: const EdgeInsets.symmetric(vertical: 8),
        itemCount: videos.length,
        itemBuilder: (context, i) =>
            VideoCard(key: ValueKey(videos[i].path), video: videos[i], onTap: () => onOpen(videos[i])),
      );
    }
    const padding = 16.0, gap = 12.0;
    return LayoutBuilder(builder: (context, constraints) {
      final width = constraints.maxWidth - padding * 2;
      final columns = (width / (view.tileWidth + gap)).ceil().clamp(1, 100);
      final tile = (width - gap * (columns - 1)) / columns;
      return GridView.builder(
        padding: const EdgeInsets.all(padding),
        gridDelegate: SliverGridDelegateWithFixedCrossAxisCount(
          crossAxisCount: columns,
          crossAxisSpacing: gap,
          mainAxisSpacing: gap,
          mainAxisExtent: tile * 9 / 16 + VideoTile.textHeight,
        ),
        itemCount: videos.length,
        itemBuilder: (context, i) => VideoTile(
          key: ValueKey(videos[i].path),
          video: videos[i],
          imageSize: view == LibraryView.large ? 512 : 256,
          onTap: () => onOpen(videos[i]),
        ),
      );
    });
  }
}

/// The "View" button that switches between list and icon sizes.
class LibraryViewButton extends StatelessWidget {
  final LibraryView view;
  final ValueChanged<LibraryView> onChanged;
  const LibraryViewButton({super.key, required this.view, required this.onChanged});

  @override
  Widget build(BuildContext context) {
    return PopupMenuButton<LibraryView>(
      tooltip: 'Change view',
      color: AppTheme.bgPopup,
      position: PopupMenuPosition.under,
      shape: RoundedRectangleBorder(
        borderRadius: BorderRadius.circular(10),
        side: const BorderSide(color: AppTheme.dividerLine),
      ),
      onSelected: onChanged,
      itemBuilder: (context) => [
        for (final v in LibraryView.values)
          PopupMenuItem(
            value: v,
            child: Row(
              children: [
                Icon(v.icon, size: 18, color: v == view ? AppTheme.accentColor : Colors.white70),
                const SizedBox(width: 10),
                Text(v.label, style: const TextStyle(fontSize: 13, color: Colors.white)),
                const SizedBox(width: 24),
                const Spacer(),
                if (v == view) const Icon(Icons.check, size: 16, color: AppTheme.accentColor),
              ],
            ),
          ),
      ],
      child: Container(
        padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 7),
        decoration: BoxDecoration(
          borderRadius: BorderRadius.circular(6),
          border: Border.all(color: AppTheme.dividerLine),
        ),
        child: Row(
          mainAxisSize: MainAxisSize.min,
          children: [
            Icon(view.icon, size: 16, color: AppTheme.accentColor),
            const SizedBox(width: 8),
            const Text('View', style: TextStyle(color: Colors.white, fontSize: 12)),
            const Icon(Icons.arrow_drop_down, size: 18, color: AppTheme.textSecondary),
          ],
        ),
      ),
    );
  }
}
