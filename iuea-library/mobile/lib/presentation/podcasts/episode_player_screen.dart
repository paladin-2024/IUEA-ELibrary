import 'package:flutter/material.dart';
import 'package:iuea_library/core/constants/app_icons.dart';
import 'package:provider/provider.dart';
import '../../core/constants/app_colors.dart';
import '../../core/constants/app_text_styles.dart';
import '../../data/models/podcast_model.dart';
import '../../providers/podcast_provider.dart';
import 'podcasts_home_screen.dart' show ShowCover;

const _speeds = [0.75, 1.0, 1.25, 1.5, 2.0];

/// Plays [episode] (or carries on if it already is) and opens the player.
void openEpisode(BuildContext context, PodcastModel show, EpisodeModel episode) {
  context.read<PodcastProvider>().playEpisode(episode, show: show);
  showModalBottomSheet<void>(
    context: context, isScrollControlled: true, useSafeArea: true, useRootNavigator: true, showDragHandle: true,
    backgroundColor: AppColors.surface,
    builder: (_) => const _Player(),
  );
}

class _Player extends StatefulWidget {
  const _Player();

  @override
  State<_Player> createState() => _PlayerState();
}

class _PlayerState extends State<_Player> {
  double? _dragging; // seconds, while the thumb is held

  static String _time(num seconds) {
    final d = Duration(seconds: seconds.round());
    final m = d.inMinutes.remainder(60), s = '${d.inSeconds.remainder(60)}'.padLeft(2, '0');
    return d.inHours > 0 ? '${d.inHours}:${'$m'.padLeft(2, '0')}:$s' : '$m:$s';
  }

  @override
  Widget build(BuildContext context) {
    final p       = context.watch<PodcastProvider>();
    final episode = p.currentEpisode;
    final show    = p.playingShow;
    if (episode == null || show == null) return const SizedBox.shrink();

    final total = p.duration.inSeconds.toDouble();
    final now   = (_dragging ?? p.position.inSeconds.toDouble()).clamp(0.0, total > 0 ? total : 0.0);
    final notes = episode.description.replaceAll(RegExp(r'<[^>]*>'), '').trim();

    return SingleChildScrollView(
      padding: EdgeInsets.fromLTRB(24, 0, 24, 24 + MediaQuery.paddingOf(context).bottom),
      child: Column(children: [
        LayoutBuilder(builder: (_, box) => ShowCover(show: show, size: (box.maxWidth * 0.74).clamp(160, 340))),
        const SizedBox(height: 26),
        Text(episode.title, textAlign: TextAlign.center, maxLines: 3, overflow: TextOverflow.ellipsis,
          style: AppTextStyles.h2.copyWith(fontSize: 19)),
        const SizedBox(height: 6),
        Text(show.title, textAlign: TextAlign.center, style: AppTextStyles.body),
        const SizedBox(height: 18),
        Slider(
          value: now, max: total > 0 ? total : 1,
          semanticFormatterCallback: _time,
          onChanged: total > 0 ? (v) => setState(() => _dragging = v) : null,
          onChangeEnd: (v) {
            p.seek(Duration(seconds: v.round()));
            setState(() => _dragging = null);
          },
        ),
        Padding(
          padding: const EdgeInsets.symmetric(horizontal: 22),
          child: Row(mainAxisAlignment: MainAxisAlignment.spaceBetween, children: [
            for (final t in [_time(now), total > 0 ? _time(total) : 'Loading'])
              Text(t, style: AppTextStyles.bodySmall.copyWith(
                fontFeatures: const [FontFeature.tabularFigures()])),
          ]),
        ),
        const SizedBox(height: 10),
        Row(mainAxisAlignment: MainAxisAlignment.center, children: [
          IconButton(
            tooltip: 'Back 15 seconds', iconSize: 34, padding: const EdgeInsets.all(12),
            onPressed: () => p.seekDelta(-15), icon: const Icon(AppIcons.back15)),
          const SizedBox(width: 18),
          IconButton.filled(
            tooltip: p.isPlaying ? 'Pause' : 'Play', iconSize: 36, padding: const EdgeInsets.all(20),
            style: IconButton.styleFrom(backgroundColor: AppColors.primary, foregroundColor: AppColors.white),
            onPressed: p.togglePlay, icon: Icon(p.isPlaying ? AppIcons.pause : AppIcons.play)),
          const SizedBox(width: 18),
          IconButton(
            tooltip: 'Forward 30 seconds', iconSize: 34, padding: const EdgeInsets.all(12),
            onPressed: () => p.seekDelta(30), icon: const Icon(AppIcons.forward30)),
        ]),
        const SizedBox(height: 18),
        Wrap(spacing: 6, alignment: WrapAlignment.center, children: [
          for (final s in _speeds)
            ChoiceChip(
              label: Text('${s.toString().replaceAll('.0', '')}x'),
              selected: s == p.speed, showCheckmark: false,
              labelStyle: AppTextStyles.label.copyWith(
                fontSize: 14, color: s == p.speed ? AppColors.white : AppColors.ink900),
              onSelected: (_) => p.setSpeed(s)),
        ]),
        if (notes.isNotEmpty) ...[
          const SizedBox(height: 26),
          Align(alignment: Alignment.centerLeft, child: Text('About this episode', style: AppTextStyles.h3)),
          const SizedBox(height: 8),
          Align(alignment: Alignment.centerLeft, child: Text(notes, style: AppTextStyles.body)),
        ],
      ]),
    );
  }
}
