import 'package:flutter/material.dart';
import 'app_colors.dart';

/// 3D illustrations from 3dicons.co (CC0). For moments worth noticing: heroes,
/// topics, badges, empty states. Tappable UI uses `AppIcons`.
enum Art {
  bookmark, bulb, calculator, calendar, chart, chat, clock, computer, explorer,
  fire, flash, folder, headphone, heart, lab, lock, mail, medal, megaphone, mic,
  money, moon, notebook, palette, puzzle, rocket, setting, shield, star, sun,
  target, trophy, wifi, zoom;

  String get asset => 'assets/art/$name.webp';

  /// Illustration and tint for a book category or podcast topic.
  static ({Art art, Color tint}) forTopic(String topic) {
    final t = topic.toLowerCase();
    for (final (keys, art, tint) in _topics) {
      if (keys.any(t.contains)) return (art: art, tint: tint);
    }
    return (art: Art.explorer, tint: AppColors.violet100);
  }

  // First match wins, so "Computer Science" and "Health Sciences" sit above "science".
  static const _topics = <(List<String>, Art, Color)>[
    (['law', 'legal', 'justice'],              Art.shield,     AppColors.teal100),
    (['medic', 'health', 'nurs'],              Art.heart,      AppColors.orange100),
    (['comput', 'technolog', 'information'],   Art.computer,   AppColors.teal100),
    (['engineer'],                             Art.setting,    AppColors.gold100),
    (['business', 'econom', 'financ'],         Art.money,      AppColors.violet100),
    (['fiction', 'literature', 'poet'],        Art.notebook,   AppColors.gold100),
    (['education'],                            Art.target,     AppColors.teal100),
    (['math'],                                 Art.calculator, AppColors.orange100),
    (['philosoph'],                            Art.bulb,       AppColors.violet100),
    (['psycholog'],                            Art.puzzle,     AppColors.gold100),
    (['history'],                              Art.clock,      AppColors.orange100),
    (['art', 'humanit', 'design'],             Art.palette,    AppColors.orange100),
    (['scien'],                                Art.lab,        AppColors.violet100),
  ];

  static Art forBadge(String id) => switch (id) {
    'first_book'   => Art.bookmark,
    'streak_3'     => Art.fire,
    'streak_7'     => Art.flash,
    'streak_30'    => Art.trophy,
    'night_owl'    => Art.moon,
    'speed_reader' => Art.rocket,
    'polyglot'     => Art.chat,
    'book_worm'    => Art.notebook,
    'scholar'      => Art.medal,
    _              => Art.star,
  };
}

/// Decorative, so hidden from screen readers. [pop] springs it in once.
class ArtImage extends StatelessWidget {
  final Art    art;
  final double size;
  final bool   pop;
  const ArtImage(this.art, {super.key, this.size = 48, this.pop = false});

  @override
  Widget build(BuildContext context) {
    final image = Image.asset(
      art.asset,
      width:  size,
      height: size,
      // Decode at display size: a list of these must not hold full-size bitmaps.
      cacheWidth: (size * MediaQuery.devicePixelRatioOf(context)).round(),
      excludeFromSemantics: true,
    );
    if (!pop || MediaQuery.disableAnimationsOf(context)) return image;
    return TweenAnimationBuilder<double>(
      tween:    Tween(begin: 0.6, end: 1),
      duration: const Duration(milliseconds: 520),
      curve:    Curves.easeOutBack,
      builder:  (_, v, child) => Transform.scale(scale: v, child: child),
      child:    image,
    );
  }
}
