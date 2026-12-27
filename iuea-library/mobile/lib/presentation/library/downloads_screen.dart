import 'package:flutter/material.dart';
import 'package:go_router/go_router.dart';
import 'package:iuea_library/core/constants/app_art.dart';
import 'package:iuea_library/core/constants/app_icons.dart';
import '../../core/constants/app_colors.dart';
import '../../core/constants/app_text_styles.dart';
import '../../data/services/download_service.dart';
import '../widgets/app_empty_state.dart';
import '../widgets/book_card.dart';
import '../widgets/loading_widget.dart';

class DownloadsScreen extends StatefulWidget {
  const DownloadsScreen({super.key});

  @override
  State<DownloadsScreen> createState() => _DownloadsScreenState();
}

class _DownloadsScreenState extends State<DownloadsScreen> {
  final _service = DownloadService();
  List<DownloadedBook>? _books;

  @override
  void initState() {
    super.initState();
    _load();
  }

  Future<void> _load() async {
    final books = await _service.getDownloads();
    if (mounted) setState(() => _books = books);
  }

  Future<void> _remove(DownloadedBook book) async {
    final sure = await showDialog<bool>(
      context: context,
      builder: (ctx) => AlertDialog(
        title: const Text('Remove from this phone?'),
        content: Text('${book.title} stays in My books. You can download it again.'),
        actions: [
          TextButton(onPressed: () => Navigator.pop(ctx, false), child: const Text('Keep it')),
          TextButton(
            style: TextButton.styleFrom(foregroundColor: AppColors.error),
            onPressed: () => Navigator.pop(ctx, true), child: const Text('Remove')),
        ],
      ),
    );
    if (sure != true) return;
    await _service.deleteDownload(book.id);
    await _load();
  }

  @override
  Widget build(BuildContext context) {
    final books = _books;
    final mb    = (books ?? const []).fold<int>(0, (sum, b) => sum + b.fileSizeBytes) / (1024 * 1024);
    return Scaffold(
      appBar: AppBar(title: const Text('Offline books')),
      body: books == null
          ? const LoadingWidget()
          : books.isEmpty
              ? AppEmptyState(
                  art: Art.folder, title: 'Take a book offline',
                  subtitle: 'Books you open or download are kept here, ready without data.',
                  actionLabel: 'Find a book', onAction: () => context.go('/search'))
              : ListView(padding: const EdgeInsets.only(bottom: 104), children: [
                  Padding(
                    padding: const EdgeInsets.fromLTRB(16, 0, 16, 12),
                    child: Text('${books.length} ${books.length == 1 ? 'book' : 'books'} using '
                      '${mb.toStringAsFixed(1)} MB on this phone', style: AppTextStyles.body),
                  ),
                  for (final b in books)
                    InkWell(
                      onTap: () => context.push('/reader/${b.id}'),
                      child: Padding(
                        padding: const EdgeInsets.fromLTRB(16, 10, 4, 10),
                        child: Row(children: [
                          BookCover(book: b.toBook(), width: 56),
                          const SizedBox(width: 16),
                          Expanded(
                            child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                              Text(b.title, maxLines: 2, overflow: TextOverflow.ellipsis,
                                style: AppTextStyles.h3.copyWith(fontSize: 16)),
                              const SizedBox(height: 2),
                              Text('${b.author}, ${b.sizeLabel}', maxLines: 1, overflow: TextOverflow.ellipsis,
                                style: AppTextStyles.bodySmall),
                            ]),
                          ),
                          IconButton(
                            tooltip: 'Remove ${b.title} from this phone', onPressed: () => _remove(b),
                            icon: const Icon(AppIcons.delete, size: 22, color: AppColors.ink500)),
                        ]),
                      ),
                    ),
                ]),
    );
  }
}
