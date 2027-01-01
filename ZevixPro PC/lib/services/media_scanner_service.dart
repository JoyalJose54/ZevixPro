import 'dart:io';
import 'dart:isolate';
import 'package:path/path.dart' as p;
import '../models/video_item.dart';
import '../models/music_item.dart';
import '../models/folder_item.dart';
import 'playback_preferences.dart';

class MediaScannerService {
  /// Every video container mpv/FFmpeg can play.
  static const Set<String> videoExtensions = {
    '.mp4', '.m4v', '.mkv', '.mk3d', '.webm', '.avi', '.divx', '.xvid', '.mov', '.qt',
    '.wmv', '.asf', '.flv', '.f4v', '.ts', '.mts', '.m2ts', '.m2t', '.tp', '.trp',
    '.3gp', '.3g2', '.rm', '.rmvb', '.vob', '.mpg', '.mpeg', '.mpe', '.m1v', '.m2v',
    '.mpv', '.ogv', '.ogm', '.mxf', '.dv', '.mod', '.tod', '.vro', '.wtv', '.dvr-ms',
    '.nut', '.y4m', '.h264', '.264', '.h265', '.265', '.hevc', '.avc', '.ivf', '.amv',
  };

  /// Every audio format mpv/FFmpeg can play.
  static const Set<String> musicExtensions = {
    '.mp3', '.flac', '.wav', '.aac', '.m4a', '.m4b', '.ogg', '.oga', '.wma', '.opus',
    '.alac', '.aiff', '.aif', '.ape', '.wv', '.mka', '.ac3', '.eac3', '.dts', '.amr',
    '.caf', '.tta', '.mpc', '.spx', '.au', '.mp2',
  };

  /// Folders never worth scanning (system, programs, caches, dev tooling).
  static const Set<String> _skipDirNames = {
    'windows', 'program files', 'program files (x86)', 'programdata', 'appdata',
    'system volume information', 'recovery', 'perflogs', 'msocache', 'intel', 'amd',
    'nvidia', 'drivers', 'node_modules', 'build', '.gradle', '.git', '.dart_tool',
    'pub-cache', '.android', '.vscode', 'windowsapps', 'steamapps', 'temp', 'tmp',
  };

  /// Smaller clips are UI sounds, game assets or broken files.
  static const int minVideoBytes = 100 * 1024;

  static bool isVideo(String path) => videoExtensions.contains(p.extension(path).toLowerCase());

  static bool _isSkippedDir(String name) =>
      name.startsWith('.') || name.startsWith('\$') || _skipDirNames.contains(name.toLowerCase());

  /// Whether a path, given relative to a scanned folder, is inside a folder the scan skips.
  static bool isSkipped(String relativePath) {
    final parts = p.split(relativePath);
    return parts.take(parts.length - 1).any(_isSkippedDir) || parts.last.startsWith('\$');
  }

  final PlaybackPreferences preferences;

  MediaScannerService(this.preferences);

  /// Folders to scan: every drive on the PC (Settings → Scan all drives), or the
  /// standard user folders, plus any folders the user added.
  Future<List<Directory>> getDefaultSearchDirectories() async {
    final dirs = <Directory>[];

    if (preferences.scanAllDrives && Platform.isWindows) {
      for (var c = 'C'.codeUnitAt(0); c <= 'Z'.codeUnitAt(0); c++) {
        final drive = Directory('${String.fromCharCode(c)}:\\');
        try {
          if (drive.existsSync()) dirs.add(drive);
        } catch (_) {}
      }
    }

    if (dirs.isEmpty) {
      final userProfile = Platform.environment['USERPROFILE'];
      if (userProfile != null) {
        for (final name in ['Videos', 'Downloads', 'Music', 'Desktop']) {
          final d = Directory(p.join(userProfile, name));
          if (d.existsSync()) dirs.add(d);
        }
      }
    }

    // Custom watched folders from preferences
    for (final customPath in preferences.watchedFolders) {
      final dir = Directory(customPath);
      if (dir.existsSync() && !dirs.any((d) => d.path.toLowerCase() == dir.path.toLowerCase())) {
        dirs.add(dir);
      }
    }

    return dirs;
  }

  // Videos and music come from one walk of the disk, shared by both scans.
  static Future<ScanResult>? _pendingScan;
  static String _pendingRoots = '';
  static DateTime _pendingStarted = DateTime.fromMillisecondsSinceEpoch(0);

  Future<ScanResult> _scanAll({bool fresh = false}) async {
    final roots = (await getDefaultSearchDirectories()).map((d) => d.path).toList();
    final key = roots.join('|');
    if (!fresh && _pendingScan != null && key == _pendingRoots &&
        DateTime.now().difference(_pendingStarted) < const Duration(seconds: 20)) {
      return _pendingScan!;
    }
    _pendingRoots = key;
    _pendingStarted = DateTime.now();
    // Walk the disk on a background isolate so the window never freezes.
    _pendingScan = Isolate.run(() => walk(roots));
    return _pendingScan!;
  }

