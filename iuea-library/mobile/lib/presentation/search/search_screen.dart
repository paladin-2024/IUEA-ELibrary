import 'dart:async';
import 'package:flutter/material.dart';
import 'package:go_router/go_router.dart';
import 'package:iuea_library/core/constants/app_art.dart';
import 'package:iuea_library/core/constants/app_icons.dart';
import 'package:provider/provider.dart';
import '../../core/constants/app_colors.dart';
import '../../core/constants/app_spacing.dart';
import '../../core/constants/app_strings.dart';
import '../../core/constants/app_text_styles.dart';
import '../../data/models/book_model.dart';
import '../../providers/book_provider.dart';
import '../widgets/app_empty_state.dart';
import '../widgets/app_error_state.dart';
import '../widgets/book_card.dart';
import '../widgets/shimmer_card.dart';

const _languages = ['English', 'French', 'Arabic', 'Swahili', 'Luganda'];

class SearchScreen extends StatefulWidget {
  const SearchScreen({super.key});

  @override
  State<SearchScreen> createState() => _SearchScreenState();
}

class _SearchScreenState extends State<SearchScreen> {
  final _field = TextEditingController();
  Timer?  _debounce;
  String  _query = '';
  String? _topic;
  String? _language;

  @override
  void dispose() {
    _debounce?.cancel();
    _field.dispose();
    super.dispose();
  }

  void _typed(String value) {
    _debounce?.cancel();
    _debounce = Timer(const Duration(milliseconds: 400), () => _search(value));
  }

  void _search(String value) {
    _debounce?.cancel();
    final books = context.read<BookProvider>();
    setState(() => _query = value.trim());
    _query.isEmpty
        ? books.clearSearch()
        : books.searchBooks(_query, category: _topic, language: _language);
  }

  void _try(String value) {
    _field.text = value;
    FocusScope.of(context).unfocus();
    _search(value);
  }

  @override
  Widget build(BuildContext context) => Scaffold(
    backgroundColor: AppColors.surface,
    body: SafeArea(
      bottom: false,
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Padding(
            padding: const EdgeInsets.fromLTRB(16, 16, 16, 12),
            child: TextField(
              controller:      _field,
              onChanged:       _typed,
              onSubmitted:     _search,
              textInputAction: TextInputAction.search,
              style:           AppTextStyles.body.copyWith(fontSize: 16),
              decoration: InputDecoration(
                hintText: 'Title, author or topic',
                contentPadding: const EdgeInsets.symmetric(vertical: 18),
                prefixIcon: const Padding(
                  padding: EdgeInsets.only(left: 18, right: 12),
                  child: Icon(AppIcons.search, color: AppColors.primary)),
                suffixIcon: _query.isEmpty ? null : IconButton(
                  tooltip: 'Clear search',
                  onPressed: () { _field.clear(); _search(''); },
                  icon: const Icon(AppIcons.close, size: 20)),
                enabledBorder: OutlineInputBorder(
                  borderRadius: BorderRadius.circular(AppRadius.full),
                  borderSide: const BorderSide(color: AppColors.border, width: 1.5)),
                focusedBorder: OutlineInputBorder(
                  borderRadius: BorderRadius.circular(AppRadius.full),
                  borderSide: const BorderSide(color: AppColors.primary, width: 2)),
              ),
            ),
          ),
          if (_query.isNotEmpty) _filters(),
          Expanded(child: _query.isEmpty ? _browse() : _results(context.watch<BookProvider>())),
        ],
      ),
    ),
  );

  Widget _filters() => SingleChildScrollView(
    scrollDirection: Axis.horizontal,
    padding: const EdgeInsets.fromLTRB(16, 0, 8, 8),
    child: Row(children: [
      _Filter(name: 'Topic', value: _topic, options: AppStrings.topics,
        onChanged: (v) { _topic = v; _search(_query); }),
      const SizedBox(width: 8),
      _Filter(name: 'Language', value: _language, options: _languages,
        onChanged: (v) { _language = v; _search(_query); }),
    ]),
  );

  Widget _browse() => ListView(
    padding: const EdgeInsets.fromLTRB(16, 8, 16, 104),
    children: [
      Text('What are you in the mood for?', style: AppTextStyles.h1),
      const SizedBox(height: 14),
      Wrap(spacing: 8, runSpacing: 4, children: [
        for (final s in const ['Sherlock Holmes', 'Love stories', 'African history', 'Einstein'])
          ActionChip(label: Text(s), onPressed: () => _try(s)),
      ]),
      const SizedBox(height: 18),
      GridView.count(
        crossAxisCount: MediaQuery.sizeOf(context).width > 600 ? 3 : 2,
        childAspectRatio: 1.62,
        mainAxisSpacing: 12, crossAxisSpacing: 12,
        shrinkWrap: true, physics: const NeverScrollableScrollPhysics(),
        children: [
          for (final (i, t) in AppStrings.topics.indexed) _TopicBlock(topic: t, index: i),
        ],
      ),
    ],
  );

  Widget _results(BookProvider bp) {
    if (bp.searchLoading) return const SingleChildScrollView(child: ShimmerCardGrid());
    final all = [...bp.searchResults, ...bp.externalResults];
    if (all.isEmpty && bp.error != null) {
      return AppErrorState(message: bp.error, onRetry: () => _search(_query));
    }
    if (all.isEmpty) {
      final filtered = _topic != null || _language != null;
      return AppEmptyState(
        art:      Art.zoom,
        title:    'Nothing for "$_query"',
        subtitle: filtered ? 'Try again without the filters.' : 'Check the spelling or try the author.',
        actionLabel: filtered ? 'Clear filters' : null,
        onAction:    filtered ? () { _topic = _language = null; _search(_query); } : null,
      );
    }
    return ListView.builder(
      padding:     const EdgeInsets.fromLTRB(16, 4, 16, 104),
      itemCount:   all.length,
      itemBuilder: (_, i) => _Result(book: all[i], outside: i >= bp.searchResults.length),
    );
  }
}

