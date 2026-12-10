import 'package:flutter/material.dart';

/// Subtitle appearance shared by Settings → Subtitles and the in-player menu.
class SubtitleStyleOptions {
  /// Fonts that ship with Windows, so mpv can actually find them.
  static const List<String> fonts = ['Segoe UI', 'Arial', 'Verdana', 'Georgia'];
  static const String defaultFont = 'Segoe UI';

  static const List<Color> colors = [
    Color(0xFFFFFFFF), // White
    Color(0xFFFDE047), // Yellow
    Color(0xFF93C5FD), // Light blue
    Color(0xFF86EFAC), // Light green
    Color(0xFFFF80DF), // Pink
  ];

  static const double minSize = 50.0;
  static const double maxSize = 200.0;
  static const double defaultSize = 100.0;
  static const double defaultPosition = 100.0;

  static String normalizeFont(String? font) => fonts.contains(font) ? font! : defaultFont;
}
