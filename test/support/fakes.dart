import 'dart:async';

import 'package:flutter/services.dart';
import 'package:flutter/widgets.dart';
import 'package:gymassistant/analysis/analysis_bridge.dart';
import 'package:gymassistant/analysis/analysis_event.dart';
import 'package:gymassistant/analysis/body.dart';
import 'package:gymassistant/analysis/camera_permission.dart';
import 'package:gymassistant/analysis/rom.dart';
import 'package:gymassistant/feedback/tone_player.dart';
import 'package:gymassistant/preferences/preferences_service.dart';
import 'package:gymassistant/research/research_bridge.dart';
import 'package:gymassistant/training/exercise.dart';

/// An [AnalysisBridge] without native code: it records the commands it gets and emits the
/// events a test hands it.
class FakeAnalysisBridge implements AnalysisBridge {
  /// Marks the stand-in for the native camera view.
  static const cameraViewKey = Key('fake-camera-view');

  final _events = StreamController<AnalysisEvent>.broadcast();

  int startCameraCalls = 0;

  /// The lens of each [startCamera], in order.
  final startCameraLenses = <CameraLens>[];

  /// What [startRomMode] was asked for, in order.
  final startRomModeCalls = <({RomMovement movement, Side side, String romRulesVersion})>[];

  /// Thrown by [startRomMode], as the native side would.
  AnalysisException? startRomModeError;

  int stopRomModeCalls = 0;
  int releaseCameraCalls = 0;

  /// What [checkFraming] was asked for, in order.
  final checkFramingCalls = <({Exercise exercise, String rulesVersion})>[];

  /// Thrown by the next [startCamera], as the native side would.
  AnalysisException? startCameraError;

  /// Thrown by [checkFraming], as the native side would.
  AnalysisException? checkFramingError;

  /// What [startSet] was asked for, in order.
  final startSetCalls = <({Exercise exercise, bool silentMode, String rulesVersion})>[];

  /// How many times [stopSet] was called.
  int stopSetCalls = 0;

  /// Thrown by [startSet], as the native side would.
  AnalysisException? startSetError;

  void emit(AnalysisEvent event) => _events.add(event);

  @override
  Stream<AnalysisEvent> get events => _events.stream;

  @override
  Widget cameraView({required VoidCallback onCreated}) => _FakeCameraView(onCreated: onCreated);

  @override
  Future<void> startCamera({CameraLens lens = CameraLens.front}) async {
    startCameraCalls++;
    startCameraLenses.add(lens);
    final error = startCameraError;
    if (error != null) throw error;
  }

  @override
  Future<void> releaseCamera() async => releaseCameraCalls++;

  @override
  Future<void> startRomMode({required RomMovement movement, required Side side, required String romRulesVersion}) async {
    startRomModeCalls.add((movement: movement, side: side, romRulesVersion: romRulesVersion));
    final error = startRomModeError;
    if (error != null) throw error;
  }

  @override
  Future<void> stopRomMode() async => stopRomModeCalls++;

  @override
  Future<AnalysisCapabilities> capabilities() async => const AnalysisCapabilities(modelVariant: ModelVariant.full);

  @override
  Future<void> checkFraming({required Exercise exercise, required String rulesVersion}) async {
    checkFramingCalls.add((exercise: exercise, rulesVersion: rulesVersion));
    final error = checkFramingError;
    if (error != null) throw error;
  }

  @override
  Future<void> startSet({required Exercise exercise, required bool silentMode, required String rulesVersion}) async {
    startSetCalls.add((exercise: exercise, silentMode: silentMode, rulesVersion: rulesVersion));
    final error = startSetError;
    if (error != null) throw error;
  }

  @override
  Future<SetSummary> stopSet() async {
    stopSetCalls++;
    return const SetSummary(totalRepetitions: 0, correctRepetitions: 0);
  }
}

class _FakeCameraView extends StatefulWidget {
  const _FakeCameraView({required this.onCreated});

  final VoidCallback onCreated;

  @override
  State<_FakeCameraView> createState() => _FakeCameraViewState();
}

class _FakeCameraViewState extends State<_FakeCameraView> {
  @override
  void initState() {
    super.initState();
    // Like a platform view, it exists only after the frame that inserts it.
    WidgetsBinding.instance.addPostFrameCallback((_) => widget.onCreated());
  }

  @override
  Widget build(BuildContext context) => const SizedBox.expand(key: FakeAnalysisBridge.cameraViewKey);
}

/// The wall clock, in milliseconds since the epoch, which the test sets and moves on.
class FakeClock {
  FakeClock(this.nowMs);

  int nowMs;

  int call() => nowMs;
}

/// A [CameraPermission] whose answers the test sets.
class FakeCameraPermission implements CameraPermission {
  FakeCameraPermission({this.current = CameraPermissionStatus.granted, this.answer = CameraPermissionStatus.granted});

  /// What [status] reports.
  CameraPermissionStatus current;

  /// What the user answers when [request] shows the system dialog.
  CameraPermissionStatus answer;

  int requests = 0;
  int settingsOpened = 0;

  @override
  Future<CameraPermissionStatus> status() async => current;

  @override
  Future<CameraPermissionStatus> request() async {
    requests++;
    return current = answer;
  }

  @override
  Future<void> openSettings() async => settingsOpened++;
}

/// A [PreferencesService] kept in memory. Share one between two `pumpApp` calls to reopen the
/// app on the same phone.
class FakePreferencesService implements PreferencesService {
  final skippedGuides = <Exercise>{};

  @override
  Future<bool> cameraGuideSkipped(Exercise exercise) async => skippedGuides.contains(exercise);

  @override
  Future<void> setCameraGuideSkipped(Exercise exercise, {required bool skipped}) async {
    if (skipped) {
      skippedGuides.add(exercise);
    } else {
      skippedGuides.remove(exercise);
    }
  }
}

/// A [ResearchBridge] kept in memory: the phone's research settings and recordings, and the
/// share sheets it was asked to open.
class FakeResearchBridge implements ResearchBridge {
  FakeResearchBridge({
    this.current = const ResearchSettings(recordingEnabled: true, participantCode: 'DEV'),
    List<StoredRecording> recordings = const [],
  }) : stored = [...recordings];

  ResearchSettings current;
  final List<StoredRecording> stored;

  /// Thrown by [shareRecordings], as the native side would when the share sheet cannot open.
  PlatformException? shareError;

  /// The names of each share sheet opened, in order.
  final shared = <List<String>>[];

  /// The names of each deletion, in order.
  final deleted = <List<String>>[];

  @override
  Future<ResearchSettings> settings() async => current;

  @override
  Future<void> saveSettings(ResearchSettings settings) async => current = settings;

  @override
  Future<List<StoredRecording>> recordings() async => [...stored];

  @override
  Future<void> shareRecordings(List<String> names) async {
    final error = shareError;
    if (error != null) throw error;
    shared.add(names);
  }

  @override
  Future<void> deleteRecordings(List<String> names) async {
    deleted.add(names);
    stored.removeWhere((recording) => names.contains(recording.name));
  }
}

/// A [TonePlayer] that plays nothing and records what it was asked to load and play.
class FakeTonePlayer implements TonePlayer {
  final preloaded = <Tone>[];

  /// The tones played, in order.
  final played = <Tone>[];

  @override
  Future<void> preload(Tone tone) async => preloaded.add(tone);

  @override
  Future<void> play(Tone tone) async => played.add(tone);
}
