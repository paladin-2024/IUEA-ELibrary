import 'package:flutter/material.dart';
import 'package:iuea_library/core/constants/app_art.dart';
import 'package:iuea_library/core/constants/app_icons.dart';
import 'package:provider/provider.dart';
import '../../../core/constants/app_colors.dart';
import '../../../core/constants/app_spacing.dart';
import '../../../core/constants/app_text_styles.dart';
import '../../../data/models/chat_message_model.dart';
import '../../../providers/chat_provider.dart';
import '../../../providers/reader_provider.dart';

const _aboutBook = ['Sum up this page', 'Explain the main idea', 'Quiz me on it', 'Define the hard words'];
const _anything  = ['What should I read next?', 'A short book for a weekend', 'Help me read more often'];

/// Opens the assistant. Pass '__general__' as [bookId] outside a book.
void showUsomiChat(BuildContext context, String bookId) => showModalBottomSheet<void>(
  context: context, isScrollControlled: true, useSafeArea: true, showDragHandle: true,
  backgroundColor: AppColors.surface, builder: (_) => _ChatSheet(bookId: bookId));

class _ChatSheet extends StatefulWidget {
  final String bookId;
  const _ChatSheet({required this.bookId});

  @override
  State<_ChatSheet> createState() => _ChatSheetState();
}

class _ChatSheetState extends State<_ChatSheet> {
  final _text = TextEditingController();

  @override
  void initState() {
    super.initState();
    WidgetsBinding.instance.addPostFrameCallback((_) => context.read<ChatProvider>().loadHistory(widget.bookId));
  }

  @override
  void dispose() {
    _text.dispose();
    super.dispose();
  }

  void _send(String text) {
    final chat = context.read<ChatProvider>(), reader = context.read<ReaderProvider>();
    if (text.trim().isEmpty || chat.isStreaming) return;
    _text.clear();
    final inBook = widget.bookId != '__general__';
    chat.streamMessage(widget.bookId, text.trim(), inBook ? reader.readingLanguage : 'English',
      chapter: inBook ? reader.currentChapterText : '');
  }

  @override
  Widget build(BuildContext context) {
    final chat     = context.watch<ChatProvider>();
    final messages = chat.getMessages(widget.bookId);
    final empty    = messages.isEmpty && !chat.isStreaming;

    return Padding(
      padding: EdgeInsets.only(bottom: MediaQuery.viewInsetsOf(context).bottom),
      child: SizedBox(
        height: MediaQuery.sizeOf(context).height * 0.82,
        child: Column(children: [
          Padding(
            padding: const EdgeInsets.fromLTRB(20, 0, 8, 8),
            child: Row(children: [
              Expanded(child: Text('Ask Usomi', style: AppTextStyles.h1)),
              if (!empty)
                TextButton(
                  onPressed: chat.isStreaming ? null : () => chat.clearHistory(widget.bookId),
                  child: const Text('Start over')),
            ]),
          ),
          Expanded(
            child: empty
                ? ListView(padding: const EdgeInsets.fromLTRB(20, 12, 20, 20), children: [
                    const Align(alignment: Alignment.centerLeft, child: ArtImage(Art.chat, size: 112, pop: true)),
                    const SizedBox(height: 16),
                    for (final s in widget.bookId == '__general__' ? _anything : _aboutBook)
                      Padding(
                        padding: const EdgeInsets.only(bottom: 10),
                        child: Align(
                          alignment: Alignment.centerLeft,
                          child: ActionChip(
                            label: Text(s), onPressed: () => _send(s),
                            padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 10),
                            labelStyle: AppTextStyles.label.copyWith(fontSize: 15, color: AppColors.primary)),
                        ),
                      ),
                  ])
                // Newest first from the bottom, so a growing answer stays in view.
                : ListView(
                    reverse: true,
                    padding: const EdgeInsets.fromLTRB(20, 12, 20, 12),
                    children: [
                      if (chat.isStreaming)
                        chat.streamingMessage.isEmpty
                            ? Padding(
                                padding: const EdgeInsets.symmetric(vertical: 10),
                                child: Text('Thinking', style: AppTextStyles.body.copyWith(color: AppColors.ink500)))
                            : _answer(chat.streamingMessage),
                      for (final m in messages.reversed) m.isUser ? _question(m) : _answer(m.content),
                    ]),
          ),
          Padding(
            padding: const EdgeInsets.fromLTRB(16, 8, 16, 6),
            child: Row(children: [
              Expanded(
                child: TextField(
                  controller: _text, minLines: 1, maxLines: 4,
                  textCapitalization: TextCapitalization.sentences,
                  textInputAction: TextInputAction.send, onSubmitted: _send,
                  decoration: InputDecoration(
                    hintText: widget.bookId == '__general__' ? 'Ask anything about reading' : 'Ask about this book')),
              ),
              const SizedBox(width: 10),
              IconButton.filled(
                tooltip: 'Send', padding: const EdgeInsets.all(14),
                style: IconButton.styleFrom(backgroundColor: AppColors.primary, foregroundColor: AppColors.white),
                onPressed: chat.isStreaming ? null : () => _send(_text.text), icon: const Icon(AppIcons.send)),
            ]),
          ),
          SafeArea(
            top: false,
            child: Padding(
              padding: const EdgeInsets.only(bottom: 8),
              child: Text('Answers can be wrong. Check anything important.', style: AppTextStyles.bodySmall)),
          ),
        ]),
      ),
    );
  }

  Widget _question(ChatMessageModel m) => Align(
    alignment: Alignment.centerRight,
    child: Container(
      constraints: BoxConstraints(maxWidth: MediaQuery.sizeOf(context).width * 0.78),
      margin: const EdgeInsets.symmetric(vertical: 10),
      padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 10),
      decoration: const BoxDecoration(
        color: AppColors.violet100,
        borderRadius: BorderRadius.all(Radius.circular(AppRadius.xl))),
      child: Text(m.content, style: AppTextStyles.body.copyWith(fontSize: 16)),
    ),
  );

  Widget _answer(String text) => Padding(
    padding: const EdgeInsets.symmetric(vertical: 10),
    child: Align(alignment: Alignment.centerLeft, child: _SimpleMarkdown(text: text)),
  );
}

