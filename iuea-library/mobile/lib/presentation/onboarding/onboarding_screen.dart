import 'package:flutter/material.dart';
import 'package:flutter_secure_storage/flutter_secure_storage.dart';
import 'package:go_router/go_router.dart';
import '../../core/constants/app_art.dart';
import '../../core/constants/app_colors.dart';
import '../../core/constants/app_spacing.dart';
import '../../core/constants/app_text_styles.dart';

typedef _PageData = ({
  Color ground, Color disc, Color ink, Art main, Art left, Art right, String title, String body,
});

const _pages = <_PageData>[
  (
    ground: AppColors.violet700, disc: AppColors.violet500, ink: AppColors.white,
    main: Art.notebook, left: Art.star, right: Art.explorer,
    title: 'Your library, everywhere',
    body:  'Textbooks, research and stories in one place, on the bus or on campus.',
  ),
  (
    ground: AppColors.gold500, disc: AppColors.gold300, ink: AppColors.ink900,
    main: Art.headphone, left: Art.moon, right: Art.mic,
    title: 'Read it or hear it',
    body:  'Switch from page to audio when your eyes need a break, then follow a podcast.',
  ),
  (
    ground: AppColors.teal500, disc: AppColors.teal100, ink: AppColors.ink900,
    main: Art.bulb, left: Art.chat, right: Art.trophy,
    title: 'Study with a partner',
    body:  'Ask Usomi AI about the page you are on, and earn badges as you go.',
  ),
];

class OnboardingScreen extends StatefulWidget {
  const OnboardingScreen({super.key});

  @override
  State<OnboardingScreen> createState() => _OnboardingScreenState();
}

class _OnboardingScreenState extends State<OnboardingScreen> with SingleTickerProviderStateMixin {
  final _controller = PageController();
  late final AnimationController _float = AnimationController(
    vsync: this, duration: const Duration(milliseconds: 2600));
  int _page = 0;

  @override
  void didChangeDependencies() {
    super.didChangeDependencies();
    MediaQuery.disableAnimationsOf(context) ? _float.stop() : _float.repeat(reverse: true);
  }

  @override
  void dispose() {
    _controller.dispose();
    _float.dispose();
    super.dispose();
  }

  Future<void> _finish() async {
    await const FlutterSecureStorage().write(key: 'onboarding_seen', value: 'true');
    if (mounted) context.go('/login');
  }

  void _next() => _page == _pages.length - 1
      ? _finish()
      : _controller.nextPage(
          duration: const Duration(milliseconds: 380), curve: Curves.easeOutCubic);

  @override
  Widget build(BuildContext context) {
    final page = _pages[_page];
    final last = _page == _pages.length - 1;

    return Scaffold(
      body: AnimatedContainer(
        duration: const Duration(milliseconds: 380),
        color:    page.ground,
        child: SafeArea(
          child: Column(children: [
            Align(
              alignment: Alignment.centerRight,
              child: Padding(
                padding: const EdgeInsets.fromLTRB(0, 8, 12, 0),
                child: TextButton(
                  onPressed: _finish,
                  child: Text('Skip', style: AppTextStyles.button.copyWith(color: page.ink)),
                ),
              ),
            ),
            Expanded(
              child: PageView.builder(
                controller:    _controller,
                itemCount:     _pages.length,
                onPageChanged: (i) => setState(() => _page = i),
                itemBuilder:   (_, i) => _Page(data: _pages[i], float: _float),
              ),
            ),
            Padding(
              padding: const EdgeInsets.fromLTRB(24, 12, 24, 24),
              child: Row(children: [
                for (var i = 0; i < _pages.length; i++)
                  AnimatedContainer(
                    duration: const Duration(milliseconds: 280),
                    margin:   const EdgeInsets.only(right: 6),
                    width:    i == _page ? 28 : 8,
                    height:   8,
                    decoration: BoxDecoration(
                      color: page.ink.withValues(alpha: i == _page ? 1 : 0.35),
                      borderRadius: BorderRadius.circular(AppRadius.full),
                    ),
                  ),
                const Spacer(),
                ElevatedButton(
                  onPressed: _next,
                  style: ElevatedButton.styleFrom(
                    backgroundColor: AppColors.ink900,
                    foregroundColor: AppColors.white,
                  ),
                  child: Text(last ? 'Get started' : 'Next'),
                ),
              ]),
            ),
          ]),
        ),
      ),
    );
  }
}

class _Page extends StatelessWidget {
  final _PageData         data;
  final Animation<double> float;
  const _Page({required this.data, required this.float});

  @override
  Widget build(BuildContext context) => Column(
    crossAxisAlignment: CrossAxisAlignment.start,
    children: [
      Expanded(
        child: LayoutBuilder(builder: (_, box) {
          final s = box.biggest.shortestSide;
          return Center(
            child: SizedBox.square(
              dimension: s,
              child: Stack(alignment: Alignment.center, children: [
                Container(
                  width: s * 0.78, height: s * 0.78,
                  decoration: BoxDecoration(color: data.disc, shape: BoxShape.circle),
                ),
                _bob(ArtImage(data.main, size: s * 0.62), 10),
                Align(alignment: const Alignment(-0.88, -0.55),
                  child: _bob(ArtImage(data.left,  size: s * 0.24), -8)),
                Align(alignment: const Alignment(0.88, 0.62),
                  child: _bob(ArtImage(data.right, size: s * 0.27), 7)),
              ]),
            ),
          );
        }),
      ),
      Padding(
        padding: const EdgeInsets.fromLTRB(24, 16, 24, 8),
        child: Text(data.title, style: AppTextStyles.display.copyWith(color: data.ink)),
      ),
      Padding(
        padding: const EdgeInsets.fromLTRB(24, 0, 24, 12),
        child: Text(data.body, style: AppTextStyles.body.copyWith(color: data.ink, fontSize: 16)),
      ),
    ],
  );

  Widget _bob(Widget child, double distance) => AnimatedBuilder(
    animation: float,
    child:     child,
    builder: (_, c) => Transform.translate(
      offset: Offset(0, distance * Curves.easeInOut.transform(float.value)), child: c),
  );
}
