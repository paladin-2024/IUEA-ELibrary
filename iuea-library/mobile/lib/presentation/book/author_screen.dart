import 'package:flutter/material.dart';
import 'package:iuea_library/core/constants/app_art.dart';
import '../../core/constants/app_text_styles.dart';
import '../../data/models/book_model.dart';
import '../../data/repositories/book_repository.dart';
import '../../data/services/api_service.dart';
import '../widgets/app_empty_state.dart';
import '../widgets/app_error_state.dart';
import '../widgets/book_card.dart';
import '../widgets/shimmer_card.dart';

class AuthorScreen extends StatefulWidget {
  final String authorName;
  const AuthorScreen({super.key, required this.authorName});

  @override
  State<AuthorScreen> createState() => _AuthorScreenState();
}

class _AuthorScreenState extends State<AuthorScreen> {
  List<BookModel>? _books;
  String?          _error;

  @override
  void initState() {
    super.initState();
    _load();
  }

  Future<void> _load() async {
    try {
      final books = await BookRepository(ApiService()).getBooksByAuthor(widget.authorName);
      if (mounted) setState(() { _books = books; _error = null; });
    } catch (e) {
      if (mounted) setState(() => _error = e.toString());
    }
  }

  @override
  Widget build(BuildContext context) {
    final books = _books;
    return Scaffold(
      body: RefreshIndicator(
        onRefresh: _load,
        child: CustomScrollView(physics: const AlwaysScrollableScrollPhysics(), slivers: [
          const SliverAppBar(pinned: true),
          SliverToBoxAdapter(
            child: Padding(
              padding: const EdgeInsets.fromLTRB(16, 4, 16, 24),
              child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                Text(widget.authorName, style: AppTextStyles.display),
                if (books != null && books.isNotEmpty) ...[
                  const SizedBox(height: 8),
                  Text('${books.length} ${books.length == 1 ? 'book' : 'books'} on Usomi', style: AppTextStyles.body),
                ],
              ]),
            ),
          ),
          if (books == null)
            _error != null
                ? SliverFillRemaining(child: AppErrorState(message: _error, onRetry: _load))
                : const SliverToBoxAdapter(child: ShimmerCardGrid())
          else if (books.isEmpty)
            const SliverFillRemaining(
              hasScrollBody: false,
              child: AppEmptyState(art: Art.notebook, title: 'No books by this author yet'))
          else
            SliverPadding(
              padding: const EdgeInsets.fromLTRB(16, 0, 16, 32),
              sliver: SliverCoverGrid.books(context, books)),
        ]),
      ),
    );
  }
}
