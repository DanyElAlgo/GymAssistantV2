import 'dart:io';

import 'package:drift/drift.dart';
import 'package:drift/native.dart';
import 'package:flutter/widgets.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:gymassistant/analysis/analysis_providers.dart';
import 'package:gymassistant/analysis/rules_file.dart';
import 'package:gymassistant/app.dart';
import 'package:gymassistant/feedback/tone_player.dart';
import 'package:gymassistant/preferences/preferences_service.dart';
import 'package:gymassistant/research/debug_panel.dart';
import 'package:gymassistant/research/research_build.dart';
import 'package:gymassistant/research/research_settings_screen.dart';
import 'package:gymassistant/storage/local_database.dart';
import 'package:gymassistant/storage/storage_providers.dart';

import 'fakes.dart';

/// An empty phone database in memory, closed when the test ends. Pass the same one to two
/// `pumpApp` calls to reopen the app on the same phone.
LocalDatabase memoryDatabase() {
  // Each test opens its own database; Drift warns about that unless told it is intended.
  driftRuntimeOptions.dontWarnAboutMultipleDatabases = true;
  final database = LocalDatabase(DatabaseConnection(NativeDatabase.memory(), closeStreamsSynchronously: true));
  addTearDown(database.close);
  return database;
}

/// The rows of [table] as stored, with the database's own column names and values.
Future<List<Map<String, Object?>>> storedRows(LocalDatabase database, String table) async =>
    [for (final row in await database.customSelect('SELECT * FROM $table').get()) row.data];

/// Starts the app as a phone set to [locale] would, with fakes instead of native code.
/// [preferences] are the phone's saved options, empty by default; [researchBuild] adds what
/// only the research build contains, with [research] as its native recordings; [database] is
/// the phone's database, empty by default; [clock] is the wall clock the app reads; [tones]
/// plays the app's tones.
Future<void> pumpApp(
  WidgetTester tester, {
  Locale locale = const Locale('es'),
  FakeAnalysisBridge? bridge,
  FakeCameraPermission? permission,
  FakePreferencesService? preferences,
  bool researchBuild = false,
  FakeResearchBridge? research,
  LocalDatabase? database,
  FakeClock? clock,
  FakeTonePlayer? tones,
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
      wallClockMsProvider.overrideWithValue((clock ?? FakeClock(0)).call),
      tonePlayerProvider.overrideWithValue(tones ?? FakeTonePlayer()),
      // The research build's native beep is its start tone.
      playsStartToneProvider.overrideWithValue(!researchBuild),
      localDatabaseProvider.overrideWithValue(database ?? memoryDatabase()),
      // The shipped rules files, read at once: asset loading would wait on real I/O that
      // widget tests never let finish.
      rulesFileProvider.overrideWith(
        (ref, version) async => RulesFile.parse(File('assets/rules/rules_v$version.json').readAsStringSync()),
      ),
    ],
    child: const GymAssistantApp(),
  ));
  await tester.pumpAndSettle();
}
