import 'package:flutter/material.dart';
import 'package:go_router/go_router.dart';
import 'package:iuea_library/core/constants/app_icons.dart';
import 'package:provider/provider.dart';
import '../../core/constants/app_colors.dart';
import '../../core/constants/app_spacing.dart';
import '../../core/constants/app_text_styles.dart';
import '../../providers/podcast_provider.dart';
import '../../providers/reader_provider.dart';
import '../podcasts/episode_player_screen.dart';
import '../podcasts/podcasts_home_screen.dart' show ShowCover;
import 'book_card.dart';

/// Sits above the navigation bar while a podcast or a read-aloud book plays.
class MiniPlayer extends StatelessWidget {
  const MiniPlayer({super.key});

  @override
  Widget build(BuildContext context) => Consumer2<PodcastProvider, ReaderProvider>(
    builder: (context, podcast, reader, _) {
      final episode = podcast.currentEpisode, show = podcast.playingShow, book = reader.currentBook;
      final Widget bar;
      if (episode != null && show != null) {
        final total = podcast.duration.inMilliseconds;
        bar = _Bar(
          cover:    ShowCover(show: show, size: 46),
          title:    episode.title,
          subtitle: show.title,
          progress: total > 0 ? podcast.position.inMilliseconds / total : 0,
          playing:  podcast.isPlaying,
          onOpen:   () => openEpisode(context, show, episode),
          onToggle: podcast.togglePlay,
          onClose:  podcast.stopAndClear,
        );
      } else if (reader.isPlaying && book != null) {
        bar = _Bar(
          cover:    BookCover(book: book, width: 32, percent: 0),
          title:    book.title,
          subtitle: 'Reading aloud',
          progress: reader.percentComplete / 100,
          playing:  true,
          onOpen:   () => context.push('/reader/${book.id}'),
          onToggle: reader.stopSpeaking,
        );
      } else {
        bar = const SizedBox(width: double.infinity);
      }
      return AnimatedSize(
        duration: const Duration(milliseconds: 220), curve: Curves.easeOutCubic, child: bar);
    },
  );
}

class _Bar extends StatelessWidget {
  final Widget        cover;
  final String        title;
  final String        subtitle;
  final double        progress;
  final bool          playing;
  final VoidCallback  onOpen;
  final VoidCallback  onToggle;
  final VoidCallback? onClose;
  const _Bar({
    required this.cover, required this.title, required this.subtitle, required this.progress,
    required this.playing, required this.onOpen, required this.onToggle, this.onClose,
  });

  @override
  Widget build(BuildContext context) => Padding(
    padding: const EdgeInsets.fromLTRB(10, 0, 10, 8),
    child: Material(
      color: AppColors.ink900,
      borderRadius: BorderRadius.circular(AppRadius.xl),
      clipBehavior: Clip.antiAlias,
      child: InkWell(
        onTap: onOpen,
        child: Column(mainAxisSize: MainAxisSize.min, children: [
          Padding(
            padding: const EdgeInsets.fromLTRB(10, 8, 4, 8),
            child: Row(children: [
              cover,
              const SizedBox(width: 12),
              Expanded(
                child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                  Text(title, maxLines: 1, overflow: TextOverflow.ellipsis,
                    style: AppTextStyles.label.copyWith(color: AppColors.white, fontSize: 14)),
                  Text(subtitle, maxLines: 1, overflow: TextOverflow.ellipsis,
                    style: AppTextStyles.bodySmall.copyWith(color: AppColors.ink300)),
                ]),
              ),
              IconButton(
                tooltip: playing ? 'Pause' : 'Play', onPressed: onToggle,
                icon: Icon(playing ? AppIcons.pause : AppIcons.play, color: AppColors.white)),
              if (onClose != null)
                IconButton(tooltip: 'Close player', onPressed: onClose,
                  icon: const Icon(AppIcons.close, size: 20, color: AppColors.ink300)),
            ]),
          ),
          LinearProgressIndicator(
            value: progress.clamp(0, 1), minHeight: 3,
            color: AppColors.gold500, backgroundColor: AppColors.ink700),
        ]),
      ),
    ),
  );
}
