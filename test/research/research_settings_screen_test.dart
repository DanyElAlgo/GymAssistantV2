import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:gymassistant/research/research_bridge.dart';

import '../support/fakes.dart';
import '../support/test_app.dart';

final researchSettingsButton = find.byTooltip('Ajustes de investigación');

Future<void> openResearchSettings(WidgetTester tester) async {
  await tester.tap(researchSettingsButton);
  await tester.pumpAndSettle();
}

const recordings = [
  StoredRecording(name: '20261203-101722_P07_LAT_PULLDOWN.csv.gz', sizeBytes: 524288),
  StoredRecording(name: '20261202-090000_DEV_LEG_EXTENSION.csv.gz', sizeBytes: 1536),
];
final recordingNames = [for (final recording in recordings) recording.name];

/// Exports every recording, then leaves the app for the share sheet and comes back.
Future<void> exportAndReturn(WidgetTester tester) async {
  await tester.tap(find.text('Exportar todas'));
  await tester.pumpAndSettle();
  for (final state in [
    AppLifecycleState.inactive,
    AppLifecycleState.hidden,
    AppLifecycleState.paused,
    AppLifecycleState.hidden,
    AppLifecycleState.inactive,
    AppLifecycleState.resumed,
  ]) {
    tester.binding.handleAppLifecycleStateChanged(state);
  }
  await tester.pumpAndSettle();
}

void main() {
  testWidgets('the Play build has no research settings on P06', (tester) async {
    await pumpApp(tester);

    expect(researchSettingsButton, findsNothing);
  });

  testWidgets('the research build opens its settings from P06: recording is on, with the participant code',
      (tester) async {
    await pumpApp(tester, researchBuild: true);

    await openResearchSettings(tester);

    expect(find.text('Ajustes de investigación'), findsOneWidget);
    expect(tester.widget<SwitchListTile>(find.byType(SwitchListTile)).value, isTrue);
    expect(find.widgetWithText(TextField, 'DEV'), findsOneWidget);
  });

  testWidgets('turning recording off and a new participant code are saved, and an email is refused', (tester) async {
    final research = FakeResearchBridge();
    await pumpApp(tester, researchBuild: true, research: research);
    await openResearchSettings(tester);

    await tester.tap(find.byType(SwitchListTile));
    await tester.pumpAndSettle();
    expect(research.current, const ResearchSettings(recordingEnabled: false, participantCode: 'DEV'));

    await tester.enterText(find.byType(TextField), 'P07');
    await tester.pumpAndSettle();
    expect(research.current, const ResearchSettings(recordingEnabled: false, participantCode: 'P07'));

    await tester.enterText(find.byType(TextField), 'ana@example.com');
    await tester.pumpAndSettle();
    expect(research.current.participantCode, 'P07');
    expect(find.textContaining('Nunca un nombre ni un correo'), findsOneWidget);
  });

  testWidgets('the recordings on the phone are listed, newest first, with their size', (tester) async {
    await pumpApp(tester, researchBuild: true, research: FakeResearchBridge(recordings: recordings));
    await openResearchSettings(tester);

    final newest = tester.getTopLeft(find.text(recordings[0].name));
    final oldest = tester.getTopLeft(find.text(recordings[1].name));
    expect(newest.dy, lessThan(oldest.dy));
    expect(find.text('512 KB'), findsOneWidget);
    expect(find.text('1,5 KB'), findsOneWidget);
  });

  testWidgets('without recordings there is nothing to export', (tester) async {
    await pumpApp(tester, researchBuild: true);
    await openResearchSettings(tester);

    expect(find.text('Todavía no hay grabaciones.'), findsOneWidget);
    expect(tester.widget<FilledButton>(find.widgetWithText(FilledButton, 'Exportar todas')).onPressed, isNull);
  });

  testWidgets('exporting shares every recording, and on return deletes them once the researcher confirms',
      (tester) async {
    final research = FakeResearchBridge(recordings: recordings);
    await pumpApp(tester, researchBuild: true, research: research);
    await openResearchSettings(tester);

    await exportAndReturn(tester);

    expect(research.shared, [recordingNames]);
    expect(find.text('¿Borrar las grabaciones exportadas?'), findsOneWidget);
    expect(find.textContaining('Se borrarán 2 grabaciones de este teléfono.'), findsOneWidget);
    expect(research.deleted, isEmpty);

    await tester.tap(find.text('Borrar'));
    await tester.pumpAndSettle();

    expect(research.deleted, [recordingNames]);
    expect(find.text('Todavía no hay grabaciones.'), findsOneWidget);
  });

  testWidgets('exported recordings stay on the phone unless the researcher confirms', (tester) async {
    final research = FakeResearchBridge(recordings: recordings);
    await pumpApp(tester, researchBuild: true, research: research);
    await openResearchSettings(tester);

    await exportAndReturn(tester);
    await tester.tap(find.text('Conservar'));
    await tester.pumpAndSettle();

    expect(research.deleted, isEmpty);
    expect(find.text(recordings[0].name), findsOneWidget);
  });

  testWidgets('a share sheet that cannot open says so, and coming back later offers no deletion', (tester) async {
    final research = FakeResearchBridge(recordings: recordings)
      ..shareError = PlatformException(code: 'STORAGE_ERROR');
    await pumpApp(tester, researchBuild: true, research: research);
    await openResearchSettings(tester);

    await exportAndReturn(tester);

    expect(find.text('No se pudieron exportar las grabaciones.'), findsOneWidget);
    expect(find.text('¿Borrar las grabaciones exportadas?'), findsNothing);
    expect(research.deleted, isEmpty);
  });
}
