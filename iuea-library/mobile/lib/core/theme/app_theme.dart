import 'package:flutter/material.dart';
import '../constants/app_colors.dart';
import '../constants/app_spacing.dart';
import '../constants/app_text_styles.dart';

class AppTheme {
  AppTheme._();

  // ── Light theme ────────────────────────────────────────────────────────────
  static ThemeData get lightTheme {
    return ThemeData(
      useMaterial3:            true,
      scaffoldBackgroundColor: AppColors.surface,
      textTheme: ThemeData.light().textTheme.apply(fontFamily: 'DMSans').copyWith(
        displayLarge:  const TextStyle(fontFamily: 'Unbounded', fontWeight: FontWeight.w700),
        displayMedium: const TextStyle(fontFamily: 'Unbounded', fontWeight: FontWeight.w700),
        displaySmall:  const TextStyle(fontFamily: 'Unbounded', fontWeight: FontWeight.w700),
        headlineLarge: const TextStyle(fontFamily: 'Unbounded', fontWeight: FontWeight.w700),
        headlineMedium:const TextStyle(fontFamily: 'Unbounded', fontWeight: FontWeight.w700),
        headlineSmall: const TextStyle(fontFamily: 'Unbounded', fontWeight: FontWeight.w700),
      ),
      colorScheme: ColorScheme(
        brightness:        Brightness.light,
        primary:           AppColors.primary,
        onPrimary:         AppColors.onPrimary,
        primaryContainer:  AppColors.primaryContainer,
        onPrimaryContainer: AppColors.onPrimaryContainer,
        secondary:         AppColors.secondary,
        onSecondary:       AppColors.onSecondary,
        secondaryContainer: AppColors.secondaryContainer,
        onSecondaryContainer: AppColors.onSecondaryContainer,
        tertiary:          AppColors.tertiary,
        onTertiary:        AppColors.onTertiary,
        tertiaryContainer: AppColors.tertiaryContainer,
        onTertiaryContainer: AppColors.onTertiaryContainer,
        error:             AppColors.error,
        onError:           AppColors.onError,
        errorContainer:    AppColors.errorContainer,
        onErrorContainer:  AppColors.error,
        surface:           AppColors.surface,
        onSurface:         AppColors.onSurface,
        surfaceContainerHighest: AppColors.surfaceContainerHighest,
        outline:           AppColors.outline,
        outlineVariant:    AppColors.outlineVariant,
      ),

      // AppBar
      appBarTheme: AppBarTheme(
        backgroundColor: AppColors.surface,
        foregroundColor: AppColors.onSurface,
        surfaceTintColor: Colors.transparent,
        elevation:       0,
        centerTitle:     false,
        titleTextStyle: const TextStyle(
          fontFamily:  'Unbounded',
          fontSize:    17,
          fontWeight:  FontWeight.w700,
          color:       AppColors.onSurface,
        ),
        iconTheme: const IconThemeData(color: AppColors.ink900),
      ),

      // ElevatedButton — violet pill
      elevatedButtonTheme: ElevatedButtonThemeData(
        style: ElevatedButton.styleFrom(
          backgroundColor:         AppColors.primaryContainer,
          foregroundColor:         AppColors.onPrimary,
          disabledBackgroundColor: AppColors.primaryFixed,
          shape: const StadiumBorder(),
          // Height from minimumSize, not padding: fixed-height buttons would clip their label.
          minimumSize: const Size(64, 50),
          padding:   const EdgeInsets.symmetric(horizontal: 26),
          textStyle: AppTextStyles.button,
          elevation: 0,
        ),
      ),

      // OutlinedButton
      outlinedButtonTheme: OutlinedButtonThemeData(
        style: OutlinedButton.styleFrom(
          foregroundColor: AppColors.primary,
          side:  const BorderSide(color: AppColors.primary, width: 1.5),
          shape: RoundedRectangleBorder(
            borderRadius: BorderRadius.circular(AppSpacing.btnRadius),
          ),
          minimumSize: const Size(64, 50),
          padding:   const EdgeInsets.symmetric(horizontal: 24),
          textStyle: AppTextStyles.button.copyWith(color: AppColors.primary),
        ),
      ),

      // TextButton
      textButtonTheme: TextButtonThemeData(
        style: TextButton.styleFrom(
          foregroundColor: AppColors.primary,
          textStyle: AppTextStyles.body.copyWith(
            fontWeight: FontWeight.w600,
            color:      AppColors.primary,
          ),
        ),
      ),

      // Input fields — white, violet focus ring
      inputDecorationTheme: InputDecorationTheme(
        filled:    true,
        fillColor: AppColors.white,
        border: OutlineInputBorder(
          borderRadius: BorderRadius.circular(AppSpacing.inputRadius),
          borderSide:   const BorderSide(color: AppColors.border),
        ),
        enabledBorder: OutlineInputBorder(
          borderRadius: BorderRadius.circular(AppSpacing.inputRadius),
          borderSide:   const BorderSide(color: AppColors.border),
        ),
        focusedBorder: OutlineInputBorder(
          borderRadius: BorderRadius.circular(AppSpacing.inputRadius),
          borderSide:   const BorderSide(color: AppColors.primary, width: 2),
        ),
        errorBorder: OutlineInputBorder(
          borderRadius: BorderRadius.circular(AppSpacing.inputRadius),
          borderSide:   const BorderSide(color: AppColors.error),
        ),
        contentPadding: const EdgeInsets.symmetric(horizontal: 14, vertical: 14),
        hintStyle:      AppTextStyles.body.copyWith(color: AppColors.textHint),
        labelStyle:     AppTextStyles.body.copyWith(color: AppColors.textSecondary),
      ),

      // Card — 20px radius, white, flat
      cardTheme: CardThemeData(
        elevation:        0,
        color:            AppColors.white,
        surfaceTintColor: Colors.transparent,
        shape: RoundedRectangleBorder(
          borderRadius: BorderRadius.circular(AppSpacing.cardRadius),
        ),
      ),

      // NavigationBar — no band and no pill: icons sit on the page, the active one turns violet and bold
      navigationBarTheme: NavigationBarThemeData(
        backgroundColor:  Colors.transparent,
        elevation:        0,
        surfaceTintColor: Colors.transparent,
        indicatorColor:   Colors.transparent,
        height:           68,
        iconTheme: WidgetStateProperty.resolveWith((s) => IconThemeData(
          size:  24,
          color: s.contains(WidgetState.selected) ? AppColors.primary : AppColors.ink500,
        )),
        labelTextStyle: WidgetStateProperty.resolveWith((s) => AppTextStyles.label.copyWith(
          fontSize: 12,
          fontWeight: s.contains(WidgetState.selected) ? FontWeight.w700 : FontWeight.w500,
          color: s.contains(WidgetState.selected) ? AppColors.primary : AppColors.ink500,
        )),
      ),

      // Chips
      chipTheme: ChipThemeData(
        backgroundColor: AppColors.white,
        selectedColor:   AppColors.primary,
        side:            const BorderSide(color: AppColors.border),
        labelStyle:      AppTextStyles.label.copyWith(color: AppColors.primary),
        padding:         const EdgeInsets.symmetric(horizontal: 10, vertical: 4),
        shape: RoundedRectangleBorder(
          borderRadius: BorderRadius.circular(AppSpacing.chipRadius),
        ),
      ),

      // Divider
      dividerTheme: const DividerThemeData(
        color:     AppColors.border,
        thickness: 1,
        space:     1,
      ),

      // ProgressIndicator
      progressIndicatorTheme: const ProgressIndicatorThemeData(
        color:            AppColors.primary,
        linearTrackColor: AppColors.violet100,
      ),
    );
  }

