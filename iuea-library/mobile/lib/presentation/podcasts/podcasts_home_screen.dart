import 'package:cached_network_image/cached_network_image.dart';
import 'package:flutter/material.dart';
import 'package:go_router/go_router.dart';
import 'package:iuea_library/core/constants/app_art.dart';
import 'package:iuea_library/core/constants/app_icons.dart';
import 'package:provider/provider.dart';
import '../../core/constants/app_colors.dart';
import '../../core/constants/app_spacing.dart';
import '../../core/constants/app_text_styles.dart';
import '../../data/models/podcast_model.dart';
import '../../providers/podcast_provider.dart';
import '../widgets/app_empty_state.dart';
import '../widgets/app_error_state.dart';
import '../widgets/book_card.dart' show TopicPill;
import '../widgets/loading_widget.dart';
import 'episode_player_screen.dart';

class PodcastsHomeScreen extends StatefulWidget {
  const PodcastsHomeScreen({super.key});

  @override
  State<PodcastsHomeScreen> createState() => _PodcastsHomeScreenState();
}

class _PodcastsHomeScreenState extends State<PodcastsHomeScreen> {
  String _category = 'All';

  @override
  void initState() {
    super.initState();
    WidgetsBinding.instance.addPostFrameCallback((_) => _load());
  }

  Future<void> _load() {
    final p = context.read<PodcastProvider>();
    return Future.wait([
      p.loadPodcasts(category: _category == 'All' ? null : _category),
      p.loadSubscriptions(),
    ]);
  }

  @override
  Widget build(BuildContext context) {
    final provider = context.watch<PodcastProvider>();
    final playable = provider.podcasts.where((p) => p.episodes.isNotEmpty).toList();
    // The feed mixes shows with single episodes found online.
    final shows    = playable.where((p) => p.episodes.length > 1).toList();
    final latest   = [for (final p in playable) (show: p, episode: p.episodes.first)];

    return Scaffold(
      backgroundColor: AppColors.surface,
      body: SafeArea(
        bottom: false,
        child: RefreshIndicator(
          onRefresh: _load,
          child: ListView(
            padding: const EdgeInsets.only(bottom: 104),
            children: [
              Padding(
                padding: const EdgeInsets.fromLTRB(16, 16, 16, 16),
                child: Text('Podcasts', style: AppTextStyles.display),
              ),
              if (playable.isEmpty)
                SizedBox(
                  height: 460,
                  child: provider.isLoading
                      ? const LoadingWidget()
                      : provider.error != null
                          ? AppErrorState(art: Art.mic, message: provider.error, onRetry: _load)
                          : const AppEmptyState(
                              art: Art.headphone, title: 'No shows yet',
                              subtitle: 'Pull down to check again.'),
                )
              else ...[
                _Tonight(show: playable.first),
                if (provider.categories.length > 1)
                  SingleChildScrollView(
                    scrollDirection: Axis.horizontal,
                    padding: const EdgeInsets.fromLTRB(16, 20, 8, 0),
                    child: Row(children: [
                      for (final c in provider.categories)
                        Padding(
                          padding: const EdgeInsets.only(right: 8),
                          child: TopicPill(
                            topic: c, art: c == 'All' ? Art.headphone : null, selected: c == _category,
                            onTap: () { setState(() => _category = c); _load(); }),
                        ),
                    ]),
                  ),
                if (provider.subscriptions.isNotEmpty) ...[
                  const _Heading('You follow'),
                  _ShowRow(shows: provider.subscriptions, size: 92),
                ],
                if (shows.length > 1) ...[
                  const _Heading('Shows'),
                  _ShowRow(shows: shows, size: 148),
                ],
                const _Heading('Fresh episodes'),
                for (final e in latest.skip(1).take(12)) EpisodeTile(show: e.show, episode: e.episode, cover: true),
              ],
            ],
          ),
        ),
      ),
    );
  }
}

class _Heading extends StatelessWidget {
  final String text;
  const _Heading(this.text);

  @override
  Widget build(BuildContext context) => Padding(
    padding: const EdgeInsets.fromLTRB(16, 28, 16, 12),
    child: Text(text, style: AppTextStyles.h2),
  );
}

/// The lead episode, ready to play.
class _Tonight extends StatelessWidget {
  final PodcastModel show;
  const _Tonight({required this.show});

