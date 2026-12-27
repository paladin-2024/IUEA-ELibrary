import 'dart:ui';
import 'package:iuea_library/core/constants/app_icons.dart';
import 'package:flutter/material.dart';
import '../../core/constants/app_colors.dart';

/// AppBottomNav — pixel-perfect match to Stitch design.
///
/// - backdrop blur + white/80 bg
/// - rounded-t-2xl top corners
/// - subtle top border shadow
/// - 5 items: Home / Library / Podcasts / Downloads / Profile
/// - active: AppColors.primaryContainer (#7B0D1E maroon)
/// - inactive: AppColors.onSurfaceVariant.withValues(alpha: 0.4)
class AppBottomNav extends StatelessWidget {
  final int currentIndex;
  final void Function(int) onTap;

  const AppBottomNav({
    super.key,
    required this.currentIndex,
    required this.onTap,
  });

  static const _items = [
    _NavItem(AppIcons.home,     AppIcons.home,      'Home'),
    _NavItem(AppIcons.bookpen, AppIcons.bookpen, 'Library'),
    _NavItem(Icons.podcasts_outlined,  AppIcons.podcasts,  'Podcasts'),
    _NavItem(AppIcons.download,  AppIcons.download,  'Downloads'),
    _NavItem(AppIcons.personOutline,     AppIcons.person,    'Profile'),
  ];

  @override
  Widget build(BuildContext context) {
    return ClipRRect(
      borderRadius: const BorderRadius.vertical(top: Radius.circular(20)),
      child: BackdropFilter(
        filter: ImageFilter.blur(sigmaX: 20, sigmaY: 20),
        child: Container(
          decoration: BoxDecoration(
            color: AppColors.surfaceContainerLowest.withValues(alpha: 0.85),
            borderRadius: const BorderRadius.vertical(top: Radius.circular(20)),
            border: Border(
              top: BorderSide(
                color: AppColors.outlineVariant.withValues(alpha: 0.15),
              ),
            ),
            boxShadow: [
              BoxShadow(
                color:  Colors.black.withValues(alpha: 0.06),
                blurRadius:  20,
                offset: const Offset(0, -4),
              ),
            ],
          ),
          child: SafeArea(
            top: false,
            child: SizedBox(
              height: 60,
              child: Row(
                children: List.generate(_items.length, (i) {
                  final item   = _items[i];
                  final active = i == currentIndex;
                  return Expanded(
                    child: GestureDetector(
                      behavior: HitTestBehavior.opaque,
                      onTap: () => onTap(i),
                      child: Padding(
                        padding: const EdgeInsets.symmetric(vertical: 6),
                        child: Column(
                          mainAxisAlignment: MainAxisAlignment.center,
                          children: [
                            AnimatedSwitcher(
                              duration: const Duration(milliseconds: 200),
                              transitionBuilder: (child, anim) => ScaleTransition(
                                scale: anim,
                                child: child,
                              ),
                              child: Icon(
                                active ? item.iconFilled : item.iconOutlined,
                                key:   ValueKey(active),
                                color: active
                                    ? AppColors.primaryContainer
                                    : AppColors.onSurfaceVariant.withValues(alpha: 0.45),
                                size:  active ? 24 : 22,
                              ),
                            ),
                            const SizedBox(height: 3),
                            Text(
                              item.label,
                              style: TextStyle(
                                fontFamily:    'DMSans',
                                fontSize:      10,
                                fontWeight:    active ? FontWeight.w600 : FontWeight.w400,
                                color:         active
                                    ? AppColors.primaryContainer
                                    : AppColors.onSurfaceVariant.withValues(alpha: 0.45),
                                letterSpacing: 0.2,
                              ),
                            ),
                          ],
                        ),
                      ),
                    ),
                  );
                }),
              ),
            ),
          ),
        ),
      ),
    );
  }
}

class _NavItem {
  final IconData iconOutlined;
  final IconData iconFilled;
  final String   label;
  const _NavItem(this.iconOutlined, this.iconFilled, this.label);
}
