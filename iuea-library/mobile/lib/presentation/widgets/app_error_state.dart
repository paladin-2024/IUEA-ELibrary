import 'package:flutter/foundation.dart';
import 'package:flutter/material.dart';
import 'package:iuea_library/core/constants/app_art.dart';
import 'package:iuea_library/core/constants/app_icons.dart';
import '../../core/constants/app_colors.dart';
import '../../core/constants/app_spacing.dart';
import '../../core/constants/app_text_styles.dart';

class AppErrorState extends StatelessWidget {
  final String?      message;
  final VoidCallback onRetry;
  final Art          art;

  const AppErrorState({
    super.key,
    this.message,
    required this.onRetry,
    this.art = Art.wifi,
  });

  @override
  Widget build(BuildContext context) {
    return Center(
      child: Padding(
        padding: const EdgeInsets.all(AppSpacing.xl),
        child: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            ArtImage(art, size: 104, pop: true),
            const SizedBox(height: 14),
            Text(
              'That didn\'t load',
              style: AppTextStyles.h3,
              textAlign: TextAlign.center,
            ),
            ...[
              const SizedBox(height: 6),
              Text(
                // Callers pass the raw exception: useful to us, noise to a reader.
                kDebugMode && message != null
                    ? message!
                    : 'Check your connection and try again.',
                style: AppTextStyles.bodySmall
                    .copyWith(color: AppColors.textSecondary),
                textAlign: TextAlign.center,
                maxLines: 3,
                overflow: TextOverflow.ellipsis,
              ),
            ],
            const SizedBox(height: 22),
            FilledButton.icon(
              onPressed: onRetry,
              icon: const Icon(AppIcons.refresh, size: 18),
              label: const Text('Try again'),
              style: FilledButton.styleFrom(
                backgroundColor: AppColors.primary,
                foregroundColor: AppColors.onPrimary,
              ),
            ),
          ],
        ),
      ),
    );
  }
}
