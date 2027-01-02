import 'package:flutter/material.dart';
import 'package:flutter_epub_viewer/flutter_epub_viewer.dart';
import 'package:iuea_library/core/constants/app_icons.dart';
import 'package:provider/provider.dart';
import '../../core/constants/app_colors.dart';
import '../../core/constants/app_spacing.dart';
import '../../core/constants/app_text_styles.dart';
import '../../providers/reader_provider.dart';

typedef PageLook = ({String label, Color page, Color text});

const _pages = <String, PageLook>{
  'white': (label: 'Paper', page: AppColors.readerLight, text: AppColors.ink900),
  'sepia': (label: 'Sepia', page: AppColors.readerSepia, text: Color(0xFF3B2A1A)),
  'dark':  (label: 'Night', page: AppColors.readerDark,  text: Color(0xFFE9E6F7)),
};

// 'dyslexic' is the stored id; the look is wider letter and word spacing.
const _fonts = {'serif': 'Classic', 'sans': 'Modern', 'dyslexic': 'Easy read'};

PageLook pageLook(ReaderProvider r) => _pages[r.theme] ?? _pages['white']!;

TextStyle readingText(ReaderProvider r, {String? font, double? size}) {
  final f = font ?? r.fontFamily, s = size ?? r.fontSize, easy = f == 'dyslexic';
  return TextStyle(
    fontFamily: f == 'serif' ? 'Lora' : 'DMSans', fontSize: s, height: r.lineHeight,
    letterSpacing: easy ? s * 0.05 : 0, wordSpacing: easy ? s * 0.16 : 0, color: pageLook(r).text);
}

/// The same look as [readingText], as CSS for the EPUB web view.
EpubTheme epubTheme(ReaderProvider r) {
  final look = pageLook(r), easy = r.fontFamily == 'dyslexic';
  // Every key is always sent: the viewer appends rules and never removes old ones.
  final css = {
    'font-family':    '${r.fontFamily == 'serif' ? 'serif' : 'sans-serif'} !important',
    'line-height':    '${r.lineHeight} !important',
    'letter-spacing': '${easy ? '0.05em' : 'normal'} !important',
    'word-spacing':   '${easy ? '0.16em' : 'normal'} !important',
  };
  final hex = (look.text.toARGB32() & 0xFFFFFF).toRadixString(16).padLeft(6, '0');
  return EpubTheme.custom(
    backgroundDecoration: BoxDecoration(color: look.page),
    foregroundColor:      look.text,
    customCss:            {'body': {'color': '#$hex !important', ...css}, 'p, li, blockquote, dd, td': css},
  );
}

/// Font, size, spacing and page colour. Used in the reader and in Profile.
class ReadingStyleControls extends StatelessWidget {
  const ReadingStyleControls({super.key});

  @override
  Widget build(BuildContext context) {
    final r = context.watch<ReaderProvider>();
    return Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
      Row(children: [
        for (final f in _fonts.entries) ...[
          if (f.key != _fonts.keys.first) const SizedBox(width: 10),
          Expanded(child: _Choice(
            selected: r.fontFamily == f.key, label: f.value, fill: AppColors.white,
            onTap: () => r.setFontFamily(f.key),
            child: Text('Aa', style: readingText(r, font: f.key, size: 24)
                .copyWith(height: 1.1, color: AppColors.ink900)),
          )),
        ],
      ]),
      const SizedBox(height: 20),
      _slider('Text size', '${r.fontSize.round()}', r.fontSize, 14, 24, 10, r.setFontSize),
      _slider('Line spacing', r.lineHeight.toStringAsFixed(1), r.lineHeight, 1.2, 2.0, 8, r.setLineHeight),
      const SizedBox(height: 12),
      Row(children: [
        for (final p in _pages.entries) ...[
          if (p.key != _pages.keys.first) const SizedBox(width: 10),
          Expanded(child: _Choice(
            selected: r.theme == p.key, label: p.value.label, fill: p.value.page,
            onTap: () => r.setTheme(p.key),
            child: Icon(r.theme == p.key ? AppIcons.check : AppIcons.textSize, color: p.value.text, size: 24),
          )),
        ],
      ]),
    ]);
  }

  Widget _slider(String label, String shown, double value, double min, double max, int steps,
      ValueChanged<double> onChanged) => Column(children: [
    Row(children: [
      Expanded(child: Text(label, style: AppTextStyles.h3.copyWith(fontSize: 15))),
      Text(shown, style: AppTextStyles.h3.copyWith(fontSize: 15, color: AppColors.primary)),
    ]),
    Slider(
      value: value.clamp(min, max), min: min, max: max, divisions: steps,
      semanticFormatterCallback: (v) => '$label ${v.toStringAsFixed(1)}', onChanged: onChanged),
  ]);
}

class _Choice extends StatelessWidget {
  final bool         selected;
  final String       label;
  final Color        fill;
  final Widget       child;
  final VoidCallback onTap;
  const _Choice({required this.selected, required this.label, required this.fill,
    required this.child, required this.onTap});

  @override
  Widget build(BuildContext context) => Semantics(
    button: true, selected: selected, label: label, excludeSemantics: true, onTap: onTap,
    child: Column(children: [
      Material(
        color: fill,
        shape: RoundedRectangleBorder(
          borderRadius: BorderRadius.circular(AppRadius.lg),
          side: BorderSide(color: selected ? AppColors.primary : AppColors.line, width: selected ? 2.5 : 1)),
        clipBehavior: Clip.antiAlias,
        child: InkWell(onTap: onTap,
          child: SizedBox(height: 64, width: double.infinity, child: Center(child: child))),
      ),
      const SizedBox(height: 6),
      Text(label, style: AppTextStyles.label.copyWith(
        color: selected ? AppColors.primary : AppColors.textSecondary)),
    ]),
  );
}
