import 'dart:async';

import 'package:flutter/foundation.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:uuid/uuid.dart';

import '../analysis/analysis_bridge.dart';
import '../analysis/analysis_event.dart';
import '../analysis/analysis_providers.dart';
import '../analysis/repetition.dart' show ErrorCode;
import '../analysis/rules_file.dart';
import '../analysis/rules_version.dart';
import '../storage/storage_providers.dart';
import '../training/exercise.dart';
import 'workout.dart';
import 'workout_repository.dart';

/// Records the sets of a workout session as they happen (Diseño §4.2, `WorkoutService`; DS-01).
class WorkoutService {
  /// [clock] gives the wall-clock time in milliseconds since the epoch; [rulesFile] reads the
  /// shipped rules file of a version.
  WorkoutService({required this._repository, required this._bridge, required this._clock, required this._rulesFile});

  final WorkoutRepository _repository;
  final AnalysisBridge _bridge;
  final int Function() _clock;
  final Future<RulesFile> Function(String version) _rulesFile;

  static const _uuid = Uuid();

  /// The set this run of the app started, until it is finished or discarded.
  String? _setId;

  StreamSubscription<AnalysisEvent>? _repetitionEvents;

  /// The repetitions being saved, in the order their events arrived.
  Future<void> _saving = Future.value();

  DateTime _now() => DateTime.fromMillisecondsSinceEpoch(_clock(), isUtc: true);

  /// Saves a new set of [exercise] in progress, inside the open workout session or a new one,
  /// and starts it in the native analysis. From then on, each repetition is saved as soon as its
  /// event arrives (RNF-06). Throws [AnalysisException] as [AnalysisBridge.startSet] does, and
  /// then nothing of the set stays saved.
  Future<void> startSet(Exercise exercise) async {
    final session = await _repository.openSession() ?? await _startSession();
    final sets = await _repository.setsOf(session.id);
    final set = ExerciseSet(
      id: _uuid.v4(),
      sessionId: session.id,
      exercise: exercise,
      position: sets.length + 1,
      totalReps: 0,
      correctReps: 0,
      startedAt: _now(),
      status: RecordStatus.inProgress,
    );
    await _repository.saveSet(set);
    _setId = set.id;
    _repetitionEvents = _bridge.events.listen(_saveRepetition);
    try {
      // A workout session is measured with one rules version throughout (ADR-0006).
      await _bridge.startSet(exercise: exercise, silentMode: session.silentMode, rulesVersion: session.rulesVersion);
    } on AnalysisException {
      _stopListening();
      await _discard(set.id);
      rethrow;
    }
  }

  void _saveRepetition(AnalysisEvent event) {
    final setId = _setId;
    if (event is! RepetitionEvent || setId == null) return;
    final repetition = Repetition(
      id: _uuid.v4(),
      setId: setId,
      number: event.number,
      durationMs: event.durationMs,
      isCorrect: event.isCorrect,
      minAngle: event.minAngle,
      maxAngle: event.maxAngle,
    );
    final closedAt = _now();
    _saving = _saving
        .then((_) => _repository.saveRepetition(repetition, errors: event.errors, setEndedAt: closedAt))
        .catchError((Object error, StackTrace stack) => FlutterError.reportError(FlutterErrorDetails(
              exception: error,
              stack: stack,
              library: 'workout',
              context: ErrorDescription('while saving repetition ${event.number}'),
            )));
  }

  /// Ends the running set: stops the native analysis, which discards the repetition in
  /// progress, and waits until every closed repetition is saved. Returns the id of the ended
  /// set, for P10 to finish it, or null when it had no repetitions and was discarded.
  Future<String?> stopSet() async {
    final setId = _setId ?? (throw StateError('No set is running'));
    await _stopAnalysis();
    if ((await _repository.repetitionsOf(setId)).isEmpty) {
      await _discard(setId);
      return null;
    }
    final set = (await _repository.setById(setId))!;
    await _repository.saveSet(set.copyWith(endedAt: _now()));
    return setId;
  }

  /// Ends the running set without keeping it: stops the native analysis and deletes the set
  /// with its repetitions, and the workout session if the set was its only one.
  Future<void> discardSet() async {
    final setId = _setId ?? (throw StateError('No set is running'));
    await _stopAnalysis();
    await _discard(setId);
  }

