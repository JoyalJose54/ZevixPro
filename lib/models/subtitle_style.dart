import 'package:flutter/material.dart';

/// Subtitle appearance shared by Settings → Subtitles and the in-player menu.
class SubtitleStyleOptions {
  /// Fonts that ship with Windows, so mpv can actually find them.
  static const List<String> fonts = ['Segoe UI', 'Arial', 'Verdana', 'Georgia'];
  static const String defaultFont = 'Segoe UI';

  /// Preset swatches (same order as the in-player menu). Any other colour
  /// can be picked with the brush button.
  static const List<Color> colors = [
    Color(0xFFFFFFFF), // White
    Color(0xFF93C5FD), // Light blue
    Color(0xFFFDE047), // Yellow
    Color(0xFF22C55E), // Green
  ];

  static const double minSize = 50.0;
  static const double maxSize = 200.0;
  static const double defaultSize = 100.0;
  static const double defaultPosition = 100.0;

  /// Pastel mode: blend the chosen colour 45% toward white.
  static Color pastel(Color c) => Color.lerp(c, const Color(0xFFFFFFFF), 0.45)!;

  static String normalizeFont(String? font) => fonts.contains(font) ? font! : defaultFont;
}
