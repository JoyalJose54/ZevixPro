import 'package:flutter/material.dart';

/// Every button that can appear in the desktop player's bottom control bar.
/// The user can show, hide and reorder these from Settings → Player Controls.
enum PlayerControl {
  playPause,
  previous,
  rewind,
  forward,
  next,
  volume,
  time,
  endTime,
  subtitles,
  audioTrack,
  speed,
  aspectRatio,
  screenshot,
  sleepTimer,
  pip,
  settings,
  fullscreen,
}

extension PlayerControlInfo on PlayerControl {
  String get label {
    switch (this) {
      case PlayerControl.playPause:
        return "Play / Pause";
      case PlayerControl.previous:
        return "Previous video";
      case PlayerControl.rewind:
        return "Rewind";
      case PlayerControl.forward:
        return "Forward";
      case PlayerControl.next:
        return "Next video";
      case PlayerControl.volume:
        return "Volume";
      case PlayerControl.time:
        return "Time";
      case PlayerControl.endTime:
        return "Ends at";
      case PlayerControl.subtitles:
        return "Subtitles";
      case PlayerControl.audioTrack:
        return "Audio track";
      case PlayerControl.speed:
        return "Speed";
      case PlayerControl.aspectRatio:
        return "Aspect ratio";
      case PlayerControl.screenshot:
        return "Screenshot";
      case PlayerControl.sleepTimer:
        return "Sleep timer";
      case PlayerControl.pip:
        return "Picture in picture";
      case PlayerControl.settings:
        return "Settings";
      case PlayerControl.fullscreen:
        return "Fullscreen";
    }
  }

  IconData get icon {
    switch (this) {
      case PlayerControl.playPause:
        return Icons.play_arrow;
      case PlayerControl.previous:
        return Icons.skip_previous;
      case PlayerControl.rewind:
        return Icons.replay_10;
      case PlayerControl.forward:
        return Icons.forward_10;
      case PlayerControl.next:
        return Icons.skip_next;
      case PlayerControl.volume:
        return Icons.volume_up;
      case PlayerControl.time:
        return Icons.access_time;
      case PlayerControl.endTime:
        return Icons.schedule;
      case PlayerControl.subtitles:
        return Icons.subtitles_outlined;
      case PlayerControl.audioTrack:
        return Icons.audiotrack_outlined;
      case PlayerControl.speed:
        return Icons.speed;
      case PlayerControl.aspectRatio:
        return Icons.aspect_ratio;
      case PlayerControl.screenshot:
        return Icons.camera_alt_outlined;
      case PlayerControl.sleepTimer:
        return Icons.bedtime_outlined;
      case PlayerControl.pip:
        return Icons.picture_in_picture_alt;
      case PlayerControl.settings:
        return Icons.settings;
      case PlayerControl.fullscreen:
        return Icons.fullscreen;
    }
  }

  /// Play/Pause and Settings can't be removed, otherwise the player
  /// could end up with no way to pause or reach its options.
  bool get isRequired => this == PlayerControl.playPause || this == PlayerControl.settings;
}

class PlayerControlLayout {
  final List<PlayerControl> left;
  final List<PlayerControl> right;

  const PlayerControlLayout({required this.left, required this.right});

  static const PlayerControlLayout defaults = PlayerControlLayout(
    left: [
      PlayerControl.playPause,
      PlayerControl.rewind,
      PlayerControl.forward,
      PlayerControl.volume,
      PlayerControl.time,
      PlayerControl.endTime,
    ],
    right: [
      PlayerControl.pip,
      PlayerControl.subtitles,
      PlayerControl.settings,
      PlayerControl.fullscreen,
    ],
  );

  /// Controls not currently on the bar.
  List<PlayerControl> get hidden =>
      PlayerControl.values.where((c) => !left.contains(c) && !right.contains(c)).toList();

  static List<PlayerControl> parse(List<String>? names) {
    if (names == null) return const [];
    final seen = <PlayerControl>{};
    for (final n in names) {
      for (final c in PlayerControl.values) {
        if (c.name == n) seen.add(c);
      }
    }
    return seen.toList();
  }

  /// Ensures required controls are present and nothing is duplicated.
  PlayerControlLayout normalized() {
    final l = <PlayerControl>[...left];
    final r = <PlayerControl>[...right.where((c) => !l.contains(c))];
    if (!l.contains(PlayerControl.playPause) && !r.contains(PlayerControl.playPause)) {
      l.insert(0, PlayerControl.playPause);
    }
    if (!l.contains(PlayerControl.settings) && !r.contains(PlayerControl.settings)) {
      r.add(PlayerControl.settings);
    }
    return PlayerControlLayout(left: l, right: r);
  }
}
