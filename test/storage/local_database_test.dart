import 'package:flutter_test/flutter_test.dart';
import 'package:gymassistant/storage/local_database.dart';

import '../support/test_app.dart';

Future<List<Object?>> columnsOf(LocalDatabase database, String table) async =>
    [for (final row in await database.customSelect('PRAGMA table_info($table)').get()) row.data['name']];

void main() {
  test('has the tables F2 uses, with the columns of Diseño §8.2', () async {
    final database = memoryDatabase();

    final tables = await database
        .customSelect("SELECT name FROM sqlite_master WHERE type = 'table' AND name NOT LIKE 'sqlite_%'")
        .get();
    expect(tables.map((row) => row.data['name']),
        unorderedEquals(['local_account', 'workout_session', 'exercise_set', 'repetition', 'detected_error', 'preference']));
    expect(await columnsOf(database, 'local_account'),
        ['user_id', 'name', 'email', 'role', 'professional_type', 'last_server_cursor']);
    expect(await columnsOf(database, 'workout_session'),
        ['id', 'user_id', 'started_at', 'ended_at', 'silent_mode', 'rules_version', 'pose_model', 'status']);
    expect(await columnsOf(database, 'exercise_set'), [
      'id', 'session_id', 'exercise_code', 'position', 'weight_kg', 'rir', 'discomfort', 'total_reps', 'correct_reps',
      'started_at', 'ended_at', 'status',
    ]);
    expect(await columnsOf(database, 'repetition'),
        ['id', 'set_id', 'number', 'duration_ms', 'is_correct', 'min_angle', 'max_angle']);
    expect(await columnsOf(database, 'detected_error'), ['id', 'repetition_id', 'error_code', 'offset_ms']);
    expect(await columnsOf(database, 'preference'), ['key', 'value']);
  });

  test('without an account, the phone has the anonymous owner (ADR-0002)', () async {
    expect(await storedRows(memoryDatabase(), 'local_account'), [
      {
        'user_id': 'ANONYMOUS',
        'name': null,
        'email': null,
        'role': 'user',
        'professional_type': null,
        'last_server_cursor': null,
      },
    ]);
  });

  test('deleting a set deletes its repetitions and their detected errors too', () async {
    final database = memoryDatabase();
    for (final statement in [
      "INSERT INTO workout_session VALUES ('s', 'ANONYMOUS', 0, NULL, 0, '0.2.0', 'lite', 'in_progress')",
      "INSERT INTO exercise_set VALUES ('a', 's', 'LAT_PULLDOWN', 1, NULL, NULL, NULL, 0, 0, 0, NULL, 'in_progress')",
      "INSERT INTO repetition VALUES ('r', 'a', 1, 2000, 0, 60.0, 126.0)",
      "INSERT INTO detected_error VALUES ('e', 'r', 'LPD_TORSO_SWING', 900)",
    ]) {
      await database.customStatement(statement);
    }

    await database.deleteSet('a');

    for (final table in ['detected_error', 'repetition', 'exercise_set', 'workout_session']) {
      expect(await storedRows(database, table), isEmpty, reason: table);
    }
  });
}
