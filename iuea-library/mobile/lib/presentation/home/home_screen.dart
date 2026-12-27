import 'package:cached_network_image/cached_network_image.dart';
import 'package:flutter/material.dart';
import 'package:go_router/go_router.dart';
import 'package:provider/provider.dart';
import '../../core/constants/app_art.dart';
import '../../core/constants/app_colors.dart';
import '../../core/constants/app_icons.dart';
import '../../core/constants/app_spacing.dart';
import '../../core/constants/app_text_styles.dart';
import '../../data/models/book_model.dart';
import '../../providers/auth_provider.dart';
import '../../providers/book_provider.dart';
import '../widgets/app_error_state.dart';
import '../widgets/book_card.dart';
import '../widgets/shimmer_card.dart';

const _faculties = [
  'Law', 'Medicine', 'Engineering', 'Business', 'IT', 'Education', 'Arts', 'Science',
];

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
                const _QuickTiles(),
                const _SectionTitle('Pick a faculty'),
                const _FacultyRow(),
                if (reading.length > 1) ...[
                  _SectionTitle('Also reading', onSeeAll: () => context.go('/library')),
                  for (final b in reading.skip(1).take(3)) _ReadingTile(book: b),
                ],
                _SectionTitle('Just landed', onSeeAll: () => context.go('/search')),
                _BookRow(books: bp.newestBooks, loading: bp.isLoading),
                const _SectionTitle('Loved right now'),
                _BookRow(books: bp.popularBooks, loading: bp.isLoading),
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

/// Resume the current book, or an invitation to find one.
class _Hero extends StatelessWidget {
  final BookModel? current;
  const _Hero({this.current});