class _Filter extends StatelessWidget {
  final String                name;
  final String?               value;
  final List<String>          options;
  final ValueChanged<String?> onChanged;
  const _Filter({required this.name, required this.value, required this.options, required this.onChanged});

  @override
  Widget build(BuildContext context) => MenuAnchor(
    menuChildren: [
      MenuItemButton(onPressed: () => onChanged(null), child: Text('Any ${name.toLowerCase()}')),
      for (final o in options)
        MenuItemButton(
          onPressed:    () => onChanged(o),
          trailingIcon: o == value ? const Icon(AppIcons.check, size: 18) : null,
          child:        Text(o)),
    ],
    builder: (_, menu, __) => FilterChip(
      selected:      value != null,
      showCheckmark: false,
      selectedColor: AppColors.primary,
      labelStyle: AppTextStyles.label.copyWith(
        fontSize: 14, color: value != null ? AppColors.white : AppColors.ink900),
      label: Row(mainAxisSize: MainAxisSize.min, children: [
        Text(value ?? name),
        const SizedBox(width: 6),
        Icon(AppIcons.chevronDown, size: 16, color: value != null ? AppColors.white : AppColors.ink900),
      ]),
      onSelected: (_) => menu.isOpen ? menu.close() : menu.open(),
    ),
  );
}

/// Full-colour block with the illustration tipped into its corner.
class _TopicBlock extends StatelessWidget {
  static const _grounds = [
    AppColors.violet700, AppColors.gold500, AppColors.orange500, AppColors.teal500, AppColors.violet500,
  ];
  final String topic;
  final int    index;
  const _TopicBlock({required this.topic, required this.index});

  @override
  Widget build(BuildContext context) {
    final ground = _grounds[index % _grounds.length];
    final light  = ground == AppColors.violet700 || ground == AppColors.violet500;
    return Material(
      color: ground,
      borderRadius: BorderRadius.circular(AppRadius.xl),
      clipBehavior: Clip.antiAlias,
      child: InkWell(
        onTap: () => context.push('/topic/$topic'),
        child: Stack(children: [
          Positioned(
            right: -14, bottom: -16,
            child: Transform.rotate(angle: 0.22, child: ArtImage(Art.forTopic(topic).art, size: 92)),
          ),
          Padding(
            padding: const EdgeInsets.all(14),
            child: Text(topic, style: AppTextStyles.h2.copyWith(
              fontSize: 16, color: light ? AppColors.white : AppColors.ink900)),
          ),
        ]),
      ),
    );
  }
}

class _Result extends StatelessWidget {
  final BookModel book;
  final bool      outside;
  const _Result({required this.book, required this.outside});

  @override
  Widget build(BuildContext context) => InkWell(
    onTap: () => context.push('/books/${Uri.encodeComponent(book.id)}'),
    borderRadius: BorderRadius.circular(AppRadius.md),
    child: Padding(
      padding: const EdgeInsets.symmetric(vertical: 10),
      child: Row(children: [
        BookCover(book: book, width: 58),
        const SizedBox(width: 16),
        Expanded(
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Text(book.title, maxLines: 2, overflow: TextOverflow.ellipsis,
                style: AppTextStyles.h3.copyWith(fontSize: 16)),
              const SizedBox(height: 2),
              Text(book.author, maxLines: 1, overflow: TextOverflow.ellipsis, style: AppTextStyles.bodySmall),
              if (outside)
                Text(book.archiveId != null ? 'From the Internet Archive' : 'From Project Gutenberg',
                  style: AppTextStyles.bodySmall.copyWith(color: AppColors.success)),
            ],
          ),
        ),
      ]),
    ),
  );
}