  // ── Dark theme ─────────────────────────────────────────────────────────────
  static ThemeData get darkTheme {
    return ThemeData(
      useMaterial3:            true,
      scaffoldBackgroundColor: AppColors.backgroundDark,
      textTheme:               ThemeData.dark().textTheme.apply(fontFamily: 'DMSans'),
      colorScheme: ColorScheme.fromSeed(
        seedColor:  AppColors.primaryLight,
        primary:    AppColors.primaryLight,
        secondary:  AppColors.accent,
        surface:    AppColors.surfaceDark,
        error:      AppColors.error,
        brightness: Brightness.dark,
      ).copyWith(
        onPrimary: AppColors.white,
        onSurface: AppColors.white,
      ),

      appBarTheme: AppBarTheme(
        backgroundColor: AppColors.primaryDark,
        foregroundColor: AppColors.white,
        elevation:       0,
        centerTitle:     false,
        titleTextStyle: const TextStyle(
          fontFamily:  'DMSans',
          fontSize:    18,
          fontWeight:  FontWeight.w600,
          color:       AppColors.white,
        ),
      ),

      elevatedButtonTheme: ElevatedButtonThemeData(
        style: ElevatedButton.styleFrom(
          backgroundColor: AppColors.primaryLight,
          foregroundColor: AppColors.white,
          shape: RoundedRectangleBorder(
            borderRadius: BorderRadius.circular(AppSpacing.btnRadius),
          ),
          minimumSize: const Size(64, 50),
          padding:   const EdgeInsets.symmetric(horizontal: 24),
          textStyle: AppTextStyles.button,
          elevation: 0,
        ),
      ),

      inputDecorationTheme: InputDecorationTheme(
        filled:    true,
        fillColor: AppColors.surfaceDark,
        border: OutlineInputBorder(
          borderRadius: BorderRadius.circular(AppSpacing.inputRadius),
          borderSide:   const BorderSide(color: AppColors.primaryLight),
        ),
        focusedBorder: OutlineInputBorder(
          borderRadius: BorderRadius.circular(AppSpacing.inputRadius),
          borderSide:   const BorderSide(color: AppColors.accent, width: 2),
        ),
        contentPadding: const EdgeInsets.symmetric(horizontal: 14, vertical: 14),
        hintStyle:      TextStyle(color: AppColors.white.withAlpha(102)),
        labelStyle:     TextStyle(color: AppColors.white.withAlpha(179)),
      ),

      cardTheme: CardThemeData(
        color:            AppColors.surfaceDark,
        surfaceTintColor: Colors.transparent,
        elevation:        2,
        shape: RoundedRectangleBorder(
          borderRadius: BorderRadius.circular(AppSpacing.cardRadius),
        ),
      ),

      bottomNavigationBarTheme: const BottomNavigationBarThemeData(
        selectedItemColor:   AppColors.accent,
        unselectedItemColor: AppColors.grey500,
        backgroundColor:     AppColors.primaryDark,
        type:                BottomNavigationBarType.fixed,
        elevation:           8,
      ),

      progressIndicatorTheme: const ProgressIndicatorThemeData(
        color:            AppColors.accent,
        linearTrackColor: AppColors.primaryLight,
      ),
    );
  }
}
