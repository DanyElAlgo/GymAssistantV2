import 'package:drift/drift.dart';
import 'package:drift_flutter/drift_flutter.dart';

import 'package:uuid/uuid.dart';

import '../analysis/analysis_bridge.dart';
import '../analysis/repetition.dart' show DetectedError, ErrorCode;
import '../training/exercise.dart';
import '../workout/workout.dart';
import '../workout/workout_repository.dart';

part 'local_database.g.dart';

/// The account active on the phone: one row (Diseño §12.3).
@DataClassName('LocalAccountRow')
class LocalAccounts extends Table {
  @override
  String get tableName => 'local_account';

  /// The account's UUID, or [anonymousUserId].
  TextColumn get userId => text()();
  TextColumn get name => text().nullable()();
  TextColumn get email => text().nullable()();
  TextColumn get role => text()();
  TextColumn get professionalType => text().nullable()();
  IntColumn get lastServerCursor => integer().nullable()();

  @override
  Set<Column> get primaryKey => {userId};
}

@UseRowClass(WorkoutSession, generateInsertable: true)
class WorkoutSessions extends Table {
  @override
  String get tableName => 'workout_session';

  TextColumn get id => text()();
  TextColumn get userId => text().references(LocalAccounts, #userId)();
  IntColumn get startedAt => integer().map(const _UtcMilliseconds())();
  IntColumn get endedAt => integer().map(const _UtcMilliseconds()).nullable()();
  BoolColumn get silentMode => boolean()();
  TextColumn get rulesVersion => text()();
  TextColumn get poseModel => text().map(const _PoseModel())();
  TextColumn get status => text().map(const _RecordStatus())();

  @override
  Set<Column> get primaryKey => {id};
}

@UseRowClass(ExerciseSet, generateInsertable: true)
class ExerciseSets extends Table {
  @override
  String get tableName => 'exercise_set';

  TextColumn get id => text()();
  TextColumn get sessionId => text().references(WorkoutSessions, #id, onDelete: KeyAction.cascade)();
  TextColumn get exercise => text().named('exercise_code').map(const _ExerciseCode())();
  IntColumn get position => integer()();
  RealColumn get weightKg => real().nullable()();
  IntColumn get rir => integer().nullable()();
  IntColumn get discomfort => integer().nullable()();
  IntColumn get totalReps => integer()();
  IntColumn get correctReps => integer()();
  IntColumn get startedAt => integer().map(const _UtcMilliseconds())();
  IntColumn get endedAt => integer().map(const _UtcMilliseconds()).nullable()();
  TextColumn get status => text().map(const _RecordStatus())();

  @override
  Set<Column> get primaryKey => {id};
}

@UseRowClass(Repetition, generateInsertable: true)
class Repetitions extends Table {
  @override
  String get tableName => 'repetition';

  TextColumn get id => text()();
  TextColumn get setId => text().references(ExerciseSets, #id, onDelete: KeyAction.cascade)();
  IntColumn get number => integer()();
  IntColumn get durationMs => integer()();
  BoolColumn get isCorrect => boolean()();
  RealColumn get minAngle => real()();
  RealColumn get maxAngle => real()();

  @override
  Set<Column> get primaryKey => {id};

  @override
  List<Set<Column>> get uniqueKeys => [
        {setId, number},
      ];
}

@DataClassName('DetectedErrorRow')
class DetectedErrors extends Table {
  @override
  String get tableName => 'detected_error';

  TextColumn get id => text()();
  TextColumn get repetitionId => text().references(Repetitions, #id, onDelete: KeyAction.cascade)();
  TextColumn get errorCode => text()();
  IntColumn get offsetMs => integer()();

  @override
  Set<Column> get primaryKey => {id};
}

/// The user's options on this phone, as text (Diseño §12.3).
@DataClassName('PreferenceRow')
class Preferences extends Table {
  @override
  String get tableName => 'preference';

  TextColumn get key => text()();
  TextColumn get value => text()();

  @override
  Set<Column> get primaryKey => {key};
}

/// The phone's SQLite database (Diseño §8.2): only the tables F2 uses; `outbox`, `goal` and
/// `link` arrive with a migration in F3. Identifiers are UUID v4 generated in Dart, times are
/// milliseconds since the epoch in UTC, and booleans are 0 or 1 (Diseño §8.4).
@DriftDatabase(tables: [LocalAccounts, WorkoutSessions, ExerciseSets, Repetitions, DetectedErrors, Preferences])
class LocalDatabase extends _$LocalDatabase implements WorkoutRepository {
  /// The database over [executor]; tests pass an in-memory one.
  LocalDatabase(super.executor);

  /// The database file on the phone.
  LocalDatabase.onPhone() : super(driftDatabase(name: 'gymassistant'));

  static const _uuid = Uuid();

  @override
  int get schemaVersion => 1;

  @override
  MigrationStrategy get migration => MigrationStrategy(
        onCreate: (m) async {
          await m.createAll();
          // Without an account, everything belongs to the anonymous owner (ADR-0002).
          await into(localAccounts).insert(LocalAccountsCompanion.insert(userId: anonymousUserId, role: 'user'));
        },
        // SQLite leaves foreign keys off unless each connection asks for them.
        beforeOpen: (details) => customStatement('PRAGMA foreign_keys = ON'),
      );

