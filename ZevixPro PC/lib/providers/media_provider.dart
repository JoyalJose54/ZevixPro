import 'dart:async';
import 'package:flutter/widgets.dart';
import '../models/video_item.dart';
import '../models/folder_item.dart';
import '../services/playback_preferences.dart';
import '../services/library_cache.dart';
import '../services/library_watcher.dart';
import '../services/media_scanner_service.dart';
import '../services/trash_service.dart';

class MediaProvider extends ChangeNotifier {
  final PlaybackPreferences preferences;
  final TrashService trashService;
  final LibraryCache cache;
  late final MediaScannerService scanner;
  late final LibraryWatcher _watcher;
  late final AppLifecycleListener _lifecycle;

  List<VideoItem> _allVideos = [];
  List<FolderItem> _allFolders = [];
  bool _isLoading = false;
  String _searchQuery = "";
  int _sortOrder = 0; // 0: Date Desc, 1: Date Asc, 2: Name Asc, 3: Name Desc, 4: Size Desc

  MediaProvider({
    required this.preferences,
    required this.trashService,
    required this.cache,
  }) {
    scanner = MediaScannerService(preferences);
    _sortOrder = preferences.sortOrder;
    _watcher = LibraryWatcher(onChanges: _onFilesChanged, onMissedChanges: _rescanSoon);
    _lifecycle = AppLifecycleListener(onResume: () {
      if (_watcher.hasUnwatched) _rescanSoon(); // e.g. files on a USB drive
    });
    _start();
  }

  /// Shows the last known library straight away, then refreshes it from disk.
  Future<void> _start() async {
    _isLoading = true;
    final cached = await cache.load();
    if (cached.isNotEmpty) {
      _allVideos = cached;
      _allFolders = scanner.groupVideosByFolder(cached);
      notifyListeners();
    }
    await loadMedia(fresh: false);
  }

  int _scanId = 0;
  DateTime _lastScan = DateTime.fromMillisecondsSinceEpoch(0);
  Timer? _rescanTimer;
  Timer? _saveTimer;
  final List<LibraryChanges> _changesDuringScan = [];

  /// A file was added, removed, moved or renamed while the app is open.
  void _onFilesChanged(LibraryChanges changes) {
    if (_isLoading) {
      _changesDuringScan.add(changes); // the scan may have passed that folder already
      return;
    }
    if (!_applyChanges(changes)) return;
    notifyListeners();
    _saveTimer?.cancel();
    _saveTimer = Timer(const Duration(seconds: 1), () => cache.save(_allVideos));
  }

  bool _applyChanges(LibraryChanges changes) {
    final gone = {for (final path in changes.gone) path.toLowerCase()};
    final found = {for (final f in changes.found) f.path.toLowerCase(): scanner.videoFromFile(f)};

    // Gone itself, or inside a folder that is gone
    bool isGone(String path) {
      for (var at = path.length; at > 0; at = path.lastIndexOf('\\', at - 1)) {
        if (gone.contains(path.substring(0, at))) return true;
      }
      return false;
    }

    var changed = false;
    final videos = <VideoItem>[];
    for (final video in _allVideos) {
      final path = video.path.toLowerCase();
      final update = found.remove(path);
      if (update != null) {
        changed = changed || update.size != video.size || update.dateModified != video.dateModified;
        videos.add(update);
      } else if (gone.isNotEmpty && isGone(path)) {
        changed = true;
      } else {
        videos.add(video);
      }
    }
    if (!changed && found.isEmpty) return false;
    _allVideos = videos..addAll(found.values);
    _allFolders = scanner.groupVideosByFolder(_allVideos);
    return true;
  }

  void _rescanSoon() {
    if (_rescanTimer?.isActive ?? false) return;
    // At most one automatic scan every 15 s, however busy the disk is
    final wait = const Duration(seconds: 15) - DateTime.now().difference(_lastScan);
    _rescanTimer = Timer(wait > const Duration(seconds: 1) ? wait : const Duration(seconds: 1), loadMedia);
  }

