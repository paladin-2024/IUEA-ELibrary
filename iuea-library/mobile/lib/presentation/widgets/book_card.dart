import 'package:flutter/material.dart';
import 'package:iuea_library/core/constants/app_art.dart';
import 'package:cached_network_image/cached_network_image.dart';
import 'package:go_router/go_router.dart';
import 'package:shimmer/shimmer.dart';
import '../../data/models/book_model.dart';
import '../../core/constants/app_colors.dart';
import '../../core/constants/app_spacing.dart';
import '../../core/constants/app_text_styles.dart';

class BookCard extends StatelessWidget {
  final BookModel book;
  final double    width;
  final bool      showProgress;
  final double    progress; // 0.0 – 1.0

  const BookCard({
    super.key,
    required this.book,
    this.width        = 130,
    this.showProgress = false,
    this.progress     = 0,
  });

  @override
  Widget build(BuildContext context) {
    return GestureDetector(
      onTap: () => context.push('/books/${book.id}'),
      child: SizedBox(
        width: width,
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            // ── Cover ───────────────────────────────────────────────────────
            Stack(
              children: [
                BookCover(
                  book:   book,
                  width:  width,
                  height: (width * 1.5).clamp(0.0, 210.0),
                ),
                // Availability badge — top-right overlay
                if (book.availability != null)
                  Positioned(
                    top:   8,
                    right: 8,
                    child: Container(
                      padding: const EdgeInsets.symmetric(horizontal: 6, vertical: 3),
                      decoration: BoxDecoration(
                        color:        _isAvailable
                            ? Colors.green.withValues(alpha: 0.90)
                            : Colors.amber.withValues(alpha: 0.90),
                        borderRadius: BorderRadius.circular(AppSpacing.chipRadius),
                      ),
                      child: Text(
                        _isAvailable
                            ? '${book.availability!['available']} avail.'
                            : 'Out',
                        style: const TextStyle(
                          color:      AppColors.white,
                          fontSize:   10,
                          fontWeight: FontWeight.w500,
                          height:     1,
                        ),
                      ),
                    ),
                  ),

                // Progress bar overlay
                if (showProgress && progress > 0)
                  Positioned(
                    bottom: 0,
                    left:   0,
                    right:  0,
                    child: Container(
                      decoration: BoxDecoration(
                        borderRadius: const BorderRadius.vertical(
                          bottom: Radius.circular(AppSpacing.cardRadius),
                        ),
                        color: Colors.black.withValues(alpha: 0.35),
                      ),
                      padding: const EdgeInsets.fromLTRB(6, 4, 6, 6),
                      child: Column(
                        crossAxisAlignment: CrossAxisAlignment.end,
                        children: [
                          LinearProgressIndicator(
                            value:            progress,
                            color:            AppColors.primary,
                            backgroundColor:  AppColors.white.withValues(alpha: 0.3),
                            minHeight:        3,
                            borderRadius:     BorderRadius.circular(2),
                          ),
                          const SizedBox(height: 2),
                          Text(
                            '${(progress * 100).round()}% complete',
                            style: AppTextStyles.label.copyWith(
                              color: AppColors.white, fontSize: 9),
                          ),
                        ],
                      ),
                    ),
                  ),
              ],
            ),

            const SizedBox(height: 6),

            // ── Title ────────────────────────────────────────────────────────
            Text(
              book.title,
              style:    AppTextStyles.body.copyWith(
                fontSize: 14, height: 1.25, fontWeight: FontWeight.w600),
              maxLines: 2,
              overflow: TextOverflow.ellipsis,
            ),

            // ── Author ───────────────────────────────────────────────────────
            if (book.author.isNotEmpty)
              Text(
                book.author,
                style:    AppTextStyles.bodySmall.copyWith(height: 1.3),
                maxLines: 1,
                overflow: TextOverflow.ellipsis,
              ),

          ],
        ),
      ),
    );
  }

  bool get _isAvailable =>
      (book.availability?['available'] as int? ?? 0) > 0;
}

/// Cached cover, or the topic's 3D illustration when a book has none.
class BookCover extends StatelessWidget {
  final BookModel book;
  final double    width;
  final double    height;
  final double    radius;

  const BookCover({
    super.key,
    required this.book,
    required this.width,
    required this.height,
    this.radius = AppSpacing.cardRadius,
  });

  @override
  Widget build(BuildContext context) => ClipRRect(
    borderRadius: BorderRadius.circular(radius),
    child: SizedBox(
      width:  width,
      height: height,
      child: book.hasCover
          ? CachedNetworkImage(
              imageUrl:      book.coverUrl!,
              fit:           BoxFit.cover,
              memCacheWidth: (width * MediaQuery.devicePixelRatioOf(context)).round(),
              placeholder:   (_, __) => _shimmer(),
              errorWidget:   (_, __, ___) => _placeholder(),
            )
          : _placeholder(),
    ),
  );

  Widget _placeholder() {
    final topic = Art.forTopic(book.category);
    return ColoredBox(
      color: topic.tint,
      child: Center(child: ArtImage(topic.art, size: width * 0.6)),
    );
  }

  Widget _shimmer() => Shimmer.fromColors(
    baseColor:      AppColors.grey300,
    highlightColor: AppColors.grey100,
    child: Container(color: AppColors.grey300),
  );
}