  /// What P10 shows of the set [setId], or null if that set is no longer open.
  Future<EndedSet?> endedSet(String setId) async {
    final set = await _repository.setById(setId);
    if (set == null || set.status == RecordStatus.finished) return null;
    final repetitions = await _repository.repetitionsOf(setId);
    final sets = await _repository.setsOf(set.sessionId);
    final earlier = sets.where((other) => other.exercise == set.exercise && other.status == RecordStatus.finished);
    // A workout session is measured with one rules version throughout (ADR-0006).
    final rules = await _rulesFile((await _repository.sessionById(set.sessionId))!.rulesVersion);
    return EndedSet(
      id: set.id,
      exercise: set.exercise,
      totalRepetitions: repetitions.length,
      correctRepetitions: repetitions.where((repetition) => repetition.isCorrect).length,
      mostFrequentError: rules.mostFrequentError(set.exercise, await _repository.errorsOf(setId)),
      lastWeightKg: earlier.lastOrNull?.weightKg,
    );
  }

  /// Records the weight, RIR and discomfort of the ended set [setId] and leaves it finished,
  /// with its repetition counts (HU-18).
  Future<void> finishSet(String setId, {required double weightKg, required int rir, int? discomfort}) async {
    final set = (await _repository.setById(setId))!;
    final repetitions = await _repository.repetitionsOf(setId);
    await _repository.saveSet(set.copyWith(
      weightKg: weightKg,
      rir: rir,
      discomfort: discomfort,
      totalReps: repetitions.length,
      correctReps: repetitions.where((repetition) => repetition.isCorrect).length,
      status: RecordStatus.finished,
    ));
    if (_setId == setId) _setId = null;
  }

  /// A set an earlier run of the app left in progress, when it closed unexpectedly during the
  /// set or before P10 saved it (RNF-06). The user closes it on P10 with what was recorded, or
  /// discards it; it is never resumed. One without repetitions is discarded here, unasked.
  Future<EndedSet?> interruptedSet() async {
    final set = await _repository.activeSet();
    if (set == null || set.id == _setId) return null;
    final endedSet = (await this.endedSet(set.id))!;
    if (endedSet.totalRepetitions > 0) return endedSet;
    await _discard(set.id);
    return null;
  }

  /// Deletes the interrupted set [setId] with its repetitions, and its workout session if the
  /// set was its only one.
  Future<void> discardInterruptedSet(String setId) => _discard(setId);

  Future<void> _stopAnalysis() async {
    try {
      await _bridge.stopSet();
    } on AnalysisException {
      // The native side has no set running, so no other repetition can arrive.
    }
    _stopListening();
    await _saving;
  }

  void _stopListening() {
    // Cancelling a broadcast subscription takes effect at once; its future needs no wait.
    unawaited(_repetitionEvents?.cancel());
    _repetitionEvents = null;
  }

  Future<void> _discard(String setId) async {
    await _repository.deleteSet(setId);
    if (_setId == setId) _setId = null;
  }

  /// A workout session starts with its first set.
  Future<WorkoutSession> _startSession() async {
    final session = WorkoutSession(
      id: _uuid.v4(),
      userId: anonymousUserId,
      startedAt: _now(),
      silentMode: false,
      rulesVersion: activeRulesVersion,
      poseModel: (await _bridge.capabilities()).modelVariant ??
          (throw const AnalysisException(AnalysisErrorCode.unknown, 'The pose model is not loaded')),
      status: RecordStatus.inProgress,
    );
    await _repository.saveSession(session);
    return session;
  }
}

/// A set that ended and waits on P10 for its weight, RIR and discomfort, with its summary
/// (HU-17).
class EndedSet {
  const EndedSet({
    required this.id,
    required this.exercise,
    required this.totalRepetitions,
    required this.correctRepetitions,
    this.mostFrequentError,
    this.lastWeightKg,
  });

  final String id;
  final Exercise exercise;
  final int totalRepetitions;

  /// The repetitions without detected errors.
  final int correctRepetitions;

  /// Its most frequent detected error, a tie going to the higher priority and then to the
  /// earlier rule in the rules file; null when it has none.
  final ErrorCode? mostFrequentError;

  /// The weight of the last finished set of the same exercise in the workout session, which
  /// P10 starts with; null when there is none.
  final double? lastWeightKg;
}

final workoutServiceProvider = Provider<WorkoutService>((ref) => WorkoutService(
      repository: ref.watch(localDatabaseProvider),
      bridge: ref.watch(analysisBridgeProvider),
      clock: ref.watch(wallClockMsProvider),
      rulesFile: (version) => ref.read(rulesFileProvider(version).future),
    ));