/// Headings, bullets and bold: all the assistant sends.
class _SimpleMarkdown extends StatelessWidget {
  final String text;
  const _SimpleMarkdown({required this.text});

  @override
  Widget build(BuildContext context) {
    final lines   = text.split('\n');
    final result  = <Widget>[];
    final listBuf = <String>[];

    void flushList() {
      if (listBuf.isEmpty) return;
      result.add(Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: listBuf
            .map((item) => Padding(
                  padding: const EdgeInsets.only(left: 8, bottom: 3),
                  child: Row(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      const Text('• ',
                          style: TextStyle(
                              color: AppColors.textPrimary, fontSize: 16)),
                      Flexible(child: _InlineText(item)),
                    ],
                  ),
                ))
            .toList(),
      ));
      listBuf.clear();
    }

    for (final line in lines) {
      if (RegExp(r'^[-*]\s').hasMatch(line)) {
        listBuf.add(line.substring(2));
      } else {
        flushList();
        final h3 = RegExp(r'^###\s+(.+)').firstMatch(line);
        final h2 = RegExp(r'^##\s+(.+)').firstMatch(line);
        final h1 = RegExp(r'^#\s+(.+)').firstMatch(line);
        if (h3 != null) {
          result.add(Padding(
            padding: const EdgeInsets.only(top: 8, bottom: 2),
            child: Text(h3.group(1)!,
              style: const TextStyle(
                fontFamily: 'DMSans', fontSize: 14,
                fontWeight: FontWeight.w700, color: AppColors.ink900, height: 1.3)),
          ));
        } else if (h2 != null) {
          result.add(Padding(
            padding: const EdgeInsets.only(top: 10, bottom: 2),
            child: Text(h2.group(1)!,
              style: const TextStyle(
                fontFamily: 'DMSans', fontSize: 15,
                fontWeight: FontWeight.w700, color: AppColors.ink900, height: 1.3)),
          ));
        } else if (h1 != null) {
          result.add(Padding(
            padding: const EdgeInsets.only(top: 12, bottom: 4),
            child: Text(h1.group(1)!,
              style: const TextStyle(
                fontFamily: 'DMSans', fontSize: 16,
                fontWeight: FontWeight.w700, color: AppColors.ink900, height: 1.3)),
          ));
        } else if (line.trim().isEmpty) {
          result.add(const SizedBox(height: 4));
        } else {
          result.add(_InlineText(line));
        }
      }
    }
    flushList();

    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      mainAxisSize:        MainAxisSize.min,
      children:            result,
    );
  }
}

class _InlineText extends StatelessWidget {
  final String text;
  const _InlineText(this.text);

  @override
  Widget build(BuildContext context) {
    final spans = <TextSpan>[];
    final regex = RegExp(r'\*\*(.+?)\*\*');
    int last    = 0;

    for (final match in regex.allMatches(text)) {
      if (match.start > last) {
        spans.add(TextSpan(text: text.substring(last, match.start)));
      }
      spans.add(TextSpan(
        text:  match.group(1),
        style: const TextStyle(fontWeight: FontWeight.w700),
      ));
      last = match.end;
    }
    if (last < text.length) spans.add(TextSpan(text: text.substring(last)));

    return RichText(
      text: TextSpan(
        style: const TextStyle(
          fontFamily: 'DMSans',
          fontSize:   16,
          height:     1.5,
          color:      AppColors.textPrimary,
        ),
        children: spans,
      ),
    );
  }
}
