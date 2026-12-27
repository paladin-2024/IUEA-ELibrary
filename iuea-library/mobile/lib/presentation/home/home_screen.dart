import 'package:cached_network_image/cached_network_image.dart';
import 'package:flutter/material.dart';
import 'package:go_router/go_router.dart';
import 'package:provider/provider.dart';
import '../../core/constants/app_art.dart';
import '../../core/constants/app_colors.dart';
import '../../core/constants/app_icons.dart';
import '../../core/constants/app_spacing.dart';
import '../../core/constants/app_strings.dart';
import '../../core/constants/app_text_styles.dart';
import '../../data/models/book_model.dart';
import '../../providers/auth_provider.dart';
import '../../providers/book_provider.dart';
import '../widgets/app_error_state.dart';
import '../widgets/book_card.dart';
import '../widgets/shimmer_card.dart';

class HomeScreen extends StatefulWidget {
  const HomeScreen({super.key});

  @override
  State<HomeScreen> createState() => _HomeScreenState();
}

class _HomeScreenState extends State<HomeScreen> with WidgetsBindingObserver {
  @override
  void initState() {
    super.initState();
    WidgetsBinding.instance.addObserver(this);
    WidgetsBinding.instance.addPostFrameCallback((_) => _reload());
  }

  @override
  void dispose() {
    WidgetsBinding.instance.removeObserver(this);
    super.dispose();
  }

  @override
  void didChangeAppLifecycleState(AppLifecycleState state) {
    if (state == AppLifecycleState.resumed) _reload();
  }

  Future<void> _reload() {
    final bp = context.read<BookProvider>();
    return Future.wait([
      bp.loadFeatured(),
      bp.loadContinueReading(),
      bp.loadNewest(),
      bp.loadPopular(),
    ]);
  }

  @override
  Widget build(BuildContext context) {
    final bp      = context.watch<BookProvider>();
    final reading = bp.continueReading;
    final failed  = !bp.isLoading && bp.error != null &&
        bp.featured.isEmpty && bp.newestBooks.isEmpty && bp.popularBooks.isEmpty;

    return Scaffold(
      backgroundColor: AppColors.surface,
      body: SafeArea(
        bottom: false,
        child: RefreshIndicator(
          onRefresh: _reload,
          child: ListView(
            padding: const EdgeInsets.only(bottom: 96), // clears the AI button
            children: [
              const _TopBar(),
              _Hero(current: reading.firstOrNull),
              const _SearchPill(),
              if (failed)
                AppErrorState(message: bp.error, onRetry: _reload)
              else ...[
                const _Topics(),
                if (reading.length > 1) ...[
                  _SectionTitle('Also on your nightstand', onSeeAll: () => context.go('/library')),
                  BookShelf(books: reading.skip(1).toList(), ledge: AppColors.orange100, coverWidth: 96),
                ],
                _SectionTitle('Just landed', onSeeAll: () => context.go('/search')),
                bp.newestBooks.isEmpty && bp.isLoading
                    ? const ShimmerCardRow()
                    : BookShelf(books: bp.newestBooks),
                const _ListenBanner(),
                const _SectionTitle('Most loved'),
                _Ranked(books: bp.popularBooks),
              ],
            ],
          ),
        ),
      ),
    );
  }
}

class _TopBar extends StatelessWidget {
  const _TopBar();

