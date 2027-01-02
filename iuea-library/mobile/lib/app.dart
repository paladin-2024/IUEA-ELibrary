import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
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
      // Dark status icons on the paper background; screens with dark heroes override this.
      builder: (_, child) => AnnotatedRegion<SystemUiOverlayStyle>(
        value: SystemUiOverlayStyle.dark.copyWith(statusBarColor: Colors.transparent),
        child: child!,
      ),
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
