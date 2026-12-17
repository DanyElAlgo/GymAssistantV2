import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:gymassistant/analysis/analysis_event.dart';
import 'package:gymassistant/analysis/body.dart';
import 'package:gymassistant/analysis/repetition.dart';

import 'fakes.dart';

/// 2026-12-16 10:00:00 UTC, in milliseconds: when the sets in the tests start.
const startMs = 1797415200000;

/// Opens P08 for the lat pulldown from P06, through the camera guide. The texts it taps
/// default to Spanish.
Future<void> openFraming(
  WidgetTester tester, {
  String exercise = 'Jalón al pecho',
  String openCamera = 'Listo, abrir cámara',
}) async {
  await tester.tap(find.text(exercise));
  await tester.pumpAndSettle();
  await tester.tap(find.text(openCamera));
  await tester.pumpAndSettle();
}

final cameraView = find.byKey(FakeAnalysisBridge.cameraViewKey);

final startButton = find.widgetWithText(FilledButton, 'Empezar');

bool isEnabled(WidgetTester tester, Finder button) => tester.widget<FilledButton>(button).onPressed != null;

FramingEvent framing({
  bool personDetected = true,
  bool isValid = false,
  List<BodyPoint> missing = const [],
  Side? side,
  bool inStartPosition = false,
}) =>
    FramingEvent(
      emittedAtMs: 0,
      personDetected: personDetected,
      isValid: isValid,
      missingPoints: missing,
      measuredSide: side,
      inStartPosition: inStartPosition,
    );

/// Opens P08 for the lat pulldown, taps start and holds the start position for the 5 s of the
/// start hold, which starts the set (P09). The texts it taps default to Spanish.
Future<void> openSet(
  WidgetTester tester,
  FakeAnalysisBridge bridge, {
  String exercise = 'Jalón al pecho',
  String openCamera = 'Listo, abrir cámara',
  String start = 'Empezar',
}) async {
  await openFraming(tester, exercise: exercise, openCamera: openCamera);
  bridge.emit(framing(isValid: true, side: Side.left, inStartPosition: true));
  await tester.pumpAndSettle();
  await tester.tap(find.widgetWithText(FilledButton, start));
  await tester.pump(const Duration(seconds: 5));
  await tester.pumpAndSettle();
}

/// P09's button that ends the set.
final finishButton = find.widgetWithText(FilledButton, 'Terminar');

/// Repetition [number]'s event; it is correct unless it has [errors], or [isCorrect] says otherwise.
RepetitionEvent repetition(
  int number, {
  bool? isCorrect,
  List<DetectedError> errors = const [],
  int durationMs = 2000,
  double minAngle = 60,
  double maxAngle = 126,
}) =>
    RepetitionEvent(
      emittedAtMs: 0,
      number: number,
      durationMs: durationMs,
      isCorrect: isCorrect ?? errors.isEmpty,
      errors: errors,
      minAngle: minAngle,
      maxAngle: maxAngle,
    );

/// P10's weight field.
final weightField = find.byKey(const Key('weight'));

/// The 0–10 option [value] of P10's RIR or discomfort.
Finder rirOption(int value) => find.descendant(of: find.byKey(const Key('rir')), matching: find.text('$value'));
Finder discomfortOption(int value) => find.descendant(of: find.byKey(const Key('discomfort')), matching: find.text('$value'));

/// P10's «Guardar».
final saveButton = find.widgetWithText(FilledButton, 'Guardar');

Future<void> tapAndSettle(WidgetTester tester, Finder finder) async {
  await tester.ensureVisible(finder);
  await tester.tap(finder);
  await tester.pumpAndSettle();
}

/// Fills P10 with [weight] and [rir] and taps «Guardar».
Future<void> saveSetEnd(WidgetTester tester, {String weight = '40', int rir = 2}) async {
  await tester.enterText(weightField, weight);
  await tapAndSettle(tester, rirOption(rir));
  await tapAndSettle(tester, saveButton);
}
