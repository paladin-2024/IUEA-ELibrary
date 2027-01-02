import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import '../../core/constants/app_colors.dart';
import '../../core/constants/app_icons.dart';
import '../../core/constants/app_spacing.dart';
import '../../core/constants/app_text_styles.dart';
import '../../data/models/book_model.dart';

/// Copyable reference for the book.
class CitationSheet extends StatefulWidget {
  final BookModel book;
  const CitationSheet({super.key, required this.book});

  @override
  State<CitationSheet> createState() => _CitationSheetState();
}

class _CitationSheetState extends State<CitationSheet> {
  String _format = 'APA';
  static const _formats = ['APA', 'MLA', 'Chicago', 'Harvard', 'BibTeX'];

  String _citation(BookModel b) {
    final year   = b.publishedYear ?? 'n.d.';
    final author = b.author;
    final title  = b.title;
    switch (_format) {
      case 'MLA':
        return '$author. $title. $year.';
      case 'Chicago':
        return '$author. $title. $year.';
      case 'Harvard':
        return '$author ($year) $title.';
      case 'BibTeX':
        final key =
            author.split(' ').last.toLowerCase() + year.toString();
        return '@book{$key,\n  author={$author},\n  title={$title},\n  year={$year}\n}';
      default:
        return '$author ($year). $title.';
    }
  }

  @override
  Widget build(BuildContext context) {
    final text = _citation(widget.book);
    return SafeArea(
      child: Padding(
        padding: const EdgeInsets.fromLTRB(20, 0, 20, 20),
        child: Column(
          mainAxisSize: MainAxisSize.min,
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            Text('Cite this book', style: AppTextStyles.h2),
            const SizedBox(height: 14),
            Wrap(spacing: 8, children: [
              for (final f in _formats)
                ChoiceChip(
                  label: Text(f), selected: f == _format, showCheckmark: false,
                  labelStyle: AppTextStyles.label.copyWith(
                    fontSize: 14, color: f == _format ? AppColors.white : AppColors.ink900),
                  onSelected: (_) => setState(() => _format = f),
                ),
            ]),
            const SizedBox(height: 14),
            Container(
              padding: const EdgeInsets.all(16),
              decoration: BoxDecoration(
                color: AppColors.violet100, borderRadius: BorderRadius.circular(AppRadius.xl)),
              child: SelectableText(text, style: AppTextStyles.body),
            ),
            const SizedBox(height: 16),
            ElevatedButton.icon(
              onPressed: () {
                Clipboard.setData(ClipboardData(text: text));
                Navigator.pop(context);
                ScaffoldMessenger.of(context)
                    .showSnackBar(const SnackBar(content: Text('Citation copied')));
              },
              icon:  const Icon(AppIcons.copy, size: 20),
              label: const Text('Copy citation'),
            ),
          ],
        ),
      ),
    );
  }
}
