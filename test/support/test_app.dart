import 'package:flutter/widgets.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:gymassistant/analysis/analysis_providers.dart';
import 'package:gymassistant/app.dart';
import 'package:gymassistant/preferences/preferences_service.dart';
import 'package:gymassistant/research/debug_panel.dart';
import 'package:gymassistant/research/research_build.dart';
import 'package:gymassistant/research/research_settings_screen.dart';

import 'fakes.dart';

/// Starts the app as a phone set to [locale] would, with fakes instead of native code.
/// [preferences] are the phone's saved options, empty by default; [researchBuild] adds what
/// only the research build contains, with [research] as its native recordings; [nowMs] is the
/// wall clock the app reads.
Future<void> pumpApp(
  WidgetTester tester, {
  Locale locale = const Locale('es'),
  FakeAnalysisBridge? bridge,
  FakeCameraPermission? permission,
  FakePreferencesService? preferences,
  bool researchBuild = false,
  FakeResearchBridge? research,
  int nowMs = 0,
}) async {
  tester.platformDispatcher.localesTestValue = [locale];
  addTearDown(tester.platformDispatcher.clearLocalesTestValue);
  await tester.pumpWidget(ProviderScope(
    overrides: [
      analysisBridgeProvider.overrideWithValue(bridge ?? FakeAnalysisBridge()),
      cameraPermissionProvider.overrideWithValue(permission ?? FakeCameraPermission()),
      preferencesServiceProvider.overrideWithValue(preferences ?? FakePreferencesService()),
      debugPanelProvider.overrideWithValue(
        researchBuild ? (events, wallClockMs) => DebugPanel(events: events, wallClockMs: wallClockMs) : null,
      ),
      researchSettingsProvider.overrideWithValue(
        researchBuild ? () => ResearchSettingsScreen(bridge: research ?? FakeResearchBridge()) : null,
      ),
      wallClockMsProvider.overrideWithValue(() => nowMs),
    ],
    child: const GymAssistantApp(),
  ));
  await tester.pumpAndSettle();
}
