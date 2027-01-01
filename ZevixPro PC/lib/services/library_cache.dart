import 'dart:convert';
import 'dart:io';
import 'dart:isolate';
import '../models/video_item.dart';

/// The last scan result on disk, so the library appears at once on the next start
/// while a fresh scan runs in the background.
class LibraryCache {
  final File file;

  LibraryCache(this.file);

  Future<List<VideoItem>> load() async {
    final path = file.path;
    try {
      return await Isolate.run(() {
        final f = File(path);
        if (!f.existsSync()) return <VideoItem>[];
        final raw = jsonDecode(f.readAsStringSync()) as List;
        return [for (final e in raw) VideoItem.fromJson(e as Map<String, dynamic>)];
      });
    } catch (_) {
      return []; // unreadable cache: the scan fills the library instead
    }
  }

  Future<void> save(List<VideoItem> videos) async {
    final path = file.path;
    try {
      await Isolate.run(() {
        // Write beside it and swap, so closing the app mid-write can't corrupt it
        final tmp = File('$path.tmp')
          ..parent.createSync(recursive: true)
          ..writeAsStringSync(jsonEncode([for (final v in videos) v.toJson()]));
        tmp.renameSync(path);
      });
    } catch (_) {}
  }
}
