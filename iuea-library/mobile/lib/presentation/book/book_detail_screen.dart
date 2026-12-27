import 'package:flutter/material.dart';
import 'package:go_router/go_router.dart';
import 'package:provider/provider.dart';
import 'package:shimmer/shimmer.dart';
import '../../core/constants/app_art.dart';
import '../../core/constants/app_colors.dart';
import '../../core/constants/app_icons.dart';
import '../../core/constants/app_spacing.dart';
import '../../core/constants/app_text_styles.dart';
import '../../data/models/book_model.dart';
import '../../data/models/progress_model.dart';
import '../../data/models/review_model.dart';
import '../../data/repositories/book_repository.dart';
import '../../data/repositories/progress_repository.dart';
import '../../data/repositories/reviews_repository.dart';
import '../../data/services/api_service.dart';
import '../../data/services/download_service.dart';
import '../../providers/book_provider.dart';
import '../widgets/app_error_state.dart';
import '../widgets/book_card.dart';
import 'citation_sheet.dart';
import 'reviews_section.dart';

class BookDetailScreen extends StatefulWidget {
  final String bookId;
  const BookDetailScreen({super.key, required this.bookId});

  @override
  State<BookDetailScreen> createState() => _BookDetailScreenState();
}

class _BookDetailScreenState extends State<BookDetailScreen> {
  static final _api = ApiService();
  final _books      = BookRepository(_api);
  final _progress   = ProgressRepository(_api);
  final _reviews    = ReviewsRepository(_api);
  final _downloads  = DownloadService();

  // Held here, not read from the provider: another book page may be open below this one.
  BookModel?        _book;
  String?           _error;
  ProgressModel?    _place;
  bool              _saved      = false;
  bool              _downloaded = false;
  double?           _downloading; // 0–1 while in flight
  List<BookModel>   _similar    = const [];
  List<ReviewModel> _all        = const [];
  ReviewModel?      _mine;

  @override
  void initState() {
    super.initState();
    WidgetsBinding.instance.addPostFrameCallback((_) => _load());
  }

  void _set(VoidCallback change) { if (mounted) setState(change); }

  Future<void> _load() async {
    _set(() => _error = null);
    final provider = context.read<BookProvider>();
    final book     = await provider.getBook(widget.bookId);
    if (book == null) return _set(() => _error = provider.error ?? '');
    _set(() => _book = book);

    // Extras arrive on their own; none of them may block the page.
    Future<void> extra<T>(Future<T> f, void Function(T) use) =>
        f.then((v) => _set(() => use(v))).catchError((_) {});
    extra(_downloads.isDownloaded(book.id), (v) => _downloaded = v);
    extra(_books.getSimilar(book.id),       (v) => _similar = v);
    extra(_progress.getProgress(book.id),   (v) { _place = v; _saved = v?.isSaved ?? false; });
    _loadReviews();
  }

  void _loadReviews() {
    final id = _book!.id;
    Future.wait([_reviews.getBookReviews(id), _reviews.getMyReview(id)]).then((r) => _set(() {
      _all  = r[0] as List<ReviewModel>;
      _mine = r[1] as ReviewModel?;
    })).catchError((_) {});
  }

  void _say(String text) => ScaffoldMessenger.of(context)
    ..hideCurrentSnackBar()
    ..showSnackBar(SnackBar(content: Text(text)));

  Future<void> _toggleSaved() async {
    final next = !_saved;
    setState(() => _saved = next);
    try {
      await _books.setSaved(_book!.id, next);
      if (mounted) _say(next ? 'Saved for later' : 'Removed from your shelf');
    } catch (_) {
      _set(() => _saved = !next);
      if (mounted) _say('Could not update your shelf. Check your connection.');
    }
  }

  Future<void> _toggleDownload() async {
    final book = _book!;
    if (_downloaded) {
      await _downloads.deleteDownload(book.id);
      _set(() => _downloaded = false);
      if (mounted) _say('Removed from this phone');
      return;
    }
    setState(() => _downloading = 0);
    try {
      await _downloads.downloadBook(book, onProgress: (p) => _set(() => _downloading = p));
      _set(() { _downloaded = true; _downloading = null; });
      if (mounted) _say('Ready to read offline');
    } catch (_) {
      _set(() => _downloading = null);
      if (mounted) _say('Download failed. Check your connection and try again.');
    }
  }

