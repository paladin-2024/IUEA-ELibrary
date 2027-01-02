import 'package:cached_network_image/cached_network_image.dart';
import 'package:flutter/material.dart';
import 'package:go_router/go_router.dart';
import 'package:shimmer/shimmer.dart';
import '../../core/constants/app_art.dart';
import '../../core/constants/app_colors.dart';
import '../../core/constants/app_icons.dart';
import '../../core/constants/app_spacing.dart';
import '../../core/constants/app_text_styles.dart';
import '../../data/models/book_model.dart';

/// Cover with title and author. Fills its grid cell when [width] is null.
class BookCard extends StatelessWidget {
  final BookModel book;
  final double?   width;
  const BookCard({super.key, required this.book, this.width});

  /// Height of the text under a cover, for sizing grids and rows.
  static double captionHeight(BuildContext context) =>
      14 + MediaQuery.textScalerOf(context).scale(54);

  @override
  Widget build(BuildContext context) => LayoutBuilder(
    builder: (context, box) {
      final w = width ?? box.maxWidth;
      return InkWell(
        onTap:        () => context.push('/books/${Uri.encodeComponent(book.id)}'),
        borderRadius: BorderRadius.circular(BookCover.edge),
        child: SizedBox(
          width: w,
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              BookCover(book: book, width: w),
              const SizedBox(height: 10),
              Text(book.title, maxLines: 2, overflow: TextOverflow.ellipsis,
                style: AppTextStyles.label.copyWith(
                  fontSize: 14, height: 1.25, color: AppColors.textPrimary)),
              Text(book.author, maxLines: 1, overflow: TextOverflow.ellipsis,
                style: AppTextStyles.bodySmall.copyWith(height: 1.35)),
            ],
          ),
        ),
      );
    },
  );
}

/// A cover drawn as a physical book: square spine side, soft fore-edge, a crease,
/// and the Usomi ribbon marking how far the reader got.
class BookCover extends StatelessWidget {
  static const edge = 8.0;

  final BookModel book;
  final double    width;
  final double?   percent; // defaults to the progress the API embeds
  const BookCover({super.key, required this.book, required this.width, this.percent});

  @override
  Widget build(BuildContext context) {
    final pct = percent ?? (book.progress?['percentComplete'] as num?)?.toDouble() ?? 0;
    const shape = BorderRadius.horizontal(left: Radius.circular(3), right: Radius.circular(edge));

    return Container(
      width:  width,
      height: width * 1.5,
      decoration: BoxDecoration(
        borderRadius: shape,
        boxShadow: [BoxShadow(
          color:      AppColors.ink900.withValues(alpha: 0.18),
          blurRadius: width * 0.1,
          offset:     Offset(0, width * 0.045),
        )],
      ),
      child: Stack(
        clipBehavior: Clip.none,
        children: [
          Positioned.fill(
            child: ClipRRect(
              borderRadius: shape,
              child: book.hasCover
                  ? CachedNetworkImage(
                      imageUrl:      book.coverUrl!,
                      fit:           BoxFit.cover,
                      memCacheWidth: (width * MediaQuery.devicePixelRatioOf(context)).round(),
                      placeholder:   (_, __) => _loading(),
                      errorWidget:   (_, __, ___) => _plain(),
                    )
                  : _plain(),
            ),
          ),
          // Spine crease
          Positioned(
            left: width * 0.045, top: 0, bottom: 0,
            child: Container(width: 1.5, color: Colors.black.withValues(alpha: 0.16)),
          ),
          if (pct > 0)
            Positioned(right: width * 0.1, top: -4, child: Ribbon(percent: pct, coverWidth: width)),
        ],
      ),
    );
  }

  /// No artwork: the title set on the topic's colour.
  Widget _plain() {
    final topic = Art.forTopic(book.category);
    return ColoredBox(
      color: topic.tint,
      child: Padding(
        padding: EdgeInsets.fromLTRB(width * 0.12, width * 0.12, width * 0.08, width * 0.08),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Expanded(
              child: Text(book.title, overflow: TextOverflow.fade,
                style: AppTextStyles.h3.copyWith(
                  fontSize: (width * 0.115).clamp(8, 20), height: 1.15)),
            ),
            Align(
              alignment: Alignment.bottomRight,
              child: ArtImage(topic.art, size: width * 0.5),
            ),
          ],
        ),
      ),
    );
  }

  Widget _loading() => Shimmer.fromColors(
    baseColor:      AppColors.grey300,
    highlightColor: AppColors.grey100,
    child: const ColoredBox(color: AppColors.grey300),
  );
}

/// The bookmark from the Usomi logo. Shows the percentage when there is room.
class Ribbon extends StatelessWidget {
  final double percent;
  final double coverWidth;
  const Ribbon({super.key, required this.percent, required this.coverWidth});

