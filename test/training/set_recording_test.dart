import 'package:flutter_test/flutter_test.dart';
import 'package:gymassistant/analysis/analysis_bridge.dart';
import 'package:gymassistant/analysis/repetition.dart';
import 'package:gymassistant/analysis/rules_version.dart';

import '../support/fakes.dart';
import '../support/test_app.dart';
import '../support/training.dart';

/// A UUID v4, generated in Dart (Diseño §8.4).
final isUuidV4 = matches(RegExp(r'^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$'));

void main() {
  testWidgets('starting a set saves it in progress, inside a new workout session of the anonymous owner',
      (tester) async {
    final bridge = FakeAnalysisBridge();
    final database = memoryDatabase();
    await pumpApp(tester, bridge: bridge, database: database, clock: FakeClock(startMs));

    await openSet(tester, bridge);

    final sessions = await storedRows(database, 'workout_session');
    expect(sessions, [
      {
        'id': isUuidV4,
        'user_id': 'ANONYMOUS',
        'started_at': startMs,
        'ended_at': null,
        'silent_mode': 0,
        'rules_version': activeRulesVersion,
        'pose_model': 'full',
        'status': 'in_progress',
      },
    ]);
    expect(await storedRows(database, 'exercise_set'), [
      {
        'id': isUuidV4,
        'session_id': sessions.single['id'],
        'exercise_code': 'LAT_PULLDOWN',
        'position': 1,
        'weight_kg': null,
        'rir': null,
        'discomfort': null,
        'total_reps': 0,
        'correct_reps': 0,
        'started_at': startMs,
        'ended_at': null,
        'status': 'in_progress',
      },
    ]);
  });

  testWidgets('a set the native side refuses leaves nothing saved, and the next one starts cleanly', (tester) async {
    final bridge = FakeAnalysisBridge()..startSetError = const AnalysisException(AnalysisErrorCode.invalidConfig);
    final database = memoryDatabase();
    await pumpApp(tester, bridge: bridge, database: database);

    await openSet(tester, bridge);

    expect(await storedRows(database, 'exercise_set'), isEmpty);
    expect(await storedRows(database, 'workout_session'), isEmpty);
    // A late repetition event finds no set to join.
    bridge.emit(repetition(1));
    await tester.pumpAndSettle();
    expect(await storedRows(database, 'repetition'), isEmpty);

    bridge.startSetError = null;
    await tester.binding.handlePopRoute();
    await tester.pumpAndSettle();
    await tester.binding.handlePopRoute();
    await tester.pumpAndSettle();
    await openSet(tester, bridge);

    final sets = await storedRows(database, 'exercise_set');
    expect(sets.single['position'], 1);
  });

  testWidgets('each repetition is saved as soon as its event arrives, and moves the end of the set to it',
      (tester) async {
    final bridge = FakeAnalysisBridge();
    final database = memoryDatabase();
    final clock = FakeClock(startMs);
    await pumpApp(tester, bridge: bridge, database: database, clock: clock);
    await openSet(tester, bridge);
    final setId = (await storedRows(database, 'exercise_set')).single['id'];

    clock.nowMs = startMs + 4000;
    bridge.emit(repetition(1, durationMs: 2100, minAngle: 61.5, maxAngle: 125.0));
    await tester.pumpAndSettle();

    expect(await storedRows(database, 'repetition'), [
      {'id': isUuidV4, 'set_id': setId, 'number': 1, 'duration_ms': 2100, 'is_correct': 1, 'min_angle': 61.5, 'max_angle': 125.0},
    ]);
    expect((await storedRows(database, 'exercise_set')).single['ended_at'], startMs + 4000);

    clock.nowMs = startMs + 7000;
    bridge.emit(repetition(2, isCorrect: false, durationMs: 2300, minAngle: 58.0, maxAngle: 127.5));
    await tester.pumpAndSettle();

    final repetitions = await storedRows(database, 'repetition');
    expect(repetitions, [
      {'id': isUuidV4, 'set_id': setId, 'number': 1, 'duration_ms': 2100, 'is_correct': 1, 'min_angle': 61.5, 'max_angle': 125.0},
      {'id': isUuidV4, 'set_id': setId, 'number': 2, 'duration_ms': 2300, 'is_correct': 0, 'min_angle': 58.0, 'max_angle': 127.5},
    ]);
    expect(repetitions[0]['id'], isNot(repetitions[1]['id']));
    final set = (await storedRows(database, 'exercise_set')).single;
    expect(set['ended_at'], startMs + 7000);
    expect(set['status'], 'in_progress');
  });

  testWidgets('each detected error of a repetition is saved with it, at its offset within the repetition',
      (tester) async {
    final bridge = FakeAnalysisBridge();
    final database = memoryDatabase();
    await pumpApp(tester, bridge: bridge, database: database);
    await openSet(tester, bridge);

    bridge.emit(repetition(1));
    bridge.emit(repetition(2, errors: const [
      DetectedError(ErrorCode.lpdBehindNeck, offsetMs: 900),
      DetectedError(ErrorCode.lpdTorsoSwing, offsetMs: 2300),
    ]));
    await tester.pumpAndSettle();

    final repetitions = await storedRows(database, 'repetition');
    final errors = await storedRows(database, 'detected_error');
    expect(errors, [
      {'id': isUuidV4, 'repetition_id': repetitions[1]['id'], 'error_code': 'LPD_BEHIND_NECK', 'offset_ms': 900},
      {'id': isUuidV4, 'repetition_id': repetitions[1]['id'], 'error_code': 'LPD_TORSO_SWING', 'offset_ms': 2300},
    ]);
    expect(errors[0]['id'], isNot(errors[1]['id']));
    expect(repetitions.map((repetition) => repetition['is_correct']), [1, 0]);
  });
}
