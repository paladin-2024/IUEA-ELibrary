import 'package:cached_network_image/cached_network_image.dart';
import 'package:flutter/material.dart';
import '../../core/constants/app_colors.dart';
import '../../core/constants/app_icons.dart';
import '../../core/constants/app_spacing.dart';
import '../../core/constants/app_text_styles.dart';
import '../../data/models/book_model.dart';
import '../../data/models/review_model.dart';
import '../../data/repositories/reviews_repository.dart';

class ReviewsSection extends StatelessWidget {
  final BookModel         book;
  final List<ReviewModel> reviews;
  final ReviewModel?      mine;
  final ReviewsRepository repository;
  final VoidCallback      onChanged;
  const ReviewsSection({
    super.key, required this.book, required this.reviews, required this.mine,
    required this.repository, required this.onChanged,
  });

  Future<void> _write(BuildContext context) async {
    final saved = await showModalBottomSheet<bool>(
      context: context, isScrollControlled: true, showDragHandle: true,
      builder: (_) => _ReviewSheet(bookId: book.id, mine: mine, repository: repository),
    );
    if (saved == true) onChanged();
  }

  @override
  Widget build(BuildContext context) => Padding(
    padding: const EdgeInsets.fromLTRB(20, 28, 20, 0),
    child: Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        Row(children: [
          Expanded(child: Text('What readers say', style: AppTextStyles.h2)),
          TextButton(
            onPressed: () => _write(context),
            child: Text(mine == null ? 'Add yours' : 'Edit yours')),
        ]),
        const SizedBox(height: 6),
        if (reviews.isEmpty)
          Text('No reviews yet. Finished it? Tell the next reader what to expect.',
            style: AppTextStyles.body)
        else
          for (final r in reviews) _Review(review: r, onHelpful: () async {
            try {
              await repository.voteHelpful(book.id, r.id);
              onChanged();
            } catch (_) {
              if (context.mounted) {
                ScaffoldMessenger.of(context).showSnackBar(
                  const SnackBar(content: Text('Could not send your vote. Try again.')));
              }
            }
          }),
      ],
    ),
  );
}

class _Review extends StatelessWidget {
  final ReviewModel  review;
  final VoidCallback onHelpful;
  const _Review({required this.review, required this.onHelpful});

  @override
  Widget build(BuildContext context) {
    final name = review.userName ?? 'A reader';
    return Padding(
      padding: const EdgeInsets.symmetric(vertical: 12),
      child: Row(crossAxisAlignment: CrossAxisAlignment.start, children: [
        CircleAvatar(
          radius: 20, backgroundColor: AppColors.gold500,
          foregroundImage: review.userAvatar != null
              ? CachedNetworkImageProvider(review.userAvatar!) : null,
          child: Text(name[0].toUpperCase(), style: AppTextStyles.h3),
        ),
        const SizedBox(width: 12),
        Expanded(
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Text(name, style: AppTextStyles.h3.copyWith(fontSize: 15)),
              const SizedBox(height: 2),
              Stars(rating: review.rating, size: 16),
              if (review.text?.isNotEmpty ?? false) ...[
                const SizedBox(height: 6),
                Text(review.text!, style: AppTextStyles.body),
              ],
              TextButton.icon(
                onPressed: onHelpful,
                style: TextButton.styleFrom(
                  padding: EdgeInsets.zero,
                  foregroundColor: review.votedHelpful ? AppColors.primary : AppColors.textHint),
                icon:  const Icon(AppIcons.thumbUp, size: 18),
                label: Text(review.helpfulCount == 0 ? 'Helpful' : 'Helpful to ${review.helpfulCount}'),
              ),
            ],
          ),
        ),
      ]),
    );
  }
}

class Stars extends StatelessWidget {
  final int    rating;
  final double size;
  const Stars({super.key, required this.rating, required this.size});

  @override
  Widget build(BuildContext context) => Semantics(
    label: '$rating out of 5 stars',
    child: Row(mainAxisSize: MainAxisSize.min, children: [
      for (var i = 0; i < 5; i++)
        Icon(AppIcons.star, size: size, color: i < rating ? AppColors.orange500 : AppColors.grey300),
    ]),
  );
}

class _ReviewSheet extends StatefulWidget {
  final String            bookId;
  final ReviewModel?      mine;
  final ReviewsRepository repository;
  const _ReviewSheet({required this.bookId, required this.mine, required this.repository});

  @override
  State<_ReviewSheet> createState() => _ReviewSheetState();
}

class _ReviewSheetState extends State<_ReviewSheet> {
  late int   _rating = widget.mine?.rating ?? 0;
  late final _text   = TextEditingController(text: widget.mine?.text);
  bool       _saving = false;
  String?    _error;

  @override
  void dispose() {
    _text.dispose();
    super.dispose();
  }

  Future<void> _save() async {
    setState(() { _saving = true; _error = null; });
    try {
      await widget.repository.submitReview(widget.bookId, _rating, _text.text.trim());
      if (mounted) Navigator.pop(context, true);
    } catch (_) {
      if (mounted) setState(() { _saving = false; _error = 'Could not save your review. Try again.'; });
    }
  }

  @override
  Widget build(BuildContext context) => Padding(
    padding: EdgeInsets.fromLTRB(20, 0, 20,
      20 + MediaQuery.viewInsetsOf(context).bottom + MediaQuery.paddingOf(context).bottom),
    child: Column(
      mainAxisSize: MainAxisSize.min,
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        Text('How was it?', textAlign: TextAlign.center, style: AppTextStyles.h1),
        const SizedBox(height: 8),
        Row(mainAxisAlignment: MainAxisAlignment.center, children: [
          for (var i = 1; i <= 5; i++)
            IconButton(
              tooltip:   '$i ${i == 1 ? 'star' : 'stars'}',
              onPressed: () => setState(() => _rating = i),
              icon: Icon(AppIcons.star, size: 40,
                color: i <= _rating ? AppColors.orange500 : AppColors.grey300),
            ),
        ]),
        const SizedBox(height: 12),
        TextField(
          controller: _text, minLines: 3, maxLines: 6, maxLength: 2000,
          textCapitalization: TextCapitalization.sentences,
          decoration: InputDecoration(
            labelText: 'Your review (optional)', alignLabelWithHint: true, errorText: _error,
            border: OutlineInputBorder(borderRadius: BorderRadius.circular(AppRadius.xl))),
        ),
        const SizedBox(height: 12),
        ElevatedButton(
          onPressed: _rating == 0 || _saving ? null : _save,
          child: Text(_saving ? 'Saving' : 'Save review')),
      ],
    ),
  );
}
