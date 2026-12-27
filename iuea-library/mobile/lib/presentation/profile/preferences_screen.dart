import 'package:flutter/material.dart';
import 'package:provider/provider.dart';
import '../../core/constants/app_colors.dart';
import '../../core/constants/app_spacing.dart';
import '../../providers/reader_provider.dart';
import '../widgets/reading_style.dart';

class PreferencesScreen extends StatefulWidget {
  const PreferencesScreen({super.key});

  @override
  State<PreferencesScreen> createState() => _PreferencesScreenState();
}

class _PreferencesScreenState extends State<PreferencesScreen> {
  @override
  void initState() {
    super.initState();
    WidgetsBinding.instance.addPostFrameCallback((_) => context.read<ReaderProvider>().loadReadingPrefs());
  }

  @override
  Widget build(BuildContext context) {
    final r = context.watch<ReaderProvider>();
    return Scaffold(
      appBar: AppBar(title: const Text('Reading look')),
      body: ListView(
        padding: const EdgeInsets.fromLTRB(16, 8, 16, 104),
        children: [
          // A live page: every control below changes it.
          AnimatedContainer(
            duration: const Duration(milliseconds: 200),
            height: 250,
            clipBehavior: Clip.antiAlias,
            padding: const EdgeInsets.fromLTRB(28, 26, 24, 0),
            decoration: BoxDecoration(
              color: pageLook(r).page,
              borderRadius: const BorderRadius.horizontal(
                left: Radius.circular(4), right: Radius.circular(AppRadius.lg)),
              border: Border.all(color: AppColors.line),
            ),
            child: Text(
              'Alice was beginning to get very tired of sitting by her sister on the bank, and of having '
              'nothing to do: once or twice she had peeped into the book her sister was reading, but it had '
              'no pictures or conversations in it.',
              overflow: TextOverflow.fade, style: readingText(r)),
          ),
          const SizedBox(height: 24),
          const ReadingStyleControls(),
        ],
      ),
    );
  }
}
