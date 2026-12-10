import 'package:flutter/material.dart';
import '../../models/player_control.dart';
import '../../services/playback_preferences.dart';
import '../../theme/app_theme.dart';
import '../widgets/window_title_bar.dart';

/// Settings → Player Controls → Customize.
/// Shows a live preview of the player's bottom bar and lets the user
/// reorder, remove and add buttons on the left and right side.
class PlayerControlsSettingsScreen extends StatefulWidget {
  final PlaybackPreferences preferences;

  const PlayerControlsSettingsScreen({super.key, required this.preferences});

  @override
  State<PlayerControlsSettingsScreen> createState() => _PlayerControlsSettingsScreenState();
}

class _PlayerControlsSettingsScreenState extends State<PlayerControlsSettingsScreen> {
  late List<PlayerControl> _left;
  late List<PlayerControl> _right;

  @override
  void initState() {
    super.initState();
    final layout = widget.preferences.controlLayout;
    _left = [...layout.left];
    _right = [...layout.right];
  }

  List<PlayerControl> get _hidden =>
      PlayerControl.values.where((c) => !_left.contains(c) && !_right.contains(c)).toList();

  Future<void> _save() async {
    await widget.preferences.setControlLayout(PlayerControlLayout(left: _left, right: _right));
  }

  void _update(VoidCallback change) {
    setState(change);
    _save();
  }

  Future<void> _reset() async {
    await widget.preferences.resetControlLayout();
    setState(() {
      _left = [...PlayerControlLayout.defaults.left];
      _right = [...PlayerControlLayout.defaults.right];
    });
  }

  void _remove(PlayerControl c) {
    if (c.isRequired) return;
    _update(() {
      _left.remove(c);
      _right.remove(c);
    });
  }

  void _moveToOtherSide(PlayerControl c) {
    _update(() {
      if (_left.remove(c)) {
        _right.insert(0, c);
      } else if (_right.remove(c)) {
        _left.add(c);
      }
    });
  }

