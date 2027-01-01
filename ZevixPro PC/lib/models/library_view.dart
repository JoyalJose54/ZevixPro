import 'package:flutter/material.dart';

/// How the videos in a folder are laid out. The index is saved, so keep the order.
enum LibraryView {
  list('List', Icons.view_list_rounded, 0),
  small('Small icons', Icons.view_comfy_rounded, 150),
  medium('Medium icons', Icons.grid_view_rounded, 220),
  large('Large icons', Icons.crop_landscape_rounded, 340);

  final String label;
  final IconData icon;

  /// Widest a grid tile can get.
  final double tileWidth;

  const LibraryView(this.label, this.icon, this.tileWidth);
}