  @override
  Widget build(BuildContext context) {
    final book = _book;
    if (book == null) {
      return Scaffold(
        appBar: AppBar(),
        body: _error == null ? const _Skeleton() : AppErrorState(message: _error, onRetry: _load),
      );
    }
    final look     = Art.forTopic(book.category);
    final readable = book.hasFile || book.archiveId != null;
    final pct      = _place?.percentComplete ?? 0;

    return Scaffold(
      body: CustomScrollView(slivers: [
        SliverAppBar(
          pinned:           true,
          backgroundColor:  look.tint,
          surfaceTintColor: Colors.transparent,
          actions: [
            IconButton(
              tooltip:   _saved ? 'Remove from your shelf' : 'Save for later',
              onPressed: _toggleSaved,
              icon: Icon(_saved ? AppIcons.heart : AppIcons.heartOutline,
                color: _saved ? AppColors.error : AppColors.ink900),
            ),
            IconButton(
              tooltip: 'Cite this book',
              onPressed: () => showModalBottomSheet<void>(
                context: context, isScrollControlled: true, showDragHandle: true,
                builder: (_) => CitationSheet(book: book)),
              icon: const Icon(AppIcons.quote),
            ),
            const SizedBox(width: 4),
          ],
        ),
        SliverToBoxAdapter(child: _Front(book: book, tint: look.tint, percent: pct)),
        SliverToBoxAdapter(
          child: Padding(
            padding: const EdgeInsets.fromLTRB(20, 20, 20, 0),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.stretch,
              children: [
                ElevatedButton.icon(
                  onPressed: readable
                      ? () => context.push('/reader/${book.id}').then((_) => _load()) : null,
                  style: ElevatedButton.styleFrom(minimumSize: const Size.fromHeight(58)),
                  icon:  const Icon(AppIcons.bookpen, size: 22),
                  label: Text(!readable ? 'Not available to read yet'
                      : pct >= 100 ? 'Read again' : pct > 0 ? 'Keep reading' : 'Start reading'),
                ),
                const SizedBox(height: 10),
                Row(children: [
                  Expanded(child: OutlinedButton.icon(
                    onPressed: () => context.push('/audio/${book.id}'),
                    icon:  const Icon(AppIcons.headphones, size: 20),
                    label: const Text('Listen'),
                  )),
                  const SizedBox(width: 10),
                  Expanded(child: OutlinedButton.icon(
                    onPressed: readable && _downloading == null ? _toggleDownload : null,
                    icon: _downloading != null
                        ? SizedBox.square(dimension: 20, child: CircularProgressIndicator(
                            strokeWidth: 2.5, value: _downloading == 0 ? null : _downloading))
                        : Icon(_downloaded ? AppIcons.checkCircle : AppIcons.download, size: 20),
                    label: Text(_downloading != null
                        ? '${(_downloading! * 100).round()}%'
                        : _downloaded ? 'On this phone' : 'Download'),
                  )),
                ]),
                const SizedBox(height: 28),
                _About(book: book),
              ],
            ),
          ),
        ),
        SliverToBoxAdapter(
          child: ReviewsSection(
            book: book, reviews: _all, mine: _mine, repository: _reviews, onChanged: _loadReviews),
        ),
        if (_similar.isNotEmpty) ...[
          SliverToBoxAdapter(
            child: Padding(
              padding: const EdgeInsets.fromLTRB(20, 28, 20, 14),
              child: Text('On the same shelf', style: AppTextStyles.h2),
            ),
          ),
          SliverToBoxAdapter(child: BookShelf(books: _similar, ledge: look.tint, coverWidth: 104)),
        ],
        SliverPadding(padding: EdgeInsets.only(bottom: 32 + MediaQuery.paddingOf(context).bottom)),
      ]),
    );
  }
}

/// The book on its topic's colour.
class _Front extends StatelessWidget {
  final BookModel book;
  final Color     tint;
  final double    percent;
  const _Front({required this.book, required this.tint, required this.percent});