  @override
  Widget build(BuildContext context) {
    final user = context.watch<AuthProvider>().user;
    final hour = DateTime.now().hour;
    final greeting = hour < 12 ? 'Good morning' : hour < 17 ? 'Good afternoon' : 'Good evening';

    return Padding(
      padding: const EdgeInsets.fromLTRB(16, 12, 8, 16),
      child: Row(
        children: [
          ArtImage(hour < 17 ? Art.sun : Art.moon, size: 44),
          const SizedBox(width: 10),
          Expanded(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(greeting, style: AppTextStyles.bodySmall),
                Text(
                  user?.name.split(' ').first ?? 'Reader',
                  style:    AppTextStyles.h2,
                  maxLines: 1,
                  overflow: TextOverflow.ellipsis,
                ),
              ],
            ),
          ),
          IconButton(
            tooltip:   'Notifications',
            icon:      const Icon(AppIcons.notification),
            onPressed: () => context.push('/notifications'),
          ),
          IconButton(
            tooltip:   'Profile',
            onPressed: () => context.go('/profile'),
            icon: CircleAvatar(
              radius:          18,
              backgroundColor: AppColors.orange500,
              foregroundImage: user?.avatar != null
                  ? CachedNetworkImageProvider(user!.avatar!) : null,
              child: Text(
                user?.initials ?? '?',
                style: AppTextStyles.label.copyWith(color: AppColors.ink900),
              ),
            ),
          ),
        ],
      ),
    );
  }
}

/// The book in hand, or an invitation to find one.
class _Hero extends StatelessWidget {
  final BookModel? current;
  const _Hero({this.current});

  @override
  Widget build(BuildContext context) {
    final book = current;
    return Padding(
      padding: const EdgeInsets.symmetric(horizontal: AppSpacing.pagePadding),
      child: Material(
        color:        AppColors.violet700,
        borderRadius: BorderRadius.circular(AppRadius.xxxl),
        clipBehavior: Clip.antiAlias,
        child: InkWell(
          onTap: () => book == null ? context.go('/search') : context.push('/reader/${book.id}'),
          child: Stack(children: [
            Positioned(
              right: -56, bottom: -80,
              child: Container(
                width: 250, height: 250,
                decoration: const BoxDecoration(color: AppColors.violet500, shape: BoxShape.circle),
              ),
            ),
            if (book == null)
              const Positioned(right: -4, bottom: -2, child: ArtImage(Art.notebook, size: 160, pop: true)),
            Padding(
              padding: const EdgeInsets.fromLTRB(20, 24, 20, 24),
              child: Row(children: [
                Expanded(
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Text(book?.title ?? 'Find your next great read',
                        maxLines: 3, overflow: TextOverflow.ellipsis,
                        style: AppTextStyles.h1.copyWith(color: AppColors.white, fontSize: 21, height: 1.18)),
                      const SizedBox(height: 8),
                      Text(book?.author ?? 'Free to read, online or off',
                        maxLines: 1, overflow: TextOverflow.ellipsis,
                        style: AppTextStyles.body.copyWith(color: AppColors.white)),
                      const SizedBox(height: 20),
                      Container(
                        padding: const EdgeInsets.symmetric(horizontal: 20, vertical: 12),
                        decoration: BoxDecoration(
                          color: AppColors.gold500, borderRadius: BorderRadius.circular(AppRadius.full)),
                        child: Text(book == null ? 'Explore' : 'Keep reading',
                          style: AppTextStyles.button.copyWith(color: AppColors.ink900)),
                      ),
                    ],
                  ),
                ),
                const SizedBox(width: 20),
                if (book != null)
                  Transform.rotate(angle: 0.06, child: BookCover(book: book, width: 112))
                else
                  const SizedBox(width: 112, height: 150),
              ]),
            ),
          ]),
        ),
      ),
    );
  }
}

class _SearchPill extends StatelessWidget {
  const _SearchPill();

  @override
  Widget build(BuildContext context) => Padding(
    padding: const EdgeInsets.fromLTRB(16, 16, 16, 0),
    child: Material(
      color: AppColors.white,
      shape: const StadiumBorder(side: BorderSide(color: AppColors.border)),
      clipBehavior: Clip.antiAlias,
      child: InkWell(
        onTap: () => context.go('/search'),
        child: Padding(
          padding: const EdgeInsets.symmetric(horizontal: 18, vertical: 15),
          child: Row(children: [
            const Icon(AppIcons.search, size: 20, color: AppColors.primary),
            const SizedBox(width: 10),
            Expanded(
              child: Text('Search books, authors, topics',
                style: AppTextStyles.body.copyWith(color: AppColors.textHint)),
            ),
          ]),
        ),
      ),
    ),
  );
}

