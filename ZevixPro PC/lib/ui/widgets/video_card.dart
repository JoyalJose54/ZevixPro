import 'dart:io';
import 'package:flutter/material.dart';
import '../../models/video_item.dart';
import '../../theme/app_theme.dart';
import 'video_thumbnail_box.dart';

class VideoCard extends StatelessWidget {
  final VideoItem video;
  final VoidCallback onTap;
  final VoidCallback? onAddToPlaylist;
  final VoidCallback? onDelete;
  final bool isSelected;
  final bool isSelectionMode;
  final ValueChanged<bool?>? onSelectChanged;

  const VideoCard({
    super.key,
    required this.video,
    required this.onTap,
    this.onAddToPlaylist,
    this.onDelete,
    this.isSelected = false,
    this.isSelectionMode = false,
    this.onSelectChanged,
  });

  @override
  Widget build(BuildContext context) {
    return InkWell(
      onTap: isSelectionMode ? () => onSelectChanged?.call(!isSelected) : onTap,
      borderRadius: BorderRadius.circular(12),
      child: Container(
        margin: const EdgeInsets.symmetric(horizontal: 16, vertical: 6),
        padding: const EdgeInsets.all(10),
        decoration: BoxDecoration(
          color: isSelected ? AppTheme.bgCardSelected : AppTheme.bgCard,
          borderRadius: BorderRadius.circular(12),
          border: Border.all(
            color: isSelected ? AppTheme.accentColor : AppTheme.dividerLine,
            width: isSelected ? 1.5 : 1,
          ),
        ),
        child: Row(
          children: [
            if (isSelectionMode)
              Checkbox(
                value: isSelected,
                activeColor: AppTheme.accentColor,
                onChanged: onSelectChanged,
              ),
            // Video Thumbnail Box
            SizedBox(width: 120, height: 72, child: VideoThumbnailBox(video: video)),
            const SizedBox(width: 14),
            // Title & Info
            Expanded(
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                mainAxisSize: MainAxisSize.min,
                children: [
                  Text(
                    video.title,
                    maxLines: 2,
                    overflow: TextOverflow.ellipsis,
                    style: const TextStyle(
                      color: AppTheme.textPrimary,
                      fontSize: 14,
                      fontWeight: FontWeight.w600,
                      height: 1.25,
                    ),
                  ),
                  const SizedBox(height: 6),
                  Row(
                    children: [
                      Container(
                        padding: const EdgeInsets.symmetric(horizontal: 6, vertical: 1.5),
                        decoration: BoxDecoration(
                          color: Colors.white.withOpacity(0.06),
                          borderRadius: BorderRadius.circular(4),
                        ),
                        child: Text(
                          video.folderName,
                          style: const TextStyle(
                            color: AppTheme.textSecondary,
                            fontSize: 11,
                          ),
                        ),
                      ),
                      const SizedBox(width: 8),
                      Text(
                        video.formattedSize,
                        style: const TextStyle(
                          color: AppTheme.textMuted,
                          fontSize: 11,
                        ),
                      ),
                    ],
                  ),
                ],
              ),
            ),
            // Popup Menu
            PopupMenuButton<String>(
              icon: const Icon(Icons.more_vert, color: AppTheme.textSecondary, size: 20),
              color: AppTheme.bgPopup,
              shape: RoundedRectangleBorder(
                borderRadius: BorderRadius.circular(10),
                side: const BorderSide(color: AppTheme.dividerLine),
              ),
              onSelected: (action) => runVideoMenuAction(
                action,
                video,
                onPlay: onTap,
                onAddToPlaylist: onAddToPlaylist,
                onDelete: onDelete,
              ),
              itemBuilder: (context) => videoMenuItems(
                canAddToPlaylist: onAddToPlaylist != null,
                canDelete: onDelete != null,
              ),
            ),
          ],
        ),
      ),
    );
  }
}

/// The actions for one video. Only those the screen supports are listed.
List<PopupMenuEntry<String>> videoMenuItems({bool canAddToPlaylist = false, bool canDelete = false}) {
  PopupMenuItem<String> item(String value, IconData icon, String text, Color iconColor, [Color color = Colors.white]) =>
      PopupMenuItem(
        value: value,
        child: Row(
          children: [
            Icon(icon, color: iconColor, size: 18),
            const SizedBox(width: 10),
            Text(text, style: TextStyle(fontSize: 13, color: color)),
          ],
        ),
      );
  return [
    item('play', Icons.play_circle_outline, 'Play Video', AppTheme.accentColor),
    if (canAddToPlaylist) item('playlist', Icons.playlist_add, 'Add to Playlist', Colors.white70),
    item('explorer', Icons.folder_open, 'Show in File Explorer', Colors.white70),
    if (canDelete) ...[
      const PopupMenuDivider(height: 1),
      item('delete', Icons.delete_outline, 'Move to Trash', Colors.redAccent, Colors.redAccent),
    ],
  ];
}

void runVideoMenuAction(
  String action,
  VideoItem video, {
  required VoidCallback onPlay,
  VoidCallback? onAddToPlaylist,
  VoidCallback? onDelete,
}) {
  switch (action) {
    case 'play':
      onPlay();
    case 'playlist':
      onAddToPlaylist?.call();
    case 'explorer':
      if (Platform.isWindows) Process.run('explorer.exe', ['/select,', video.path]);
    case 'delete':
      onDelete?.call();
  }
}
