import '../analysis/repetition.dart' show DetectedError, ErrorCode;
import 'workout.dart';

/// Where workout sessions, sets and repetitions are kept (Diseño §4.2, `WorkoutRepository`).
/// `LocalDatabase` implements it over the phone's SQLite database.
abstract interface class WorkoutRepository {
  /// The workout session still in progress, if any.
  Future<WorkoutSession?> openSession();

  Future<void> saveSession(WorkoutSession session);

  Future<WorkoutSession?> sessionById(String id);

  /// The sets of the workout session [sessionId], by position.
  Future<List<ExerciseSet>> setsOf(String sessionId);

  Future<ExerciseSet?> setById(String id);

  /// The set still in progress, if any; the latest one if somehow there are several.
  Future<ExerciseSet?> activeSet();

  /// Inserts [set], or replaces the set with its id.
  Future<void> saveSet(ExerciseSet set);

  /// Deletes the set [id] with its repetitions and their detected errors, and its workout
  /// session if no other set is left in it.
  Future<void> deleteSet(String id);

  /// The repetitions of the set [setId], by number.
  Future<List<Repetition>> repetitionsOf(String setId);

  /// The detected errors of every repetition of the set [setId], one per repetition they occurred in.
  Future<List<ErrorCode>> errorsOf(String setId);

  /// Inserts [repetition] with its detected [errors] and moves the end of its set to
  /// [setEndedAt], together.
  Future<void> saveRepetition(Repetition repetition, {required List<DetectedError> errors, required DateTime setEndedAt});
}
