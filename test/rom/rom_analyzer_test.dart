import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:go_router/go_router.dart';
import 'package:gymassistant/analysis/analysis_bridge.dart';
import 'package:gymassistant/analysis/body.dart';
import 'package:gymassistant/analysis/camera_permission.dart';
import 'package:gymassistant/analysis/rom.dart';
import 'package:gymassistant/analysis/rom_rules_version.dart';
import 'package:gymassistant/routing/app_router.dart';

import '../support/fakes.dart';
import '../support/test_app.dart';
import '../support/training.dart';

final researchSettingsButton = find.byTooltip('Ajustes de investigación');
final romEntry = find.text('Analizador de ROM (prueba)');

/// Opens the ROM selection screen from P06, through the research settings.
Future<void> openRomSelection(WidgetTester tester) async {
  await tester.tap(researchSettingsButton);
  await tester.pumpAndSettle();
  await tester.tap(romEntry);
  await tester.pumpAndSettle();
}

/// Chooses [movement] and [arm] on the ROM selection screen and opens the measurement screen.
Future<void> openRomMeasurement(WidgetTester tester, {String movement = 'Flexión de codo', String arm = 'Brazo derecho'}) async {
  await openRomSelection(tester);
  await tester.tap(find.text(movement));
  await tester.tap(find.text(arm));
  await tester.pumpAndSettle();
  await tester.tap(find.text('Abrir cámara'));
  await tester.pumpAndSettle();
}

void main() {
  group('the ROM analyser exists only in the research build (ADR-0016)', () {
    testWidgets('the research build reaches it from the research settings', (tester) async {
      await pumpApp(tester, researchBuild: true);

      await tester.tap(researchSettingsButton);
      await tester.pumpAndSettle();

      expect(romEntry, findsOneWidget);
    });

    testWidgets('the Play build has no way to it, not even by its address', (tester) async {
      await pumpApp(tester);

      expect(researchSettingsButton, findsNothing);
      expect(romEntry, findsNothing);

      final router = GoRouter.of(tester.element(find.text('Jalón al pecho')));
      router.go(AppRoutes.romSelection);
      await tester.pumpAndSettle();
      expect(find.text('Analizador de ROM'), findsNothing);

      router.go(AppRoutes.romMeasurement(RomMovement.elbowFlexion, Side.left));
      await tester.pumpAndSettle();
      expect(cameraView, findsNothing);
      expect(find.text('Jalón al pecho'), findsOneWidget);
    });
  });

  testWidgets('the selection offers both elbow movements, both arms and how to place the phone', (tester) async {
    await pumpApp(tester, researchBuild: true);

    await openRomSelection(tester);

    for (final text in ['Flexión de codo', 'Extensión de codo', 'Brazo izquierdo', 'Brazo derecho', 'Coloca el teléfono']) {
      expect(find.text(text), findsOneWidget, reason: text);
    }
    expect(find.textContaining('cámara trasera'), findsOneWidget);
    expect(find.textContaining('De lado al paciente'), findsOneWidget);
    expect(find.textContaining('A la altura del codo, en un trípode'), findsOneWidget);
    expect(find.textContaining('ropa ajustada'), findsOneWidget);
  });

  testWidgets('the chosen movement and arm start ROM mode on the rear camera, with the active ROM rules', (tester) async {
    final bridge = FakeAnalysisBridge();
    await pumpApp(tester, researchBuild: true, bridge: bridge);

    await openRomMeasurement(tester, movement: 'Extensión de codo', arm: 'Brazo izquierdo');

    expect(cameraView, findsOneWidget);
    expect(find.text('Extensión de codo · Brazo izquierdo'), findsOneWidget);
    expect(bridge.startCameraLenses, [CameraLens.rear]);
    expect(bridge.startRomModeCalls, [
      (movement: RomMovement.elbowExtension, side: Side.left, romRulesVersion: activeRomRulesVersion),
    ]);
    expect(bridge.checkFramingCalls, isEmpty);
  });

  testWidgets('training still starts the front camera', (tester) async {
    final bridge = FakeAnalysisBridge();
    await pumpApp(tester, bridge: bridge);

    await openFraming(tester);

    expect(bridge.startCameraLenses, [CameraLens.front]);
  });

  testWidgets('the measurement says what the camera does not see on the measured side, or that it sees the arm',
      (tester) async {
    final bridge = FakeAnalysisBridge();
    await pumpApp(tester, researchBuild: true, bridge: bridge);
    await openRomMeasurement(tester);
    final status = find.byKey(const Key('rom-framing-status'));

    expect(status, findsNothing);

    bridge.emit(framing(personDetected: false, missing: [BodyPoint.shoulder, BodyPoint.elbow, BodyPoint.wrist, BodyPoint.nose, BodyPoint.ear], side: Side.right));
    await tester.pumpAndSettle();
    expect(tester.widget<Text>(status).data, 'No veo al paciente.');

    bridge.emit(framing(missing: [BodyPoint.wrist, BodyPoint.ear], side: Side.right));
    await tester.pumpAndSettle();
    expect(tester.widget<Text>(status).data, 'Fuera de la imagen: muñeca, oreja');

    bridge.emit(framing(isValid: true, side: Side.right));
    await tester.pumpAndSettle();
    expect(tester.widget<Text>(status).data, 'Se ve todo el brazo');
  });

  testWidgets('Back stops ROM mode, releases the camera and returns to the selection', (tester) async {
    final bridge = FakeAnalysisBridge();
    await pumpApp(tester, researchBuild: true, bridge: bridge);
    await openRomMeasurement(tester);

    await tester.tap(find.byType(BackButton));
    await tester.pumpAndSettle();

    expect(bridge.stopRomModeCalls, 1);
    expect(bridge.releaseCameraCalls, 1);
    expect(cameraView, findsNothing);
    expect(find.text('Abrir cámara'), findsOneWidget);
  });

  testWidgets('a ROM rules file the native side refuses says so, without measuring', (tester) async {
    final bridge = FakeAnalysisBridge()..startRomModeError = const AnalysisException(AnalysisErrorCode.invalidConfig);
    await pumpApp(tester, researchBuild: true, bridge: bridge);

    await openRomMeasurement(tester);

    expect(find.textContaining('No se pudo cargar la configuración del análisis'), findsOneWidget);
    expect(cameraView, findsNothing);
  });

  testWidgets('explains why it needs the rear camera before asking for it', (tester) async {
    final bridge = FakeAnalysisBridge();
    final permission = FakeCameraPermission(current: CameraPermissionStatus.denied);
    await pumpApp(tester, researchBuild: true, bridge: bridge, permission: permission);

    await openRomMeasurement(tester);

    expect(find.textContaining('cámara trasera para ver el brazo del paciente'), findsOneWidget);
    expect(bridge.startCameraCalls, 0);

    await tester.tap(find.text('Permitir cámara'));
    await tester.pumpAndSettle();

    expect(bridge.startCameraLenses, [CameraLens.rear]);
  });

  for (final (locale, entry, movement) in [
    (const Locale('en'), 'ROM analyser (test)', 'Elbow flexion'),
    (const Locale('pt'), 'Analisador de ROM (teste)', 'Flexão do cotovelo'),
  ]) {
    testWidgets('the ROM analyser speaks ${locale.languageCode}', (tester) async {
      await pumpApp(tester, locale: locale, researchBuild: true);

      await tester.tap(find.byIcon(Icons.science_outlined).hitTestable().first);
      await tester.pumpAndSettle();
      await tester.tap(find.text(entry));
      await tester.pumpAndSettle();

      expect(find.text(movement), findsOneWidget);
    });
  }
}
