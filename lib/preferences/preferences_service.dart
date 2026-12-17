import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:shared_preferences/shared_preferences.dart';

import '../storage/local_database.dart';
import '../storage/storage_providers.dart';
import '../training/exercise.dart';

/// The user's options on this phone (Diseño §4.2, `PreferencesService`).
abstract interface class PreferencesService {
  /// Whether the user asked not to see the camera guide (P07) for [exercise] again.
  Future<bool> cameraGuideSkipped(Exercise exercise);

  Future<void> setCameraGuideSkipped(Exercise exercise, {required bool skipped});
}

/// [PreferencesService] over the `preference` table: one row per option, its value as text
/// (Diseño §12.3).
class LocalPreferencesService implements PreferencesService {
  /// [legacy] is the key-value store where F1 kept the options. Before the first read or write,
  /// its options move to [database]: those the table does not have yet are added, and all of
  /// them leave the old store. Moving again after a crash halfway loses nothing.
  LocalPreferencesService(this._database, {this._legacy});

  final LocalDatabase _database;
  final SharedPreferencesAsync? _legacy;

  late final Future<void> _moved = _moveLegacy();

  Future<void> _moveLegacy() async {
    final legacy = _legacy;
    if (legacy == null) return;
    // F1 stored every option as text.
    final options = {
      for (final MapEntry(:key, :value) in (await legacy.getAll()).entries)
        if (value is String) key: value,
    };
    if (options.isEmpty) return;
    await _database.addMissingPreferences(options);
    await legacy.clear(allowList: options.keys.toSet());
  }

  static String _guideSeenKey(Exercise exercise) => 'guide_seen_${exercise.code}';

  @override
  Future<bool> cameraGuideSkipped(Exercise exercise) async {
    await _moved;
    return await _database.preference(_guideSeenKey(exercise)) == 'true';
  }

  @override
  Future<void> setCameraGuideSkipped(Exercise exercise, {required bool skipped}) async {
    await _moved;
    await _database.setPreference(_guideSeenKey(exercise), '$skipped');
  }
}

/// The phone's preferences; tests override it with a fake.
final preferencesServiceProvider = Provider<PreferencesService>(
  (ref) => LocalPreferencesService(ref.watch(localDatabaseProvider), legacy: SharedPreferencesAsync()),
);
