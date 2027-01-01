import 'dart:io';
import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:path/path.dart' as p;
import 'package:shared_preferences/shared_preferences.dart';
import 'package:zevix_pro/models/player_control.dart';
import 'package:zevix_pro/models/video_item.dart';
import 'package:zevix_pro/services/library_cache.dart';
import 'package:zevix_pro/services/playback_preferences.dart';
import 'package:zevix_pro/ui/screens/player/player_seek_bar.dart';
import 'package:zevix_pro/ui/screens/player/player_tap_surface.dart';

void main() {
  group('player clicks', () {
    testWidgets('a button over the video reacts without the double-click wait', (tester) async {
      var button = 0, surface = 0;
      await tester.pumpWidget(MaterialApp(
        home: Stack(fit: StackFit.expand, children: [
          PlayerTapSurface(onTap: () => surface++, onDoubleTap: () {}),
          Center(child: IconButton(icon: const Icon(Icons.settings), onPressed: () => button++)),
        ]),
      ));
      await tester.tap(find.byType(IconButton));
      // No time has passed: a surrounding onDoubleTap would still be holding the click
      expect(button, 1);
      expect(surface, 0);
      await tester.pumpAndSettle();
    });

    testWidgets('first click acts at once, second is a double click', (tester) async {
      var taps = 0, doubles = 0;
      await tester.pumpWidget(MaterialApp(
        home: PlayerTapSurface(onTap: () => taps++, onDoubleTap: () => doubles++),
      ));
      await tester.tap(find.byType(PlayerTapSurface));
      expect((taps, doubles), (1, 0));
      await tester.tap(find.byType(PlayerTapSurface));
      expect((taps, doubles), (1, 1));
      await tester.tap(find.byType(PlayerTapSurface));
      expect((taps, doubles), (2, 1));
    });
  });

  testWidgets('seek bar: click seeks, drag reports time and seeks on release', (tester) async {
    final position = ValueNotifier(Duration.zero), buffer = ValueNotifier(Duration.zero);
    final seeks = <Duration>[];
    final scrubs = <Duration?>[];
    await tester.pumpWidget(MaterialApp(
      home: Align(
        alignment: Alignment.bottomLeft,
        child: SizedBox(
          width: 400,
          child: PlayerSeekBar(
            position: position,
            buffer: buffer,
            duration: const Duration(seconds: 400),
            onSeek: seeks.add,
            onScrub: scrubs.add,
          ),
        ),
      ),
    ));
    final bar = tester.getTopLeft(find.byType(PlayerSeekBar)) + const Offset(0, 9);
    await tester.tapAt(bar + const Offset(100, 0));
    expect(seeks, [const Duration(seconds: 100)]);

    scrubs.clear();
    final g = await tester.startGesture(bar + const Offset(50, 0));
    await g.moveTo(bar + const Offset(300, 0));
    expect(seeks.length, 1, reason: 'no seek until release');
    await g.up();
    expect(seeks.last, const Duration(seconds: 300));
    expect(scrubs, [const Duration(seconds: 50), const Duration(seconds: 300), null]);
  });

  test('player time format', () {
    expect(formatPlayerTime(const Duration(seconds: 34)), '0:34');
    expect(formatPlayerTime(const Duration(hours: 1, minutes: 8, seconds: 7)), '1:08:07');
  });

  test('picture-in-picture is added to a saved control bar once only', () async {
    SharedPreferences.setMockInitialValues({
      'player_controls_left': ['playPause'],
      'player_controls_right': ['settings', 'fullscreen'],
    });
    final prefs = await PlaybackPreferences.create();
    await prefs.addPipControlOnce();
    expect(prefs.controlLayout.right, [PlayerControl.pip, PlayerControl.settings, PlayerControl.fullscreen]);

    await prefs.setControlLayout(const PlayerControlLayout(
      left: [PlayerControl.playPause],
      right: [PlayerControl.settings],
    ));
    await prefs.addPipControlOnce();
    expect(prefs.controlLayout.right, [PlayerControl.settings]);
  });

  test('library cache round trip, missing and broken file', () async {
    final dir = Directory.systemTemp.createTempSync('zevix_cache');
    addTearDown(() => dir.deleteSync(recursive: true));
    final cache = LibraryCache(File(p.join(dir.path, 'sub', 'library.json')));
    expect(await cache.load(), isEmpty);
    await cache.save([VideoItem.fromPath(r'D:\Films\Movie.mkv')]);
    final loaded = await cache.load();
    expect(loaded.single.path, r'D:\Films\Movie.mkv');
    expect(loaded.single.folderName, 'Films');
    cache.file.writeAsStringSync('{broken');
    expect(await cache.load(), isEmpty);
  });
}
