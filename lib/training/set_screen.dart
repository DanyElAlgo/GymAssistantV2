import 'dart:async';

import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../analysis/analysis_bridge.dart';
import '../analysis/analysis_event.dart';
import '../analysis/analysis_providers.dart';
import '../analysis/repetition.dart';
import '../l10n/app_localizations.dart';
import '../research/research_build.dart';
import '../routing/app_router.dart';
import '../workout/workout_service.dart';
import 'body_presentation.dart';
import 'exercise.dart';
import 'exercise_presentation.dart';
import 'portrait_lock.dart';

/// P09, Serie en curso: the camera with the skeleton, the repetition counter and the phase
/// (HU-11, DE-01), and a finish button. P08 starts the set and leaves the camera running, and
/// this screen takes it over, so the measured side chosen there stays fixed (ADR-0012); the
/// screen warns when framing is lost.
///
/// Finishing stops the set and opens P10, or goes back to P06 when the set has no repetitions.
/// Going back asks «¿Descartar la serie?» first. The camera is released when the screen closes.
class SetScreen extends ConsumerStatefulWidget {
  const SetScreen({super.key, required this.exercise});

  final Exercise exercise;

  @override
  ConsumerState<SetScreen> createState() => _SetScreenState();
}

enum _Stage { camera, cameraUnavailable }

class _SetScreenState extends ConsumerState<SetScreen> {
  late final AnalysisBridge _bridge;
  late final StreamSubscription<AnalysisEvent> _events;
  var _stage = _Stage.camera;
  var _finishing = false;

  /// The latest framing result during the set; null while nothing has changed since P08.
  FramingEvent? _framing;

  /// The repetitions counted so far: the number of the last one closed.
  var _repetitions = 0;

  /// The set starts in IDLE, waiting for the start position, until the first `phase` arrives.
  var _phase = Phase.idle;

  @override
  void initState() {
    super.initState();
    _bridge = ref.read(analysisBridgeProvider);
    _events = _bridge.events.listen((event) {
      if (!mounted) return;
      switch (event) {
        case FramingEvent():
          setState(() => _framing = event);
        case PhaseEvent(:final phase):
          setState(() => _phase = phase);
        case RepetitionEvent(:final number):
          setState(() => _repetitions = number);
        // Live alerts arrive with SCRUM-72; the errors are saved from the `repetition` events.
        case ErrorEvent() || PerformanceEvent():
          break;
      }
    });
  }

  @override
  void dispose() {
    _events.cancel();
    _bridge.releaseCamera();
    super.dispose();
  }

  /// The camera is already running: this moves its preview into this screen's view.
  Future<void> _takeOverCamera() async {
    try {
      await _bridge.startCamera();
    } on AnalysisException {
      if (mounted) setState(() => _stage = _Stage.cameraUnavailable);
    }
  }

  /// Ends the set and opens P10 to close it, or goes back to P06 when the set had no
  /// repetitions and was discarded.
  Future<void> _finish() async {
    if (_finishing) return;
    _finishing = true;
    final setId = await ref.read(workoutServiceProvider).stopSet();
    if (mounted) context.go(setId == null ? AppRoutes.train : AppRoutes.setEnd(setId));
  }

  /// Back asks before discarding the set (Diseño §10.3); discarding deletes it with its
  /// repetitions and goes back to P06.
  Future<void> _confirmDiscard() async {
    if (_finishing) return;
    final discard = await showDialog<bool>(context: context, builder: (context) => const _DiscardDialog());
    if (discard != true || !mounted || _finishing) return;
    _finishing = true;
    await ref.read(workoutServiceProvider).discardSet();
    if (mounted) context.go(AppRoutes.train);
  }

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    return PortraitLock(
      child: PopScope(
        canPop: false,
        onPopInvokedWithResult: (didPop, _) {
          if (!didPop) _confirmDiscard();
        },
        child: Scaffold(
          appBar: AppBar(title: Text(widget.exercise.localizedName(l10n))),
          body: switch (_stage) {
            _Stage.cameraUnavailable => _Message(l10n.cameraUnavailable),
            _Stage.camera => Stack(
                fit: StackFit.expand,
                children: [
                  _bridge.cameraView(onCreated: _takeOverCamera),
                  Positioned(
                    top: 16,
                    right: 16,
                    child: _Progress(repetitions: _repetitions, phase: _phase),
                  ),
                  if (ref.watch(debugPanelProvider) case final debugPanel?)
                    Positioned(top: 16, left: 16, child: debugPanel(_bridge.events, ref.watch(wallClockMsProvider))),
                  Positioned(
                    left: 0,
                    right: 0,
                    bottom: 0,
                    child: SafeArea(
                      top: false,
                      minimum: const EdgeInsets.all(16),
                      child: _SetControls(warning: _framing?.problem(l10n), onFinish: _finish),
                    ),
                  ),
                ],
              ),
          },
        ),
      ),
    );
  }
}

/// «¿Descartar la serie?»: pops true to discard, false or nothing to keep training.
class _DiscardDialog extends StatelessWidget {
  const _DiscardDialog();

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    return AlertDialog(
      title: Text(l10n.discardSetTitle),
      content: Text(l10n.discardSetBody),
      actions: [
        TextButton(onPressed: () => Navigator.pop(context, false), child: Text(l10n.discardSetKeepTraining)),
        TextButton(onPressed: () => Navigator.pop(context, true), child: Text(l10n.discardSetConfirm)),
      ],
    );
  }
}

/// The repetition counter and the phase, large enough to read from the machine.
class _Progress extends StatelessWidget {
  const _Progress({required this.repetitions, required this.phase});

  final int repetitions;
  final Phase phase;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    final text = Theme.of(context).textTheme;
    return Card(
      child: Padding(
        padding: const EdgeInsets.symmetric(horizontal: 24, vertical: 12),
        child: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            Text(
              '$repetitions',
              key: const Key('repetition-count'),
              style: text.displayLarge?.copyWith(fontWeight: FontWeight.bold),
            ),
            Text(l10n.repetitionsLabel, style: text.titleMedium),
            const SizedBox(height: 8),
            Text(phase.localizedName(l10n), style: text.titleLarge),
          ],
        ),
      ),
    );
  }
}

/// How a [Phase] is named on screen.
extension on Phase {
  String localizedName(AppLocalizations l10n) => switch (this) {
        Phase.idle => l10n.phaseIdle,
        Phase.start => l10n.phaseStart,
        Phase.outward => l10n.phaseOutward,
        Phase.turnaround => l10n.phaseTurnaround,
        Phase.returning => l10n.phaseReturn,
      };
}

/// The framing warning, if any, and the finish button.
class _SetControls extends StatelessWidget {
  const _SetControls({required this.warning, required this.onFinish});

  final String? warning;
  final VoidCallback onFinish;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    final warning = this.warning;
    return Card(
      child: Padding(
        padding: const EdgeInsets.all(16),
        child: Column(
          mainAxisSize: MainAxisSize.min,
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            if (warning != null) ...[
              Text(warning, textAlign: TextAlign.center, style: Theme.of(context).textTheme.titleMedium),
              const SizedBox(height: 12),
            ],
            FilledButton(onPressed: onFinish, child: Text(l10n.finishSet)),
          ],
        ),
      ),
    );
  }
}

class _Message extends StatelessWidget {
  const _Message(this.text);

  final String text;

  @override
  Widget build(BuildContext context) => Center(
        child: Padding(
          padding: const EdgeInsets.all(24),
          child: Text(text, textAlign: TextAlign.center),
        ),
      );
}
