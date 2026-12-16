import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:gymassistant/analysis/analysis_bridge.dart';
import 'package:gymassistant/analysis/analysis_event.dart';
import 'package:gymassistant/analysis/body.dart';
import 'package:gymassistant/analysis/repetition.dart';
import 'package:gymassistant/analysis/rules_version.dart';
import 'package:gymassistant/training/exercise.dart';

import '../support/fakes.dart';
import '../support/test_app.dart';
import '../support/training.dart';

final repetitionCount = find.byKey(const Key('repetition-count'));

String shownCount(WidgetTester tester) => tester.widget<Text>(repetitionCount).data!;

void main() {
  testWidgets('starting the set opens P09 with the camera and a finish button, and starts the set with the active rules',
      (tester) async {
    final bridge = FakeAnalysisBridge();
    await pumpApp(tester, bridge: bridge);

    await openSet(tester, bridge);

    expect(cameraView, findsOneWidget);
    expect(finishButton, findsOneWidget);
    expect(startButton, findsNothing);
    expect(bridge.startSetCalls, [(exercise: Exercise.latPulldown, silentMode: false, rulesVersion: activeRulesVersion)]);
    expect(bridge.stopSetCalls, 0);
  });

  testWidgets('the camera stays on from P08 to P09, so the framing and its measured side carry over', (tester) async {
    final bridge = FakeAnalysisBridge();
    await pumpApp(tester, bridge: bridge);

    await openSet(tester, bridge);

    expect(bridge.releaseCameraCalls, 0);
    // P09's camera view takes over the running camera instead of asking for a new framing check.
    expect(bridge.checkFramingCalls, hasLength(1));
  });

  testWidgets('Terminar before any repetition stops the set, releases the camera and goes back to the exercise list',
      (tester) async {
    final bridge = FakeAnalysisBridge();
    await pumpApp(tester, bridge: bridge);
    await openSet(tester, bridge);

    await tester.tap(finishButton);
    await tester.pumpAndSettle();

    expect(bridge.stopSetCalls, 1);
    expect(bridge.releaseCameraCalls, 1);
    expect(cameraView, findsNothing);
    expect(find.text('Elige un ejercicio'), findsOneWidget);
  });

  testWidgets('Android back asks whether to discard the set, and Seguir entrenando keeps it running', (tester) async {
    final bridge = FakeAnalysisBridge();
    final database = memoryDatabase();
    await pumpApp(tester, bridge: bridge, database: database);
    await openSet(tester, bridge);
    bridge.emit(repetition(1));
    await tester.pumpAndSettle();

    await tester.binding.handlePopRoute();
    await tester.pumpAndSettle();

    expect(find.text('¿Descartar la serie?'), findsOneWidget);
    expect(bridge.stopSetCalls, 0);

    await tester.tap(find.text('Seguir entrenando'));
    await tester.pumpAndSettle();

    expect(find.text('¿Descartar la serie?'), findsNothing);
    expect(cameraView, findsOneWidget);
    expect(bridge.stopSetCalls, 0);
    bridge.emit(repetition(2));
    await tester.pumpAndSettle();
    expect(shownCount(tester), '2');
    expect(await storedRows(database, 'repetition'), hasLength(2));
  });

  testWidgets('Descartar stops the set, deletes it with its repetitions and goes back to the exercise list',
      (tester) async {
    final bridge = FakeAnalysisBridge();
    final database = memoryDatabase();
    await pumpApp(tester, bridge: bridge, database: database);
    await openSet(tester, bridge);
    bridge.emit(repetition(1));
    bridge.emit(repetition(2));
    await tester.pumpAndSettle();

    await tester.binding.handlePopRoute();
    await tester.pumpAndSettle();
    await tester.tap(find.widgetWithText(TextButton, 'Descartar'));
    await tester.pumpAndSettle();

    expect(bridge.stopSetCalls, 1);
    expect(bridge.releaseCameraCalls, 1);
    expect(find.text('Elige un ejercicio'), findsOneWidget);
    expect(await storedRows(database, 'repetition'), isEmpty);
    expect(await storedRows(database, 'exercise_set'), isEmpty);
    expect(await storedRows(database, 'workout_session'), isEmpty);
  });

  testWidgets('discarding a later set keeps the workout session and its earlier sets', (tester) async {
    final bridge = FakeAnalysisBridge();
    final database = memoryDatabase();
    await pumpApp(tester, bridge: bridge, database: database);
    await openSet(tester, bridge);
    bridge.emit(repetition(1));
    await tester.pumpAndSettle();
    await tester.tap(finishButton);
    await tester.pumpAndSettle();
    await saveSetEnd(tester);
    final first = (await storedRows(database, 'exercise_set')).single;

    await openSet(tester, bridge);
    bridge.emit(repetition(1));
    await tester.pumpAndSettle();
    await tester.binding.handlePopRoute();
    await tester.pumpAndSettle();
    await tester.tap(find.widgetWithText(TextButton, 'Descartar'));
    await tester.pumpAndSettle();

    expect(await storedRows(database, 'exercise_set'), [first]);
    expect(await storedRows(database, 'repetition'), hasLength(1));
    expect((await storedRows(database, 'workout_session')).single['id'], first['session_id']);
  });

  testWidgets('P09 warns when framing is lost during the set, and the warning goes once it is back', (tester) async {
    final bridge = FakeAnalysisBridge();
    await pumpApp(tester, bridge: bridge);
    await openSet(tester, bridge);

    expect(find.textContaining('Fuera de la imagen'), findsNothing);

    bridge.emit(framing(missing: [BodyPoint.wrist], side: Side.left));
    await tester.pumpAndSettle();
    expect(find.text('Fuera de la imagen: muñeca'), findsOneWidget);

    bridge.emit(framing(personDetected: false, missing: [BodyPoint.shoulder, BodyPoint.elbow, BodyPoint.wrist], side: Side.left));
    await tester.pumpAndSettle();
    expect(find.text('No veo a nadie. Ponte frente a la cámara.'), findsOneWidget);

    bridge.emit(framing(isValid: true, side: Side.left));
    await tester.pumpAndSettle();
    expect(find.textContaining('Fuera de la imagen'), findsNothing);
    expect(find.textContaining('No veo a nadie'), findsNothing);
    expect(finishButton, findsOneWidget);
  });

  testWidgets('a set the native side refuses stays out of P09 and explains that the analysis cannot start',
      (tester) async {
    final bridge = FakeAnalysisBridge()..startSetError = const AnalysisException(AnalysisErrorCode.invalidConfig);
    await pumpApp(tester, bridge: bridge);

    await openSet(tester, bridge);

    expect(find.textContaining('configuración del análisis'), findsOneWidget);
    expect(finishButton, findsNothing);
  });

  testWidgets('a second tap on the start button starts only one set', (tester) async {
    final bridge = FakeAnalysisBridge();
    await pumpApp(tester, bridge: bridge);
    await openFraming(tester);
    bridge.emit(framing(isValid: true, side: Side.left));
    await tester.pumpAndSettle();

    await tester.tap(startButton);
    await tester.tap(startButton, warnIfMissed: false);
    await tester.pumpAndSettle();

    expect(bridge.startSetCalls, hasLength(1));
  });

  testWidgets('P09 counts from 0, one more as each repetition closes', (tester) async {
    final bridge = FakeAnalysisBridge();
    await pumpApp(tester, bridge: bridge);
    await openSet(tester, bridge);

    expect(shownCount(tester), '0');
    expect(find.text('Repeticiones'), findsOneWidget);

    bridge.emit(repetition(1));
    await tester.pumpAndSettle();
    expect(shownCount(tester), '1');

    bridge.emit(repetition(2));
    await tester.pumpAndSettle();
    expect(shownCount(tester), '2');
  });

  testWidgets('P09 shows the phase the set is in, waiting for the start position until the first phase arrives',
      (tester) async {
    final bridge = FakeAnalysisBridge();
    await pumpApp(tester, bridge: bridge);
    await openSet(tester, bridge);

    expect(find.text('En espera'), findsOneWidget);

    for (final (phase, text) in [
      (Phase.start, 'Posición inicial'),
      (Phase.outward, 'Ida'),
      (Phase.turnaround, 'Extremo del recorrido'),
      (Phase.returning, 'Regreso'),
      (Phase.idle, 'En espera'),
    ]) {
      bridge.emit(PhaseEvent(emittedAtMs: 0, phase: phase));
      await tester.pumpAndSettle();
      expect(find.text(text), findsOneWidget, reason: phase.code);
    }
  });

  for (final (locale, exercise, openCamera, start, title, keep, discard) in [
    (const Locale('en'), 'Lat pulldown', 'Ready, open camera', 'Start', 'Discard the set?', 'Keep training', 'Discard'),
    (const Locale('pt'), 'Puxada frontal', 'Pronto, abrir câmera', 'Começar', 'Descartar a série?', 'Continuar treinando', 'Descartar'),
  ]) {
    testWidgets('the discard dialog is translated (${locale.languageCode})', (tester) async {
      final bridge = FakeAnalysisBridge();
      await pumpApp(tester, bridge: bridge, locale: locale);
      await openSet(tester, bridge, exercise: exercise, openCamera: openCamera, start: start);

      await tester.binding.handlePopRoute();
      await tester.pumpAndSettle();

      expect(find.text(title), findsOneWidget);
      expect(find.text(keep), findsOneWidget);
      expect(find.text(discard), findsOneWidget);
    });
  }

  for (final (locale, exercise, openCamera, start, label, phase) in [
    (const Locale('en'), 'Lat pulldown', 'Ready, open camera', 'Start', 'Repetitions', 'Turnaround'),
    (const Locale('pt'), 'Puxada frontal', 'Pronto, abrir câmera', 'Começar', 'Repetições', 'Extremo do movimento'),
  ]) {
    testWidgets('the counter and the phase are translated (${locale.languageCode})', (tester) async {
      final bridge = FakeAnalysisBridge();
      await pumpApp(tester, bridge: bridge, locale: locale);
      await tester.tap(find.text(exercise));
      await tester.pumpAndSettle();
      await tester.tap(find.text(openCamera));
      await tester.pumpAndSettle();
      bridge.emit(framing(isValid: true, side: Side.left));
      await tester.pumpAndSettle();
      await tester.tap(find.widgetWithText(FilledButton, start));
      await tester.pumpAndSettle();

      bridge.emit(const PhaseEvent(emittedAtMs: 0, phase: Phase.turnaround));
      bridge.emit(repetition(1));
      await tester.pumpAndSettle();

      expect(find.text(label), findsOneWidget);
      expect(find.text(phase), findsOneWidget);
      expect(shownCount(tester), '1');
    });
  }
}
