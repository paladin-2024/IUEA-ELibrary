import 'dart:async';
import 'dart:io';
import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:flutter_epub_viewer/flutter_epub_viewer.dart';
import 'package:go_router/go_router.dart';
import 'package:iuea_library/core/constants/app_art.dart';
import 'package:iuea_library/core/constants/app_icons.dart';
import 'package:provider/provider.dart';
import '../../core/constants/app_colors.dart';
import '../../core/constants/app_text_styles.dart';
import '../../data/models/book_model.dart';
import '../../data/services/download_service.dart';
import '../../providers/book_provider.dart';
import '../../providers/reader_provider.dart';
import '../widgets/app_empty_state.dart';
import '../widgets/app_error_state.dart';
import '../widgets/book_card.dart';
import '../widgets/loading_widget.dart';
import '../widgets/reading_style.dart';
import 'widgets/chatbot_sheet.dart';
import 'widgets/language_switcher_sheet.dart';
import 'widgets/table_of_contents_sheet.dart';

class ReaderScreen extends StatefulWidget {
  final String bookId;
  const ReaderScreen({super.key, required this.bookId});

  @override
  State<ReaderScreen> createState() => _ReaderScreenState();
}

enum _Stage { opening, downloading, reading, noFile, failed }

class _ReaderScreenState extends State<ReaderScreen> {
  final _epub = EpubController();
  late final ReaderProvider _reader = context.read<ReaderProvider>();

  _Stage     _stage    = _Stage.opening;
  double     _progress = 0;
  bool       _rendered = false; // the web view has drawn its first page
  bool       _listenOn = false; // read the next page aloud once its text arrives
  BookModel? _book;
  String?    _path;
  Timer?     _autoSave, _slowOpen, _textDebounce;
  List<EpubChapter> _chapters = [];
  String?    _chapterTitle;
  double?    _resumeAt; // the web reader saves a percentage, not a place inside the file
  (double, String, String, double)? _applied; // look last sent to the web view

  @override
  void initState() {
    super.initState();
    WidgetsBinding.instance.addPostFrameCallback((_) => _open());
  }

  Future<void> _open() async {
    final books = context.read<BookProvider>(), files = DownloadService();
    setState(() => _stage = _Stage.opening);
    _reader.initTts();
    _reader.loadReadingPrefs();

    var (book, path) = await (books.getBook(widget.bookId), files.getLocalPath(widget.bookId)).wait;
    // Offline: the download record knows enough to open the file.
    if (book == null && path != null) {
      book = (await files.getDownloads()).where((d) => d.id == widget.bookId).firstOrNull?.toBook();
    }
    if (!mounted) return;
    if (book == null) return setState(() => _stage = _Stage.failed);

    _book = _reader.currentBook = book;
    await _reader.loadProgress(book.id);
    if (!mounted) return;
    if (_reader.currentCfi == null && _reader.percentComplete > 0) _resumeAt = _reader.percentComplete;
    if (book.fileFormat == 'pdf' || (path == null && (book.fileUrl ?? '').isEmpty)) {
      return setState(() => _stage = _Stage.noFile);
    }
    if (path == null) {
      setState(() { _stage = _Stage.downloading; _progress = 0; });
      try {
        path = (await files.downloadBook(book,
          onProgress: (p) { if (mounted) setState(() => _progress = p); })).localPath;
      } catch (_) {
        if (mounted) setState(() => _stage = _Stage.failed);
        return;
      }
      if (!mounted) return;
    }
    setState(() { _path = path; _stage = _Stage.reading; });
    _slowOpen = Timer(const Duration(seconds: 60), () {
      if (mounted && !_rendered) setState(() => _stage = _Stage.failed);
    });
    _autoSave = Timer.periodic(const Duration(seconds: 30), (_) => _reader.saveProgress(book!.id));
    // At the end of a page read aloud, turn it and carry on.
    _reader.setChunkCompletionCallback(() { _listenOn = true; _epub.next(); });
  }

