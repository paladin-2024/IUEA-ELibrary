import 'package:flutter/material.dart';
import 'app_colors.dart';

/// Usomi type: Unbounded (wide display) for headings, DM Sans for UI text,
/// Lora for long-form reading.
class AppTextStyles {
  AppTextStyles._();

  // ── Display / headings (Unbounded runs wide, so sizes sit a step lower) ───
  static TextStyle get display => const TextStyle(
    fontFamily:    'Unbounded',
    fontSize:      30,
    fontWeight:    FontWeight.w800,
    color:         AppColors.textPrimary,
    height:        1.08,
    letterSpacing: -0.6,
  );

  static TextStyle get h1 => const TextStyle(
    fontFamily:    'Unbounded',
    fontSize:      24,
    fontWeight:    FontWeight.w800,
    color:         AppColors.textPrimary,
    height:        1.12,
    letterSpacing: -0.4,
  );

  static TextStyle get h2 => const TextStyle(
    fontFamily:    'Unbounded',
    fontSize:      18,
    fontWeight:    FontWeight.w700,
    color:         AppColors.textPrimary,
    height:        1.2,
    letterSpacing: -0.2,
  );

  static TextStyle get h3 => const TextStyle(
    fontFamily: 'DMSans',
    fontSize:   17,
    fontWeight: FontWeight.w700,
    color:      AppColors.textPrimary,
    height:     1.3,
  );

  // ── Body ──────────────────────────────────────────────────────────────────
  static TextStyle get body => const TextStyle(
    fontFamily: 'DMSans',
    fontSize:   15,
    color:      AppColors.textPrimary,
    height:     1.55,
  );

  static TextStyle get bodySmall => const TextStyle(
    fontFamily: 'DMSans',
    fontSize:   13,
    color:      AppColors.textSecondary,
    height:     1.5,
  );

  static TextStyle get label => const TextStyle(
    fontFamily: 'DMSans',
    fontSize:   13,
    fontWeight: FontWeight.w600,
    color:      AppColors.textSecondary,
  );

  static TextStyle get button => const TextStyle(
    fontFamily: 'DMSans',
    fontSize:   15,
    fontWeight: FontWeight.w700,
    color:      Colors.white,
  );

  // ── Reading (serif, generous leading) ─────────────────────────────────────
  static TextStyle get readingBody => const TextStyle(
    fontFamily: 'Lora',
    fontSize:   18,
    height:     1.8,
    color:      AppColors.textPrimary,
  );

  static TextStyle readerBody(double fontSize, Color color) => TextStyle(
    fontFamily: 'Lora',
    fontSize:   fontSize,
    height:     1.8,
    color:      color,
  );

  // ── Legacy aliases ────────────────────────────────────────────────────────
  static TextStyle get headline1 => h1;
  static TextStyle get headline2 => h2;
  static TextStyle get headline3 => h3;
  static TextStyle get body1     => body;
  static TextStyle get body2     => bodySmall;
  static TextStyle get caption   => label;
}
