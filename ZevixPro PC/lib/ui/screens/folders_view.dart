import 'package:file_picker/file_picker.dart';
import 'package:flutter/material.dart';
import 'package:provider/provider.dart';
import '../../models/video_item.dart';
import '../../providers/media_provider.dart';
import '../../theme/app_theme.dart';
import 'player/desktop_player_screen.dart';
import '../widgets/folder_card.dart';
import '../widgets/video_collection.dart';

class FoldersView extends StatefulWidget {
  const FoldersView({super.key});

  @override
  State<FoldersView> createState() => _FoldersViewState();
}

class _FoldersViewState extends State<FoldersView> {
  String? _openFolderPath;

  void _play(MediaProvider media, VideoItem video, List<VideoItem> playlist) {
    Navigator.of(context).push(
      MaterialPageRoute(
        builder: (_) => DesktopPlayerScreen(video: video, playlist: playlist, preferences: media.preferences),
      ),
    );
  }

  Widget _buildViewButton(MediaProvider media) => LibraryViewButton(
        view: media.preferences.libraryView,
        onChanged: (v) {
          media.preferences.setLibraryView(v);
          setState(() {});
        },
      );

  Widget _buildVideos(MediaProvider media, List<VideoItem> videos) => VideoCollection(
        videos: videos,
        view: media.preferences.libraryView,
        onOpen: (v) => _play(media, v, videos),
      );

  Widget _buildSearchResults(MediaProvider media) {
    final results = media.filteredVideos;
    if (results.isEmpty) {
      return Center(
        child: Text(
          'No videos match "${media.searchQuery.trim()}"',
          style: const TextStyle(color: AppTheme.textSecondary, fontSize: 14),
        ),
      );
    }
    return Column(
      children: [
        Padding(
          padding: const EdgeInsets.fromLTRB(16, 12, 16, 4),
          child: Row(
            children: [
              Text(
                "${results.length} ${results.length == 1 ? 'result' : 'results'}",
                style: const TextStyle(color: AppTheme.textSecondary, fontSize: 13),
              ),
              const Spacer(),
              _buildViewButton(media),
            ],
          ),
        ),
        Expanded(child: _buildVideos(media, results)),
      ],
    );
  }

  @override
  Widget build(BuildContext context) {
    final media = context.watch<MediaProvider>();

    // A refresh in the background must not hide a library that is already there
    if (media.isLoading && media.allVideos.isEmpty) {
      return const Center(child: CircularProgressIndicator(color: AppTheme.accentColor));
    }

    if (media.searchQuery.trim().isNotEmpty) {
      return _buildSearchResults(media);
    }

    final folders = media.allFolders;
    final openFolder = folders.where((f) => f.path == _openFolderPath).firstOrNull;
    if (openFolder == null) _openFolderPath = null; // deleted or moved while it was open

    if (openFolder != null) {
      final folderVideos = media.getVideosInFolder(openFolder.path);
      return Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Padding(
            padding: const EdgeInsets.all(16),
            child: Row(
              children: [
                IconButton(
                  icon: const Icon(Icons.arrow_back, color: Colors.white),
                  onPressed: () => setState(() => _openFolderPath = null),
                ),
                const SizedBox(width: 8),
                Expanded(
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Text(
                        openFolder.name,
                        style: const TextStyle(fontSize: 18, fontWeight: FontWeight.bold, color: Colors.white),
                      ),
                      Text(
                        "${folderVideos.length} ${folderVideos.length == 1 ? 'video' : 'videos'} • ${openFolder.formattedSize}",
                        style: const TextStyle(color: AppTheme.textSecondary, fontSize: 12),
                      ),
                    ],
                  ),
                ),
                _buildViewButton(media),
              ],
            ),
          ),
          const Divider(),
          Expanded(child: _buildVideos(media, folderVideos)),
        ],
      );
    }

    if (folders.isEmpty) {
      return Center(
        child: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            const Icon(Icons.folder_open_outlined, size: 64, color: AppTheme.textMuted),
            const SizedBox(height: 16),
            const Text(
              "No video folders selected",
              style: TextStyle(color: Colors.white, fontSize: 18, fontWeight: FontWeight.bold),
            ),
            const SizedBox(height: 8),
            const Text(
              "Select a folder on your PC to view and play movies.",
              style: TextStyle(color: AppTheme.textSecondary, fontSize: 13),
            ),
            const SizedBox(height: 20),
            ElevatedButton.icon(
              style: ElevatedButton.styleFrom(
                backgroundColor: AppTheme.accentColor,
                foregroundColor: Colors.black,
                padding: const EdgeInsets.symmetric(horizontal: 20, vertical: 12),
                shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(8)),
              ),
              icon: const Icon(Icons.folder_open, size: 18),
              label: const Text("Select Folder", style: TextStyle(fontWeight: FontWeight.bold, fontSize: 13)),
              onPressed: () async {
                final selectedDir = await FilePicker.getDirectoryPath();
                if (selectedDir != null && context.mounted) {
                  await context.read<MediaProvider>().addWatchedFolder(selectedDir);
                }
              },
            ),
          ],
        ),
      );
    }

    return GridView.builder(
      padding: const EdgeInsets.all(16),
      gridDelegate: const SliverGridDelegateWithMaxCrossAxisExtent(
        maxCrossAxisExtent: 340,
        mainAxisExtent: 80,
        crossAxisSpacing: 12,
        mainAxisSpacing: 12,
      ),
      itemCount: folders.length + 1,
      itemBuilder: (context, i) {
        if (i == 0) {
          return Material(
            color: Colors.transparent,
            child: InkWell(
              onTap: () async {
                final selectedDir = await FilePicker.getDirectoryPath();
                if (selectedDir != null && context.mounted) {
                  await context.read<MediaProvider>().addWatchedFolder(selectedDir);
                }
              },
              borderRadius: BorderRadius.circular(12),
              child: Container(
                padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 12),
                decoration: BoxDecoration(
                  color: AppTheme.bgCard,
                  borderRadius: BorderRadius.circular(12),
                  border: Border.all(color: AppTheme.accentColor.withValues(alpha: 0.5), width: 1.2),
                ),
                child: Row(
                  children: [
                    Container(
                      width: 44,
                      height: 44,
                      decoration: BoxDecoration(
                        color: AppTheme.accentColor.withValues(alpha: 0.15),
                        borderRadius: BorderRadius.circular(8),
                      ),
                      child: const Icon(Icons.create_new_folder_outlined, color: AppTheme.accentColor, size: 24),
                    ),
                    const SizedBox(width: 14),
                    const Expanded(
                      child: Column(
                        crossAxisAlignment: CrossAxisAlignment.start,
                        mainAxisAlignment: MainAxisAlignment.center,
                        children: [
                          Text(
                            "Add Folder",
                            style: TextStyle(color: Colors.white, fontSize: 14, fontWeight: FontWeight.bold),
                          ),
                          Text(
                            "Browse and scan folders",
                            style: TextStyle(color: AppTheme.textSecondary, fontSize: 11),
                          ),
                        ],
                      ),
                    ),
                  ],
                ),
              ),
            ),
          );
        }
        final folder = folders[i - 1];
        return FolderCard(
          folder: folder,
          onTap: () => setState(() => _openFolderPath = folder.path),
        );
      },
    );
  }
}
