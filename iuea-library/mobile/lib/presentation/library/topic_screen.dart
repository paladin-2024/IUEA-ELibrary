import 'package:flutter/material.dart';
import 'package:iuea_library/core/constants/app_art.dart';
import 'package:iuea_library/core/constants/app_icons.dart';
import '../../core/constants/app_text_styles.dart';
import '../../data/models/book_model.dart';
import '../../data/repositories/book_repository.dart';
import '../../data/services/api_service.dart';
import '../widgets/app_empty_state.dart';
import '../widgets/app_error_state.dart';
import '../widgets/book_card.dart';
import '../widgets/shimmer_card.dart';

enum _Sort {
  popular('Best rated'), recent('Newest'), title('Title');
  final String label;
  const _Sort(this.label);
}

class TopicScreen extends StatefulWidget {
  final String topic;
  const TopicScreen({super.key, required this.topic});

  @override
  State<TopicScreen> createState() => _TopicScreenState();
}

class _TopicScreenState extends State<TopicScreen> {
  List<BookModel>? _books;
  String?          _error;
  _Sort            _sort = _Sort.popular;

  @override
  void initState() {
    super.initState();
    _load();
  }

  Future<void> _load() async {
    try {
      final books = await BookRepository(ApiService())
          .getBooks(filters: {'category': widget.topic, 'limit': 40});
      if (mounted) setState(() { _books = books; _error = null; });
    } catch (e) {
      if (mounted) setState(() => _error = e.toString());
    }
  }

  List<BookModel> _sorted(List<BookModel> books) => [...books]..sort((a, b) => switch (_sort) {
    _Sort.popular => b.rating.compareTo(a.rating),
    _Sort.recent  => (b.publishedYear ?? 0).compareTo(a.publishedYear ?? 0),
    _Sort.title   => a.title.compareTo(b.title),
  });

  @override
  Widget build(BuildContext context) {
    final look  = Art.forTopic(widget.topic);
    final books = _books;
    return Scaffold(
      body: RefreshIndicator(
        onRefresh: _load,
        child: CustomScrollView(physics: const AlwaysScrollableScrollPhysics(), slivers: [
          SliverAppBar(pinned: true, backgroundColor: look.tint),
          SliverToBoxAdapter(
            child: Container(
              decoration: BoxDecoration(
                color: look.tint, borderRadius: const BorderRadius.vertical(bottom: Radius.circular(36))),
              padding: const EdgeInsets.fromLTRB(20, 0, 12, 20),
              child: Row(children: [
                Expanded(
                  child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                    Text(widget.topic, style: AppTextStyles.display),
                    if (books != null && books.isNotEmpty) ...[
                      const SizedBox(height: 6),
                      Text('${books.length} ${books.length == 1 ? 'book' : 'books'}', style: AppTextStyles.body),
                    ],
                  ]),
                ),
                ArtImage(look.art, size: 116, pop: true),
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
                art: look.art, title: 'Nothing here yet',
                subtitle: 'New ${widget.topic} books will show up on this shelf.'))
          else ...[
            SliverToBoxAdapter(
              child: Align(
                alignment: Alignment.centerRight,
                child: Padding(
                  padding: const EdgeInsets.fromLTRB(16, 8, 8, 4),
                  child: MenuAnchor(
                    menuChildren: [
                      for (final s in _Sort.values)
                        MenuItemButton(onPressed: () => setState(() => _sort = s), child: Text(s.label)),
                    ],
                    builder: (_, menu, __) => TextButton.icon(
                      onPressed: () => menu.isOpen ? menu.close() : menu.open(),
                      iconAlignment: IconAlignment.end,
                      icon: const Icon(AppIcons.chevronDown, size: 20), label: Text(_sort.label)),
                  ),
                ),
              ),
            ),
            SliverPadding(
              padding: const EdgeInsets.fromLTRB(16, 4, 16, 32),
              sliver: SliverCoverGrid.books(context, _sorted(books))),
          ],
        ]),
      ),
    );
  }
}
