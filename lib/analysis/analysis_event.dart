import 'package:flutter/foundation.dart';

import 'body.dart';
import 'repetition.dart';

/// An event from the native analysis over `gymassistant/analysis/events`
/// (Diseño §11.4): `framing`, `phase`, `error`, `repetition` and `performance`.
sealed class AnalysisEvent {
  const AnalysisEvent({required this.emittedAtMs});

  /// When Kotlin emitted the event (`t`), in wall-clock milliseconds since the epoch.
  final int emittedAtMs;
}

/// `framing`, whenever the framing check's result changes: in P08 (HU-10), where the start
/// position starts the set (HU-34), and in P09 when framing is lost or regained during the set.
final class FramingEvent extends AnalysisEvent {
  const FramingEvent({
    required super.emittedAtMs,
    required this.personDetected,
    required this.isValid,
    required this.missingPoints,
    this.measuredSide,
    required this.inStartPosition,
  });

  /// Whether the camera sees a person at all.
  final bool personDetected;

  /// Whether every required body point has been seen long enough for a set to start.
  final bool isValid;

  /// The required body points the camera does not see; all of them when no person is detected.
  final List<BodyPoint> missingPoints;

  /// The side the exercise is measured on: known while [isValid], and during a set it stays
  /// fixed even while framing is lost (ADR-0012).
  final Side? measuredSide;

  /// Whether the user holds the start position: framing is valid and the primary angle is in the
  /// exercise's start band. Reported before the set starts too.
  final bool inStartPosition;

  @override
  bool operator ==(Object other) =>
      other is FramingEvent &&
      other.emittedAtMs == emittedAtMs &&
      other.personDetected == personDetected &&
      other.isValid == isValid &&
      listEquals(other.missingPoints, missingPoints) &&
      other.measuredSide == measuredSide &&
      other.inStartPosition == inStartPosition;

  @override
  int get hashCode =>
      Object.hash(emittedAtMs, personDetected, isValid, Object.hashAll(missingPoints), measuredSide, inStartPosition);

  @override
  String toString() =>
      'FramingEvent(t: $emittedAtMs, person: $personDetected, valid: $isValid, missing: $missingPoints, side: $measuredSide, startPosition: $inStartPosition)';
}

/// `phase`, on each change of the repetition's phase during a set (DE-01): one event per phase
/// entered, in order, even when one frame goes through several.
final class PhaseEvent extends AnalysisEvent {
  const PhaseEvent({required super.emittedAtMs, required this.phase});

  final Phase phase;

  @override
  bool operator ==(Object other) => other is PhaseEvent && other.emittedAtMs == emittedAtMs && other.phase == phase;

  @override
  int get hashCode => Object.hash(emittedAtMs, phase);

  @override
  String toString() => 'PhaseEvent(t: $emittedAtMs, phase: ${phase.code})';
}

/// `repetition`, as each repetition of the set closes (HU-11).
///
/// It spans from the moment the primary angle left the start band to the moment it came back:
/// [durationMs] long, its joint angle between [minAngle] and [maxAngle] degrees.
final class RepetitionEvent extends AnalysisEvent {
  const RepetitionEvent({
    required super.emittedAtMs,
    required this.number,
    required this.durationMs,
    required this.isCorrect,
    required this.errors,
    required this.minAngle,
    required this.maxAngle,
  });

  /// Its number in the set, from 1.
  final int number;

  final int durationMs;

  /// Whether it has no detected errors.
  final bool isCorrect;

  /// The distinct posture errors confirmed during it, in the order they were first confirmed.
  final List<DetectedError> errors;

  final double minAngle;
  final double maxAngle;

  @override
  bool operator ==(Object other) =>
      other is RepetitionEvent &&
      other.emittedAtMs == emittedAtMs &&
      other.number == number &&
      other.durationMs == durationMs &&
      other.isCorrect == isCorrect &&
      listEquals(other.errors, errors) &&
      other.minAngle == minAngle &&
      other.maxAngle == maxAngle;

  @override
  int get hashCode => Object.hash(emittedAtMs, number, durationMs, isCorrect, Object.hashAll(errors), minAngle, maxAngle);

  @override
  String toString() =>
      'RepetitionEvent(t: $emittedAtMs, number: $number, duration_ms: $durationMs, correct: $isCorrect, errors: $errors, angles: $minAngle–$maxAngle)';
}

/// `error`, as the native analysis confirms a posture error during a set, in silent mode too
/// (HU-16, ADR-0007).
final class ErrorEvent extends AnalysisEvent {
  const ErrorEvent({required super.emittedAtMs, required this.errorCode, required this.priority, required this.capturedAtMs});

  final ErrorCode errorCode;

  /// Its rule's priority, 1 the highest: 1 sounds the alert tone, 2 the soft one.
  final int priority;

  /// When the frame that confirmed it was captured, in wall-clock milliseconds since the epoch,
  /// like [emittedAtMs]: the start of the alert latency (RNF-01).
  final int capturedAtMs;

  @override
  bool operator ==(Object other) =>
      other is ErrorEvent &&
      other.emittedAtMs == emittedAtMs &&
      other.errorCode == errorCode &&
      other.priority == priority &&
      other.capturedAtMs == capturedAtMs;

  @override
  int get hashCode => Object.hash(emittedAtMs, errorCode, priority, capturedAtMs);

  @override
  String toString() => 'ErrorEvent(t: $emittedAtMs, ${errorCode.code}, priority: $priority, captured_at_ms: $capturedAtMs)';
}

/// `performance`, once per second, to measure RNF-01 and RNF-02.
final class PerformanceEvent extends AnalysisEvent {
  const PerformanceEvent({required super.emittedAtMs, required this.fps, required this.captureToAnalysisMs});

  /// Frames analysed during the last second.
  final double fps;

  /// Median time from capturing a frame to having its pose, during the last second;
  /// null if no frame was analysed.
  final int? captureToAnalysisMs;

  @override
  bool operator ==(Object other) =>
      other is PerformanceEvent &&
      other.emittedAtMs == emittedAtMs &&
      other.fps == fps &&
      other.captureToAnalysisMs == captureToAnalysisMs;

  @override
  int get hashCode => Object.hash(emittedAtMs, fps, captureToAnalysisMs);

  @override
  String toString() => 'PerformanceEvent(t: $emittedAtMs, fps: $fps, latency_ms: $captureToAnalysisMs)';
}
