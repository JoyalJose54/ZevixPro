import 'dart:async';
import 'dart:collection';
import 'dart:ffi';
import 'dart:isolate';
import 'dart:ui' as ui;
import 'package:ffi/ffi.dart';
import '../models/video_item.dart';

/// What Windows knows about a video: the picture File Explorer shows, and its
/// length and frame size. Any of them can be missing.
class VideoThumbnail {
  final ui.Image? image;
  final Duration duration;
  final int width;
  final int height;

  const VideoThumbnail({this.image, this.duration = Duration.zero, this.width = 0, this.height = 0});
}

/// Loads File Explorer's thumbnails on background isolates, newest request first,
/// so the videos on screen come before the ones already scrolled past.
class VideoThumbnails {
  VideoThumbnails._();
  static final VideoThumbnails instance = VideoThumbnails._();

  static const int _workerCount = 3;
  static const int _maxCacheBytes = 64 * 1024 * 1024;

  final _cache = LinkedHashMap<String, VideoThumbnail>(); // oldest use first
  int _cacheBytes = 0;
  final _waiting = LinkedHashMap<String, _Request>();
  final _running = <String, _Request>{};
  final _idle = <SendPort>[];
  bool _started = false;

  static String _key(VideoItem v, int size) =>
      '$size|${v.size}|${v.dateModified.millisecondsSinceEpoch}|${v.path}';

  /// The thumbnail if it is already in memory.
  VideoThumbnail? cached(VideoItem video, int size) {
    final key = _key(video, size);
    final hit = _cache.remove(key);
    if (hit != null) _cache[key] = hit;
    return hit;
  }

  /// Asks for a thumbnail. Call the returned function when it is no longer needed.
  void Function() request(VideoItem video, int size, void Function(VideoThumbnail) onReady) {
    final key = _key(video, size);
    final request = _running[key] ?? _waiting.remove(key) ?? _Request(key, video.path, size);
    request.listeners.add(onReady);
    if (!_running.containsKey(key)) _waiting[key] = request;
    _start();
    _next();
    return () {
      request.listeners.remove(onReady);
      if (request.listeners.isEmpty) _waiting.remove(key);
    };
  }

  void _start() {
    if (_started) return;
    _started = true;
    for (var i = 0; i < _workerCount; i++) {
      final ready = ReceivePort();
      Isolate.spawn(_worker, ready.sendPort);
      ready.first.then((port) {
        if (port is! SendPort) return; // not running inside the app (tests)
        _idle.add(port);
        _next();
      });
    }
  }

  void _next() {
    while (_idle.isNotEmpty && _waiting.isNotEmpty) {
      final request = _waiting.remove(_waiting.keys.last)!;
      _running[request.key] = request;
      _load(_idle.removeLast(), request);
    }
  }

  Future<void> _load(SendPort worker, _Request request) async {
    final reply = ReceivePort();
    worker.send((request.path, request.size, reply.sendPort));
    final raw = await reply.first as _RawThumbnail;
    _idle.add(worker);
    _next();

    ui.Image? image;
    final pixels = raw.pixels;
    if (pixels != null) {
      final decoded = Completer<ui.Image>();
      ui.decodeImageFromPixels(
        pixels.materialize().asUint8List(),
        raw.imageWidth,
        raw.imageHeight,
        ui.PixelFormat.bgra8888,
        decoded.complete,
      );
      image = await decoded.future;
    }
    final result = VideoThumbnail(
      image: image,
      duration: Duration(milliseconds: raw.durationMs),
      width: raw.videoWidth,
      height: raw.videoHeight,
    );
    _running.remove(request.key);
    _cache[request.key] = result;
    _cacheBytes += _bytes(result);
    for (final listener in request.listeners.toList()) {
      listener(result);
    }
    while (_cacheBytes > _maxCacheBytes && _cache.length > 1) {
      final old = _cache.remove(_cache.keys.first)!;
      _cacheBytes -= _bytes(old);
      old.image?.dispose(); // widgets draw their own clone
    }
  }

  static int _bytes(VideoThumbnail t) => t.image == null ? 0 : t.image!.width * t.image!.height * 4;

  static void _worker(SendPort ready) {
    final _ThumbnailDart load;
    try {
      load = DynamicLibrary.executable().lookupFunction<_ThumbnailNative, _ThumbnailDart>('ZevixVideoThumbnail');
    } catch (_) {
      ready.send(null);
      return;
    }
    final jobs = ReceivePort();
    ready.send(jobs.sendPort);
    jobs.listen((job) {
      final (path, size, reply) = job as (String, int, SendPort);
      reply.send(using((arena) {
        final capacity = size * size * 4;
        final pixels = arena<Uint8>(capacity);
        final ints = arena<Int32>(4);
        final duration = arena<Int64>();
        final ok = load(path.toNativeUtf16(allocator: arena), size, pixels, capacity, ints, ints + 1, duration,
            ints + 2, ints + 3);
        final w = ints[0], h = ints[1];
        return _RawThumbnail(
          ok == 1 ? TransferableTypedData.fromList([pixels.asTypedList(w * h * 4)]) : null,
          w,
          h,
          duration.value,
          ints[2],
          ints[3],
        );
      }));
    });
  }
}

class _Request {
  final String key;
  final String path;
  final int size;
  final listeners = <void Function(VideoThumbnail)>[];
  _Request(this.key, this.path, this.size);
}

class _RawThumbnail {
  final TransferableTypedData? pixels;
  final int imageWidth, imageHeight, durationMs, videoWidth, videoHeight;
  const _RawThumbnail(
      this.pixels, this.imageWidth, this.imageHeight, this.durationMs, this.videoWidth, this.videoHeight);
}

typedef _ThumbnailNative = Int32 Function(Pointer<Utf16>, Int32, Pointer<Uint8>, Int32, Pointer<Int32>,
    Pointer<Int32>, Pointer<Int64>, Pointer<Int32>, Pointer<Int32>);
typedef _ThumbnailDart = int Function(Pointer<Utf16>, int, Pointer<Uint8>, int, Pointer<Int32>, Pointer<Int32>,
    Pointer<Int64>, Pointer<Int32>, Pointer<Int32>);