  void _add(PlayerControl c, {required bool toLeft}) {
    _update(() => toLeft ? _left.add(c) : _right.insert(0, c));
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      backgroundColor: AppTheme.bgMain,
      body: Column(
        children: [
          const WindowTitleBar(title: "Zevix Pro"),
          Expanded(
            child: ListView(
              padding: const EdgeInsets.fromLTRB(24, 16, 24, 32),
              children: [
                Row(
                  children: [
                    IconButton(
                      icon: const Icon(Icons.arrow_back, color: Colors.white),
                      tooltip: "Back",
                      onPressed: () => Navigator.of(context).pop(),
                    ),
                    const SizedBox(width: 6),
                    const Icon(Icons.tune, color: AppTheme.accentColor, size: 22),
                    const SizedBox(width: 10),
                    const Text(
                      "Player Controls",
                      style: TextStyle(color: Colors.white, fontSize: 22, fontWeight: FontWeight.bold),
                    ),
                  ],
                ),
                const SizedBox(height: 16),

                // Live preview card
                _card(
                  title: "Your player",
                  trailing: TextButton.icon(
                    icon: const Icon(Icons.restart_alt, size: 16),
                    label: const Text("Reset"),
                    style: TextButton.styleFrom(foregroundColor: AppTheme.textSecondary),
                    onPressed: _reset,
                  ),
                  child: _buildPreview(),
                ),
                const SizedBox(height: 20),

                LayoutBuilder(builder: (context, constraints) {
                  final wide = constraints.maxWidth > 760;
                  final leftCard = _card(
                    title: "Left side",
                    subtitle: "Drag to reorder",
                    child: _buildReorderList(_left, isLeft: true),
                  );
                  final rightCard = _card(
                    title: "Right side",
                    subtitle: "Drag to reorder",
                    child: _buildReorderList(_right, isLeft: false),
                  );
                  if (!wide) {
                    return Column(children: [leftCard, const SizedBox(height: 20), rightCard]);
                  }
                  return Row(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Expanded(child: leftCard),
                      const SizedBox(width: 20),
                      Expanded(child: rightCard),
                    ],
                  );
                }),
                const SizedBox(height: 20),

                _card(
                  title: "Available actions",
                  subtitle: "Buttons not on your player. Click one to add it.",
                  child: _hidden.isEmpty
                      ? const Padding(
                          padding: EdgeInsets.symmetric(vertical: 8),
                          child: Text("All controls are on the player.",
                              style: TextStyle(color: AppTheme.textMuted, fontSize: 12)),
                        )
                      : Wrap(
                          spacing: 8,
                          runSpacing: 8,
                          children: [for (final c in _hidden) _availableChip(c)],
                        ),
                ),
              ],
            ),
          ),
        ],
      ),
    );
  }

  Widget _card({required String title, String? subtitle, Widget? trailing, required Widget child}) {
    return Container(
      padding: const EdgeInsets.all(18),
      decoration: BoxDecoration(
        color: AppTheme.bgCard,
        borderRadius: BorderRadius.circular(16),
        border: Border.all(color: AppTheme.dividerLine),
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Row(
            children: [
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(title, style: const TextStyle(color: Colors.white, fontSize: 15, fontWeight: FontWeight.w600)),
                    if (subtitle != null) ...[
                      const SizedBox(height: 2),
                      Text(subtitle, style: const TextStyle(color: AppTheme.textSecondary, fontSize: 12)),
                    ],
                  ],
                ),
              ),
              ?trailing,
            ],
          ),
          const SizedBox(height: 14),
          child,
        ],
      ),
    );
  }

  // A mock of the player's bottom bar, built from the current layout.
  Widget _buildPreview() {
    return AspectRatio(
      aspectRatio: 16 / 6,
      child: ClipRRect(
        borderRadius: BorderRadius.circular(12),
        child: Container(
          decoration: const BoxDecoration(
            gradient: LinearGradient(
              begin: Alignment.topLeft,
              end: Alignment.bottomRight,
              colors: [Color(0xFF1B2A1B), Color(0xFF0A0A0A), Color(0xFF16213A)],
            ),
          ),
          child: Stack(
            children: [
              const Positioned(
                top: 10,
                left: 12,
                child: Icon(Icons.arrow_back, color: Colors.white70, size: 18),
              ),
              const Positioned(
                top: 12,
                left: 0,
                right: 0,
                child: Center(child: Text("Title", style: TextStyle(color: Colors.white70, fontSize: 12))),
              ),
              const Center(child: Icon(Icons.play_circle_outline, color: Colors.white24, size: 56)),
              Positioned(
                left: 0,
                right: 0,
                bottom: 0,
                child: Container(
                  padding: const EdgeInsets.fromLTRB(12, 24, 12, 8),
                  decoration: const BoxDecoration(
                    gradient: LinearGradient(
                      begin: Alignment.bottomCenter,
                      end: Alignment.topCenter,
                      colors: [Colors.black87, Colors.transparent],
                    ),
                  ),
                  child: Column(
                    mainAxisSize: MainAxisSize.min,
                    children: [
                      LayoutBuilder(builder: (context, c) {
                        return Stack(children: [
                          Container(height: 3, color: const Color(0xFF333333)),
                          Container(height: 3, width: c.maxWidth * 0.35, color: AppTheme.accentColor),
                        ]);
                      }),
                      const SizedBox(height: 6),
                      Row(
                        children: [
                          for (final c in _left) ..._previewItem(c),
                          const Spacer(),
                          for (final c in _right) ..._previewItem(c),
                        ],
                      ),
                    ],
                  ),
                ),
              ),
            ],
          ),
        ),
      ),
    );
  }

  List<Widget> _previewItem(PlayerControl c) {
    final seek = widget.preferences.seekSeconds;
    Widget icon(IconData d) => Padding(
          padding: const EdgeInsets.symmetric(horizontal: 6),
          child: Tooltip(message: c.label, child: Icon(d, color: Colors.white, size: 18)),
        );
    switch (c) {
      case PlayerControl.rewind:
        return [icon(seek == 5 ? Icons.replay_5 : seek == 30 ? Icons.replay_30 : Icons.replay_10)];
      case PlayerControl.forward:
        return [icon(seek == 5 ? Icons.forward_5 : seek == 30 ? Icons.forward_30 : Icons.forward_10)];
      case PlayerControl.volume:
        return [
          icon(Icons.volume_up),
          Container(width: 40, height: 3, color: AppTheme.accentColor),
          const SizedBox(width: 4),
        ];
      case PlayerControl.time:
        return const [
          Padding(
            padding: EdgeInsets.symmetric(horizontal: 6),
            child: Text("12:04 / 48:20", style: TextStyle(color: Colors.white, fontSize: 11)),
          ),
        ];
      case PlayerControl.endTime:
        return [
          Container(
            margin: const EdgeInsets.symmetric(horizontal: 4),
            padding: const EdgeInsets.symmetric(horizontal: 6, vertical: 2),
            decoration: BoxDecoration(
              color: Colors.white.withValues(alpha: 0.08),
              borderRadius: BorderRadius.circular(10),
            ),
            child: const Text("Ends at 9:41 PM", style: TextStyle(color: Colors.white70, fontSize: 9)),
          ),
        ];
      default:
        return [icon(c.icon)];
    }
  }

  Widget _buildReorderList(List<PlayerControl> list, {required bool isLeft}) {
    if (list.isEmpty) {
      return const Padding(
        padding: EdgeInsets.symmetric(vertical: 8),
        child: Text("No buttons on this side.", style: TextStyle(color: AppTheme.textMuted, fontSize: 12)),
      );
    }
    return ReorderableListView(
      shrinkWrap: true,
      physics: const NeverScrollableScrollPhysics(),
      buildDefaultDragHandles: false,
      onReorderItem: (oldIndex, newIndex) {
        _update(() {
          final item = list.removeAt(oldIndex);
          list.insert(newIndex, item);
        });
      },
      children: [
        for (var i = 0; i < list.length; i++)
          Container(
            key: ValueKey(list[i]),
            margin: const EdgeInsets.only(bottom: 6),
            decoration: BoxDecoration(
              color: AppTheme.bgPopup,
              borderRadius: BorderRadius.circular(10),
            ),
            child: ListTile(
              dense: true,
              leading: ReorderableDragStartListener(
                index: i,
                child: const MouseRegion(
                  cursor: SystemMouseCursors.grab,
                  child: Icon(Icons.drag_indicator, color: AppTheme.textMuted, size: 20),
                ),
              ),
              title: Row(
                children: [
                  Icon(list[i].icon, color: Colors.white, size: 18),
                  const SizedBox(width: 10),
                  Text(list[i].label, style: const TextStyle(color: Colors.white, fontSize: 13)),
                  if (list[i].isRequired) ...[
                    const SizedBox(width: 8),
                    const Text("Required", style: TextStyle(color: AppTheme.textMuted, fontSize: 10)),
                  ],
                ],
              ),
              trailing: Row(
                mainAxisSize: MainAxisSize.min,
                children: [
                  IconButton(
                    icon: Icon(isLeft ? Icons.east : Icons.west, size: 16, color: AppTheme.textSecondary),
                    tooltip: isLeft ? "Move to right side" : "Move to left side",
                    onPressed: () => _moveToOtherSide(list[i]),
                  ),
                  IconButton(
                    icon: Icon(
                      Icons.close,
                      size: 16,
                      color: list[i].isRequired ? Colors.white12 : AppTheme.textSecondary,
                    ),
                    tooltip: list[i].isRequired ? "This button can't be removed" : "Remove from player",
                    onPressed: list[i].isRequired ? null : () => _remove(list[i]),
                  ),
                ],
              ),
            ),
          ),
      ],
    );
  }

  Widget _availableChip(PlayerControl c) {
    return PopupMenuButton<bool>(
      tooltip: "Add ${c.label}",
      color: AppTheme.bgPopup,
      onSelected: (toLeft) => _add(c, toLeft: toLeft),
      itemBuilder: (_) => const [
        PopupMenuItem(value: true, child: Text("Add to left side")),
        PopupMenuItem(value: false, child: Text("Add to right side")),
      ],
      child: Container(
        padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 8),
        decoration: BoxDecoration(
          color: AppTheme.bgPopup,
          borderRadius: BorderRadius.circular(20),
          border: Border.all(color: AppTheme.dividerLine),
        ),
        child: Row(
          mainAxisSize: MainAxisSize.min,
          children: [
            Icon(c.icon, color: Colors.white, size: 16),
            const SizedBox(width: 6),
            Text(c.label, style: const TextStyle(color: Colors.white, fontSize: 12)),
            const SizedBox(width: 4),
            const Icon(Icons.add, color: AppTheme.accentColor, size: 14),
          ],
        ),
      ),
    );
  }
}
