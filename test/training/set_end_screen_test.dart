import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';

import 'package:gymassistant/analysis/repetition.dart';

import '../support/fakes.dart';
import '../support/test_app.dart';
import '../support/training.dart';

/// Starts a lat pulldown set from P06, closes [repetitions] repetitions in it, the last
/// [incorrect] of them with errors, and taps «Terminar».
Future<void> finishSetWith(WidgetTester tester, FakeAnalysisBridge bridge, int repetitions, {int incorrect = 0}) async {
  await openSet(tester, bridge);
  for (var number = 1; number <= repetitions; number++) {
    bridge.emit(repetition(
      number,
      errors: number <= repetitions - incorrect ? const [] : const [DetectedError(ErrorCode.lpdTorsoSwing, offsetMs: 1500)],
    ));
  }
  await tester.pumpAndSettle();
  await tester.tap(finishButton);
  await tester.pumpAndSettle();
}

String shownWeight(WidgetTester tester) => tester.widget<TextField>(find.descendant(of: weightField, matching: find.byType(TextField))).controller!.text;

void main() {
  testWidgets('Terminar stops the set and opens P10 with the exercise and its total repetitions', (tester) async {
    final bridge = FakeAnalysisBridge();
    final database = memoryDatabase();
    final clock = FakeClock(startMs);
    await pumpApp(tester, bridge: bridge, database: database, clock: clock);
    await openSet(tester, bridge);
    for (final number in [1, 2, 3]) {
      bridge.emit(repetition(number));
    }
    await tester.pumpAndSettle();

    clock.nowMs = startMs + 30000;
    await tester.tap(finishButton);
    await tester.pumpAndSettle();

    expect(bridge.stopSetCalls, 1);
    expect(bridge.releaseCameraCalls, 1);
    expect(cameraView, findsNothing);
    expect(find.text('Serie terminada'), findsOneWidget);
    expect(find.text('Jalón al pecho'), findsOneWidget);
    expect(find.text('3 repeticiones'), findsOneWidget);
    // Still open until the weight, RIR and discomfort are saved.
    final set = (await storedRows(database, 'exercise_set')).single;
    expect(set['status'], 'in_progress');
    expect(set['ended_at'], startMs + 30000);
  });

  testWidgets('P10 shows the correct percentage and the most frequent error, a tie going to the higher priority',
      (tester) async {
    final bridge = FakeAnalysisBridge();
    await pumpApp(tester, bridge: bridge);
    await openSet(tester, bridge);
    const swing = DetectedError(ErrorCode.lpdTorsoSwing, offsetMs: 2000);
    const behindNeck = DetectedError(ErrorCode.lpdBehindNeck, offsetMs: 900);

    bridge.emit(repetition(1));
    bridge.emit(repetition(2, errors: const [swing]));
    bridge.emit(repetition(3, errors: const [swing, behindNeck]));
    bridge.emit(repetition(4, errors: const [behindNeck]));
    await tester.pumpAndSettle();
    await tester.tap(finishButton);
    await tester.pumpAndSettle();

    expect(find.text('4 repeticiones'), findsOneWidget);
    expect(find.text('25\u00a0% correctas'), findsOneWidget);
    // Two each: the bar behind the neck has priority 1, the torso swing 2.
    expect(find.text('Error más frecuente: barra tras la nuca'), findsOneWidget);
  });

  testWidgets('a set without errors is all correct on P10, with no most frequent error', (tester) async {
    final bridge = FakeAnalysisBridge();
    await pumpApp(tester, bridge: bridge);

    await finishSetWith(tester, bridge, 3);

    expect(find.text('100\u00a0% correctas'), findsOneWidget);
    expect(find.textContaining('Error más frecuente'), findsNothing);
  });

  testWidgets('a set without repetitions is discarded without P10, with the workout session it started',
      (tester) async {
    final bridge = FakeAnalysisBridge();
    final database = memoryDatabase();
    await pumpApp(tester, bridge: bridge, database: database);

    await finishSetWith(tester, bridge, 0);

    expect(bridge.stopSetCalls, 1);
    expect(find.text('Serie terminada'), findsNothing);
    expect(find.text('Elige un ejercicio'), findsOneWidget);
    expect(await storedRows(database, 'exercise_set'), isEmpty);
    expect(await storedRows(database, 'workout_session'), isEmpty);
  });

  testWidgets('Guardar records the weight, RIR and discomfort, finishes the set and goes back to P06', (tester) async {
    final bridge = FakeAnalysisBridge();
    final database = memoryDatabase();
    final clock = FakeClock(startMs);
    await pumpApp(tester, bridge: bridge, database: database, clock: clock);
    await finishSetWith(tester, bridge, 3, incorrect: 1);
    final ended = (await storedRows(database, 'exercise_set')).single;

    await tester.enterText(weightField, '42,5');
    await tapAndSettle(tester, rirOption(2));
    await tapAndSettle(tester, discomfortOption(3));
    clock.nowMs = startMs + 90000;
    await tapAndSettle(tester, saveButton);

    expect(find.text('Elige un ejercicio'), findsOneWidget);
    expect(await storedRows(database, 'exercise_set'), [
      {
        ...ended,
        'weight_kg': 42.5,
        'rir': 2,
        'discomfort': 3,
        'total_reps': 3,
        'correct_reps': 2,
        'status': 'finished',
      },
    ]);
  });

  testWidgets('the weight and the RIR are required, and nothing is saved without them', (tester) async {
    final bridge = FakeAnalysisBridge();
    final database = memoryDatabase();
    await pumpApp(tester, bridge: bridge, database: database);
    await finishSetWith(tester, bridge, 2);

    await tapAndSettle(tester, saveButton);

    expect(find.text('Ingresa el peso'), findsOneWidget);
    expect(find.text('Elige el RIR'), findsOneWidget);
    expect(find.text('Serie terminada'), findsOneWidget);

    await tester.enterText(weightField, '40');
    await tapAndSettle(tester, saveButton);

    expect(find.text('Ingresa el peso'), findsNothing);
    expect(find.text('Elige el RIR'), findsOneWidget);
    expect((await storedRows(database, 'exercise_set')).single['status'], 'in_progress');
  });

  testWidgets('the discomfort is optional and has no default; a second tap clears it', (tester) async {
    final bridge = FakeAnalysisBridge();
    final database = memoryDatabase();
    await pumpApp(tester, bridge: bridge, database: database);
    await finishSetWith(tester, bridge, 2);

    for (var value = 0; value <= 10; value++) {
      final option = tester.widget<ChoiceChip>(find.ancestor(of: discomfortOption(value), matching: find.byType(ChoiceChip)));
      expect(option.selected, isFalse, reason: '$value');
    }
    await tester.enterText(weightField, '40');
    await tapAndSettle(tester, rirOption(0));
    await tapAndSettle(tester, discomfortOption(5));
    await tapAndSettle(tester, discomfortOption(5));
    await tapAndSettle(tester, saveButton);

    final set = (await storedRows(database, 'exercise_set')).single;
    expect(set['status'], 'finished');
    expect(set['rir'], 0);
    expect(set['discomfort'], isNull);
  });

  testWidgets('the weight takes kilograms with at most one decimal, with a comma or a point', (tester) async {
    final bridge = FakeAnalysisBridge();
    final database = memoryDatabase();
    await pumpApp(tester, bridge: bridge, database: database);
    await finishSetWith(tester, bridge, 1);

    await tester.enterText(weightField, '37.5');
    expect(shownWeight(tester), '37.5');
    // A second decimal is not taken.
    await tester.enterText(weightField, '37.55');
    expect(shownWeight(tester), '37.5');
    await tester.enterText(weightField, '37,5');
    expect(shownWeight(tester), '37,5');
    await tapAndSettle(tester, rirOption(1));
    await tapAndSettle(tester, saveButton);

    expect((await storedRows(database, 'exercise_set')).single['weight_kg'], 37.5);
  });

  testWidgets('the weight starts with the last set of the same exercise in the workout session', (tester) async {
    final bridge = FakeAnalysisBridge();
    final database = memoryDatabase();
    await pumpApp(tester, bridge: bridge, database: database);

    await finishSetWith(tester, bridge, 2);
    expect(shownWeight(tester), isEmpty);
    await saveSetEnd(tester, weight: '42,5', rir: 2);

    await finishSetWith(tester, bridge, 2);
    expect(shownWeight(tester), '42,5');
    await saveSetEnd(tester, weight: '45', rir: 1);

    await finishSetWith(tester, bridge, 2);
    expect(shownWeight(tester), '45');

    final sets = await storedRows(database, 'exercise_set');
    expect(sets.map((set) => set['position']), [1, 2, 3]);
    expect(sets.map((set) => set['session_id']).toSet(), hasLength(1));
  });

  testWidgets('Android back does not leave P10 before the set is saved', (tester) async {
    final bridge = FakeAnalysisBridge();
    final database = memoryDatabase();
    await pumpApp(tester, bridge: bridge, database: database);
    await finishSetWith(tester, bridge, 2);

    await tester.binding.handlePopRoute();
    await tester.pumpAndSettle();

    expect(find.text('Serie terminada'), findsOneWidget);
    expect((await storedRows(database, 'exercise_set')).single['status'], 'in_progress');
  });

  for (final (locale, exercise, openCamera, start, finish, texts) in [
    (
      const Locale('en'),
      'Lat pulldown',
      'Ready, open camera',
      'Start',
      'Finish',
      ['Set finished', '2 repetitions', 'Weight used (kg)', 'Repetitions in reserve (RIR)', 'Discomfort (0 to 10), optional', 'Save', '100% correct'],
    ),
    (
      const Locale('pt'),
      'Puxada frontal',
      'Pronto, abrir câmera',
      'Começar',
      'Terminar',
      ['Série concluída', '2 repetições', 'Peso usado (kg)', 'Repetições em reserva (RIR)', 'Desconforto (0 a 10), opcional', 'Salvar', '100% corretas'],
    ),
  ]) {
    testWidgets('P10 is translated (${locale.languageCode})', (tester) async {
      final bridge = FakeAnalysisBridge();
      await pumpApp(tester, bridge: bridge, locale: locale);
      await openSet(tester, bridge, exercise: exercise, openCamera: openCamera, start: start);
      bridge.emit(repetition(1));
      bridge.emit(repetition(2));
      await tester.pumpAndSettle();
      await tester.tap(find.widgetWithText(FilledButton, finish));
      await tester.pumpAndSettle();

      for (final text in texts) {
        expect(find.text(text), findsOneWidget, reason: text);
      }
    });
  }
}
