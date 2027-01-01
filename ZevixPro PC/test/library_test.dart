import 'dart:io';
import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:path/path.dart' as p;
import 'package:provider/provider.dart';
import 'package:shared_preferences/shared_preferences.dart';
import 'package:zevix_pro/models/video_item.dart';
import 'package:zevix_pro/providers/media_provider.dart';
import 'package:zevix_pro/services/library_cache.dart';
import 'package:zevix_pro/services/playback_preferences.dart';
import 'package:zevix_pro/services/trash_service.dart';
import 'package:zevix_pro/ui/screens/folders_view.dart';

void main() {
  testWidgets('cached library shows before the scan ends, then search filters it', (tester) async {
    final dir = Directory.systemTemp.createTempSync('zevix_lib');
    addTearDown(() => dir.deleteSync(recursive: true));
    final films = Directory(p.join(dir.path, 'Films'))..createSync();
    for (final name in ['Alien.mkv', 'Heat.mkv']) {
      File(p.join(films.path, name)).writeAsBytesSync(List.filled(200 * 1024, 0));
    }
    SharedPreferences.setMockInitialValues({
      'scan_all_drives': false,
      'watched_folders': [dir.path],
    });

    late MediaProvider media;
    final states = <(bool, int)>[];
    await tester.runAsync(() async {
      final sp = await SharedPreferences.getInstance();
      final cache = LibraryCache(File(p.join(dir.path, 'library.json')));
      await cache.save([VideoItem.fromPath(p.join(films.path, 'Alien.mkv'))]);
      media = MediaProvider(preferences: PlaybackPreferences(sp), trashService: TrashService(sp), cache: cache);
      media.addListener(() => states.add((media.isLoading, media.allVideos.length)));
      while (media.isLoading) {
        await Future<void>.delayed(const Duration(milliseconds: 10));
      }
    });
    expect(states.first, (true, 1), reason: 'cached video is listed while the scan still runs');
    final scanned = media.allVideos.where((v) => v.folderPath == films.path).map((v) => v.title);
    expect(scanned, unorderedEquals(['Alien', 'Heat']));

    await tester.pumpWidget(ChangeNotifierProvider.value(
      value: media,
      child: const MaterialApp(home: Scaffold(body: FoldersView())),
    ));
    expect(find.text('Films'), findsOneWidget);
    media.setSearchQuery('heat');
    await tester.pump();
    expect(find.text('Heat'), findsOneWidget);
    expect(find.text('Alien'), findsNothing);
    media.setSearchQuery('zzz-no-such-video');
    await tester.pump();
    expect(find.textContaining('No videos match'), findsOneWidget);
  });

  testWidgets('library follows files while the app is open', (tester) async {
    final dir = Directory.systemTemp.createTempSync('zevix_live');
    final films = Directory(p.join(dir.path, 'Films'))..createSync();
    final outside = Directory.systemTemp.createTempSync('zevix_out');
    final clip = List.filled(200 * 1024, 0);
    File add(String folder, String name) => File(p.join(folder, name))..writeAsBytesSync(clip);
    final heat = add(films.path, 'Heat.mkv');
    add(films.path, 'Alien.mkv');
    SharedPreferences.setMockInitialValues({'scan_all_drives': false, 'watched_folders': [dir.path]});

    await tester.runAsync(() async {
      final sp = await SharedPreferences.getInstance();
      final media = MediaProvider(
        preferences: PlaybackPreferences(sp),
        trashService: TrashService(sp),
        cache: LibraryCache(File(p.join(outside.path, 'library.json'))),
      );
      Set<String> titles() =>
          {for (final v in media.allVideos) if (p.isWithin(dir.path, v.path)) v.title};
      Future<void> becomes(Set<String> expected, String why) async {
        final watch = Stopwatch()..start();
        while (media.isLoading || titles().length != expected.length || !titles().containsAll(expected)) {
          if (watch.elapsed > const Duration(seconds: 8)) fail('$why: got ${titles()}');
          await Future<void>.delayed(const Duration(milliseconds: 10));
        }
        debugPrint('$why: ${watch.elapsedMilliseconds} ms');
      }

      await becomes({'Alien', 'Heat'}, 'scan');
      heat.deleteSync();
      await becomes({'Alien'}, 'file deleted');
      add(films.path, 'Ronin.mkv');
      await becomes({'Alien', 'Ronin'}, 'file added');
      File(p.join(films.path, 'Ronin.mkv')).renameSync(p.join(films.path, 'Ronin 1998.mkv'));
      await becomes({'Alien', 'Ronin 1998'}, 'file renamed');
      final download = File(p.join(films.path, 'Big.mkv'))..writeAsBytesSync([0]);
      await Future<void>.delayed(const Duration(milliseconds: 500));
      expect(titles(), isNot(contains('Big')));
      download.writeAsBytesSync(clip);
      await becomes({'Alien', 'Ronin 1998', 'Big'}, 'file finished copying');
      films.renameSync(p.join(dir.path, 'Movies'));
      await becomes({'Alien', 'Ronin 1998', 'Big'}, 'folder renamed');
      while (media.allFolders.any((f) => f.path == films.path)) {
        await Future<void>.delayed(const Duration(milliseconds: 10));
      }
      expect(media.allFolders.map((f) => f.name), contains('Movies'));
      add(p.join(dir.path, 'Movies'), 'note.txt');
      Directory(p.join(dir.path, 'Movies')).renameSync(p.join(outside.path, 'Movies'));
      await becomes({}, 'folder moved away');
      media.dispose();
      await Future<void>.delayed(const Duration(milliseconds: 300));
    });
    dir.deleteSync(recursive: true);
    outside.deleteSync(recursive: true);
  });
}
