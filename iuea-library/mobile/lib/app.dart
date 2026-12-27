import 'package:flutter/material.dart';
import 'core/router/app_router.dart';
import 'core/theme/app_theme.dart';

class UsomiApp extends StatelessWidget {
  const UsomiApp({super.key});

  @override
  Widget build(BuildContext context) {
    return MaterialApp.router(
      title:                    'Usomi',
      debugShowCheckedModeBanner: false,
      theme:                    AppTheme.lightTheme,
      themeMode:                ThemeMode.light,
      routerConfig:             AppRouter.router,
      supportedLocales: const [
        Locale('en'),
        Locale('sw'),
        Locale('fr'),
        Locale('ar'),
        Locale('lg'),
        Locale('rw'),
        Locale('so'),
        Locale('am'),
      ],
    );
  }
}
