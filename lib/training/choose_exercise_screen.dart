import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_svg/flutter_svg.dart';
import 'package:go_router/go_router.dart';

import '../l10n/app_localizations.dart';
import '../preferences/preferences_service.dart';
import '../research/research_build.dart';
import '../routing/app_router.dart';
import '../workout/workout_service.dart';
import 'exercise.dart';
import 'exercise_presentation.dart';
import 'training_notice.dart';

/// P06, Elegir ejercicio. The silent mode switch arrives in F2 (HU-20). In the research build,
/// the app bar also opens the research settings (ADR-0013).
///
/// The app opens here, so this is where a set left open by an unexpected close is offered to
/// be closed on P10 or discarded (RNF-06, Diseño §10.2). It also shows the [TrainingNotice] of a
/// training screen that gave up and came back here.
class ChooseExerciseScreen extends ConsumerStatefulWidget {
  const ChooseExerciseScreen({super.key});

  @override
  ConsumerState<ChooseExerciseScreen> createState() => _ChooseExerciseScreenState();
}

class _ChooseExerciseScreenState extends ConsumerState<ChooseExerciseScreen> {
  @override
  void initState() {
    super.initState();
    _offerInterruptedSet();
  }

  Future<void> _offerInterruptedSet() async {
    final workout = ref.read(workoutServiceProvider);
    final interrupted = await workout.interruptedSet();
    if (interrupted == null || !mounted) return;
    final close = await showDialog<bool>(
      context: context,
      barrierDismissible: false,
      builder: (context) => _InterruptedSetDialog(interrupted),
    );
    if (close == true) {
      if (mounted) context.go(AppRoutes.setEnd(interrupted.id));
    } else {
      await workout.discardInterruptedSet(interrupted.id);
    }
  }

  /// Shows the pending notice once the screen that posted it has left the navigator.
  void _showNoticeAfterThisFrame() {
    WidgetsBinding.instance.addPostFrameCallback((_) async {
      if (!mounted) return;
      final notice = ref.read(pendingTrainingNoticeProvider.notifier).take();
      if (notice == null) return;
      await showDialog<void>(context: context, barrierDismissible: false, builder: (context) => _NoticeDialog(notice));
    });
  }

  @override
  Widget build(BuildContext context) {
    ref.listen(pendingTrainingNoticeProvider, (_, notice) {
      if (notice != null) _showNoticeAfterThisFrame();
    });
    final l10n = AppLocalizations.of(context);
    return Scaffold(
      appBar: AppBar(
        title: Text(l10n.chooseExerciseTitle),
        actions: [
          if (ref.watch(researchSettingsProvider) != null)
            IconButton(
              icon: const Icon(Icons.science_outlined),
              tooltip: l10n.researchSettingsTitle,
              onPressed: () => context.go(AppRoutes.researchSettings),
            ),
        ],
      ),
      body: ListView(
        padding: const EdgeInsets.all(16),
        children: [
          for (final exercise in Exercise.values) _ExerciseOption(exercise: exercise),
        ],
      ),
    );
  }
}

/// Close the interrupted set on P10 (pops true) or discard it (pops false). Only a choice
/// closes it, and resuming the set is not offered.
class _InterruptedSetDialog extends StatelessWidget {
  const _InterruptedSetDialog(this.interrupted);

  final EndedSet interrupted;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    return PopScope(
      canPop: false,
      child: AlertDialog(
        title: Text(l10n.interruptedSetTitle),
        content: Text(l10n.interruptedSetBody(interrupted.exercise.localizedName(l10n), interrupted.totalRepetitions)),
        actions: [
          TextButton(onPressed: () => Navigator.pop(context, false), child: Text(l10n.discardSetConfirm)),
          TextButton(onPressed: () => Navigator.pop(context, true), child: Text(l10n.interruptedSetClose)),
        ],
      ),
    );
  }
}

/// A [TrainingNotice], closed only by its button.
class _NoticeDialog extends StatelessWidget {
  const _NoticeDialog(this.notice);

  final TrainingNotice notice;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    final (text, close) = switch (notice) {
      TrainingNotice.startHoldTimedOut => (l10n.startHoldTimedOut, l10n.startHoldTimedOutClose),
    };
    return PopScope(
      canPop: false,
      child: AlertDialog(
        content: Text(text),
        actions: [TextButton(onPressed: () => Navigator.pop(context), child: Text(close))],
      ),
    );
  }
}

class _ExerciseOption extends ConsumerWidget {
  const _ExerciseOption({required this.exercise});

  final Exercise exercise;

  /// P07 first, unless the user asked not to see it again for this exercise (Diseño §10.1).
  Future<void> _open(BuildContext context, WidgetRef ref) async {
    final skipGuide = await ref.read(preferencesServiceProvider).cameraGuideSkipped(exercise);
    if (!context.mounted) return;
    context.go(skipGuide ? AppRoutes.framing(exercise) : AppRoutes.cameraGuide(exercise));
  }

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final theme = Theme.of(context);
    return Card(
      clipBehavior: Clip.antiAlias,
      margin: const EdgeInsets.only(bottom: 16),
      child: InkWell(
        onTap: () => _open(context, ref),
        child: Padding(
          padding: const EdgeInsets.all(16),
          child: Row(
            children: [
              SvgPicture.asset(
                exercise.illustrationAsset,
                width: 120,
                height: 80,
                excludeFromSemantics: true,
                colorFilter: ColorFilter.mode(theme.colorScheme.onSurfaceVariant, BlendMode.srcIn),
              ),
              const SizedBox(width: 16),
              Expanded(
                child: Text(
                  exercise.localizedName(AppLocalizations.of(context)),
                  style: theme.textTheme.titleMedium,
                ),
              ),
            ],
          ),
        ),
      ),
    );
  }
}