  @override
  void dispose() {
    _autoSave?.cancel();
    _slowOpen?.cancel();
    _textDebounce?.cancel();
    _reader.removeListener(_applyLook);
    _reader.clearChunkCompletionCallback();
    if (_stage == _Stage.reading) _reader.saveProgress(_book!.id);
    super.dispose();
  }

  void _onRendered() {
    _slowOpen?.cancel();
    if (!mounted || _rendered) return;
    setState(() => _rendered = true);
    _reader.addListener(_applyLook);
    _applyLook();
    _readPageText();
  }

  /// Pushes font, size and colour into the web view without reloading the book.
  void _applyLook() {
    final now = (_reader.fontSize, _reader.theme, _reader.fontFamily, _reader.lineHeight);
    if (!mounted || now == _applied) return;
    if (now.$1 != _applied?.$1) _epub.setFontSize(fontSize: _reader.fontSize);
    _epub.updateTheme(theme: epubTheme(_reader));
    _applied = now;
  }

  /// Percentages only work once the viewer has measured the whole book.
  void _onMeasured() {
    final at = _resumeAt;
    _resumeAt = null;
    if (at != null) _epub.toProgressPercentage((at / 100).clamp(0, 1));
  }

  void _onMoved(EpubLocation at) {
    if (_resumeAt != null) return; // still on page one, about to jump: must not overwrite the saved place
    final i = _chapters.lastIndexWhere((c) {
      final file = c.href.split('#').first;
      return (file.isNotEmpty && at.startCfi.contains(file)) || (c.id.isNotEmpty && at.startCfi.contains(c.id));
    });
    if (i >= 0) _chapterTitle = _chapters[i].title.trim();
    final pages = _book?.pageCount ?? 0;
    _reader.setPositionFromEpub(
      at.startCfi, pages > 0 ? (at.progress * pages).round().clamp(1, pages) : 0,
      at.progress * 100, i >= 0 ? i : _reader.currentChapter);
    _readPageText();
  }

  /// The visible text feeds translation, read-aloud and the assistant.
  void _readPageText() {
    _textDebounce?.cancel();
    _textDebounce = Timer(const Duration(milliseconds: 600), () async {
      try {
        final text = (await _epub.extractCurrentPageText()).text;
        if (!mounted || text == null || text.isEmpty) return;
        await _reader.setCurrentChapterText(text);
        if (mounted && _listenOn) {
          _listenOn = false;
          _reader.speakCurrentChapter();
        }
      } catch (_) {}
    });
  }

  void _toggleListen() {
    if (_reader.isPlaying || _listenOn) {
      _listenOn = false;
      _reader.stopSpeaking();
    } else {
      _reader.speakCurrentChapter();
    }
  }

  void _sheet(Widget child) => showModalBottomSheet<void>(
    context: context, isScrollControlled: true, useSafeArea: true, showDragHandle: true,
    backgroundColor: AppColors.surface, builder: (_) => child);

  @override
  Widget build(BuildContext context) => switch (_stage) {
    _Stage.opening     => const Scaffold(body: LoadingWidget()),
    _Stage.failed      => Scaffold(appBar: AppBar(), body: AppErrorState(art: Art.notebook, onRetry: _open)),
    _Stage.downloading => _Fetching(book: _book!, progress: _progress),
    _Stage.noFile      => Scaffold(
      appBar: AppBar(),
      body: AppEmptyState(
        art: Art.headphone,
        title: _book!.fileFormat == 'pdf' ? 'This one is a PDF' : 'No copy to read yet',
        subtitle: _book!.fileFormat == 'pdf'
            ? 'Usomi cannot open PDFs in the app yet. You can still hear an introduction.'
            : 'You can still hear an introduction to it.',
        actionLabel: 'Hear the introduction',
        onAction: () => context.pushReplacement('/audio/${_book!.id}'),
      )),
    _Stage.reading     => _page(context),
  };

