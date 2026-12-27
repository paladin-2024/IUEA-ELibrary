import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:iuea_library/presentation/widgets/book_card.dart';
import 'package:iuea_library/core/constants/app_art.dart';
import 'package:iuea_library/core/constants/app_icons.dart';
import 'package:provider/provider.dart';
import 'package:go_router/go_router.dart';
import 'package:cached_network_image/cached_network_image.dart';
import '../../providers/auth_provider.dart';
import '../../data/repositories/progress_repository.dart';
import '../../data/models/progress_model.dart';
import '../../data/services/api_service.dart';
import '../../core/constants/app_colors.dart';
import '../../core/constants/app_spacing.dart';
import '../../core/constants/app_text_styles.dart';
import '../widgets/app_error_state.dart';

class ProfileScreen extends StatefulWidget {
  const ProfileScreen({super.key});

  @override
  State<ProfileScreen> createState() => _ProfileScreenState();
}

class _ProfileScreenState extends State<ProfileScreen> {
  final _progressRepo             = ProgressRepository(ApiService());
  List<ProgressModel> _progresses = [];
  bool    _statsLoading = true;
  String? _statsError;

  @override
  void initState() {
    super.initState();
    _loadStats();
  }

  Future<void> _loadStats() async {
    setState(() { _statsLoading = true; _statsError = null; });
    try {
      final data = await _progressRepo.getAllProgress();
      if (mounted) setState(() { _progresses = data; _statsLoading = false; });
    } catch (e) {
      if (mounted) setState(() { _statsError = e.toString(); _statsLoading = false; });
    }
  }

