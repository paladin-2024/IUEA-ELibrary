import 'package:flutter/material.dart';
import 'package:iuea_library/core/constants/app_art.dart';
import 'package:iuea_library/core/constants/app_icons.dart';
import 'package:provider/provider.dart';
import '../../core/constants/api_constants.dart';
import '../../core/constants/app_colors.dart';
import '../../core/constants/app_spacing.dart';
import '../../core/constants/app_text_styles.dart';
import '../../data/models/book_model.dart';
import '../../data/services/api_service.dart';
import '../../providers/book_provider.dart';
import '../../providers/reader_provider.dart';
import '../widgets/app_error_state.dart';
import '../widgets/book_card.dart';
import '../widgets/loading_widget.dart';
import 'widgets/language_switcher_sheet.dart';

// The phone's voice engine treats 0.5 as normal speed.
final _speeds = {0.25: '0.5x', 0.4: '0.8x', 0.5: '1x', 0.7: '1.4x', 1.0: '2x'};

/// A spoken introduction to the book, with its words on screen.
class AudioPlayerScreen extends StatefulWidget {
  final String bookId;
  const AudioPlayerScreen({super.key, required this.bookId});

  @override
  State<AudioPlayerScreen> createState() => _AudioPlayerScreenState();
}

class _AudioPlayerScreenState extends State<AudioPlayerScreen> {
  late final ReaderProvider _reader = context.read<ReaderProvider>();
  BookModel?   _book;
  bool         _failed = false;
  List<String> _parts  = [];
  int          _at     = 0;

  @override
  void initState() {
    super.initState();
    WidgetsBinding.instance.addPostFrameCallback((_) => _open());
  }

  Future<void> _open() async {
    setState(() => _failed = false);
    final books = context.read<BookProvider>();
    await _reader.initTts();
    final book = await books.getBook(widget.bookId);
    if (!mounted) return;
    if (book == null) return setState(() => _failed = true);

    _reader.currentBook = book;
    await _reader.loadProgress(book.id);
    String? text;
    try {
      final res = await ApiService().get(ApiConstants.audioNarrate(book.id));
      text = ((res.data as Map)['narration'] as String?)?.trim();
    } catch (_) {} // no assistant available: introduce it from what we know
    if (!mounted) return;
    setState(() { _book = book; _parts = splitForSpeech((text ?? '').isEmpty ? _fromDetails(book) : text!); });
    _reader.setCurrentChapterText(_parts.first);
    _reader.setChunkCompletionCallback(() { if (mounted && _at + 1 < _parts.length) _play(_at + 1); });
  }

  @override
  void dispose() {
    _reader.clearChunkCompletionCallback();
    _reader.stopSpeaking();
    super.dispose();
  }

  Future<void> _play(int i) async {
    if (_reader.isPlaying) await _reader.stopSpeaking();
    if (!mounted) return;
    setState(() => _at = i);
    await _reader.setCurrentChapterText(_parts[i]);
    if (mounted && _at == i) _reader.speakCurrentChapter();
  }

  static String _fromDetails(BookModel b) => [
    '${b.title}, by ${b.author}.',
    if (b.publishedYear != null) 'Published in ${b.publishedYear}.',
    if ((b.description ?? '').isNotEmpty) b.description!.trim()
    else 'You will find it with our ${b.category} books.',
  ].join(' ');

