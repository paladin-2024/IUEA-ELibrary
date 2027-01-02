import 'package:flutter/material.dart';
import 'package:iuea_library/core/constants/app_icons.dart';
import 'package:provider/provider.dart';
import '../../../core/constants/app_colors.dart';
import '../../../core/constants/app_text_styles.dart';
import '../../../providers/reader_provider.dart';

const _languages = {
  'English': 'Original', 'Swahili': 'Kiswahili', 'French': 'Français', 'Luganda': 'Oluganda',
  'Arabic': 'العربية', 'Kinyarwanda': 'Ikinyarwanda', 'Somali': 'Soomaali', 'Amharic': 'አማርኛ',
};

/// Picks the language the current page is shown and read aloud in.
Future<void> showLanguageSheet(BuildContext context) async {
  final reader = context.read<ReaderProvider>(), messenger = ScaffoldMessenger.of(context);
  final picked = await showModalBottomSheet<String>(
    context: context, isScrollControlled: true, useSafeArea: true, showDragHandle: true,
    backgroundColor: AppColors.surface,
    builder: (_) => _LanguageSheet(current: reader.readingLanguage),
  );
  if (picked == null || picked == reader.readingLanguage) return;
  if (reader.isPlaying) await reader.stopSpeaking();
  if (picked == 'English') return reader.setReadingLanguage(picked);
  if (!await reader.translateCurrentChapter(picked)) {
    reader.setReadingLanguage('English');
    messenger.showSnackBar(SnackBar(content: Text('Could not translate to $picked. Try again in a moment.')));
  }
}

class _LanguageSheet extends StatelessWidget {
  final String current;
  const _LanguageSheet({required this.current});

  @override
  Widget build(BuildContext context) => ListView(
    shrinkWrap: true,
    padding: const EdgeInsets.only(bottom: 24),
    children: [
      Padding(
        padding: const EdgeInsets.fromLTRB(20, 0, 20, 4),
        child: Text('Read it in', style: AppTextStyles.h1),
      ),
      Padding(
        padding: const EdgeInsets.fromLTRB(20, 0, 20, 12),
        child: Text('Translated by machine, so check anything important.', style: AppTextStyles.body),
      ),
      for (final MapEntry(key: name, value: own) in _languages.entries)
        ListTile(
          contentPadding: const EdgeInsets.symmetric(horizontal: 20),
          selected: name == current,
          title: Text(name, style: AppTextStyles.h3.copyWith(
            fontSize: 16, color: name == current ? AppColors.primary : null)),
          subtitle: own == name ? null : Text(own, style: AppTextStyles.bodySmall),
          trailing: name == current ? const Icon(AppIcons.check, color: AppColors.primary) : null,
          onTap: () => Navigator.pop(context, name),
        ),
    ],
  );
}