  @override
  Widget build(BuildContext context) {
    final auth     = context.watch<AuthProvider>();
    final user     = auth.user;
    final finished = _progresses.where((p) => p.isCompleted).length;
    final hours    = _progresses.fold<int>(
      0, (s, p) => s + p.totalReadingMinutes) ~/ 60;
    final days     = _progresses
        .map((p) => p.lastReadAt).nonNulls
        .map((d) => DateUtils.dateOnly(d.toLocal())).toSet().length;
    final goal     = user?.readingGoal ?? 20;
    final goalPct  = (finished / goal).clamp(0.0, 1.0);

    // Find currently reading book
    final currentlyReading = _progresses
        .where((p) => !p.isCompleted && p.percentComplete > 0)
        .toList()
      ..sort((a, b) => (b.lastReadAt ?? DateTime(0))
          .compareTo(a.lastReadAt ?? DateTime(0)));
    final current = currentlyReading.isNotEmpty ? currentlyReading.first : null;

    if (user == null) return const Scaffold(body: Center(child: CircularProgressIndicator()));

    return AnnotatedRegion<SystemUiOverlayStyle>(
      value: SystemUiOverlayStyle.light.copyWith(statusBarColor: Colors.transparent),
      child: Scaffold(
        body: RefreshIndicator(
          onRefresh: _loadStats,
          child: ListView(
            padding: const EdgeInsets.only(bottom: 96),
            children: [
              _ProfileHeader(
                name:   user.name,
                email:  user.email,
                avatar: user.avatar,
                initials: user.initials,
                onEdit: () => _showEditProfile(context),
              ),
              if (_statsError != null)
                AppErrorState(message: _statsError, onRetry: _loadStats)
              else
                Transform.translate(
                  offset: const Offset(0, -34),
                  child: Padding(
                    padding: const EdgeInsets.symmetric(horizontal: 16),
                    child: Row(children: [
                      _StatTile(Art.notebook, _statsLoading ? '–' : '$finished', 'finished'),
                      const SizedBox(width: 10),
                      _StatTile(Art.clock,    _statsLoading ? '–' : '$hours',    'hours'),
                      const SizedBox(width: 10),
                      _StatTile(Art.calendar, _statsLoading ? '–' : '$days',     'days read'),
                    ]),
                  ),
                ),
              Padding(
                padding: const EdgeInsets.symmetric(horizontal: 16),
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.stretch,
                  children: [
                    _GoalCard(done: finished, goal: goal, progress: goalPct.toDouble()),
                    if (current?.book != null) ...[
                      const SizedBox(height: 24),
                      Text('On your nightstand', style: AppTextStyles.h2),
                      const SizedBox(height: 12),
                      _NightstandCard(progress: current!),
                    ],
                    const SizedBox(height: 24),
                    Text('Make it yours', style: AppTextStyles.h2),
                    const SizedBox(height: 12),
                    Material(
                      color: AppColors.white,
                      shape: RoundedRectangleBorder(
                        borderRadius: BorderRadius.circular(AppRadius.xxl),
                        side: const BorderSide(color: AppColors.border)),
                      clipBehavior: Clip.antiAlias,
                      child: Column(children: [
                        _Entry(Art.fire,       'Streaks and badges',  '/profile/streaks'),
                        _Entry(Art.palette,    'Reading look',        '/profile/preferences'),
                        _Entry(Art.chat,       'Languages and audio', '/profile/language'),
                        _Entry(Art.folder,     'Offline books',       '/library/downloads'),
                        _Entry(Art.bookmark,   'My loans',            '/library/loans'),
                      ]),
                    ),
                    const SizedBox(height: 16),
                    TextButton.icon(
                      onPressed: () async {
                        await auth.logout();
                        if (context.mounted) context.go('/login');
                      },
                      style: TextButton.styleFrom(
                        foregroundColor: AppColors.error, minimumSize: const Size.fromHeight(50)),
                      icon:  const Icon(AppIcons.logout, size: 20),
                      label: const Text('Sign out'),
                    ),
                  ],
                ),
              ),
            ],
          ),
        ),
      ),
    );
  }

  void _showEditProfile(BuildContext context) {
    final auth      = context.read<AuthProvider>();
    final nameCtrl  = TextEditingController(text: auth.user?.name ?? '');
    int   goalValue = auth.user?.readingGoal ?? 20;

    showModalBottomSheet(
      context:            context,
      isScrollControlled: true,
      shape: const RoundedRectangleBorder(
        borderRadius: BorderRadius.vertical(top: Radius.circular(20))),
      builder: (ctx) => StatefulBuilder(
        builder: (ctx, setModal) => Padding(
          padding: EdgeInsets.only(
            left: 20, right: 20, top: 20,
            bottom: MediaQuery.of(ctx).viewInsets.bottom + 24),
          child: Column(
            mainAxisSize: MainAxisSize.min,
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Center(child: Container(
                width: 40, height: 4,
                decoration: BoxDecoration(
                  color: AppColors.grey300,
                  borderRadius: BorderRadius.circular(2)),
              )),
              const SizedBox(height: 16),
              Text('Edit Profile',
                style: AppTextStyles.h2.copyWith(fontSize: 18)),
              const SizedBox(height: 16),
              TextField(
                controller: nameCtrl,
                decoration: InputDecoration(
                  labelText: 'Display Name',
                  labelStyle: AppTextStyles.label.copyWith(color: AppColors.textSecondary),
                  filled: true,
                  fillColor: AppColors.grey100,
                  border: OutlineInputBorder(
                    borderRadius: BorderRadius.circular(10),
                    borderSide: BorderSide.none),
                  contentPadding: const EdgeInsets.symmetric(horizontal: 14, vertical: 12),
                ),
              ),
              const SizedBox(height: 12),
              Text('Annual Reading Goal: $goalValue books',
                style: AppTextStyles.label.copyWith(color: AppColors.textSecondary)),
              Slider(
                value:     goalValue.toDouble(),
                min:       5, max: 100, divisions: 19,
                activeColor: AppColors.primary,
                label:     '$goalValue',
                onChanged: (v) => setModal(() => goalValue = v.toInt()),
              ),
              const SizedBox(height: 8),
              SizedBox(
                width: double.infinity,
                child: ElevatedButton(
                  onPressed: () async {
                    Navigator.pop(ctx);
                    final ok = await auth.updateProfile({
                      'name': nameCtrl.text.trim(),
                      'readingGoal': goalValue,
                    });
                    if (mounted) {
                      ScaffoldMessenger.of(context).showSnackBar(SnackBar(
                        content: Text(ok ? 'Profile updated!' : 'Could not update profile.'),
                        backgroundColor: ok ? AppColors.success : null,
                      ));
                    }
                  },
                  style: ElevatedButton.styleFrom(
                    backgroundColor: AppColors.primary,
                    foregroundColor: AppColors.white,
                    elevation: 0,
                    ),
                  child: const Text('Save Changes'),
                ),
              ),
            ],
          ),
        ),
      ),
    );
  }
}

class _ProfileHeader extends StatelessWidget {
  final String       name;
  final String       email;
  final String?      avatar;
  final String       initials;
  final VoidCallback onEdit;
  const _ProfileHeader({
    required this.name, required this.email, required this.avatar,
    required this.initials, required this.onEdit,
  });