  /// The value of the preference [key], or null if it was never set.
  Future<String?> preference(String key) async =>
      (await (select(preferences)..where((row) => row.key.equals(key))).getSingleOrNull())?.value;

  Future<void> setPreference(String key, String value) =>
      into(preferences).insertOnConflictUpdate(PreferencesCompanion.insert(key: key, value: value));

  /// Adds the preferences in [values] whose key has no value yet; the others keep theirs.
  Future<void> addMissingPreferences(Map<String, String> values) => batch((batch) => batch.insertAll(
        preferences,
        [for (final MapEntry(:key, :value) in values.entries) PreferencesCompanion.insert(key: key, value: value)],
        mode: InsertMode.insertOrIgnore,
      ));

  @override
  Future<WorkoutSession?> openSession() =>
      (select(workoutSessions)..where((session) => session.status.equalsValue(RecordStatus.inProgress)))
          .getSingleOrNull();

  @override
  Future<void> saveSession(WorkoutSession session) =>
      into(workoutSessions).insertOnConflictUpdate(session.toInsertable());

  @override
  Future<WorkoutSession?> sessionById(String id) =>
      (select(workoutSessions)..where((session) => session.id.equals(id))).getSingleOrNull();

  @override
  Future<List<ExerciseSet>> setsOf(String sessionId) => (select(exerciseSets)
        ..where((set) => set.sessionId.equals(sessionId))
        ..orderBy([(set) => OrderingTerm(expression: set.position)]))
      .get();

  @override
  Future<void> saveSet(ExerciseSet set) => into(exerciseSets).insertOnConflictUpdate(set.toInsertable());

  @override
  Future<ExerciseSet?> setById(String id) =>
      (select(exerciseSets)..where((set) => set.id.equals(id))).getSingleOrNull();

  @override
  Future<ExerciseSet?> activeSet() => (select(exerciseSets)
        ..where((set) => set.status.equalsValue(RecordStatus.inProgress))
        ..orderBy([(set) => OrderingTerm.desc(set.startedAt)])
        ..limit(1))
      .getSingleOrNull();

  @override
  Future<void> deleteSet(String id) => transaction(() async {
        final set = await setById(id);
        if (set == null) return;
        // Its repetitions and their detected errors go with it (ON DELETE CASCADE).
        await (delete(exerciseSets)..where((row) => row.id.equals(id))).go();
        if ((await setsOf(set.sessionId)).isEmpty) {
          await (delete(workoutSessions)..where((session) => session.id.equals(set.sessionId))).go();
        }
      });

  @override
  Future<List<Repetition>> repetitionsOf(String setId) => (select(repetitions)
        ..where((repetition) => repetition.setId.equals(setId))
        ..orderBy([(repetition) => OrderingTerm(expression: repetition.number)]))
      .get();

  @override
  Future<List<ErrorCode>> errorsOf(String setId) async {
    final query = select(detectedErrors).join([innerJoin(repetitions, repetitions.id.equalsExp(detectedErrors.repetitionId))])
      ..where(repetitions.setId.equals(setId))
      ..orderBy([OrderingTerm(expression: repetitions.number)]);
    return [for (final row in await query.get()) ?ErrorCode.fromCode(row.readTable(detectedErrors).errorCode)];
  }

  @override
  Future<void> saveRepetition(Repetition repetition, {required List<DetectedError> errors, required DateTime setEndedAt}) =>
      transaction(() async {
        await into(repetitions).insert(repetition.toInsertable());
        for (final error in errors) {
          await into(detectedErrors).insert(DetectedErrorsCompanion.insert(
            id: _uuid.v4(),
            repetitionId: repetition.id,
            errorCode: error.errorCode.code,
            offsetMs: error.offsetMs,
          ));
        }
        await (update(exerciseSets)..where((set) => set.id.equals(repetition.setId)))
            .write(ExerciseSetsCompanion(endedAt: Value(setEndedAt)));
      });
}

/// A moment as milliseconds since the epoch, in UTC (Diseño §8.4).
class _UtcMilliseconds extends TypeConverter<DateTime, int> {
  const _UtcMilliseconds();

  @override
  DateTime fromSql(int fromDb) => DateTime.fromMillisecondsSinceEpoch(fromDb, isUtc: true);

  @override
  int toSql(DateTime value) => value.millisecondsSinceEpoch;
}

class _ExerciseCode extends TypeConverter<Exercise, String> {
  const _ExerciseCode();

  @override
  Exercise fromSql(String fromDb) => Exercise.fromCode(fromDb)!;

  @override
  String toSql(Exercise value) => value.code;
}

class _RecordStatus extends TypeConverter<RecordStatus, String> {
  const _RecordStatus();

  @override
  RecordStatus fromSql(String fromDb) => RecordStatus.values.firstWhere((status) => status.code == fromDb);

  @override
  String toSql(RecordStatus value) => value.code;
}

/// The `pose_model` values of Diseño §12.1, which are lowercase, unlike the channel's.
class _PoseModel extends TypeConverter<ModelVariant, String> {
  const _PoseModel();

  @override
  ModelVariant fromSql(String fromDb) => switch (fromDb) {
        'lite' => ModelVariant.lite,
        'full' => ModelVariant.full,
        _ => throw ArgumentError.value(fromDb, 'pose_model'),
      };

  @override
  String toSql(ModelVariant value) => switch (value) {
        ModelVariant.lite => 'lite',
        ModelVariant.full => 'full',
      };
}
