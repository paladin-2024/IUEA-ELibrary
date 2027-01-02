import 'package:flutter/material.dart';
import 'package:iuea_library/core/constants/app_art.dart';
import 'package:iuea_library/core/constants/app_icons.dart';
import 'package:provider/provider.dart';
import '../../core/constants/app_text_styles.dart';
import '../../data/models/podcast_model.dart';
import '../../providers/podcast_provider.dart';
import '../widgets/app_error_state.dart';
import '../widgets/loading_widget.dart';
import 'podcasts_home_screen.dart';

class PodcastDetailScreen extends StatefulWidget {
  final String podcastId;
  const PodcastDetailScreen({super.key, required this.podcastId});

  @override
  State<PodcastDetailScreen> createState() => _PodcastDetailScreenState();
}

class _PodcastDetailScreenState extends State<PodcastDetailScreen> {
  PodcastModel? _show;
  bool _failed = false;
  bool _open   = false;

  @override
  void initState() {
    super.initState();
    WidgetsBinding.instance.addPostFrameCallback((_) => _load());
  }

  Future<void> _load() async {
    setState(() => _failed = false);
    final show = await context.read<PodcastProvider>().getPodcast(widget.podcastId);
    if (mounted) setState(() { _show = show; _failed = show == null; });
  }

  Future<void> _toggleFollow(bool following) async {
    final p  = context.read<PodcastProvider>();
    final ok = following ? await p.unsubscribe(_show!.id) : await p.subscribe(_show!.id);
    if (!ok && mounted) {
      ScaffoldMessenger.of(context).showSnackBar(
        const SnackBar(content: Text('Could not update. Check your connection.')));
    }
  }

  @override
  Widget build(BuildContext context) {
    final show = _show;
    if (show == null) {
      return Scaffold(
        appBar: AppBar(),
        body: _failed ? AppErrorState(art: Art.mic, onRetry: _load) : const LoadingWidget(),
      );
    }
    final tint      = Art.forTopic(show.category ?? '').tint;
    final following = context.select<PodcastProvider, bool>((p) => p.isSubscribed(show.id));
    final about     = show.description.replaceAll(RegExp(r'<[^>]*>'), '').trim();

    return Scaffold(
      body: CustomScrollView(slivers: [
        SliverAppBar(pinned: true, backgroundColor: tint),
        SliverToBoxAdapter(
          child: Container(
            decoration: BoxDecoration(
              color: tint, borderRadius: const BorderRadius.vertical(bottom: Radius.circular(36))),
            padding: const EdgeInsets.fromLTRB(20, 4, 20, 24),
            child: Row(children: [
              ShowCover(show: show, size: 128),
              const SizedBox(width: 18),
              Expanded(
                child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                  Text(show.title, maxLines: 4, overflow: TextOverflow.ellipsis,
                    style: AppTextStyles.h1.copyWith(fontSize: 20)),
                  const SizedBox(height: 6),
                  Text(show.author, maxLines: 2, overflow: TextOverflow.ellipsis, style: AppTextStyles.body),
                ]),
              ),
            ]),
          ),
        ),
        SliverToBoxAdapter(
          child: Padding(
            padding: const EdgeInsets.fromLTRB(20, 18, 20, 0),
            child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
              following
                  ? OutlinedButton.icon(
                      onPressed: () => _toggleFollow(true),
                      icon: const Icon(AppIcons.check, size: 20), label: const Text('Following'))
                  : ElevatedButton.icon(
                      onPressed: () => _toggleFollow(false),
                      icon: const Icon(AppIcons.notification, size: 20), label: const Text('Follow this show')),
              if (about.isNotEmpty) ...[
                const SizedBox(height: 18),
                GestureDetector(
                  onTap: () => setState(() => _open = !_open),
                  child: Text(about, maxLines: _open ? null : 4,
                    overflow: _open ? TextOverflow.visible : TextOverflow.ellipsis, style: AppTextStyles.body),
                ),
              ],
              const SizedBox(height: 26),
              Text('${show.episodes.length} ${show.episodes.length == 1 ? 'episode' : 'episodes'}',
                style: AppTextStyles.h2),
              const SizedBox(height: 6),
            ]),
          ),
        ),
        SliverList.builder(
          itemCount:   show.episodes.length,
          itemBuilder: (_, i) => EpisodeTile(show: show, episode: show.episodes[i]),
        ),
        SliverPadding(padding: EdgeInsets.only(bottom: 24 + MediaQuery.paddingOf(context).bottom)),
      ]),
    );
  }
}