  Widget _page(BuildContext context) {
    final r    = context.watch<ReaderProvider>();
    final look = pageLook(r);
    final dark = r.theme == 'dark';
    final soft = look.text.withValues(alpha: 0.72);
    final showTranslation = r.translatedContent != null || (r.isTranslating && _rendered);

    return AnnotatedRegion<SystemUiOverlayStyle>(
      value: dark ? SystemUiOverlayStyle.light : SystemUiOverlayStyle.dark,
      child: Scaffold(
        backgroundColor: look.page,
        body: SafeArea(
          child: IconTheme(
            data: IconThemeData(color: look.text, size: 24),
            child: Column(children: [
              Row(children: [
                IconButton(
                  tooltip: 'Back', color: look.text, onPressed: () => context.pop(),
                  icon: const Icon(AppIcons.arrowBack)),
                Expanded(
                  child: Column(children: [
                    Text(_book!.title, maxLines: 1, overflow: TextOverflow.ellipsis,
                      style: AppTextStyles.label.copyWith(fontSize: 14, color: look.text)),
                    if (_chapterTitle?.isNotEmpty ?? false)
                      Text(_chapterTitle!, maxLines: 1, overflow: TextOverflow.ellipsis,
                        style: AppTextStyles.bodySmall.copyWith(color: soft, height: 1.3)),
                  ]),
                ),
                IconButton(
                  tooltip: 'Ask about this book',
                  onPressed: () => showUsomiChat(context, _book!.id),
                  icon: const ArtImage(Art.chat, size: 30)),
              ]),
              Expanded(
                child: Stack(children: [
                  Positioned.fill(
                    child: EpubViewer(
                      epubSource:     EpubSource.fromFile(File(_path!)),
                      epubController: _epub,
                      initialCfi:     r.currentCfi,
                      displaySettings: EpubDisplaySettings(
                        fontSize: r.fontSize.toInt(), spread: EpubSpread.none,
                        flow: EpubFlow.paginated, snap: true, theme: epubTheme(r)),
                      onChaptersLoaded: (c) { _chapters = c; _onRendered(); },
                      onEpubLoaded:     _onRendered,
                      onLocationLoaded: _onMeasured,
                      onRelocated:      _onMoved,
                    ),
                  ),
                  if (!_rendered)
                    Positioned.fill(child: ColoredBox(color: look.page,
                      child: const Center(child: CircularProgressIndicator()))),
                  if (showTranslation) Positioned.fill(child: _translation(r, look)),
                ]),
              ),
              _PlaceLine(percent: r.percentComplete, text: look.text),
              Row(children: [
                _tool(AppIcons.list, 'Contents', look, () => _sheet(ContentsSheet(
                  chapters: _chapters, current: _chapterTitle, onOpen: (c) => _epub.display(cfi: c.href)))),
                _tool(AppIcons.textSize, 'Text', look, () => _sheet(const SingleChildScrollView(
                  padding: EdgeInsets.fromLTRB(20, 0, 20, 28), child: ReadingStyleControls()))),
                _tool(r.isPlaying ? AppIcons.stop : AppIcons.headphones, r.isPlaying ? 'Stop' : 'Listen',
                  look, _toggleListen, on: r.isPlaying),
                _tool(AppIcons.translate, r.readingLanguage == 'English' ? 'Translate' : r.readingLanguage,
                  look, () => showLanguageSheet(context), on: r.readingLanguage != 'English'),
              ]),
            ]),
          ),
        ),
      ),
    );
  }

