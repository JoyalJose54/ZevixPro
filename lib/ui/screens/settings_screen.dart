import 'package:flutter/material.dart';
import 'package:file_picker/file_picker.dart';
import 'package:provider/provider.dart';
import '../../providers/media_provider.dart';
import '../../services/playback_preferences.dart';
import '../../theme/app_theme.dart';
import '../widgets/equalizer_dialog.dart';
import 'player_controls_settings_screen.dart';
import '../../models/subtitle_style.dart';

class SettingsScreen extends StatefulWidget {
  const SettingsScreen({super.key});

  @override
  State<SettingsScreen> createState() => _SettingsScreenState();
}

class _SettingsScreenState extends State<SettingsScreen> {
  late PlaybackPreferences _prefs;

  @override
  void initState() {
    super.initState();
    _prefs = context.read<MediaProvider>().preferences;
  }

  Future<void> _pickFolder() async {
    final selectedDir = await FilePicker.getDirectoryPath();
    if (selectedDir != null) {
      final media = context.read<MediaProvider>();
      await media.addWatchedFolder(selectedDir);
      setState(() {});
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          SnackBar(content: Text("Added '$selectedDir' to library"), backgroundColor: AppTheme.bgCard),
        );
      }
    }
  }

  @override
  Widget build(BuildContext context) {
    final media = context.watch<MediaProvider>();

    return ListView(
      padding: const EdgeInsets.all(24),
      children: [
        // Playback Engine Section
        const Text(
          "CINEMA PLAYBACK ENGINE",
          style: TextStyle(color: AppTheme.accentColor, fontSize: 12, fontWeight: FontWeight.bold, letterSpacing: 1),
        ),
        const SizedBox(height: 12),

        Container(
          decoration: BoxDecoration(
            color: AppTheme.bgCard,
            borderRadius: BorderRadius.circular(12),
            border: Border.all(color: AppTheme.dividerLine),
          ),
          child: Column(
            children: [
              ListTile(
                leading: const Icon(Icons.bolt, color: AppTheme.accentColor),
                title: const Text("Hardware Video Acceleration", style: TextStyle(color: Colors.white)),
                subtitle: const Text(
                  "Direct3D11 (GPU Decode) — Uses your PC's GPU for stutter-free 4K/HDR 60fps playback",
                  style: TextStyle(color: AppTheme.textSecondary, fontSize: 12),
                ),
                trailing: Container(
                  padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 4),
                  decoration: BoxDecoration(
                    color: AppTheme.accentColor.withValues(alpha: 0.2),
                    borderRadius: BorderRadius.circular(6),
                    border: Border.all(color: AppTheme.accentColor),
                  ),
                  child: const Text("D3D11 Active", style: TextStyle(color: AppTheme.accentColor, fontSize: 11, fontWeight: FontWeight.bold)),
                ),
              ),
              const Divider(),
              SwitchListTile(
                secondary: const Icon(Icons.history, color: Colors.white70),
                title: const Text("Resume Playback", style: TextStyle(color: Colors.white)),
                subtitle: const Text("Resume video from where you stopped", style: TextStyle(color: AppTheme.textSecondary, fontSize: 12)),
                activeColor: AppTheme.accentColor,
                value: _prefs.resumePlayback,
                onChanged: (val) {
                  setState(() => _prefs.setResumePlayback(val));
                },
              ),
              const Divider(),
              SwitchListTile(
                secondary: const Icon(Icons.skip_next, color: Colors.white70),
                title: const Text("Auto-Play Next Video", style: TextStyle(color: Colors.white)),
                subtitle: const Text("Automatically play the next media file in queue", style: TextStyle(color: AppTheme.textSecondary, fontSize: 12)),
                activeColor: AppTheme.accentColor,
                value: _prefs.autoPlayNext,
                onChanged: (val) {
                  setState(() => _prefs.setAutoPlayNext(val));
                },
              ),
              const Divider(),
              SwitchListTile(
                secondary: const Icon(Icons.closed_caption_outlined, color: Colors.white70),
                title: const Text("Auto Subtitles", style: TextStyle(color: Colors.white)),
                subtitle: const Text(
                    "Automatically load a subtitle file with the same name as the video (e.g. Movie.srt or Movie.en.srt)",
                    style: TextStyle(color: AppTheme.textSecondary, fontSize: 12)),
                activeThumbColor: AppTheme.accentColor,
                value: _prefs.autoSubtitles,
                onChanged: (val) async {
                  await _prefs.setAutoSubtitles(val);
                  setState(() {});
                },
              ),
              const Divider(),
              ListTile(
                leading: const Icon(Icons.tune, color: Colors.white70),
                title: const Text("Player Controls", style: TextStyle(color: Colors.white)),
                subtitle: const Text("Rearrange the player's buttons, or take the ones you don't use off it",
                    style: TextStyle(color: AppTheme.textSecondary, fontSize: 12)),
                trailing: OutlinedButton.icon(
                  icon: const Icon(Icons.chevron_right, size: 18),
                  label: const Text("Customize"),
                  style: OutlinedButton.styleFrom(
                    foregroundColor: Colors.white,
                    side: const BorderSide(color: AppTheme.dividerLine),
                    shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(20)),
                  ),
                  onPressed: () {
                    Navigator.of(context).push(MaterialPageRoute(
                      builder: (_) => PlayerControlsSettingsScreen(preferences: _prefs),
                    ));
                  },
                ),
              ),
              const Divider(),
              ListTile(
                leading: const Icon(Icons.fast_forward_outlined, color: Colors.white70),
                title: const Text("Seek Time", style: TextStyle(color: Colors.white)),
                subtitle: const Text("How far the rewind/forward buttons and arrow keys skip (Shift doubles it)",
                    style: TextStyle(color: AppTheme.textSecondary, fontSize: 12)),
                trailing: DropdownButton<int>(
                  value: _prefs.seekSeconds,
                  dropdownColor: AppTheme.bgPopup,
                  underline: const SizedBox.shrink(),
                  borderRadius: BorderRadius.circular(12),
                  items: [
                    for (final s in PlaybackPreferences.seekOptions)
                      DropdownMenuItem(value: s, child: Text("$s seconds", style: const TextStyle(color: Colors.white))),
                  ],
                  onChanged: (val) async {
                    if (val == null) return;
                    await _prefs.setSeekSeconds(val);
                    setState(() {});
                  },
                ),
              ),
            ],
          ),
        ),

        const SizedBox(height: 28),

        // Subtitles Section
        Row(
          mainAxisAlignment: MainAxisAlignment.spaceBetween,
          children: [
            const Text(
              "SUBTITLES",
              style: TextStyle(color: AppTheme.accentColor, fontSize: 12, fontWeight: FontWeight.bold, letterSpacing: 1),
            ),
            TextButton.icon(
              icon: const Icon(Icons.restart_alt, size: 16),
              label: const Text("Reset"),
              style: TextButton.styleFrom(foregroundColor: AppTheme.textSecondary),
              onPressed: () async {
                await _prefs.resetSubtitleStyle();
                setState(() {});
              },
            ),
          ],
        ),
        const SizedBox(height: 8),
        _buildSubtitleSettings(),

        const SizedBox(height: 28),

        // Audio & Visual Section
        const Text(
          "AUDIO & EQUALIZER",
          style: TextStyle(color: AppTheme.accentColor, fontSize: 12, fontWeight: FontWeight.bold, letterSpacing: 1),
        ),
        const SizedBox(height: 12),

        Container(
          decoration: BoxDecoration(
            color: AppTheme.bgCard,
            borderRadius: BorderRadius.circular(12),
            border: Border.all(color: AppTheme.dividerLine),
          ),
          child: ListTile(
            leading: const Icon(Icons.equalizer, color: AppTheme.accentColor),
            title: const Text("Audio Equalizer & Sound FX", style: TextStyle(color: Colors.white)),
            subtitle: const Text("10-Band EQ presets, Bass Boost, and 3D Virtualizer", style: TextStyle(color: AppTheme.textSecondary, fontSize: 12)),
            trailing: const Icon(Icons.chevron_right, color: Colors.white70),
            onTap: () {
              showDialog(
                context: context,
                builder: (_) => EqualizerDialog(preferences: _prefs),
              );
            },
          ),
        ),

        const SizedBox(height: 28),

        // Watched Folders Library Section
        Row(
          mainAxisAlignment: MainAxisAlignment.spaceBetween,
          children: [
            const Text(
              "LIBRARY WATCHED FOLDERS",
              style: TextStyle(color: AppTheme.accentColor, fontSize: 12, fontWeight: FontWeight.bold, letterSpacing: 1),
            ),
            TextButton.icon(
              icon: const Icon(Icons.add, size: 18),
              label: const Text("Add Folder / Drive"),
              style: TextButton.styleFrom(foregroundColor: AppTheme.accentColor),
              onPressed: _pickFolder,
            ),
          ],
        ),
        const SizedBox(height: 8),

        Container(
          decoration: BoxDecoration(
            color: AppTheme.bgCard,
            borderRadius: BorderRadius.circular(12),
            border: Border.all(color: AppTheme.dividerLine),
          ),
          child: Column(
            children: [
              SwitchListTile(
                secondary: const Icon(Icons.storage, color: Colors.white70),
                title: const Text("Scan all drives", style: TextStyle(color: Colors.white)),
                subtitle: Text(
                  _prefs.scanAllDrives
                      ? "Finds videos and music anywhere on this PC (skips Windows and program folders)"
                      : "Only Videos, Downloads, Music and Desktop",
                  style: const TextStyle(color: AppTheme.textSecondary, fontSize: 12),
                ),
                value: _prefs.scanAllDrives,
                activeColor: AppTheme.accentColor,
                onChanged: (v) async {
                  await _prefs.setScanAllDrives(v);
                  setState(() {});
                  await media.loadMedia();
                },
              ),
              if (_prefs.watchedFolders.isNotEmpty) const Divider(),
              ..._prefs.watchedFolders.map((fPath) {
                return ListTile(
                  leading: const Icon(Icons.folder, color: AppTheme.accentColor),
                  title: Text(fPath, style: const TextStyle(color: Colors.white, fontSize: 13)),
                  trailing: IconButton(
                    icon: const Icon(Icons.remove_circle_outline, color: Colors.redAccent, size: 20),
                    tooltip: "Remove folder",
                    onPressed: () async {
                      await media.removeWatchedFolder(fPath);
                      setState(() {});
                    },
                  ),
                );
              }),
            ],
          ),
        ),

        const SizedBox(height: 36),

        // About Zevix Pro for Windows
        Center(
          child: Column(
            children: [
              Image.asset('assets/logo.png', width: 48, height: 48, errorBuilder: (_, __, ___) => const Icon(Icons.play_circle_fill, color: AppTheme.accentColor, size: 48)),
              const SizedBox(height: 10),
              const Text("Zevix Pro for Windows", style: TextStyle(color: Colors.white, fontSize: 15, fontWeight: FontWeight.bold)),
              const SizedBox(height: 4),
              const Text("Version 1.0.0 • Direct3D11 Accelerated • MPV Engine", style: TextStyle(color: AppTheme.textMuted, fontSize: 12)),
            ],
          ),
        ),
      ],
    );
  }

  Widget _buildSubtitleSettings() {
    final font = _prefs.subtitleFont;
    final size = _prefs.subtitleSize;
    final color = _prefs.subtitleColor;
    final background = _prefs.subtitleBackground;
    final native = _prefs.nativeSubtitles;
    final pastel = _prefs.pastelSubtitles;
    final shownColor = pastel ? SubtitleStyleOptions.pastel(color) : color;

    Widget row({required IconData icon, required String title, required String subtitle, required Widget control}) {
      return Padding(
        padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 10),
        child: Row(
          children: [
            Icon(icon, color: Colors.white70, size: 22),
            const SizedBox(width: 16),
            Expanded(
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Text(title, style: const TextStyle(color: Colors.white, fontSize: 15)),
                  const SizedBox(height: 2),
                  Text(subtitle, style: const TextStyle(color: AppTheme.textSecondary, fontSize: 12)),
                ],
              ),
            ),
            const SizedBox(width: 16),
            control,
          ],
        ),
      );
    }

    return Container(
      decoration: BoxDecoration(
        color: AppTheme.bgCard,
        borderRadius: BorderRadius.circular(12),
        border: Border.all(color: AppTheme.dividerLine),
      ),
      child: Column(
        children: [
          // Live preview
          Container(
            height: 120,
            margin: const EdgeInsets.all(12),
            decoration: BoxDecoration(
              borderRadius: BorderRadius.circular(10),
              gradient: const LinearGradient(
                begin: Alignment.topLeft,
                end: Alignment.bottomRight,
                colors: [Color(0xFF1B2A1B), Color(0xFF0A0A0A), Color(0xFF16213A)],
              ),
            ),
            alignment: Alignment.bottomCenter,
            padding: const EdgeInsets.only(bottom: 16),
            child: Container(
              padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 3),
              decoration: BoxDecoration(
                color: background && !native ? const Color(0xB0000000) : Colors.transparent,
                borderRadius: BorderRadius.circular(4),
              ),
              child: Text(
                "This is how your subtitles will look.",
                style: TextStyle(
                  fontFamily: native ? null : font,
                  fontSize: native ? 18 : 18 * size / 100,
                  color: native ? Colors.white : shownColor,
                  shadows: background && !native
                      ? null
                      : const [Shadow(color: Colors.black, blurRadius: 3, offset: Offset(1, 1))],
                ),
              ),
            ),
          ),
          const Divider(),
          row(
            icon: Icons.auto_awesome_outlined,
            title: "Use Native Subtitles",
            subtitle: "Keep the subtitle file's own styling (ASS/SSA). Turns off the options below.",
            control: Switch(
              value: native,
              activeThumbColor: AppTheme.accentColor,
              onChanged: (v) async {
                await _prefs.setNativeSubtitles(v);
                setState(() {});
              },
            ),
          ),
          const Divider(),
          IgnorePointer(
            ignoring: native,
            child: Opacity(
              opacity: native ? 0.35 : 1.0,
              child: Column(children: [
          row(
            icon: Icons.font_download_outlined,
            title: "Font",
            subtitle: "Choose your preferred subtitle font",
            control: Wrap(
              spacing: 6,
              children: [
                for (final f in SubtitleStyleOptions.fonts)
                  ChoiceChip(
                    label: Text(f, style: TextStyle(fontFamily: f, fontSize: 12)),
                    selected: f == font,
                    selectedColor: AppTheme.accentColor.withValues(alpha: 0.2),
                    side: BorderSide(color: f == font ? AppTheme.accentColor : AppTheme.dividerLine),
                    showCheckmark: false,
                    onSelected: (_) async {
                      await _prefs.setSubtitleFont(f);
                      setState(() {});
                    },
                  ),
              ],
            ),
          ),
          const Divider(),
          row(
            icon: Icons.format_size,
            title: "Text Size",
            subtitle: "Adjust subtitle size for your display",
            control: SizedBox(
              width: 260,
              child: Row(
                children: [
                  Expanded(
                    child: Slider(
                      value: size,
                      min: SubtitleStyleOptions.minSize,
                      max: SubtitleStyleOptions.maxSize,
                      divisions: 15,
                      activeColor: AppTheme.accentColor,
                      inactiveColor: Colors.white24,
                      onChanged: (v) => setState(() => _prefs.setSubtitleSize(v)),
                    ),
                  ),
                  SizedBox(
                    width: 44,
                    child: Text("${size.round()}%",
                        textAlign: TextAlign.right,
                        style: const TextStyle(color: Colors.white70, fontSize: 13, fontWeight: FontWeight.bold)),
                  ),
                ],
              ),
            ),
          ),
          const Divider(),
          row(
            icon: Icons.palette_outlined,
            title: "Text Color",
            subtitle: "Pick a high-contrast subtitle color",
            control: Row(
              mainAxisSize: MainAxisSize.min,
              children: [
                for (final c in SubtitleStyleOptions.colors)
                  Padding(
                    padding: const EdgeInsets.only(left: 8),
                    child: InkWell(
                      customBorder: const CircleBorder(),
                      onTap: () async {
                        await _prefs.setSubtitleColor(c);
                        setState(() {});
                      },
                      child: Container(
                        width: 28,
                        height: 28,
                        decoration: BoxDecoration(
                          color: c,
                          shape: BoxShape.circle,
                          border: Border.all(
                            color: c.toARGB32() == color.toARGB32() ? AppTheme.accentColor : Colors.white24,
                            width: c.toARGB32() == color.toARGB32() ? 2.5 : 1,
                          ),
                        ),
                        child: c.toARGB32() == color.toARGB32()
                            ? const Icon(Icons.check, color: Colors.black, size: 16)
                            : null,
                      ),
                    ),
                  ),
              ],
            ),
          ),
          const Divider(),
          row(
            icon: Icons.subtitles_outlined,
            title: "Background",
            subtitle: "Dark box behind the text for better readability",
            control: Switch(
              value: background,
              activeThumbColor: AppTheme.accentColor,
              onChanged: (v) async {
                await _prefs.setSubtitleBackground(v);
                setState(() {});
              },
            ),
          ),
          const Divider(),
          row(
            icon: Icons.gradient_outlined,
            title: "Pastel Mode",
            subtitle: "Soften the text color into a gentler pastel tone",
            control: Switch(
              value: pastel,
              activeThumbColor: AppTheme.accentColor,
              onChanged: (v) async {
                await _prefs.setPastelSubtitles(v);
                setState(() {});
              },
            ),
          ),
              ]),
            ),
          ),
        ],
      ),
    );
  }
}
