import 'dart:async';

import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../analysis/analysis_bridge.dart';
import '../analysis/analysis_event.dart';
import '../analysis/analysis_providers.dart';
import '../analysis/camera_permission.dart';
import '../analysis/rules_version.dart';
import '../feedback/tone_player.dart';
import '../l10n/app_localizations.dart';
import '../research/research_build.dart';
import '../routing/app_router.dart';
import '../workout/workout_service.dart';
import 'body_presentation.dart';
import 'exercise.dart';
import 'exercise_presentation.dart';
import 'portrait_lock.dart';
import 'training_notice.dart';

/// How long the user holds the start position, without a break, before the set starts by itself
/// (HU-34). An app constant, not a threshold of the rules file: it changes nothing measured.
const startHoldDuration = Duration(seconds: 5);

/// How long the app waits for the start hold after «Empezar» before giving up (HU-34). An app
/// constant, like [startHoldDuration].
const startHoldWindow = Duration(minutes: 1);

/// P08, Verificar encuadre: the user sees themself in the front camera, as in a mirror, with
/// the skeleton on top (HU-08). The screen says which body parts the camera does not see, or
/// that it sees no one (HU-10).
///
/// The start button works as soon as the camera does. Tapping it begins the wait for the start
/// hold (HU-34): the screen asks the user to get into position and, while they hold the start
/// position with framing valid, counts down from 5 to 1 in large digits, readable from the
/// machine (RNF-13). Leaving the start position or the framing starts the count again. Once the
/// hold completes, the set starts and P09 opens, with the start tone; in the research build the
/// native synchronisation beep is the start tone instead (ADR-0013). If the set has not started
/// a minute after the tap, the app goes back to P06, which says so ([TrainingNotice]), and the
/// camera is released; «Cancelar» stops waiting and leaves P08 as before the tap.
///
/// The camera permission is asked with an explanation first; if it is denied, the screen
/// leads to the system settings. The screen stays in portrait, and the camera is released
/// when the user leaves, except towards P09, which takes the running camera over so the
/// framing and its measured side carry into the set.
class FramingScreen extends ConsumerStatefulWidget {
  const FramingScreen({super.key, required this.exercise});

  final Exercise exercise;

  @override
  ConsumerState<FramingScreen> createState() => _FramingScreenState();
}

enum _Stage { checkingPermission, explainingPermission, permissionDenied, camera, cameraUnavailable, analysisUnavailable }

class _FramingScreenState extends ConsumerState<FramingScreen> with WidgetsBindingObserver {
  late final AnalysisBridge _bridge;
  late final CameraPermission _permission;
  late final StreamSubscription<AnalysisEvent> _events;
  var _stage = _Stage.checkingPermission;
  var _cameraStarted = false;

  /// Whether the start button was tapped, so a second tap starts no second set.
  var _startingSet = false;

  /// Whether P09 took over the camera, which this screen must then leave running.
  var _handedOver = false;

  /// Whether the camera runs and the framing check answers, which unlocks the start button.
  var _analysisRunning = false;

  /// Whether the user tapped start and the app waits for the start hold (HU-34).
  var _waitingForStartHold = false;

  /// Runs out [startHoldWindow] after the tap on start, unless the set starts or the user cancels.
  Timer? _windowTimer;

  /// The seconds left of the start hold in progress, shown as the countdown; null when none is.
  int? _secondsLeft;
  Timer? _holdTick;

  /// The latest framing result; null until the first one arrives.
  FramingEvent? _framing;

  @override
  void initState() {
    super.initState();
    _bridge = ref.read(analysisBridgeProvider);
    _permission = ref.read(cameraPermissionProvider);
    _events = _bridge.events.listen((event) {
      if (event is FramingEvent && mounted) {
        setState(() {
          _framing = event;
          _followStartPosition();
        });
      }
    });
    WidgetsBinding.instance.addObserver(this);
    _checkPermission();
  }

  @override
  void dispose() {
    _windowTimer?.cancel();
    _stopHold();
    _events.cancel();
    WidgetsBinding.instance.removeObserver(this);
    if (_cameraStarted && !_handedOver) _bridge.releaseCamera();
    super.dispose();
  }

  @override
  void didChangeAppLifecycleState(AppLifecycleState state) {
    // Back from the system settings, where the user may have granted the permission. Closing
    // the permission dialog resumes the app too, so anything short of a grant stays put.
    if (state == AppLifecycleState.resumed && _stage == _Stage.permissionDenied) _recheckGrant();
  }

  Future<void> _recheckGrant() async {
    final status = await _permission.status();
    if (status == CameraPermissionStatus.granted) _showPermission(status, deniedStage: _Stage.permissionDenied);
  }

