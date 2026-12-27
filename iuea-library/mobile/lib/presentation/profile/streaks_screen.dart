import '../../core/constants/app_spacing.dart';
import 'package:flutter/material.dart';
import 'package:iuea_library/core/constants/app_art.dart';
import '../../core/constants/app_colors.dart';
import '../../core/constants/app_text_styles.dart';
import '../widgets/app_error_state.dart';
import '../widgets/loading_widget.dart';
import '../../data/models/streak_model.dart';
import '../../data/repositories/streak_repository.dart';
import '../../data/services/api_service.dart';

class StreaksScreen extends StatefulWidget {
  const StreaksScreen({super.key});

  @override
  State<StreaksScreen> createState() => _StreaksScreenState();
}

class _StreaksScreenState extends State<StreaksScreen> {
  final _repo = StreakRepository(ApiService());
  StreakModel? _data;
  bool         _loading = true;
  String?      _error;

  @override
  void initState() { super.initState(); _load(); }

  Future<void> _load() async {
    setState(() { _loading = true; _error = null; });
    try {
      final data = await _repo.getStreak();
      if (mounted) setState(() { _data = data; _loading = false; });
    } catch (e) {
      if (mounted) setState(() { _error = e.toString(); _loading = false; });
    }
  }

  @override
  Widget build(BuildContext context) {
    final data = _data;
    return Scaffold(
      appBar: AppBar(title: const Text('Streaks and badges')),
      body: _loading
          ? const LoadingWidget()
          : data == null
              ? AppErrorState(art: Art.fire, message: _error, onRetry: _load)
              : RefreshIndicator(
                  onRefresh: _load,
                  child: ListView(
                    padding: const EdgeInsets.fromLTRB(16, 4, 16, 104),
                    children: [
                      _StreakHero(data: data),
                      const SizedBox(height: 24),
                      Row(children: [
                        Expanded(child: Text('Level ${data.level}', style: AppTextStyles.h2)),
                        Text('${100 - data.xpProgress} points to level ${data.level + 1}', style: AppTextStyles.body),
                      ]),
                      const SizedBox(height: 10),
                      LinearProgressIndicator(
                        value: data.xpProgress / 100, minHeight: 12, borderRadius: BorderRadius.circular(6)),
                      const SizedBox(height: 32),
                      if (data.allBadges.any((b) => b.earned)) ...[
                        Text('Earned', style: AppTextStyles.h2),
                        const SizedBox(height: 14),
                        Wrap(spacing: 12, runSpacing: 16, children: [
                          for (final b in data.allBadges.where((b) => b.earned)) _Earned(badge: b)]),
                        const SizedBox(height: 32),
                      ],
                      if (data.allBadges.any((b) => !b.earned)) ...[
                        Text('Still to earn', style: AppTextStyles.h2),
                        const SizedBox(height: 6),
                        for (final b in data.allBadges.where((b) => !b.earned)) _ToEarn(badge: b),
                      ],
                    ],
                  ),
                ),
    );
  }
}

class _StreakHero extends StatelessWidget {
  final StreakModel data;
  const _StreakHero({required this.data});

  @override
  Widget build(BuildContext context) {
    final hours = data.totalReadingMinutes ~/ 60, days = data.currentStreak;
    return Container(
      padding: const EdgeInsets.fromLTRB(24, 24, 12, 24),
      decoration: BoxDecoration(
        color: AppColors.violet700, borderRadius: BorderRadius.circular(AppRadius.xxxl)),
      child: Row(children: [
        Expanded(
          child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
            Text('$days', style: AppTextStyles.display.copyWith(fontSize: 72, height: 1, color: AppColors.white)),
            Text(days == 1 ? 'day in a row' : 'days in a row',
              style: AppTextStyles.h3.copyWith(color: AppColors.white)),
            const SizedBox(height: 14),
            Text('Best run: ${data.longestStreak} ${data.longestStreak == 1 ? 'day' : 'days'}\n${hours > 0 ? '$hours ${hours == 1 ? 'hour' : 'hours'}'
                : '${data.totalReadingMinutes} minutes'} read so far.',
              style: AppTextStyles.body.copyWith(color: AppColors.white)),
          ]),
        ),
        ArtImage(days >= 30 ? Art.trophy : days >= 7 ? Art.flash : Art.fire, size: 136, pop: true),
      ]),
    );
  }
}

class _Earned extends StatelessWidget {
  final BadgeModel badge;
  const _Earned({required this.badge});

  @override
  Widget build(BuildContext context) => SizedBox(
    width: 104,
    child: Column(children: [
      Container(
        width: 96, height: 96, alignment: Alignment.center,
        decoration: const BoxDecoration(color: AppColors.gold100, shape: BoxShape.circle),
        child: ArtImage(Art.forBadge(badge.id), size: 68)),
      const SizedBox(height: 8),
      Text(badge.label, textAlign: TextAlign.center, style: AppTextStyles.label.copyWith(color: AppColors.ink900)),
    ]),
  );
}

class _ToEarn extends StatelessWidget {
  final BadgeModel badge;
  const _ToEarn({required this.badge});

  @override
  Widget build(BuildContext context) => Padding(
    padding: const EdgeInsets.symmetric(vertical: 10),
    child: Row(children: [
      Opacity(opacity: 0.55, child: ArtImage(Art.forBadge(badge.id), size: 48)),
      const SizedBox(width: 16),
      Expanded(
        child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
          Text(badge.label, style: AppTextStyles.h3.copyWith(fontSize: 16)),
          Text(badge.desc, style: AppTextStyles.bodySmall),
        ]),
      ),
      const SizedBox(width: 12),
      Text('${badge.xp} points', style: AppTextStyles.label),
    ]),
  );
}