  /// Covers the web view, so it carries its own page turns.
  Widget _translation(ReaderProvider r, PageLook look) => ColoredBox(
    color: look.page,
    child: Column(children: [
      Expanded(
        child: r.isTranslating
            ? const Center(child: CircularProgressIndicator())
            : SingleChildScrollView(
                key: ValueKey(r.translatedContent),
                padding: const EdgeInsets.fromLTRB(24, 16, 24, 16),
                child: Text(r.translatedContent!, style: readingText(r),
                  textDirection: r.readingLanguage == 'Arabic' ? TextDirection.rtl : null)),
      ),
      Row(mainAxisAlignment: MainAxisAlignment.spaceBetween, children: [
        IconButton(tooltip: 'Previous page', color: look.text, onPressed: () => _epub.prev(),
          icon: const Icon(AppIcons.arrowBack)),
        IconButton(tooltip: 'Next page', color: look.text, onPressed: () => _epub.next(),
          icon: const Icon(AppIcons.arrowForward)),
      ]),
    ]),
  );

  Widget _tool(IconData icon, String label, PageLook look, VoidCallback onTap, {bool on = false}) {
    // Violet is too dark to read on the night page.
    final color = !on ? look.text : _reader.theme == 'dark' ? AppColors.gold500 : AppColors.primary;
    return Expanded(
      child: InkWell(
        onTap: onTap,
        child: Padding(
          padding: const EdgeInsets.symmetric(vertical: 10),
          child: Column(children: [
            Icon(icon, color: color),
            const SizedBox(height: 4),
            Text(label, maxLines: 1, overflow: TextOverflow.ellipsis,
              style: AppTextStyles.label.copyWith(fontSize: 12, color: color)),
          ]),
        ),
      ),
    );
  }
}

/// How far through the book, marked with the ribbon.
class _PlaceLine extends StatelessWidget {
  final double percent;
  final Color  text;
  const _PlaceLine({required this.percent, required this.text});

  @override
  Widget build(BuildContext context) => Semantics(
    label: '${percent.round()} percent read', excludeSemantics: true,
    child: Padding(
      padding: const EdgeInsets.fromLTRB(20, 6, 20, 2),
      child: Row(children: [
        Expanded(
          child: SizedBox(
            height: 22,
            child: LayoutBuilder(builder: (_, box) {
              final x = (box.maxWidth - 12) * (percent / 100).clamp(0.0, 1.0);
              return Stack(children: [
                Positioned(left: 0, right: 0, top: 3,
                  child: Container(height: 3, color: text.withValues(alpha: 0.14))),
                Positioned(left: 0, width: x, top: 3,
                  child: Container(height: 3, color: AppColors.orange500)),
                Positioned(left: x, top: 0, child: Ribbon(percent: percent, coverWidth: 48)),
              ]);
            }),
          ),
        ),
        const SizedBox(width: 12),
        Text('${percent.round()}%', style: AppTextStyles.label.copyWith(color: text)),
      ]),
    ),
  );
}

/// First open: the book is being fetched, so show the book.
class _Fetching extends StatelessWidget {
  final BookModel book;
  final double    progress;
  const _Fetching({required this.book, required this.progress});

  @override
  Widget build(BuildContext context) => Scaffold(
    backgroundColor: Art.forTopic(book.category).tint,
    appBar: AppBar(backgroundColor: Colors.transparent),
    body: Center(
      child: SingleChildScrollView(
        padding: const EdgeInsets.fromLTRB(40, 0, 40, 60),
        child: Column(children: [
          BookCover(book: book, width: 168, percent: 0),
          const SizedBox(height: 32),
          Text(book.title, textAlign: TextAlign.center, maxLines: 3, overflow: TextOverflow.ellipsis,
            style: AppTextStyles.h2),
          const SizedBox(height: 24),
          SizedBox(
            width: 200,
            child: LinearProgressIndicator(
              value: progress > 0 ? progress : null, minHeight: 6,
              backgroundColor: AppColors.white, borderRadius: BorderRadius.circular(3)),
          ),
          const SizedBox(height: 14),
          Text('Getting your copy. It opens offline after this.',
            textAlign: TextAlign.center, style: AppTextStyles.body),
        ]),
      ),
    ),
  );
}
