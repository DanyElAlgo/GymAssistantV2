import 'package:flutter/services.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:gymassistant/analysis/analysis_bridge.dart';
import 'package:gymassistant/analysis/analysis_event.dart';
import 'package:gymassistant/analysis/body.dart';
import 'package:gymassistant/analysis/channel_analysis_bridge.dart';
import 'package:gymassistant/analysis/repetition.dart';
import 'package:gymassistant/analysis/rom.dart';
import 'package:gymassistant/training/exercise.dart';

const methods = MethodChannel('gymassistant/analysis');
const events = EventChannel('gymassistant/analysis/events');

void main() {
  TestWidgetsFlutterBinding.ensureInitialized();
  final messenger = TestDefaultBinaryMessengerBinding.instance.defaultBinaryMessenger;

  tearDown(() {
    messenger.setMockMethodCallHandler(methods, null);
    messenger.setMockStreamHandler(events, null);
  });

  void answer(Future<Object?> Function(MethodCall call) handler) => messenger.setMockMethodCallHandler(methods, handler);

  void emit(List<Object?> natives) => messenger.setMockStreamHandler(
        events,
        MockStreamHandler.inline(onListen: (arguments, sink) {
          natives.forEach(sink.success);
          sink.endOfStream();
        }),
      );

  test('performance events arrive typed, and event types it does not know yet are skipped', () async {
    emit([
      {'type': 'performance', 't': 1700000000123, 'fps': 23.5, 'latency_ms': 71},
      {'type': 'future_event', 't': 1700000000200, 'value': 1},
      {'type': 'performance', 't': 1700000001123, 'fps': 0.0, 'latency_ms': null},
    ]);

    final received = await ChannelAnalysisBridge().events.toList();

    expect(received, const [
      PerformanceEvent(emittedAtMs: 1700000000123, fps: 23.5, captureToAnalysisMs: 71),
      PerformanceEvent(emittedAtMs: 1700000001123, fps: 0, captureToAnalysisMs: null),
    ]);
  });

  test('framing events arrive typed, with the missing body points by name, the measured side and the start position',
      () async {
    emit([
      {'type': 'framing', 't': 1700000000100, 'person_detected': false, 'is_valid': false, 'missing_points': ['shoulder', 'elbow', 'wrist'], 'measured_side': null, 'in_start_position': false},
      {'type': 'framing', 't': 1700000000200, 'person_detected': true, 'is_valid': false, 'missing_points': ['knee'], 'measured_side': null, 'in_start_position': false},
      {'type': 'framing', 't': 1700000002300, 'person_detected': true, 'is_valid': true, 'missing_points': <Object?>[], 'measured_side': 'right', 'in_start_position': false},
      {'type': 'framing', 't': 1700000002400, 'person_detected': true, 'is_valid': true, 'missing_points': <Object?>[], 'measured_side': 'right', 'in_start_position': true},
    ]);

    final received = await ChannelAnalysisBridge().events.toList();

    expect(received, const [
      FramingEvent(
        emittedAtMs: 1700000000100,
        personDetected: false,
        isValid: false,
        missingPoints: [BodyPoint.shoulder, BodyPoint.elbow, BodyPoint.wrist],
        inStartPosition: false,
      ),
      FramingEvent(emittedAtMs: 1700000000200, personDetected: true, isValid: false, missingPoints: [BodyPoint.knee], inStartPosition: false),
      FramingEvent(emittedAtMs: 1700000002300, personDetected: true, isValid: true, missingPoints: [], measuredSide: Side.right, inStartPosition: false),
      FramingEvent(emittedAtMs: 1700000002400, personDetected: true, isValid: true, missingPoints: [], measuredSide: Side.right, inStartPosition: true),
    ]);
  });

  test('the ear, the nose, the heel and the foot index arrive as body points', () async {
    emit([
      {'type': 'framing', 't': 1700000000100, 'person_detected': true, 'is_valid': false, 'missing_points': ['ear', 'nose', 'heel', 'foot_index'], 'measured_side': null, 'in_start_position': false},
    ]);

    final received = await ChannelAnalysisBridge().events.toList();

    expect(received, const [
      FramingEvent(
        emittedAtMs: 1700000000100,
        personDetected: true,
        isValid: false,
        missingPoints: [BodyPoint.ear, BodyPoint.nose, BodyPoint.heel, BodyPoint.footIndex],
        inStartPosition: false,
      ),
    ]);
  });

  test('phase events arrive typed, one per phase of DE-01', () async {
    emit([
      for (final (i, code) in ['IDLE', 'START', 'OUTWARD', 'TURNAROUND', 'RETURN'].indexed) {'type': 'phase', 't': 1700000000100 + i, 'phase': code},
    ]);

    final received = await ChannelAnalysisBridge().events.toList();

    expect(received, const [
      PhaseEvent(emittedAtMs: 1700000000100, phase: Phase.idle),
      PhaseEvent(emittedAtMs: 1700000000101, phase: Phase.start),
      PhaseEvent(emittedAtMs: 1700000000102, phase: Phase.outward),
      PhaseEvent(emittedAtMs: 1700000000103, phase: Phase.turnaround),
      PhaseEvent(emittedAtMs: 1700000000104, phase: Phase.returning),
    ]);
  });

  test('repetition events arrive typed, with their errors by code and offset and their angle range in degrees', () async {
    emit([
      {
        'type': 'repetition',
        't': 1700000000300,
        'number': 1,
        'duration_ms': 1850,
        'is_correct': true,
        'errors': <Object?>[],
        'error_offsets_ms': <Object?>[],
        'min_angle': 61.5,
        'max_angle': 126.0,
      },
      {
        'type': 'repetition',
        't': 1700000005300,
        'number': 2,
        'duration_ms': 2100,
        'is_correct': false,
        'errors': ['LPD_TORSO_SWING', 'LPD_GRIP_WIDTH', 'LPD_BEHIND_NECK'],
        'error_offsets_ms': [700, 900, 2100],
        'min_angle': 40,
        'max_angle': 128.25,
      },
    ]);

    final received = await ChannelAnalysisBridge().events.toList();

    expect(received, const [
      RepetitionEvent(emittedAtMs: 1700000000300, number: 1, durationMs: 1850, isCorrect: true, errors: [], minAngle: 61.5, maxAngle: 126),
      RepetitionEvent(
        emittedAtMs: 1700000005300,
        number: 2,
        durationMs: 2100,
        isCorrect: false,
        // An error this version doesn't know is left out, with its offset.
        errors: [
          DetectedError(ErrorCode.lpdTorsoSwing, offsetMs: 700),
          DetectedError(ErrorCode.lpdBehindNeck, offsetMs: 2100),
        ],
        minAngle: 40,
        maxAngle: 128.25,
      ),
    ]);
  });

  test('error events arrive typed, with their priority and the capture time of the frame that confirmed them',
      () async {
    emit([
      {'type': 'error', 't': 1700000000450, 'error_code': 'LPD_BEHIND_NECK', 'priority': 1, 'captured_at_ms': 1700000000380},
      {'type': 'error', 't': 1700000000460, 'error_code': 'LPD_GRIP_WIDTH', 'priority': 2, 'captured_at_ms': 1700000000390},
      {'type': 'error', 't': 1700000002450, 'error_code': 'LPD_TORSO_SWING', 'priority': 2, 'captured_at_ms': 1700000002390},
    ]);

    final received = await ChannelAnalysisBridge().events.toList();

    expect(received, const [
      ErrorEvent(emittedAtMs: 1700000000450, errorCode: ErrorCode.lpdBehindNeck, priority: 1, capturedAtMs: 1700000000380),
      ErrorEvent(emittedAtMs: 1700000002450, errorCode: ErrorCode.lpdTorsoSwing, priority: 2, capturedAtMs: 1700000002390),
    ]);
  });

  test('checkFraming sends the exercise code and the rules version', () async {
    final calls = <MethodCall>[];
    answer((call) async {
      calls.add(call);
      return null;
    });

    await ChannelAnalysisBridge().checkFraming(exercise: Exercise.legPress45, rulesVersion: '0.2.0');

    expect(calls.single.method, 'checkFraming');
    expect(calls.single.arguments, {'exercise': 'LEG_PRESS_45', 'rulesVersion': '0.2.0'});
  });

  test('a native refusal arrives as an AnalysisException with its contract code', () async {
    answer((call) async => throw PlatformException(code: 'CAMERA_PERMISSION', message: 'not granted'));

    await expectLater(
      ChannelAnalysisBridge().startCamera(),
      throwsA(isA<AnalysisException>().having((e) => e.code, 'code', AnalysisErrorCode.cameraPermission)),
    );
  });

  test('commands go to the native methods of Diseño §11.4', () async {
    final calls = <String>[];
    answer((call) async {
      calls.add(call.method);
      return null;
    });
    final bridge = ChannelAnalysisBridge();

    await bridge.startCamera();
    await bridge.releaseCamera();

    expect(calls, ['startCamera', 'releaseCamera']);
  });

  test('startSet sends the exercise, silent mode and rules version, and stopSet returns the repetition counts',
      () async {
    final calls = <MethodCall>[];
    answer((call) async {
      calls.add(call);
      return call.method == 'stopSet' ? {'total_repetitions': 8, 'correct_repetitions': 6} : null;
    });
    final bridge = ChannelAnalysisBridge();

    await bridge.startSet(exercise: Exercise.latPulldown, silentMode: false, rulesVersion: '0.2.0');
    final summary = await bridge.stopSet();

    expect(calls.first.method, 'startSet');
    expect(calls.first.arguments, {'exercise': 'LAT_PULLDOWN', 'silentMode': false, 'rulesVersion': '0.2.0'});
    expect(calls.last.method, 'stopSet');
    expect(summary.totalRepetitions, 8);
    expect(summary.correctRepetitions, 6);
  });

  test('capabilities report the model variant, the analysis resolution and the measured fps', () async {
    answer((call) async => {'model_variant': 'FULL', 'analysis_width': 480, 'analysis_height': 640, 'fps': 21.0});

    final capabilities = await ChannelAnalysisBridge().capabilities();

    expect(capabilities.modelVariant, ModelVariant.full);
    expect(capabilities.analysisWidth, 480);
    expect(capabilities.analysisHeight, 640);
    expect(capabilities.fps, 21.0);
  });

  test('startCamera sends the front lens by default, as training always has, and the rear one when asked', () async {
    final calls = <MethodCall>[];
    answer((call) async {
      calls.add(call);
      return null;
    });
    final bridge = ChannelAnalysisBridge();

    await bridge.startCamera();
    await bridge.startCamera(lens: CameraLens.rear);

    expect(calls.map((call) => call.method), ['startCamera', 'startCamera']);
    expect(calls.map((call) => call.arguments), [
      {'lens': 'front'},
      {'lens': 'rear'},
    ]);
  });

  test('startRomMode sends the ROM movement, the side and the ROM rules version, and stopRomMode ends it', () async {
    final calls = <MethodCall>[];
    answer((call) async {
      calls.add(call);
      return null;
    });
    final bridge = ChannelAnalysisBridge();

    await bridge.startRomMode(movement: RomMovement.elbowExtension, side: Side.left, romRulesVersion: '0.1.0');
    await bridge.stopRomMode();

    expect(calls.map((call) => call.method), ['startRomMode', 'stopRomMode']);
    expect(calls.first.arguments, {'movement': 'ELBOW_EXTENSION', 'side': 'left', 'romRulesVersion': '0.1.0'});
    expect(calls.last.arguments, isNull);
  });

  test('startRomMode refusals arrive with their contract codes', () async {
    for (final (code, expected) in [
      ('UNKNOWN_MOVEMENT', AnalysisErrorCode.unknownMovement),
      ('INVALID_CONFIG', AnalysisErrorCode.invalidConfig),
    ]) {
      answer((call) async => throw PlatformException(code: code, message: 'refused'));

      await expectLater(
        ChannelAnalysisBridge().startRomMode(movement: RomMovement.elbowFlexion, side: Side.right, romRulesVersion: '9.9.9'),
        throwsA(isA<AnalysisException>().having((e) => e.code, 'code', expected)),
      );
    }
  });

  test('framing in ROM mode arrives typed, with the chosen side and no start position', () async {
    emit([
      {'type': 'framing', 't': 1700000000100, 'person_detected': true, 'is_valid': false, 'missing_points': ['wrist', 'ear'], 'measured_side': 'left', 'in_start_position': false},
    ]);

    final received = await ChannelAnalysisBridge().events.toList();

    expect(received, const [
      FramingEvent(
        emittedAtMs: 1700000000100,
        personDetected: true,
        isValid: false,
        missingPoints: [BodyPoint.wrist, BodyPoint.ear],
        measuredSide: Side.left,
        inStartPosition: false,
      ),
    ]);
  });
}
