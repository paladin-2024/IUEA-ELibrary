import 'package:flutter/material.dart';
import 'package:go_router/go_router.dart';
import 'package:iuea_library/core/constants/app_art.dart';
import 'package:iuea_library/core/constants/app_icons.dart';
import '../../core/constants/app_colors.dart';
import '../../core/constants/app_spacing.dart';
import '../../core/constants/app_text_styles.dart';
import '../../data/models/progress_model.dart';
import '../../data/repositories/progress_repository.dart';
import '../../data/services/api_service.dart';
import '../widgets/app_empty_state.dart';
import '../widgets/app_error_state.dart';
import '../widgets/book_card.dart';
import '../widgets/shimmer_card.dart';

enum _Shelf {
  all('All'), reading('Reading'), later('For later'), finished('Finished');

  final String label;
  const _Shelf(this.label);

  bool holds(ProgressModel p) => switch (this) {
    all      => true,
    reading  => !p.isCompleted && p.percentComplete > 0,
    later    => !p.isCompleted && p.percentComplete == 0,
    finished => p.isCompleted,
  };
}

class MyLibraryScreen extends StatefulWidget {
  const MyLibraryScreen({super.key});

  @override
  State<MyLibraryScreen> createState() => _MyLibraryScreenState();
}

class _MyLibraryScreenState extends State<MyLibraryScreen> {
  final _repo = ProgressRepository(ApiService());
  List<ProgressModel>? _books; // null while loading
  String?              _error;
  _Shelf               _shelf = _Shelf.all;

  @override
  void initState() {
    super.initState();
    _load();
  }

  Future<void> _load() async {
    try {
      final all = await _repo.getAllProgress();
      if (mounted) {
        setState(() {
          // Un-saved books that were never opened leave a bare record behind; skip those.
          _books = all.where((p) => p.book != null && (p.isSaved || p.percentComplete > 0)).toList();
          _error = null;
        });
      }
    } catch (e) {
      if (mounted) setState(() => _error = e.toString());
    }
  }

  @override
  Widget build(BuildContext context) {
    final books = _books;
    final shown = books?.where(_shelf.holds).toList() ?? const [];

    return Scaffold(
      backgroundColor: AppColors.surface,
      body: SafeArea(
        bottom: false,
        child: RefreshIndicator(
          onRefresh: _load,
          child: CustomScrollView(
            physics: const AlwaysScrollableScrollPhysics(),
            slivers: [
              SliverToBoxAdapter(
                child: Padding(
                  padding: const EdgeInsets.fromLTRB(16, 16, 8, 12),
                  child: Row(children: [
                    Expanded(child: Text('My books', style: AppTextStyles.display)),
                    TextButton.icon(
                      onPressed: () => context.push('/library/downloads'),
                      icon:  const Icon(AppIcons.downloadDone, size: 20),
                      label: const Text('Offline'),
                    ),
                  ]),
                ),
              ),
              if (books == null)
                _error != null
                    ? SliverFillRemaining(child: AppErrorState(message: _error, onRetry: _load))
                    : const SliverToBoxAdapter(child: ShimmerCardGrid())
              else if (books.isEmpty)
                SliverFillRemaining(
                  hasScrollBody: false,
                  child: AppEmptyState(
                    art:         Art.bookmark,
                    title:       'Your shelf is waiting',
                    subtitle:    'Books you start or save for later live here.',
                    actionLabel: 'Find a book',
                    onAction:    () => context.go('/search'),
                  ),
                )
              else ...[
                SliverToBoxAdapter(
                  child: SingleChildScrollView(
                    scrollDirection: Axis.horizontal,
                    padding: const EdgeInsets.fromLTRB(16, 0, 8, 20),
                    child: Row(children: [
                      for (final s in _Shelf.values)
                        Padding(
                          padding: const EdgeInsets.only(right: 8),
                          child: ChoiceChip(
                            label:         Text('${s.label}  ${books.where(s.holds).length}'),
                            selected:      s == _shelf,
                            showCheckmark: false,
                            labelStyle: AppTextStyles.label.copyWith(
                              fontSize: 14,
                              color: s == _shelf ? AppColors.white : AppColors.ink900),
                            onSelected: (_) => setState(() => _shelf = s),
                          ),
                        ),
                    ]),
                  ),
                ),
                if (shown.isEmpty)
                  SliverFillRemaining(
                    hasScrollBody: false,
                    child: AppEmptyState(
                      art: _shelf == _Shelf.finished ? Art.trophy : Art.notebook,
                      title: _shelf == _Shelf.finished
                          ? 'Your first finish goes here' : 'Nothing on this shelf yet',
                    ),
                  )
                else
                  SliverPadding(
                    padding: const EdgeInsets.fromLTRB(16, 4, 16, 104),
                    sliver: _grid(context, shown),
                  ),
              ],
            ],
          ),
        ),
      ),
    );
  }

  Widget _grid(BuildContext context, List<ProgressModel> shown) => SliverLayoutBuilder(
    builder: (context, box) {
      const gap  = 18.0;
      final cols = (box.crossAxisExtent / 120).floor().clamp(3, 8);
      final w    = (box.crossAxisExtent - gap * (cols - 1)) / cols;
      return SliverGrid.builder(
        gridDelegate: SliverGridDelegateWithFixedCrossAxisCount(
          crossAxisCount:   cols,
          crossAxisSpacing: gap,
          mainAxisSpacing:  AppSpacing.md,
          mainAxisExtent:   w * 1.5 + 14 + MediaQuery.textScalerOf(context).scale(38),
        ),
        itemCount: shown.length,
        itemBuilder: (context, i) {
          final p = shown[i];
          return InkWell(
            onTap: () => p.percentComplete > 0 && !p.isCompleted
                ? context.push('/reader/${p.bookId}')
                : context.push('/books/${p.bookId}'),
            onLongPress: () => context.push('/books/${p.bookId}'),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                BookCover(book: p.book!, width: w, percent: p.percentComplete),
                const SizedBox(height: 10),
                Text(p.book!.title, maxLines: 2, overflow: TextOverflow.ellipsis,
                  style: AppTextStyles.label.copyWith(color: AppColors.textPrimary, height: 1.25)),
              ],
            ),
          );
        },
      );
    },
  );
}