  @override
  Widget build(BuildContext context) {
    final book = current;
    final pct  = _percent(book);

    return Padding(
      padding: const EdgeInsets.symmetric(horizontal: AppSpacing.pagePadding),
      child: Material(
        color:        AppColors.violet700,
        borderRadius: BorderRadius.circular(AppRadius.xxxl),
        clipBehavior: Clip.antiAlias,
        child: InkWell(
          onTap: () => book == null ? context.go('/search') : context.push('/reader/${book.id}'),
          child: Stack(
            children: [
              // Solid discs give the illustration a stage without a gradient.
              Positioned(
                right: -56, bottom: -72,
                child: Container(
                  width: 230, height: 230,
                  decoration: const BoxDecoration(
                    color: AppColors.violet500, shape: BoxShape.circle),
                ),
              ),
              const Positioned(
                right: -6, bottom: -4,
                child: ArtImage(Art.notebook, size: 156, pop: true),
              ),
              Padding(
                padding: const EdgeInsets.fromLTRB(20, 22, 138, 22),
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(
                      book == null ? 'Find your next great read' : 'Keep the story going',
                      style: AppTextStyles.h1.copyWith(color: AppColors.white, fontSize: 22),
                    ),
                    const SizedBox(height: 10),
                    Text(
                      book?.title ?? 'Search the catalogue or start from your faculty.',
                      maxLines: 2,
                      overflow: TextOverflow.ellipsis,
                      style: AppTextStyles.body.copyWith(color: AppColors.white),
                    ),
                    if (book != null) ...[
                      const SizedBox(height: 14),
                      _ProgressBar(percent: pct, track: AppColors.violet900, fill: AppColors.gold500),
                      const SizedBox(height: 6),
                      Text('${pct.round()}% read',
                        style: AppTextStyles.label.copyWith(color: AppColors.gold300)),
                    ],
                    const SizedBox(height: 16),
                    Container(
                      padding: const EdgeInsets.symmetric(horizontal: 18, vertical: 11),
                      decoration: BoxDecoration(
                        color: AppColors.gold500,
                        borderRadius: BorderRadius.circular(AppRadius.full),
                      ),
                      child: Text(book == null ? 'Explore' : 'Continue',
                        style: AppTextStyles.button.copyWith(color: AppColors.ink900)),
                    ),
                  ],
                ),
              ),
            ],
          ),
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

class _QuickTiles extends StatelessWidget {
  const _QuickTiles();

  @override
  Widget build(BuildContext context) => Padding(
    padding: const EdgeInsets.fromLTRB(16, 16, 16, 0),
    child: Row(children: [
      Expanded(child: _ArtTile(art: Art.headphone, tint: AppColors.orange100, label: 'Podcasts',
        onTap: () => context.go('/podcasts'))),
      const SizedBox(width: 10),
      Expanded(child: _ArtTile(art: Art.fire, tint: AppColors.gold100, label: 'Streak',
        onTap: () => context.go('/profile/streaks'))),
      const SizedBox(width: 10),
      Expanded(child: _ArtTile(art: Art.folder, tint: AppColors.teal100, label: 'Offline',
        onTap: () => context.go('/library/downloads'))),
    ]),
  );
}

class _FacultyRow extends StatelessWidget {
  const _FacultyRow();

  @override
  Widget build(BuildContext context) => SingleChildScrollView(
    scrollDirection: Axis.horizontal,
    padding: const EdgeInsets.symmetric(horizontal: AppSpacing.pagePadding),
    child: Row(children: [
      for (final f in _faculties)
        Padding(
          padding: const EdgeInsets.only(right: 10),
          child: SizedBox(
            width: 108,
            child: _ArtTile(
              art:   Art.forTopic(f).art,
              tint:  Art.forTopic(f).tint,
              label: f,
              onTap: () => context.push('/faculty/$f'),
            ),
          ),
        ),
    ]),
  );
}

class _ArtTile extends StatelessWidget {
  final Art          art;
  final Color        tint;
  final String       label;
  final VoidCallback onTap;
  const _ArtTile({required this.art, required this.tint, required this.label, required this.onTap});

  @override
  Widget build(BuildContext context) => Material(
    color:        tint,
    borderRadius: BorderRadius.circular(AppRadius.xl),
    clipBehavior: Clip.antiAlias,
    child: InkWell(
      onTap: onTap,
      child: Padding(
        padding: const EdgeInsets.fromLTRB(8, 12, 8, 12),
        child: Column(children: [
          ArtImage(art, size: 60),
          const SizedBox(height: 8),
          Text(label, maxLines: 1, overflow: TextOverflow.ellipsis,
            style: AppTextStyles.label.copyWith(color: AppColors.ink900)),
        ]),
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

class _ReadingTile extends StatelessWidget {
  final BookModel book;
  const _ReadingTile({required this.book});

  @override
  Widget build(BuildContext context) => Padding(
    padding: const EdgeInsets.fromLTRB(16, 0, 16, 10),
    child: Material(
      color:        AppColors.white,
      borderRadius: BorderRadius.circular(AppRadius.xl),
      clipBehavior: Clip.antiAlias,
      child: InkWell(
        onTap: () => context.push('/reader/${book.id}'),
        child: Padding(
          padding: const EdgeInsets.all(12),
          child: Row(children: [
            BookCover(book: book, width: 48, height: 68, radius: AppRadius.sm),
            const SizedBox(width: 14),
            Expanded(
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Text(book.title, maxLines: 1, overflow: TextOverflow.ellipsis,
                    style: AppTextStyles.h3.copyWith(fontSize: 15)),
                  Text(book.author, maxLines: 1, overflow: TextOverflow.ellipsis,
                    style: AppTextStyles.bodySmall),
                  const SizedBox(height: 8),
                  _ProgressBar(percent: _percent(book), track: AppColors.violet100, fill: AppColors.primary),
                ],
              ),
            ),
            const SizedBox(width: 14),
            Text('${_percent(book).round()}%',
              style: AppTextStyles.label.copyWith(color: AppColors.primary)),
          ]),
        ),
      ),
    ),
  );
}

class _BookRow extends StatelessWidget {
  final List<BookModel> books;
  final bool            loading;
  const _BookRow({required this.books, required this.loading});

  @override
  Widget build(BuildContext context) {
    if (books.isEmpty) return loading ? const ShimmerCardRow() : const SizedBox.shrink();
    return SizedBox(
      // Cover (1.5 x width) plus two title lines and an author, growing with the user's text size.
      height: 206 + MediaQuery.textScalerOf(context).scale(66),
      child: ListView.separated(
        scrollDirection:  Axis.horizontal,
        padding:          const EdgeInsets.symmetric(horizontal: AppSpacing.pagePadding),
        itemCount:        books.length,
        separatorBuilder: (_, __) => const SizedBox(width: 12),
        itemBuilder:      (_, i) => BookCard(book: books[i], width: 132),
      ),
    );
  }
}

class _ProgressBar extends StatelessWidget {
  final double percent;
  final Color  track;
  final Color  fill;
  const _ProgressBar({required this.percent, required this.track, required this.fill});

  @override
  Widget build(BuildContext context) => LinearProgressIndicator(
    value:           percent / 100,
    minHeight:       7,
    color:           fill,
    backgroundColor: track,
    borderRadius:    BorderRadius.circular(AppRadius.full),
  );
}

double _percent(BookModel? b) =>
    ((b?.progress?['percentComplete'] as num?)?.toDouble() ?? 0).clamp(0, 100);