/// Two rows of topics that scroll together.
class _Topics extends StatelessWidget {
  const _Topics();

  @override
  Widget build(BuildContext context) {
    const topics = AppStrings.topics;
    final half   = (topics.length / 2).ceil();
    return SingleChildScrollView(
      scrollDirection: Axis.horizontal,
      padding: const EdgeInsets.fromLTRB(16, 20, 8, 0),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          for (final row in [topics.take(half), topics.skip(half)])
            Padding(
              padding: const EdgeInsets.only(bottom: 8),
              child: Row(children: [
                for (final t in row)
                  Padding(padding: const EdgeInsets.only(right: 8), child: TopicPill(topic: t)),
              ]),
            ),
        ],
      ),
    );
  }
}

class _ListenBanner extends StatelessWidget {
  const _ListenBanner();

  @override
  Widget build(BuildContext context) => Padding(
    padding: const EdgeInsets.fromLTRB(16, 28, 16, 0),
    child: Material(
      color:        AppColors.gold500,
      borderRadius: BorderRadius.circular(AppRadius.xxxl),
      clipBehavior: Clip.antiAlias,
      child: InkWell(
        onTap: () => context.go('/podcasts'),
        child: const Row(children: [
          Padding(padding: EdgeInsets.fromLTRB(12, 10, 0, 10), child: ArtImage(Art.headphone, size: 104)),
          SizedBox(width: 12),
          Expanded(child: _ListenText()),
          Padding(
            padding: EdgeInsets.only(right: 16),
            child: Icon(AppIcons.chevronRight, color: AppColors.ink900),
          ),
        ]),
      ),
    ),
  );
}

class _ListenText extends StatelessWidget {
  const _ListenText();

  @override
  Widget build(BuildContext context) => Column(
    crossAxisAlignment: CrossAxisAlignment.start,
    mainAxisSize: MainAxisSize.min,
    children: [
      Text('Rest your eyes', style: AppTextStyles.h2),
      const SizedBox(height: 4),
      Text('Podcasts for the walk home', style: AppTextStyles.body),
    ],
  );
}

/// Popularity order, so the rank is real information.
class _Ranked extends StatelessWidget {
  final List<BookModel> books;
  const _Ranked({required this.books});

  @override
  Widget build(BuildContext context) => SizedBox(
    height: 172,
    child: ListView.builder(
      scrollDirection: Axis.horizontal,
      padding:         const EdgeInsets.fromLTRB(16, 8, 4, 0),
      itemCount:       books.length,
      itemBuilder: (_, i) => Semantics(
        label: 'Number ${i + 1}, ${books[i].title}',
        button: true,
        child: InkWell(
          onTap: () => context.push('/books/${books[i].id}'),
          child: SizedBox(
            width: i < 9 ? 144 : 176,
            child: Stack(children: [
              Positioned(
                left: 0, bottom: 0,
                child: ExcludeSemantics(
                  child: Text('${i + 1}',
                    textScaler: TextScaler.noScaling,
                    style: AppTextStyles.display.copyWith(
                      fontSize: 92, height: 1, letterSpacing: -6,
                      color: AppColors.spectrum[i % AppColors.spectrum.length])),
                ),
              ),
              Positioned(right: 16, top: 0, child: BookCover(book: books[i], width: 92)),
            ]),
          ),
        ),
      ),
    ),
  );
}

class _SectionTitle extends StatelessWidget {
  final String        title;
  final VoidCallback? onSeeAll;
  const _SectionTitle(this.title, {this.onSeeAll});

  @override
  Widget build(BuildContext context) => Padding(
    padding: const EdgeInsets.fromLTRB(16, 20, 8, 4),
    child: ConstrainedBox(
      constraints: const BoxConstraints(minHeight: 48),
      child: Row(children: [
        Expanded(child: Text(title, style: AppTextStyles.h2)),
        if (onSeeAll != null) TextButton(onPressed: onSeeAll, child: const Text('See all')),
      ]),
    ),
  );
}
