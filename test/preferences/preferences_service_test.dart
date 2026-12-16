import 'package:flutter_test/flutter_test.dart';
import 'package:gymassistant/preferences/preferences_service.dart';
import 'package:gymassistant/training/exercise.dart';
import 'package:shared_preferences/shared_preferences.dart';
import 'package:shared_preferences_platform_interface/in_memory_shared_preferences_async.dart';
import 'package:shared_preferences_platform_interface/shared_preferences_async_platform_interface.dart';

import '../support/test_app.dart';

void main() {
  setUp(() => SharedPreferencesAsyncPlatform.instance = InMemorySharedPreferencesAsync.empty());

  test('the camera guide shows until the user skips it, one exercise at a time', () async {
    final preferences = LocalPreferencesService(memoryDatabase());

    expect(await preferences.cameraGuideSkipped(Exercise.legPress45), isFalse);

    await preferences.setCameraGuideSkipped(Exercise.legPress45, skipped: true);

    expect(await preferences.cameraGuideSkipped(Exercise.legPress45), isTrue);
    expect(await preferences.cameraGuideSkipped(Exercise.latPulldown), isFalse);

    await preferences.setCameraGuideSkipped(Exercise.legPress45, skipped: false);

    expect(await preferences.cameraGuideSkipped(Exercise.legPress45), isFalse);
  });

  test('keeps each option in the preference table, as text (Diseño §12.3)', () async {
    final database = memoryDatabase();

    await LocalPreferencesService(database).setCameraGuideSkipped(Exercise.legExtension, skipped: true);

    expect(await storedRows(database, 'preference'), [
      {'key': 'guide_seen_LEG_EXTENSION', 'value': 'true'},
    ]);
  });

  test("F1's options move from shared_preferences to the preference table without losing values", () async {
    final legacy = SharedPreferencesAsync();
    await legacy.setString('guide_seen_LEG_PRESS_45', 'true');
    await legacy.setString('guide_seen_LAT_PULLDOWN', 'false');
    final database = memoryDatabase();

    final preferences = LocalPreferencesService(database, legacy: legacy);

    expect(await preferences.cameraGuideSkipped(Exercise.legPress45), isTrue);
    expect(await preferences.cameraGuideSkipped(Exercise.latPulldown), isFalse);
    expect(await storedRows(database, 'preference'), unorderedEquals([
      {'key': 'guide_seen_LEG_PRESS_45', 'value': 'true'},
      {'key': 'guide_seen_LAT_PULLDOWN', 'value': 'false'},
    ]));
    expect(await legacy.getKeys(), isEmpty);
  });

  test('an option already in the preference table is not overwritten by an F1 value left behind', () async {
    final database = memoryDatabase();
    await LocalPreferencesService(database).setCameraGuideSkipped(Exercise.legPress45, skipped: false);
    final legacy = SharedPreferencesAsync();
    await legacy.setString('guide_seen_LEG_PRESS_45', 'true');

    final preferences = LocalPreferencesService(database, legacy: legacy);

    expect(await preferences.cameraGuideSkipped(Exercise.legPress45), isFalse);
    expect(await legacy.getKeys(), isEmpty);
  });
}