  @override
  Widget build(BuildContext context) {
    final episode = show.episodes.first;
    return Padding(
      padding: const EdgeInsets.symmetric(horizontal: 16),
      child: Material(
        color: AppColors.gold500,
        borderRadius: BorderRadius.circular(AppRadius.xxxl),
        clipBehavior: Clip.antiAlias,
        child: InkWell(
          onTap: () => openEpisode(context, show, episode),
          child: Stack(children: [
            const Positioned(right: -22, bottom: -18, child: ArtImage(Art.headphone, size: 176, pop: true)),
            Padding(
              padding: const EdgeInsets.fromLTRB(20, 22, 20, 22),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Text(episode.title, maxLines: 3, overflow: TextOverflow.ellipsis,
                    style: AppTextStyles.h1.copyWith(fontSize: 20, height: 1.2)),
                  const SizedBox(height: 8),
                  Padding(
                    padding: const EdgeInsets.only(right: 130),
                    child: Text(show.title, maxLines: 2, overflow: TextOverflow.ellipsis, style: AppTextStyles.body),
                  ),
                  const SizedBox(height: 22),
                  Container(
                    padding: const EdgeInsets.fromLTRB(16, 12, 22, 12),
                    decoration: BoxDecoration(
                      color: AppColors.ink900, borderRadius: BorderRadius.circular(AppRadius.full)),
                    child: Row(mainAxisSize: MainAxisSize.min, children: [
                      const Icon(AppIcons.play, size: 20, color: AppColors.white),
                      const SizedBox(width: 8),
                      Text(episode.duration > 0 ? 'Play ${episode.length}' : 'Play', style: AppTextStyles.button),
                    ]),
                  ),
                ],
              ),
            ),
          ]),
        ),
      ),
    );
  }
}

class _ShowRow extends StatelessWidget {
  final List<PodcastModel> shows;
  final double             size;
  const _ShowRow({required this.shows, required this.size});

  @override
  Widget build(BuildContext context) => SizedBox(
    height: size + 12 + MediaQuery.textScalerOf(context).scale(38),
    child: ListView.separated(
      scrollDirection:  Axis.horizontal,
      padding:          const EdgeInsets.symmetric(horizontal: 16),
      itemCount:        shows.length,
      separatorBuilder: (_, __) => const SizedBox(width: 14),
      itemBuilder: (context, i) => InkWell(
        onTap: () => context.push('/podcasts/${shows[i].id}'),
        borderRadius: BorderRadius.circular(AppRadius.xl),
        child: SizedBox(
          width: size,
          child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
            ShowCover(show: shows[i], size: size),
            const SizedBox(height: 8),
            Text(shows[i].title, maxLines: 2, overflow: TextOverflow.ellipsis,
              style: AppTextStyles.label.copyWith(fontSize: 14, height: 1.25, color: AppColors.textPrimary)),
          ]),
        ),
      ),
    ),
  );
}

class ShowCover extends StatelessWidget {
  final PodcastModel show;
  final double       size;
  const ShowCover({super.key, required this.show, required this.size});

  @override
  Widget build(BuildContext context) => ClipRRect(
    borderRadius: BorderRadius.circular((size * 0.14).clamp(8, 24)),
    child: Container(
      width: size, height: size,
      color: Art.forTopic(show.category ?? '').tint,
      child: Stack(fit: StackFit.expand, children: [
        Center(child: ArtImage(Art.mic, size: size * 0.55)),
        if (show.coverUrl.isNotEmpty)
          CachedNetworkImage(
            imageUrl: show.coverUrl, fit: BoxFit.cover,
            memCacheWidth: (size * MediaQuery.devicePixelRatioOf(context)).round(),
            errorWidget: (_, __, ___) => const SizedBox.shrink()),
      ]),
    ),
  );
}

class EpisodeTile extends StatelessWidget {
  final PodcastModel show;
  final EpisodeModel episode;
  final bool         cover;
  const EpisodeTile({super.key, required this.show, required this.episode, this.cover = false});

  @override
  Widget build(BuildContext context) {
    final playing = context.select<PodcastProvider, bool>((p) => p.currentEpisode?.audioUrl == episode.audioUrl);
    final facts = [
      if (cover) show.title else if (episode.publishedAt != null)
        MaterialLocalizations.of(context).formatMediumDate(episode.publishedAt!.toLocal()),
      if (episode.duration > 0) episode.length,
    ];
    return InkWell(
      onTap: () => openEpisode(context, show, episode),
      child: Padding(
        padding: const EdgeInsets.fromLTRB(16, 10, 16, 10),
        child: Row(children: [
          if (cover) ...[ShowCover(show: show, size: 60), const SizedBox(width: 14)],
          Expanded(
            child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
              Text(episode.title, maxLines: 2, overflow: TextOverflow.ellipsis,
                style: AppTextStyles.h3.copyWith(
                  fontSize: 15, color: playing ? AppColors.primary : AppColors.textPrimary)),
              if (facts.isNotEmpty) ...[
                const SizedBox(height: 3),
                Text(facts.join(', '), maxLines: 1, overflow: TextOverflow.ellipsis, style: AppTextStyles.bodySmall),
              ],
            ]),
          ),
          const SizedBox(width: 12),
          Container(
            width: 42, height: 42,
            decoration: BoxDecoration(
              color: playing ? AppColors.primary : AppColors.violet100, shape: BoxShape.circle),
            child: Icon(playing ? AppIcons.volume : AppIcons.play, size: 20,
              color: playing ? AppColors.white : AppColors.primary),
          ),
        ]),
      ),
    );
  }
}