  @override
  Widget build(BuildContext context) {
    final r    = context.watch<ReaderProvider>();
    final book = _book;
    if (book == null) {
      return Scaffold(
        appBar: AppBar(),
        body: _failed ? AppErrorState(art: Art.headphone, onRetry: _open) : const LoadingWidget());
    }
    final tint = Art.forTopic(book.category).tint;

    return Scaffold(
      appBar: AppBar(backgroundColor: tint, actions: [
        TextButton.icon(
          onPressed: () => showLanguageSheet(context),
          icon: const Icon(AppIcons.translate, size: 20), label: Text(r.readingLanguage)),
        const SizedBox(width: 8),
      ]),
      body: Column(children: [
        Container(
          color: tint,
          padding: const EdgeInsets.fromLTRB(20, 4, 20, 22),
          child: Row(children: [
            BookCover(book: book, width: 84, percent: 0),
            const SizedBox(width: 18),
            Expanded(
              child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                Text(book.title, maxLines: 3, overflow: TextOverflow.ellipsis, style: AppTextStyles.h2),
                const SizedBox(height: 4),
                Text('A short introduction', style: AppTextStyles.body),
              ]),
            ),
          ]),
        ),
        Expanded(
          child: ListView.builder(
            padding: const EdgeInsets.symmetric(vertical: 14),
            itemCount: _parts.length,
            itemBuilder: (_, i) => InkWell(
              onTap: () => _play(i),
              child: Padding(
                padding: const EdgeInsets.symmetric(horizontal: 24, vertical: 10),
                child: i == _at && r.isTranslating
                    ? const Center(child: CircularProgressIndicator())
                    : Text(i == _at ? r.translatedContent ?? _parts[i] : _parts[i],
                        textDirection: i == _at && r.translatedContent != null && r.readingLanguage == 'Arabic'
                            ? TextDirection.rtl : null,
                        style: AppTextStyles.readingBody.copyWith(
                          height: 1.6, color: i == _at ? AppColors.ink900 : AppColors.ink500)),
              ),
            ),
          ),
        ),
        Container(
          decoration: const BoxDecoration(
            color: AppColors.ink900,
            borderRadius: BorderRadius.vertical(top: Radius.circular(AppRadius.xxxl))),
          padding: EdgeInsets.fromLTRB(16, 16, 16, 16 + MediaQuery.paddingOf(context).bottom),
          child: Row(children: [
            SizedBox(
              width: 64,
              child: PopupMenuButton<double>(
                tooltip: 'Speed', initialValue: r.playbackSpeed, onSelected: r.setPlaybackSpeed,
                itemBuilder: (_) => [
                  for (final s in _speeds.entries) PopupMenuItem(value: s.key, child: Text(s.value))],
                child: SizedBox(height: 48, child: Center(child: Text(_speeds[r.playbackSpeed] ?? '1x',
                  style: AppTextStyles.button))),
              ),
            ),
            const Spacer(),
            _skip('Previous part', AppIcons.rewind, _at > 0 ? () => _play(_at - 1) : null),
            const SizedBox(width: 12),
            IconButton.filled(
              tooltip: r.isPlaying ? 'Stop' : 'Play', iconSize: 32, padding: const EdgeInsets.all(18),
              style: IconButton.styleFrom(
                backgroundColor: AppColors.gold500, foregroundColor: AppColors.ink900),
              onPressed: r.isPlaying ? r.stopSpeaking : () => _play(_at),
              icon: Icon(r.isPlaying ? AppIcons.stop : AppIcons.play)),
            const SizedBox(width: 12),
            _skip('Next part', AppIcons.skipForward, _at + 1 < _parts.length ? () => _play(_at + 1) : null),
            const Spacer(),
            SizedBox(width: 64, child: Text('${_at + 1} of ${_parts.length}', textAlign: TextAlign.center,
              style: AppTextStyles.label.copyWith(color: AppColors.white))),
          ]),
        ),
      ]),
    );
  }

  Widget _skip(String tip, IconData icon, VoidCallback? onTap) => IconButton(
    tooltip: tip, iconSize: 28, color: AppColors.white, disabledColor: AppColors.ink500,
    onPressed: onTap, icon: Icon(icon));
}

/// Paragraph-sized parts that end on a sentence, so the voice never stops mid-thought.
List<String> splitForSpeech(String text, {int size = 320}) {
  final parts = <String>[];
  var part = '';
  for (final sentence in text.split(RegExp(r'(?<=[.!?])\s+|\n+'))) {
    if (part.isNotEmpty && part.length + sentence.length > size) {
      parts.add(part);
      part = '';
    }
    part = '$part $sentence'.trim();
  }
  return [...parts, if (part.isNotEmpty || parts.isEmpty) part];
}
