import 'package:flutter/material.dart';

/// Usomi palette. Screens use the semantic names below; the primitives exist
/// so a new token is always derived from the palette, never invented inline.
class AppColors {
  AppColors._();

  // ── Usomi primitives ───────────────────────────────────────────────────────
  static const Color violet900 = Color(0xFF1E0F73);
  static const Color violet700 = Color(0xFF4B2FE0); // jacaranda — primary
  static const Color violet500 = Color(0xFF7B5CFF);
  static const Color violet100 = Color(0xFFEDE8FF);

  static const Color orange600 = Color(0xFFE8501F);
  static const Color orange500 = Color(0xFFFF6A3D); // kente — accent
  static const Color orange100 = Color(0xFFFFE6DC);

  static const Color gold700 = Color(0xFF8A5A00);
  static const Color gold500 = Color(0xFFFFC145); // savanna
  static const Color gold300 = Color(0xFFFFDA8A);
  static const Color gold100 = Color(0xFFFFF1D1);

  static const Color teal600 = Color(0xFF0E8F83);
  static const Color teal500 = Color(0xFF12B5A5); // lake
  static const Color teal100 = Color(0xFFD5F5F1);

  static const Color ink900 = Color(0xFF14112B); // night ink — text & deep surfaces
  static const Color ink700 = Color(0xFF3A3558);
  static const Color ink500 = Color(0xFF6B6785);
  static const Color ink300 = Color(0xFFA9A5BF);
  static const Color line   = Color(0xFFE8E6F0);

  static const Color paper  = Color(0xFFFBFAFE); // near-white page background
  static const Color paper2 = Color(0xFFF3F1FA);

  // ── Semantic / Material 3 tokens ──────────────────────────────────────────
  static const Color primary              = violet700;
  static const Color onPrimary            = Color(0xFFFFFFFF);
  static const Color primaryContainer     = violet700;
  static const Color onPrimaryContainer   = Color(0xFFFFFFFF);
  static const Color primaryFixed         = violet100;
  static const Color primaryFixedDim      = violet500;

  static const Color secondary            = orange500;
  static const Color onSecondary          = Color(0xFFFFFFFF);
  static const Color secondaryContainer   = orange100;
  static const Color onSecondaryContainer = orange600;

  static const Color tertiary             = gold700;
  static const Color onTertiary           = Color(0xFFFFFFFF);
  static const Color tertiaryContainer    = gold500;
  static const Color onTertiaryContainer  = ink900;
  static const Color tertiaryFixed        = gold100;
  static const Color tertiaryFixedDim     = gold300;

  static const Color error                = Color(0xFFD6334A);
  static const Color onError              = Color(0xFFFFFFFF);
  static const Color errorContainer       = Color(0xFFFFE0E4);

  // ── Surfaces ──────────────────────────────────────────────────────────────
  static const Color surface                  = paper;
  static const Color onSurface               = ink900;
  static const Color surfaceVariant           = paper2;
  static const Color onSurfaceVariant         = ink700;
  static const Color surfaceContainerLowest   = Color(0xFFFFFFFF); // cards
  static const Color surfaceContainerLow      = Color(0xFFFFFFFF);
  static const Color surfaceContainer         = paper2;
  static const Color surfaceContainerHigh     = Color(0xFFEBE8F6);
  static const Color surfaceContainerHighest  = line;

  static const Color background     = paper;
  static const Color onBackground   = ink900;
  static const Color outline        = ink500;
  static const Color outlineVariant = line;

  // ── Legacy aliases (names used across the screens) ─────────────────────────
  static const Color primaryDark    = ink900;
  static const Color primaryLight   = violet500;
  static const Color accent         = orange500;
  static const Color accentLight    = gold500;
  static const Color surfaceDark    = ink900;
  static const Color backgroundDark = ink900;
  static const Color textPrimary    = ink900;
  static const Color textSecondary  = ink700;
  static const Color textHint       = ink500; // ink500 keeps hint text at 4.5:1 on paper
  static const Color border         = line;

  // ── Neutrals ──────────────────────────────────────────────────────────────
  static const Color white   = Color(0xFFFFFFFF);
  static const Color black   = ink900;
  static const Color grey100 = Color(0xFFF4F3F8);
  static const Color grey300 = Color(0xFFE0DEE9);
  static const Color grey500 = Color(0xFF9A96AE);
  static const Color grey700 = Color(0xFF5A5672);

  // ── Status ────────────────────────────────────────────────────────────────
  static const Color success = teal600;
  static const Color warning = Color(0xFFE08A00);
  static const Color info    = violet700;

  // ── Reader themes ─────────────────────────────────────────────────────────
  static const Color readerLight = Color(0xFFFFFFFF);
  static const Color readerSepia = Color(0xFFF6EAD3);
  static const Color readerDark  = Color(0xFF15122A);

  /// Cycled for categories, shelves and stats so lists read as colourful, not uniform.
  static const List<Color> spectrum = [violet700, orange500, teal500, gold500, violet500, orange600];
}
