import 'dart:async';
import 'dart:ffi';
import 'dart:io';
import 'dart:isolate';
import 'package:ffi/ffi.dart';
import 'package:path/path.dart' as p;
import 'media_scanner_service.dart';

/// Videos that appeared or changed, and paths (files or whole folders) that are gone.
class LibraryChanges {
  final List<FoundFile> found;
  final List<String> gone;
  const LibraryChanges(this.found, this.gone);
}

/// Follows file changes under the library folders while the app is open.
///
/// Runs on its own isolate: a whole drive reports every temporary file, and only
/// the few changes that can matter to the library are passed on.
class LibraryWatcher {
  final void Function(LibraryChanges) onChanges;

  /// Windows dropped some events (too many at once); only a new scan is reliable.
  final void Function() onMissedChanges;

  LibraryWatcher({required this.onChanges, required this.onMissedChanges});

  String _roots = '';
  Isolate? _isolate;
  ReceivePort? _port;

  /// True when some library folders can't be followed. Removable drives are left
  /// alone, because watching one stops Windows from ejecting it.
  bool hasUnwatched = false;

  /// Starts following [roots]; does nothing if they are already followed.
  /// Completes when changes are being recorded.
  Future<void> watch(List<String> roots) async {
    final key = roots.join('|');
    if (key == _roots) return;
    stop();
    _roots = key;
    final port = _port = ReceivePort();
    final started = Completer<void>();
    port.listen((message) {
      if (message is LibraryChanges) {
        onChanges(message);
      } else if (message is bool) {
        hasUnwatched = message;
        if (!started.isCompleted) started.complete();
      } else {
        onMissedChanges();
      }
    });
    final isolate = await Isolate.spawn(_run, (roots, port.sendPort));
    if (_port != port) {
      isolate.kill(); // stopped or replaced meanwhile
      return;
    }
    _isolate = isolate;
    await started.future.timeout(const Duration(seconds: 5), onTimeout: () {});
  }

  void stop() {
    _roots = '';
    _port?.close();
    _port = null;
    _isolate?.kill();
    _isolate = null;
  }

  static void _run((List<String>, SendPort) args) {
    final (roots, out) = args;
    final touched = <String>{};
    final growing = <String, (int, int, int)>{}; // path -> size, modified, unchanged checks
    Timer? flushTimer;
    Timer? growTimer;

    void checkGrowing(Timer timer) {
      final found = <FoundFile>[];
      for (final path in growing.keys.toList()) {
        final (size, modified, unchanged) = growing[path]!;
        final st = FileStat.statSync(path);
        final ms = st.modified.millisecondsSinceEpoch;
        if (st.type != FileSystemEntityType.file) {
          growing.remove(path);
        } else if (st.size != size || ms != modified) {
          growing[path] = (st.size, ms, 0);
          if (st.size >= MediaScannerService.minVideoBytes) found.add(FoundFile(path, st.size, ms));
        } else if (unchanged >= 4) {
          growing.remove(path);
        } else {
          growing[path] = (size, modified, unchanged + 1);
        }
      }
      if (found.isNotEmpty) out.send(LibraryChanges(found, const []));
      if (growing.isEmpty) {
        timer.cancel();
        growTimer = null;
      }
    }

    // Look at what is on disk now instead of trusting the order of the events
    void flush() {
      flushTimer = null;
      final found = <FoundFile>[];
      final gone = <String>[];
      for (final path in touched) {
        final st = FileStat.statSync(path);
        if (st.type == FileSystemEntityType.notFound) {
          gone.add(path);
        } else if (st.type == FileSystemEntityType.directory) {
          found.addAll(MediaScannerService.walk([path]).videos);
        } else if (MediaScannerService.isVideo(path)) {
          final ms = st.modified.millisecondsSinceEpoch;
          if (st.size >= MediaScannerService.minVideoBytes) found.add(FoundFile(path, st.size, ms));
          growing[path] = (st.size, ms, 0); // may still be copying or downloading
          growTimer ??= Timer.periodic(const Duration(seconds: 2), checkGrowing);
        }
      }
      touched.clear();
      if (found.isNotEmpty || gone.isNotEmpty) out.send(LibraryChanges(found, gone));
    }

    void follow(String root) {
      void touch(String rawPath) {
        final path = p.normalize(rawPath); // under a drive root they arrive as D:\\Folder
        if (MediaScannerService.isSkipped(p.relative(path, from: root))) return;
        touched.add(path);
        flushTimer ??= Timer(const Duration(milliseconds: 100), flush);
      }

      void restart() {
        out.send('missed');
        Timer(const Duration(seconds: 1), () {
          if (Directory(root).existsSync()) follow(root);
        });
      }

      var ended = false;
      void end() {
        if (ended) return;
        ended = true;
        restart();
      }

      // Renames and deletions are enough; following writes would report every log file
      const events = FileSystemEvent.create | FileSystemEvent.delete | FileSystemEvent.move;
      Directory(root).watch(events: events, recursive: true).listen((e) {
        if (e is FileSystemCreateEvent) {
          if (e.isDirectory || MediaScannerService.isVideo(e.path)) touch(e.path);
        } else {
          touch(e.path);
          final to = e is FileSystemMoveEvent ? e.destination : null;
          if (to != null && (e.isDirectory || MediaScannerService.isVideo(to) || p.extension(to).isEmpty)) touch(to);
        }
      }, onError: (_) => end(), onDone: end, cancelOnError: true);
    }

    var unwatched = false;
    for (final root in roots) {
      if (_isFixedDrive(root)) {
        follow(root);
      } else {
        unwatched = true;
      }
    }
    out.send(unwatched);
  }

  static bool _isFixedDrive(String path) => using((arena) {
        final driveType = DynamicLibrary.open('kernel32.dll')
            .lookupFunction<Uint32 Function(Pointer<Utf16>), int Function(Pointer<Utf16>)>('GetDriveTypeW');
        const driveFixed = 3;
        return driveType('${p.rootPrefix(path)}\\'.replaceAll(r'\\', r'\').toNativeUtf16(allocator: arena)) ==
            driveFixed;
      });
}