  @override
  void dispose() {
    _rescanTimer?.cancel();
    _saveTimer?.cancel();
    _lifecycle.dispose();
    _watcher.stop();
    super.dispose();
  }

  List<VideoItem> get allVideos => _allVideos;
  List<FolderItem> get allFolders => _allFolders;
  bool get isLoading => _isLoading;
  String get searchQuery => _searchQuery;
  int get sortOrder => _sortOrder;

  List<VideoItem> get recentVideos {
    // Return videos that have a saved position, or top 8 most recent
    final withPos = _allVideos.where((v) => preferences.getSavedPosition(v.path) > 0).toList();
    if (withPos.isNotEmpty) {
      return withPos.take(10).toList();
    }
    return _allVideos.take(8).toList();
  }

  List<VideoItem> get filteredVideos {
    var list = List<VideoItem>.from(_allVideos);
    if (_searchQuery.trim().isNotEmpty) {
      final q = _searchQuery.trim().toLowerCase();
      list = list.where((v) => v.title.toLowerCase().contains(q) || v.displayName.toLowerCase().contains(q)).toList();
    }

    switch (_sortOrder) {
      case 0: // Date Descending (Newest first)
        list.sort((a, b) => b.dateModified.compareTo(a.dateModified));
        break;
      case 1: // Date Ascending (Oldest first)
        list.sort((a, b) => a.dateModified.compareTo(b.dateModified));
        break;
      case 2: // Name Ascending (A-Z)
        list.sort((a, b) => a.title.toLowerCase().compareTo(b.title.toLowerCase()));
        break;
      case 3: // Name Descending (Z-A)
        list.sort((a, b) => b.title.toLowerCase().compareTo(a.title.toLowerCase()));
        break;
      case 4: // Size Descending
        list.sort((a, b) => b.size.compareTo(a.size));
        break;
      default:
        list.sort((a, b) => b.dateModified.compareTo(a.dateModified));
    }
    return list;
  }

  List<VideoItem> getVideosInFolder(String folderPath) {
    final folder = folderPath.toLowerCase();
    return _allVideos.where((v) => v.folderPath.toLowerCase() == folder).toList()
      ..sort((a, b) => a.displayName.toLowerCase().compareTo(b.displayName.toLowerCase()));
  }

  Future<void> loadMedia({bool fresh = true}) async {
    final id = ++_scanId;
    _isLoading = true;
    _lastScan = DateTime.now();
    notifyListeners();

    try {
      // Follow changes first, so nothing that happens during the scan is missed
      await _watcher.watch([for (final d in await scanner.getDefaultSearchDirectories()) d.path]);
      final videos = await scanner.scanVideos(fresh: fresh);
      if (id != _scanId) return; // a newer scan is running
      _allVideos = videos;
      _changesDuringScan.forEach(_applyChanges);
      _allFolders = scanner.groupVideosByFolder(_allVideos);
      cache.save(_allVideos);
    } catch (_) {}
    if (id != _scanId) return;

    _changesDuringScan.clear();
    _isLoading = false;
    notifyListeners();
  }

  void setSearchQuery(String q) {
    _searchQuery = q;
    notifyListeners();
  }

  Future<void> setSortOrder(int order) async {
    _sortOrder = order;
    await preferences.setSortOrder(order);
    notifyListeners();
  }

  Future<bool> deleteVideo(VideoItem video) async {
    final success = await trashService.moveToTrash(video.path, isVideo: true);
    if (success) {
      _allVideos.removeWhere((v) => v.path == video.path);
      _allFolders = scanner.groupVideosByFolder(_allVideos);
      cache.save(_allVideos);
      notifyListeners();
    }
    return success;
  }

  Future<void> addWatchedFolder(String folderPath) async {
    await preferences.addWatchedFolder(folderPath);
    await loadMedia();
  }

  Future<void> removeWatchedFolder(String folderPath) async {
    await preferences.removeWatchedFolder(folderPath);
    await loadMedia();
  }
}