  /// Finds every video. [fresh] never reuses a scan that started a moment ago.
  Future<List<VideoItem>> scanVideos({bool fresh = false}) async {
    final result = await _scanAll(fresh: fresh);
    return result.videos.map(videoFromFile).toList();
  }

  VideoItem videoFromFile(FoundFile f) {
    final fileName = p.basename(f.path);
    final parentDir = p.dirname(f.path);
    final parentName = p.basename(parentDir);

    // Estimate basic resolution hint from filename if present (e.g. 4K, 2160p, 1080p, 720p)
    int width = 0;
    int height = 0;
    final upper = fileName.toUpperCase();
    if (upper.contains("4K") || upper.contains("2160P") || upper.contains("UHD")) {
      width = 3840; height = 2160;
    } else if (upper.contains("1080P") || upper.contains("FHD")) {
      width = 1920; height = 1080;
    } else if (upper.contains("720P") || upper.contains("HD")) {
      width = 1280; height = 720;
    }

    return VideoItem(
      id: f.path.hashCode,
      title: p.basenameWithoutExtension(fileName),
      displayName: fileName,
      path: f.path,
      duration: const Duration(seconds: 0), // populated on load or playback
      size: f.size,
      dateModified: DateTime.fromMillisecondsSinceEpoch(f.modifiedMs),
      width: width,
      height: height,
      folderName: parentName.isEmpty ? parentDir : parentName,
      folderPath: parentDir,
    );
  }

  Future<List<MusicItem>> scanMusic() async {
    final result = await _scanAll();
    return result.music.map((f) {
      final fileName = p.basename(f.path);
      final parentName = p.basename(p.dirname(f.path));
      return MusicItem(
        id: f.path.hashCode,
        title: p.basenameWithoutExtension(fileName),
        artist: parentName.isEmpty ? "Unknown Artist" : parentName,
        album: "Local Music",
        path: f.path,
        duration: const Duration(seconds: 0),
        size: f.size,
      );
    }).toList();
  }

  /// Runs on a background isolate: finds every video and audio file under [roots].
  static ScanResult walk(List<String> roots) {
    final videos = <FoundFile>[];
    final music = <FoundFile>[];
    final seen = <String>{};

    void visit(Directory dir, int depth) {
      if (depth > 14) return;
      List<FileSystemEntity> entries;
      try {
        entries = dir.listSync(followLinks: false);
      } catch (_) {
        return; // no permission, offline drive, etc.
      }
      for (final e in entries) {
        if (e is File) {
          final ext = p.extension(e.path).toLowerCase();
          final isVideo = videoExtensions.contains(ext);
          final isMusic = !isVideo && musicExtensions.contains(ext);
          if (!isVideo && !isMusic) continue;
          if (!seen.add(e.path.toLowerCase())) continue;
          try {
            final st = e.statSync();
            // Skip tiny clips (UI sounds, game assets, broken files).
            if (st.size < (isVideo ? minVideoBytes : 50 * 1024)) continue;
            final f = FoundFile(e.path, st.size, st.modified.millisecondsSinceEpoch);
            (isVideo ? videos : music).add(f);
          } catch (_) {}
        } else if (e is Directory) {
          final name = p.basename(e.path);
          if (_isSkippedDir(name)) continue;
          visit(e, depth + 1);
        }
      }
    }

    for (final r in roots) {
      visit(Directory(r), 0);
    }
    return ScanResult(videos, music);
  }

  List<FolderItem> groupVideosByFolder(List<VideoItem> videos) {
    final Map<String, List<VideoItem>> map = {};
    for (final v in videos) {
      map.putIfAbsent(v.folderPath, () => []).add(v);
    }

    final folders = <FolderItem>[];
    for (final entry in map.entries) {
      final folderVideos = entry.value;
      final totalSize = folderVideos.fold<int>(0, (sum, item) => sum + item.size);
      folders.add(FolderItem(
        name: folderVideos.first.folderName,
        path: entry.key,
        videoCount: folderVideos.length,
        totalSize: totalSize,
      ));
    }

    // Sort folders by name
    folders.sort((a, b) => a.name.toLowerCase().compareTo(b.name.toLowerCase()));
    return folders;
  }
}

class FoundFile {
  final String path;
  final int size;
  final int modifiedMs;
  const FoundFile(this.path, this.size, this.modifiedMs);
}

class ScanResult {
  final List<FoundFile> videos;
  final List<FoundFile> music;
  const ScanResult(this.videos, this.music);
}
