import 'dart:async';
import 'package:flutter/material.dart';
import 'package:iuea_library/core/constants/app_art.dart';
import '../../core/constants/api_constants.dart';
import '../../core/constants/app_text_styles.dart';
import '../../data/services/api_service.dart';

class NotificationsScreen extends StatefulWidget {
  const NotificationsScreen({super.key});

  @override
  State<NotificationsScreen> createState() => _NotificationsScreenState();
}

class _NotificationsScreenState extends State<NotificationsScreen> {
  final _api = ApiService();
  Timer? _debounce;

  // Keys are shared with the server, which checks them before every push.
  Map<String, dynamic> _prefs = {};
  bool _on(String key) => _prefs[key] as bool? ?? key != 'silenced';

  @override
  void initState() {
    super.initState();
    _load();
  }

  @override
  void dispose() {
    if (_debounce?.isActive ?? false) {
      _debounce!.cancel();
      _save(); // leaving right after a tap must not lose it
    }
    super.dispose();
  }

  Future<void> _load() async {
    try {
      final res = await _api.get(ApiConstants.notificationPrefs);
      final prefs = (res.data as Map<String, dynamic>)['prefs'] as Map<String, dynamic>?;
      if (mounted && prefs != null) setState(() => _prefs = {...prefs, ..._prefs});
    } catch (_) {}
  }

  void _set(String key, bool value) {
    setState(() => _prefs[key] = value);
    _debounce?.cancel();
    _debounce = Timer(const Duration(milliseconds: 600), _save);
  }

  Future<void> _save() async {
    try {
      await _api.patch(ApiConstants.notificationPrefs, data: {'prefs': _prefs});
    } catch (_) {
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          const SnackBar(content: Text('Could not save. Check your connection.')));
      }
    }
  }

  @override
  Widget build(BuildContext context) {
    final all = !_on('silenced');
    Widget row(String key, Art art, String title, String detail) => SwitchListTile(
      contentPadding: const EdgeInsets.symmetric(horizontal: 20, vertical: 8),
      secondary: ArtImage(art, size: 44),
      title:     Text(title, style: AppTextStyles.h3.copyWith(fontSize: 16)),
      subtitle:  Text(detail, style: AppTextStyles.bodySmall),
      value:     all && _on(key),
      onChanged: all ? (v) => _set(key, v) : null,
    );

    return Scaffold(
      appBar: AppBar(title: const Text('Notifications')),
      body: ListView(children: [
        SwitchListTile(
          contentPadding: const EdgeInsets.fromLTRB(20, 8, 20, 16),
          title:     Text('Let Usomi send me nudges', style: AppTextStyles.h2),
          value:     all,
          onChanged: (v) => _set('silenced', !v),
        ),
        const Divider(),
        AnimatedOpacity(
          opacity: all ? 1 : 0.45, duration: const Duration(milliseconds: 180),
          child: Column(children: [
            row('readingRemind', Art.bookmark, 'Pick up where I left off', 'An evening reminder when a book has been waiting a day.'),
            row('newArrivals',   Art.rocket,   'New books I might like',   'When something lands in a topic you already read.'),
            row('weeklySummary', Art.chart,    'My week in reading',       'Sunday morning, only if you read that week.'),
          ]),
        ),
      ]),
    );
  }
}
