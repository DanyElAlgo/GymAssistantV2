import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:gymassistant/storage/local_database.dart';

import '../support/fakes.dart';
import '../support/test_app.dart';
import '../support/training.dart';

final interruptedDialog = find.byType(AlertDialog);

/// Closes the app without ending the set, as a crash would, and opens it again on the same
/// phone.
Future<void> crashAndReopen(WidgetTester tester, LocalDatabase database, {Locale locale = const Locale('es')}) async {
  await tester.pumpWidget(const SizedBox.shrink());
  await pumpApp(tester, database: database, locale: locale);
}

/// Starts a lat pulldown set and closes [repetitions] repetitions in it, one every 3 s from
/// [startMs].
Future<void> runSet(WidgetTester tester, FakeAnalysisBridge bridge, FakeClock clock, int repetitions) async {
  await openSet(tester, bridge);
  for (var number = 1; number <= repetitions; number++) {
    clock.nowMs = startMs + 3000 * number;
    bridge.emit(repetition(number));
    await tester.pumpAndSettle();
  }
}

void main() {
  testWidgets('after a crash during a set, reopening the app offers to close it with what was recorded or discard it',
      (tester) async {
    final bridge = FakeAnalysisBridge();
    final database = memoryDatabase();
    final clock = FakeClock(startMs);
    await pumpApp(tester, bridge: bridge, database: database, clock: clock);
    await runSet(tester, bridge, clock, 3);

    await crashAndReopen(tester, database);

    expect(interruptedDialog, findsOneWidget);
    expect(find.text('Serie interrumpida'), findsOneWidget);
    expect(
      find.text('La app se cerró durante una serie de Jalón al pecho. Quedaron guardadas 3 repeticiones. '
          'Puedes cerrarla con lo registrado o descartarla.'),
      findsOneWidget,
    );
    // Closing or discarding: resuming it is not offered.
    expect(find.descendant(of: interruptedDialog, matching: find.byType(TextButton)), findsNWidgets(2));
  });

  testWidgets('closing the interrupted set opens P10, and the set ends at its last repetition', (tester) async {
    final bridge = FakeAnalysisBridge();
    final database = memoryDatabase();
    final clock = FakeClock(startMs);
    await pumpApp(tester, bridge: bridge, database: database, clock: clock);
    await runSet(tester, bridge, clock, 3);
    await crashAndReopen(tester, database);

    await tester.tap(find.text('Cerrar la serie'));
    await tester.pumpAndSettle();

    expect(find.text('Serie terminada'), findsOneWidget);
    expect(find.text('3 repeticiones'), findsOneWidget);
    await saveSetEnd(tester, rir: 3);

    expect(find.text('Elige un ejercicio'), findsOneWidget);
    final set = (await storedRows(database, 'exercise_set')).single;
    expect(set['status'], 'finished');
    expect(set['total_reps'], 3);
    expect(set['ended_at'], startMs + 9000);
  });

  testWidgets('discarding the interrupted set deletes it with its repetitions', (tester) async {
    final bridge = FakeAnalysisBridge();
    final database = memoryDatabase();
    final clock = FakeClock(startMs);
    await pumpApp(tester, bridge: bridge, database: database, clock: clock);
    await runSet(tester, bridge, clock, 2);
    await crashAndReopen(tester, database);

    await tester.tap(find.widgetWithText(TextButton, 'Descartar'));
    await tester.pumpAndSettle();

    expect(interruptedDialog, findsNothing);
    expect(find.text('Elige un ejercicio'), findsOneWidget);
    expect(await storedRows(database, 'repetition'), isEmpty);
    expect(await storedRows(database, 'exercise_set'), isEmpty);
    expect(await storedRows(database, 'workout_session'), isEmpty);
  });

  testWidgets('an interrupted set without repetitions is discarded without asking', (tester) async {
    final bridge = FakeAnalysisBridge();
    final database = memoryDatabase();
    await pumpApp(tester, bridge: bridge, database: database);
    await openSet(tester, bridge);

    await crashAndReopen(tester, database);

    expect(interruptedDialog, findsNothing);
    expect(await storedRows(database, 'exercise_set'), isEmpty);
    expect(await storedRows(database, 'workout_session'), isEmpty);
  });

  testWidgets('a set ended but not yet saved on P10 is offered again, still ending where it was stopped',
      (tester) async {
    final bridge = FakeAnalysisBridge();
    final database = memoryDatabase();
    final clock = FakeClock(startMs);
    await pumpApp(tester, bridge: bridge, database: database, clock: clock);
    await runSet(tester, bridge, clock, 2);
    clock.nowMs = startMs + 20000;
    await tester.tap(finishButton);
    await tester.pumpAndSettle();
    expect(find.text('Serie terminada'), findsOneWidget);

    await crashAndReopen(tester, database);
    await tester.tap(find.text('Cerrar la serie'));
    await tester.pumpAndSettle();

    expect(find.text('2 repeticiones'), findsOneWidget);
    expect((await storedRows(database, 'exercise_set')).single['ended_at'], startMs + 20000);
  });

  testWidgets('the dialog stays until the user chooses', (tester) async {
    final bridge = FakeAnalysisBridge();
    final database = memoryDatabase();
    final clock = FakeClock(startMs);
    await pumpApp(tester, bridge: bridge, database: database, clock: clock);
    await runSet(tester, bridge, clock, 1);
    await crashAndReopen(tester, database);

    await tester.tapAt(const Offset(5, 5));
    await tester.pumpAndSettle();
    await tester.binding.handlePopRoute();
    await tester.pumpAndSettle();

    expect(interruptedDialog, findsOneWidget);
  });

  for (final (locale, title, body, close, discard) in [
    (
      const Locale('en'),
      'Interrupted set',
      'The app closed during a Lat pulldown set. 1 repetition was saved. '
          'You can close it with what was recorded or discard it.',
      'Close the set',
      'Discard',
    ),
    (
      const Locale('pt'),
      'Série interrompida',
      'O app fechou durante uma série de Puxada frontal. 1 repetição ficou salva. '
          'Você pode encerrá-la com o que foi registrado ou descartá-la.',
      'Encerrar a série',
      'Descartar',
    ),
  ]) {
    testWidgets('the interrupted set dialog is translated (${locale.languageCode})', (tester) async {
      final bridge = FakeAnalysisBridge();
      final database = memoryDatabase();
      await pumpApp(tester, bridge: bridge, database: database);
      await openSet(tester, bridge);
      bridge.emit(repetition(1));
      await tester.pumpAndSettle();

      await crashAndReopen(tester, database, locale: locale);

      for (final text in [title, body, close, discard]) {
        expect(find.text(text), findsOneWidget, reason: text);
      }
    });
  }
}
