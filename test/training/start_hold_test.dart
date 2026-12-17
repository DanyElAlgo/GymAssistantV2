import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:gymassistant/analysis/body.dart';
import 'package:gymassistant/feedback/tone_player.dart';

import '../support/fakes.dart';
import '../support/test_app.dart';
import '../support/training.dart';

/// The start hold on P08 (HU-34): after «Empezar», the set starts by itself once the user holds
/// the start position for 5 s, within a minute. The test binding's clock stands in for time;
/// `pump(Duration.zero)`, unlike `pump()`, delivers the events emitted before drawing the frame.
void main() {
  final cancelButton = find.widgetWithText(FilledButton, 'Cancelar');
  final countdown = find.byKey(const Key('start-hold-countdown'));
  final inPosition = framing(isValid: true, side: Side.left, inStartPosition: true);
  final outOfPosition = framing(isValid: true, side: Side.left);

  String? shownCountdown(WidgetTester tester) => countdown.evaluate().isEmpty ? null : tester.widget<Text>(countdown).data;

  /// Opens P08 and taps start.
  Future<void> waitForStartHold(WidgetTester tester, FakeAnalysisBridge bridge, {FakeTonePlayer? tones, bool researchBuild = false}) async {
    await pumpApp(tester, bridge: bridge, tones: tones, researchBuild: researchBuild);
    await openFraming(tester);
    await tester.tap(startButton);
    await tester.pumpAndSettle();
  }

  testWidgets('the start button works as soon as the camera does, before framing is valid', (tester) async {
    final bridge = FakeAnalysisBridge();
    await pumpApp(tester, bridge: bridge);
    await openFraming(tester);

    bridge.emit(framing(personDetected: false, missing: [BodyPoint.shoulder, BodyPoint.elbow, BodyPoint.wrist]));
    await tester.pumpAndSettle();

    expect(isEnabled(tester, startButton), isTrue);
  });

  testWidgets('tapping start asks the user to get into position and offers to cancel, without starting the set yet',
      (tester) async {
    final bridge = FakeAnalysisBridge();
    await pumpApp(tester, bridge: bridge);
    await openFraming(tester);

    await tester.tap(startButton);
    await tester.pumpAndSettle();

    expect(find.text('Ponte en posición'), findsOneWidget);
    expect(cancelButton, findsOneWidget);
    expect(startButton, findsNothing);
    expect(bridge.startSetCalls, isEmpty);
  });

  testWidgets('while waiting, P08 no longer says it is ready to start, but still names what the camera misses',
      (tester) async {
    final bridge = FakeAnalysisBridge();
    await waitForStartHold(tester, bridge);

    bridge.emit(outOfPosition);
    await tester.pump(Duration.zero);
    expect(find.text('Listo, puedes empezar'), findsNothing);

    bridge.emit(framing(missing: [BodyPoint.wrist]));
    await tester.pump(Duration.zero);
    expect(find.text('Fuera de la imagen: muñeca'), findsOneWidget);
  });

  testWidgets('holding the start position for 5 s counts down from 5 to 1, then starts the set and plays the start tone',
      (tester) async {
    final bridge = FakeAnalysisBridge();
    final tones = FakeTonePlayer();
    await waitForStartHold(tester, bridge, tones: tones);

    bridge.emit(inPosition);
    await tester.pump(Duration.zero);
    for (final shown in ['5', '4', '3', '2', '1']) {
      expect(shownCountdown(tester), shown);
      expect(bridge.startSetCalls, isEmpty);
      await tester.pump(const Duration(seconds: 1));
    }
    await tester.pumpAndSettle();

    expect(bridge.startSetCalls, hasLength(1));
    expect(finishButton, findsOneWidget);
    expect(tones.played, [Tone.start]);
  });

  testWidgets('the countdown reads from 2 m: large and bold', (tester) async {
    final bridge = FakeAnalysisBridge();
    await waitForStartHold(tester, bridge);

    bridge.emit(inPosition);
    await tester.pump(Duration.zero);

    final style = tester.widget<Text>(countdown).style!;
    expect(style.fontSize, greaterThanOrEqualTo(96));
    expect(style.fontWeight, FontWeight.bold);
    await tester.pump(const Duration(seconds: 5));
    await tester.pumpAndSettle();
  });

  testWidgets('leaving the start position, or the framing, starts the count again', (tester) async {
    final bridge = FakeAnalysisBridge();
    await waitForStartHold(tester, bridge);

    bridge.emit(inPosition);
    await tester.pump(const Duration(seconds: 3));
    bridge.emit(outOfPosition);
    await tester.pump(Duration.zero);
    expect(shownCountdown(tester), isNull);
    expect(find.text('Ponte en posición'), findsOneWidget);

    bridge.emit(inPosition);
    await tester.pump(const Duration(seconds: 3));
    bridge.emit(framing(missing: [BodyPoint.wrist]));
    await tester.pump(const Duration(seconds: 3));
    expect(shownCountdown(tester), isNull);

    bridge.emit(inPosition);
    await tester.pump(Duration.zero);
    expect(shownCountdown(tester), '5');
    await tester.pump(const Duration(seconds: 4));
    expect(bridge.startSetCalls, isEmpty);
    await tester.pump(const Duration(seconds: 1));
    await tester.pumpAndSettle();
    expect(bridge.startSetCalls, hasLength(1));
  });

  testWidgets('already in the start position when tapping start, the count starts at once', (tester) async {
    final bridge = FakeAnalysisBridge();
    await pumpApp(tester, bridge: bridge);
    await openFraming(tester);
    bridge.emit(inPosition);
    await tester.pumpAndSettle();

    await tester.tap(startButton);
    await tester.pump(Duration.zero);
    expect(shownCountdown(tester), '5');
    await tester.pump(const Duration(seconds: 5));
    await tester.pumpAndSettle();

    expect(bridge.startSetCalls, hasLength(1));
  });

  testWidgets('without tapping start, holding the start position starts nothing', (tester) async {
    final bridge = FakeAnalysisBridge();
    await pumpApp(tester, bridge: bridge);
    await openFraming(tester);

    bridge.emit(inPosition);
    await tester.pump(const Duration(seconds: 10));

    expect(shownCountdown(tester), isNull);
    expect(bridge.startSetCalls, isEmpty);
  });

  testWidgets('the research build plays no start tone of its own: its synchronisation beep is the start tone',
      (tester) async {
    final bridge = FakeAnalysisBridge();
    final tones = FakeTonePlayer();
    await waitForStartHold(tester, bridge, tones: tones, researchBuild: true);

    bridge.emit(inPosition);
    await tester.pump(const Duration(seconds: 5));
    await tester.pumpAndSettle();

    expect(bridge.startSetCalls, hasLength(1));
    expect(tones.played, isEmpty);
  });

  testWidgets('a minute without the set starting goes back to P06, with a message that stays until closed', (tester) async {
    final bridge = FakeAnalysisBridge();
    await waitForStartHold(tester, bridge);
    bridge.emit(outOfPosition);

    await tester.pump(const Duration(seconds: 59));
    expect(cameraView, findsOneWidget);

    await tester.pump(const Duration(seconds: 1));
    await tester.pumpAndSettle();
    expect(cameraView, findsNothing);
    expect(bridge.releaseCameraCalls, 1);
    expect(bridge.startSetCalls, isEmpty);
    expect(find.text('Elige un ejercicio'), findsOneWidget);
    expect(find.text('No estabas en pantalla'), findsOneWidget);

    // Tapping outside, or back, leaves it there: the user reads it once back at the phone.
    await tester.tapAt(const Offset(8, 8));
    await tester.binding.handlePopRoute();
    await tester.pumpAndSettle();
    expect(find.text('No estabas en pantalla'), findsOneWidget);

    await tester.tap(find.text('Aceptar'));
    await tester.pumpAndSettle();
    expect(find.text('No estabas en pantalla'), findsNothing);
  });

  testWidgets('a start hold in progress when the minute runs out does not start the set', (tester) async {
    final bridge = FakeAnalysisBridge();
    await waitForStartHold(tester, bridge);

    await tester.pump(const Duration(seconds: 57));
    bridge.emit(inPosition);
    await tester.pump(const Duration(seconds: 3));
    await tester.pumpAndSettle();

    expect(bridge.startSetCalls, isEmpty);
    expect(find.text('No estabas en pantalla'), findsOneWidget);
  });

  testWidgets('cancel leaves P08 as it was before tapping start, and the minute running out then does nothing',
      (tester) async {
    final bridge = FakeAnalysisBridge();
    await waitForStartHold(tester, bridge);
    bridge.emit(inPosition);
    await tester.pump(const Duration(seconds: 2));

    await tester.tap(cancelButton);
    await tester.pump(Duration.zero);
    expect(shownCountdown(tester), isNull);
    expect(find.text('Ponte en posición'), findsNothing);
    expect(isEnabled(tester, startButton), isTrue);

    await tester.pump(const Duration(minutes: 2));
    await tester.pumpAndSettle();
    expect(bridge.startSetCalls, isEmpty);
    expect(cameraView, findsOneWidget);
    expect(find.text('No estabas en pantalla'), findsNothing);
  });

  for (final (locale, exercise, openCamera, start, prompt, cancel, timedOut, close) in [
    (const Locale('en'), 'Lat pulldown', 'Ready, open camera', 'Start', 'Get into position', 'Cancel', "You weren't on screen", 'OK'),
    (const Locale('pt'), 'Puxada frontal', 'Pronto, abrir câmera', 'Começar', 'Fique em posição', 'Cancelar', 'Você não estava na tela', 'OK'),
  ]) {
    testWidgets('the start hold is translated (${locale.languageCode})', (tester) async {
      await pumpApp(tester, locale: locale);
      await openFraming(tester, exercise: exercise, openCamera: openCamera);

      await tester.tap(find.widgetWithText(FilledButton, start));
      await tester.pumpAndSettle();
      expect(find.text(prompt), findsOneWidget);
      expect(find.widgetWithText(FilledButton, cancel), findsOneWidget);

      await tester.pump(const Duration(minutes: 1));
      await tester.pumpAndSettle();
      expect(find.text(timedOut), findsOneWidget);
      expect(find.text(close), findsOneWidget);
    });
  }
}
