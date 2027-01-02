import 'package:flutter/material.dart';
import 'package:flutter_epub_viewer/flutter_epub_viewer.dart';
import '../../../core/constants/app_colors.dart';
import '../../../core/constants/app_text_styles.dart';

class ContentsSheet extends StatelessWidget {
  final List<EpubChapter>         chapters;
  final String?                   current;
  final ValueChanged<EpubChapter> onOpen;
  const ContentsSheet({super.key, required this.chapters, required this.current, required this.onOpen});

  static Iterable<(EpubChapter, int)> _flat(List<EpubChapter> list, [int depth = 0]) sync* {
    for (final c in list) {
      yield (c, depth);
      yield* _flat(c.subitems, depth + 1);
    }
  }

  @override
  Widget build(BuildContext context) {
    final rows = _flat(chapters).toList();
    return ListView(
      shrinkWrap: true,
      padding: const EdgeInsets.only(bottom: 24),
      children: [
        Padding(
          padding: const EdgeInsets.fromLTRB(20, 0, 20, 12),
          child: Text('Contents', style: AppTextStyles.h1),
        ),
        if (rows.isEmpty)
          Padding(
            padding: const EdgeInsets.fromLTRB(20, 0, 20, 24),
            child: Text('This book has no chapter list. Swipe to turn pages.', style: AppTextStyles.body),
          ),
        for (final (chapter, depth) in rows)
          ListTile(
            contentPadding: EdgeInsets.only(left: 20.0 + depth * 18, right: 20),
            title: Text(chapter.title.trim(), maxLines: 2, overflow: TextOverflow.ellipsis,
              style: (depth == 0 ? AppTextStyles.h3 : AppTextStyles.body).copyWith(
                fontSize: 16, color: chapter.title.trim() == current ? AppColors.primary : null)),
            onTap: () { Navigator.pop(context); onOpen(chapter); },
          ),
      ],
    );
  }
}