  @override
  Widget build(BuildContext context) {
    final done  = percent >= 100;
    final w     = (coverWidth * 0.24).clamp(12.0, 40.0);
    final label = w >= 26;
    return Semantics(
      label: done ? 'Finished' : '${percent.round()} percent read',
      child: ClipPath(
        clipper: const _RibbonShape(),
        child: Container(
          width:     w,
          height:    w * 1.6,
          color:     done ? AppColors.teal500 : AppColors.orange500,
          alignment: const Alignment(0, -0.35),
          child: label
              ? ExcludeSemantics(
                  child: done
                      ? Icon(AppIcons.check, size: w * 0.6, color: AppColors.ink900)
                      : Text('${percent.round()}',
                          textScaler: TextScaler.noScaling,
                          style: AppTextStyles.label.copyWith(
                            color: AppColors.ink900, fontSize: w * 0.42, height: 1,
                            fontWeight: FontWeight.w700)),
                )
              : null,
        ),
      ),
    );
  }
}

class _RibbonShape extends CustomClipper<Path> {
  const _RibbonShape();

  @override
  Path getClip(Size s) => Path()
    ..lineTo(s.width, 0)
    ..lineTo(s.width, s.height)
    ..lineTo(s.width / 2, s.height - s.width * 0.38)
    ..lineTo(0, s.height)
    ..close();

  @override
  bool shouldReclip(_RibbonShape old) => false;
}

/// Books standing on a ledge; they slide along it as the reader scrolls.
class BookShelf extends StatelessWidget {
  final List<BookModel> books;
  final Color           ledge;
  final double          coverWidth;
  const BookShelf({
    super.key,
    required this.books,
    this.ledge      = AppColors.violet100,
    this.coverWidth = 124,
  });

  @override
  Widget build(BuildContext context) {
    final coverHeight = coverWidth * 1.5;
    return SizedBox(
      height: coverHeight + 16 + BookCard.captionHeight(context),
      child: Stack(children: [
        Positioned(
          left: 0, right: 0, top: 6 + coverHeight - 6, height: 14,
          child: ColoredBox(color: ledge),
        ),
        ListView.separated(
          scrollDirection:  Axis.horizontal,
          padding:          const EdgeInsets.fromLTRB(AppSpacing.pagePadding, 6, AppSpacing.pagePadding, 0),
          itemCount:        books.length,
          separatorBuilder: (_, __) => const SizedBox(width: 16),
          itemBuilder: (context, i) => InkWell(
            onTap: () => context.push('/books/${Uri.encodeComponent(books[i].id)}'),
            child: SizedBox(
              width: coverWidth,
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  BookCover(book: books[i], width: coverWidth),
                  const SizedBox(height: 18),
                  Text(books[i].title, maxLines: 2, overflow: TextOverflow.ellipsis,
                    style: AppTextStyles.label.copyWith(
                      fontSize: 14, height: 1.25, color: AppColors.textPrimary)),
                  Text(books[i].author, maxLines: 1, overflow: TextOverflow.ellipsis,
                    style: AppTextStyles.bodySmall.copyWith(height: 1.35)),
                ],
              ),
            ),
          ),
        ),
      ]),
    );
  }
}

/// Pill with a topic's 3D icon; opens the topic unless [onTap] says otherwise.
class TopicPill extends StatelessWidget {
  final String        topic;
  final Art?          art;
  final bool          selected;
  final VoidCallback? onTap;
  const TopicPill({super.key, required this.topic, this.art, this.selected = false, this.onTap});

  @override
  Widget build(BuildContext context) {
    final look = Art.forTopic(topic);
    return Semantics(
      button: true, selected: selected,
      child: Material(
        color: selected ? AppColors.primary : look.tint,
        shape: const StadiumBorder(),
        clipBehavior: Clip.antiAlias,
        child: InkWell(
          onTap: onTap ?? () => context.push('/topic/$topic'),
          child: Padding(
            padding: const EdgeInsets.fromLTRB(8, 6, 18, 6),
            child: Row(mainAxisSize: MainAxisSize.min, children: [
              ArtImage(art ?? look.art, size: 36),
              const SizedBox(width: 8),
              Text(topic, style: AppTextStyles.label.copyWith(
                fontSize: 15, color: selected ? AppColors.white : AppColors.ink900)),
            ]),
          ),
        ),
      ),
    );
  }
}

/// Covers in a grid: three across on a phone, more on wider screens.
class SliverCoverGrid extends StatelessWidget {
  final int    itemCount;
  final double caption; // height of the text under each cover
  final Widget Function(BuildContext context, int index, double width) itemBuilder;
  const SliverCoverGrid({
    super.key, required this.itemCount, required this.caption, required this.itemBuilder});

  /// Plain book cards that open the book.
  static Widget books(BuildContext context, List<BookModel> books) => SliverCoverGrid(
    itemCount: books.length, caption: BookCard.captionHeight(context),
    itemBuilder: (_, i, w) => BookCard(book: books[i], width: w));

  @override
  Widget build(BuildContext context) => SliverLayoutBuilder(
    builder: (context, box) {
      const gap  = 18.0;
      final cols = (box.crossAxisExtent / 120).floor().clamp(3, 8);
      final w    = (box.crossAxisExtent - gap * (cols - 1)) / cols;
      return SliverGrid.builder(
        gridDelegate: SliverGridDelegateWithFixedCrossAxisCount(
          crossAxisCount: cols, crossAxisSpacing: gap, mainAxisSpacing: AppSpacing.md,
          mainAxisExtent: w * 1.5 + caption),
        itemCount:   itemCount,
        itemBuilder: (context, i) => itemBuilder(context, i, w),
      );
    },
  );
}