  @override
  Widget build(BuildContext context) => Container(
    decoration: BoxDecoration(
      color: tint, borderRadius: const BorderRadius.vertical(bottom: Radius.circular(36))),
    padding: const EdgeInsets.fromLTRB(24, 8, 24, 28),
    child: Column(children: [
      BookCover(book: book, width: 168, percent: percent),
      const SizedBox(height: 26),
      Text(book.title, textAlign: TextAlign.center, maxLines: 4, overflow: TextOverflow.ellipsis,
        style: AppTextStyles.h1.copyWith(fontSize: 23, height: 1.18)),
      TextButton(
        onPressed: () => context.push('/author/${Uri.encodeComponent(book.author)}'),
        child: Text(book.author, textAlign: TextAlign.center,
          style: AppTextStyles.body.copyWith(
            fontSize: 16, fontWeight: FontWeight.w600, color: AppColors.primary)),
      ),
      if (book.ratingCount > 0)
        Row(mainAxisAlignment: MainAxisAlignment.center, children: [
          const Icon(AppIcons.star, size: 20, color: AppColors.orange600),
          const SizedBox(width: 4),
          Text(book.rating.toStringAsFixed(1), style: AppTextStyles.h3.copyWith(fontSize: 16)),
          Text('  from ${book.ratingCount} ${book.ratingCount == 1 ? 'reader' : 'readers'}',
            style: AppTextStyles.body),
        ]),
    ]),
  );
}

class _About extends StatefulWidget {
  final BookModel book;
  const _About({required this.book});

  @override
  State<_About> createState() => _AboutState();
}

class _AboutState extends State<_About> {
  bool _open = false;

  @override
  Widget build(BuildContext context) {
    final b     = widget.book;
    final about = b.description?.trim() ?? '';
    final facts = [
      ('Topic', b.category),
      if (b.publishedYear != null) ('Published', '${b.publishedYear}'),
      if (b.pageCount != null) ('Pages', '${b.pageCount}'),
      if (b.languages.isNotEmpty) ('Language', b.languages.join(', ')),
    ];
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Text('About this book', style: AppTextStyles.h2),
        const SizedBox(height: 10),
        if (about.isNotEmpty) ...[
          AnimatedSize(
            duration: const Duration(milliseconds: 200), curve: Curves.easeOutCubic,
            alignment: Alignment.topCenter,
            child: Text(about,
              maxLines: _open ? null : 5,
              overflow: _open ? TextOverflow.visible : TextOverflow.ellipsis,
              style: AppTextStyles.body.copyWith(fontSize: 16, height: 1.6)),
          ),
          if (about.length > 220)
            TextButton(
              onPressed: () => setState(() => _open = !_open),
              style: TextButton.styleFrom(padding: EdgeInsets.zero),
              child: Text(_open ? 'Show less' : 'Read more'),
            )
          else
            const SizedBox(height: 14),
        ],
        for (final (name, value) in facts)
          Padding(
            padding: const EdgeInsets.symmetric(vertical: 7),
            child: Row(crossAxisAlignment: CrossAxisAlignment.start, children: [
              SizedBox(width: 104, child: Text(name, style: AppTextStyles.body.copyWith(color: AppColors.textHint))),
              Expanded(child: Text(value,
                style: AppTextStyles.body.copyWith(fontWeight: FontWeight.w600))),
            ]),
          ),
      ],
    );
  }
}

class _Skeleton extends StatelessWidget {
  const _Skeleton();

  @override
  Widget build(BuildContext context) {
    Widget bar(double w, double h, [double r = AppRadius.sm]) => Container(
      width: w, height: h, margin: const EdgeInsets.only(bottom: 14),
      decoration: BoxDecoration(color: AppColors.white, borderRadius: BorderRadius.circular(r)));
    return Shimmer.fromColors(
      baseColor: AppColors.grey300, highlightColor: AppColors.grey100,
      child: Center(
        child: Column(children: [
          const SizedBox(height: 8),
          bar(168, 252), const SizedBox(height: 12), bar(220, 24), bar(130, 18),
          const SizedBox(height: 30), bar(340, 58, AppRadius.full), bar(340, 50, AppRadius.full),
        ]),
      ),
    );
  }
}