  Future<void> _checkPermission() async {
    final status = await _permission.status();
    _showPermission(status, deniedStage: _Stage.explainingPermission);
  }

  Future<void> _requestPermission() async {
    final status = await _permission.request();
    _showPermission(status, deniedStage: _Stage.permissionDenied);
  }

  void _showPermission(CameraPermissionStatus status, {required _Stage deniedStage}) {
    if (!mounted) return;
    setState(() => _stage = switch (status) {
          CameraPermissionStatus.granted => _Stage.camera,
          CameraPermissionStatus.permanentlyDenied => _Stage.permissionDenied,
          CameraPermissionStatus.denied => deniedStage,
        });
  }

  Future<void> _startCamera() async {
    setState(() => _framing = null);
    try {
      await _bridge.startCamera();
      _cameraStarted = true;
    } on AnalysisException catch (e) {
      if (!mounted) return;
      setState(() => _stage =
          e.code == AnalysisErrorCode.cameraPermission ? _Stage.permissionDenied : _Stage.cameraUnavailable);
      return;
    }
    try {
      await _bridge.checkFraming(exercise: widget.exercise, rulesVersion: activeRulesVersion);
    } on AnalysisException {
      // An invalid rules file, or an exercise the native side does not know: nothing to retry.
      if (mounted) setState(() => _stage = _Stage.analysisUnavailable);
      return;
    }
    if (mounted) setState(() => _analysisRunning = true);
  }

  /// «Empezar»: waits for the user to hold the start position (HU-34).
  void _waitForStartHold() {
    if (_startTonePlayer case final tones?) unawaited(tones.preload(Tone.start));
    _windowTimer = Timer(startHoldWindow, _giveUp);
    setState(() {
      _waitingForStartHold = true;
      _followStartPosition();
    });
  }

  /// «Cancelar»: P08 goes back to how it was before «Empezar».
  void _cancelStartHold() {
    _closeWindow();
    setState(() {
      _waitingForStartHold = false;
      _stopHold();
    });
  }

  /// The minute ran out: back to P06, which says why; leaving releases the camera.
  void _giveUp() {
    setState(_stopHold);
    ref.read(pendingTrainingNoticeProvider.notifier).post(TrainingNotice.startHoldTimedOut);
    context.go(AppRoutes.train);
  }

  /// Begins the start hold when the user gets into the start position, and ends it when they
  /// leave it. Call inside setState.
  void _followStartPosition() {
    if (!_waitingForStartHold || _startingSet) return;
    final inStartPosition = _framing?.inStartPosition ?? false;
    if (!inStartPosition) return _stopHold();
    if (_holdTick != null) return;
    _secondsLeft = startHoldDuration.inSeconds;
    _holdTick = Timer.periodic(const Duration(seconds: 1), (_) => _tickHold());
  }

  /// One more second of the start hold; the last one completes it and starts the set.
  void _tickHold() {
    if (_secondsLeft! > 1) return setState(() => _secondsLeft = _secondsLeft! - 1);
    _closeWindow();
    setState(_stopHold);
    _openSet();
  }

  void _closeWindow() {
    _windowTimer?.cancel();
    _windowTimer = null;
  }

  /// Who plays the start tone: null in the research build, whose native beep is the start tone.
  TonePlayer? get _startTonePlayer => ref.read(playsStartToneProvider) ? ref.read(tonePlayerProvider) : null;

  void _stopHold() {
    _holdTick?.cancel();
    _holdTick = null;
    _secondsLeft = null;
  }