  @override
  Widget build(BuildContext context) => Container(
    decoration: const BoxDecoration(
      color: AppColors.violet700,
      borderRadius: BorderRadius.vertical(bottom: Radius.circular(36)),
    ),
    padding: EdgeInsets.fromLTRB(20, MediaQuery.paddingOf(context).top + 20, 12, 58),
    child: Row(children: [
      CircleAvatar(
        radius:          38,
        backgroundColor: AppColors.gold500,
        foregroundImage: avatar != null ? CachedNetworkImageProvider(avatar!) : null,
        child: Text(initials, style: AppTextStyles.h1.copyWith(color: AppColors.ink900)),
      ),
      const SizedBox(width: 16),
      Expanded(
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Text(name, maxLines: 2, overflow: TextOverflow.ellipsis,
              style: AppTextStyles.h2.copyWith(color: AppColors.white, fontSize: 20)),
            const SizedBox(height: 4),
            Text(email, maxLines: 1, overflow: TextOverflow.ellipsis,
              style: AppTextStyles.bodySmall.copyWith(color: AppColors.white)),
          ],
        ),
      ),
      IconButton(
        tooltip:   'Edit profile',
        onPressed: onEdit,
        icon:      const Icon(AppIcons.edit, color: AppColors.white),
      ),
    ]),
  );
}

class _StatTile extends StatelessWidget {
  final Art    art;
  final String value;
  final String label;
  const _StatTile(this.art, this.value, this.label);

  @override
  Widget build(BuildContext context) => Expanded(
    child: Container(
      padding: const EdgeInsets.symmetric(vertical: 14, horizontal: 6),
      decoration: BoxDecoration(
        color:        AppColors.white,
        borderRadius: BorderRadius.circular(AppRadius.xxl),
        border:       Border.all(color: AppColors.border),
      ),
      child: Column(children: [
        ArtImage(art, size: 44),
        const SizedBox(height: 6),
        Text(value, style: AppTextStyles.h1.copyWith(fontSize: 22)),
        Text(label, style: AppTextStyles.bodySmall),
      ]),
    ),
  );
}

class _GoalCard extends StatelessWidget {
  final int    done;
  final int    goal;
  final double progress;
  const _GoalCard({required this.done, required this.goal, required this.progress});

  @override
  Widget build(BuildContext context) => Container(
    padding: const EdgeInsets.fromLTRB(18, 14, 10, 14),
    decoration: BoxDecoration(
      color: AppColors.gold100, borderRadius: BorderRadius.circular(AppRadius.xxl)),
    child: Row(children: [
      Expanded(
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Text('$done of $goal books this year', style: AppTextStyles.h3),
            const SizedBox(height: 10),
            LinearProgressIndicator(
              value: progress, minHeight: 10,
              color: AppColors.orange500, backgroundColor: AppColors.white,
              borderRadius: BorderRadius.circular(AppRadius.full),
            ),
          ],
        ),
      ),
      const SizedBox(width: 10),
      const ArtImage(Art.target, size: 72),
    ]),
  );
}

class _NightstandCard extends StatelessWidget {
  final ProgressModel progress;
  const _NightstandCard({required this.progress});

  @override
  Widget build(BuildContext context) => Material(
    color:        AppColors.violet100,
    borderRadius: BorderRadius.circular(AppRadius.xxl),
    clipBehavior: Clip.antiAlias,
    child: InkWell(
      onTap: () => context.push('/reader/${progress.bookId}'),
      child: Padding(
        padding: const EdgeInsets.all(14),
        child: Row(children: [
          BookCover(book: progress.book!, width: 60, height: 88, radius: AppRadius.sm),
          const SizedBox(width: 14),
          Expanded(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(progress.book!.title, maxLines: 2, overflow: TextOverflow.ellipsis,
                  style: AppTextStyles.h3),
                Text(progress.book!.author, maxLines: 1, overflow: TextOverflow.ellipsis,
                  style: AppTextStyles.bodySmall),
                const SizedBox(height: 8),
                Text('${progress.percentComplete.round()}% read',
                  style: AppTextStyles.label.copyWith(color: AppColors.primary)),
              ],
            ),
          ),
          const Icon(AppIcons.chevronRight, color: AppColors.primary),
        ]),
      ),
    ),
  );
}

class _Entry extends StatelessWidget {
  final Art    art;
  final String label;
  final String route;
  const _Entry(this.art, this.label, this.route);

  @override
  Widget build(BuildContext context) => ListTile(
    onTap:          () => context.push(route),
    minTileHeight:  64,
    contentPadding: const EdgeInsets.symmetric(horizontal: 14),
    leading:        ArtImage(art, size: 40),
    title:          Text(label, style: AppTextStyles.body.copyWith(fontSize: 16, fontWeight: FontWeight.w600)),
    trailing:       const Icon(AppIcons.chevronRight, size: 20, color: AppColors.textHint),
  );
}
