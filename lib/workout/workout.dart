import '../analysis/analysis_bridge.dart';
import '../training/exercise.dart';

/// The owner of everything recorded without an account (ADR-0002).
const anonymousUserId = 'ANONYMOUS';

/// Whether a workout session or a set is still open (Diseño §12.1, `record_status`).
enum RecordStatus {
  inProgress('in_progress'),
  finished('finished');

  const RecordStatus(this.code);

  /// The value stored in the database.
  final String code;
}

/// One visit to the gym (Diseño §4.2, `WorkoutSession`): it starts with its first set.
class WorkoutSession {
  const WorkoutSession({
    required this.id,
    required this.userId,
    required this.startedAt,
    this.endedAt,
    required this.silentMode,
    required this.rulesVersion,
    required this.poseModel,
    required this.status,
  });

  /// A UUID v4 generated on the phone.
  final String id;

  /// The owner: the account's id, or [anonymousUserId] without an account.
  final String userId;

  final DateTime startedAt;

  /// Null while the workout session is open.
  final DateTime? endedAt;

  final bool silentMode;

  /// The rules version its sets are measured with (ADR-0006).
  final String rulesVersion;

  final ModelVariant poseModel;

  final RecordStatus status;
}

/// A run of consecutive repetitions of one exercise (Diseño §4.2, `ExerciseSet`).
///
/// It is `in_progress` from its start until the user records its weight, RIR and discomfort on
/// P10, which leaves it `finished`.
class ExerciseSet {
  const ExerciseSet({
    required this.id,
    required this.sessionId,
    required this.exercise,
    required this.position,
    this.weightKg,
    this.rir,
    this.discomfort,
    required this.totalReps,
    required this.correctReps,
    required this.startedAt,
    this.endedAt,
    required this.status,
  });

  /// A UUID v4 generated on the phone.
  final String id;

  final String sessionId;
  final Exercise exercise;

  /// Its place in the workout session, from 1.
  final int position;

  /// Recorded on P10; null until then.
  final double? weightKg;
  final int? rir;

  /// Optional, from 0 to 10.
  final int? discomfort;

  /// Counted when the set is finished; 0 until then.
  final int totalReps;
  final int correctReps;

  final DateTime startedAt;

  /// When the set ended: moved to each repetition as it closes, so a set interrupted by a crash
  /// ends at its last repetition, then to the moment the user ends it.
  final DateTime? endedAt;

  final RecordStatus status;

  ExerciseSet copyWith({
    double? weightKg,
    int? rir,
    int? discomfort,
    int? totalReps,
    int? correctReps,
    DateTime? endedAt,
    RecordStatus? status,
  }) =>
      ExerciseSet(
        id: id,
        sessionId: sessionId,
        exercise: exercise,
        position: position,
        weightKg: weightKg ?? this.weightKg,
        rir: rir ?? this.rir,
        discomfort: discomfort ?? this.discomfort,
        totalReps: totalReps ?? this.totalReps,
        correctReps: correctReps ?? this.correctReps,
        startedAt: startedAt,
        endedAt: endedAt ?? this.endedAt,
        status: status ?? this.status,
      );
}

/// One complete cycle of the movement (Diseño §4.2, `Repetition`), saved as soon as its
/// `repetition` event arrives (RNF-06).
class Repetition {
  const Repetition({
    required this.id,
    required this.setId,
    required this.number,
    required this.durationMs,
    required this.isCorrect,
    required this.minAngle,
    required this.maxAngle,
  });

  /// A UUID v4 generated on the phone.
  final String id;

  final String setId;

  /// Its number in the set, from 1.
  final int number;

  final int durationMs;
  final bool isCorrect;
  final double minAngle;
  final double maxAngle;
}