  /// Starts the set (DS-01) with the start tone, and hands the running camera over to P09.
  Future<void> _openSet() async {
    if (_startingSet) return;
    _startingSet = true;
    try {
      await ref.read(workoutServiceProvider).startSet(widget.exercise);
    } on AnalysisException {
      if (mounted) setState(() => _stage = _Stage.analysisUnavailable);
      return;
    }
    // Left meanwhile: dispose releases the camera, which ends the set too.
    if (!mounted) return;
    if (_startTonePlayer case final tones?) unawaited(tones.play(Tone.start));
    _handedOver = true;
    // P09 replaces P08: going back from the set leads to P06, not to the framing check.
    context.pushReplacement(AppRoutes.set(widget.exercise));
  }

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    return PortraitLock(
      child: Scaffold(
        appBar: AppBar(title: Text(widget.exercise.localizedName(l10n))),
        body: switch (_stage) {
          _Stage.checkingPermission => const SizedBox.shrink(),
          _Stage.explainingPermission => _Notice(
              icon: Icons.videocam_outlined,
              text: l10n.cameraPermissionExplanation,
              action: l10n.cameraPermissionAllow,
              onAction: _requestPermission,
            ),
          _Stage.permissionDenied => _Notice(
              icon: Icons.videocam_off_outlined,
              text: l10n.cameraPermissionDenied,
              action: l10n.cameraPermissionOpenSettings,
              onAction: _permission.openSettings,
            ),
          _Stage.cameraUnavailable => _Notice(
              icon: Icons.videocam_off_outlined,
              text: l10n.cameraUnavailable,
              action: l10n.retry,
              onAction: () => setState(() => _stage = _Stage.camera),
            ),
          _Stage.analysisUnavailable => Center(
              child: Padding(
                padding: const EdgeInsets.all(24),
                child: Text(l10n.analysisConfigInvalid, textAlign: TextAlign.center),
              ),
            ),
          _Stage.camera => Stack(
              fit: StackFit.expand,
              children: [
                _bridge.cameraView(onCreated: _startCamera),
                if (_secondsLeft case final secondsLeft?) Center(child: _Countdown(secondsLeft)),
                if (ref.watch(debugPanelProvider) case final debugPanel?)
                  Positioned(top: 16, left: 16, child: debugPanel(_bridge.events, ref.watch(wallClockMsProvider))),
                // The camera fills the screen edge to edge; the card keeps clear of the system bars.
                Positioned(
                  left: 0,
                  right: 0,
                  bottom: 0,
                  child: SafeArea(
                    top: false,
                    minimum: const EdgeInsets.all(16),
                    child: _FramingStatus(
                      framing: _framing,
                      waitingForStartHold: _waitingForStartHold,
                      onStart: _analysisRunning ? _waitForStartHold : null,
                      onCancel: _cancelStartHold,
                    ),
                  ),
                ),
              ],
            ),
        },
      ),
    );
  }
}

/// What the framing check says, and the start button; during the start hold, the prompt to get
/// into position and the cancel button.
class _FramingStatus extends StatelessWidget {
  const _FramingStatus({required this.framing, required this.waitingForStartHold, required this.onStart, required this.onCancel});

  final FramingEvent? framing;
  final bool waitingForStartHold;

  /// Null while the start button is locked.
  final VoidCallback? onStart;
  final VoidCallback onCancel;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    final theme = Theme.of(context);
    final framing = this.framing;
    final message = switch (framing) {
      null => null,
      FramingEvent(isValid: false) => framing.problem(l10n) ?? l10n.framingHold,
      // «Ponte en posición» says what to do once waiting for the start hold.
      FramingEvent() => waitingForStartHold ? null : l10n.framingReady,
    };
    return Card(
      child: Padding(
        padding: const EdgeInsets.all(16),
        child: Column(
          mainAxisSize: MainAxisSize.min,
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            if (waitingForStartHold) ...[
              // Read from the machine, about 2 m away (RNF-13).
              Text(
                l10n.startHoldPrompt,
                textAlign: TextAlign.center,
                style: theme.textTheme.headlineMedium?.copyWith(fontSize: 32, fontWeight: FontWeight.bold),
              ),
              const SizedBox(height: 12),
            ],
            if (message != null) ...[
              Text(message, textAlign: TextAlign.center, style: theme.textTheme.titleMedium),
              const SizedBox(height: 12),
            ],
            if (waitingForStartHold)
              FilledButton(onPressed: onCancel, child: Text(l10n.startHoldCancel))
            else
              FilledButton(onPressed: onStart, child: Text(l10n.startSet)),
          ],
        ),
      ),
    );
  }
}

/// The start hold's countdown over the camera image, large enough to read from the machine
/// (RNF-13).
class _Countdown extends StatelessWidget {
  const _Countdown(this.secondsLeft);

  final int secondsLeft;

  @override
  Widget build(BuildContext context) {
    return Text(
      '$secondsLeft',
      key: const Key('start-hold-countdown'),
      style: Theme.of(context).textTheme.displayLarge?.copyWith(
        fontSize: 160,
        fontWeight: FontWeight.bold,
        color: Colors.white,
        shadows: const [Shadow(blurRadius: 16, color: Colors.black54)],
      ),
    );
  }
}

/// A centred message with one action, for the states without a camera image.
class _Notice extends StatelessWidget {
  const _Notice({required this.icon, required this.text, required this.action, required this.onAction});

  final IconData icon;
  final String text;
  final String action;
  final VoidCallback onAction;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    return Center(
      child: Padding(
        padding: const EdgeInsets.all(24),
        child: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            Icon(icon, size: 64, color: theme.colorScheme.primary),
            const SizedBox(height: 24),
            Text(text, textAlign: TextAlign.center, style: theme.textTheme.bodyLarge),
            const SizedBox(height: 24),
            FilledButton(onPressed: onAction, child: Text(action)),
          ],
        ),
      ),
    );
  }
}
