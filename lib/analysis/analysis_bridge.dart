import 'package:flutter/widgets.dart';

import '../training/exercise.dart';
import 'analysis_event.dart';
import 'body.dart';
import 'rom.dart';

/// The app's only way into the native analysis (Diseño §4.2, §11.4).
///
/// Screens depend on this interface; [ChannelAnalysisBridge] talks to Kotlin, and tests use a
/// fake. No image ever crosses it (RNF-07, ADR-0005): it carries commands, events and the
/// native camera view.
abstract interface class AnalysisBridge {
  /// The native camera preview with the skeleton (PlatformView `gymassistant/camera-view`).
  /// [onCreated] runs once the native view exists, which [startCamera] requires.
  Widget cameraView({required VoidCallback onCreated});

  /// Starts [lens] in the camera view: the front camera for training, the rear one for ROM
  /// measurement, whose preview and skeleton are not mirrored (ADR-0011, amended). Throws
  /// [AnalysisException] with [AnalysisErrorCode.cameraPermission] or
  /// [AnalysisErrorCode.cameraInUse].
  Future<void> startCamera({CameraLens lens = CameraLens.front});

  /// Asks for `framing` events for [exercise], with the thresholds of [rulesVersion]. Throws
  /// [AnalysisException] with [AnalysisErrorCode.unknownExercise], or with
  /// [AnalysisErrorCode.invalidConfig] when that rules file is missing or invalid.
  Future<void> checkFraming({required Exercise exercise, required String rulesVersion});

  /// Starts a set of [exercise] with the thresholds of [rulesVersion]: from now until [stopSet]
  /// the measured side stays fixed, `framing` reports when framing is lost or regained, and
  /// `phase` and `repetition` follow the repetitions. Throws [AnalysisException] like
  /// [checkFraming].
  Future<void> startSet({required Exercise exercise, required bool silentMode, required String rulesVersion});

  /// Ends the set, discarding the repetition in progress, and returns the native repetition
  /// counts, as a cross-check of the `repetition` events. Throws [AnalysisException] with
  /// [AnalysisErrorCode.noActiveSet] when no set is running.
  Future<SetSummary> stopSet();

  /// Starts ROM mode (ADR-0016): from now until [stopRomMode], each frame is analysed for
  /// [movement] on [side], the side the professional chose, with the ROM rules of
  /// [romRulesVersion], and `framing` reports what is missing on that side. It ends the training
  /// analysis, if any. Throws [AnalysisException] with [AnalysisErrorCode.unknownMovement], or with
  /// [AnalysisErrorCode.invalidConfig] when that ROM rules file is missing or invalid.
  Future<void> startRomMode({required RomMovement movement, required Side side, required String romRulesVersion});

  /// Ends ROM mode, if on; the camera keeps running until [releaseCamera].
  Future<void> stopRomMode();

  /// Stops the camera and frees the pose model.
  Future<void> releaseCamera();

  /// The model variant in use, the analysis resolution and the measured fps.
  Future<AnalysisCapabilities> capabilities();

  /// Events from the native analysis.
  Stream<AnalysisEvent> get events;
}

/// The error codes of the native channel (Diseño §11.4).
enum AnalysisErrorCode {
  cameraPermission('CAMERA_PERMISSION'),
  cameraInUse('CAMERA_IN_USE'),
  unknownExercise('UNKNOWN_EXERCISE'),
  invalidConfig('INVALID_CONFIG'),
  noActiveSet('NO_ACTIVE_SET'),
  unknownMovement('UNKNOWN_MOVEMENT'),

  /// Any code outside the contract.
  unknown('');

  const AnalysisErrorCode(this.code);

  final String code;

  static AnalysisErrorCode fromCode(String code) =>
      values.firstWhere((value) => value.code == code, orElse: () => unknown);
}

/// A command the native analysis refused.
class AnalysisException implements Exception {
  const AnalysisException(this.code, [this.message]);

  final AnalysisErrorCode code;
  final String? message;

  @override
  String toString() => 'AnalysisException(${code.name}${message == null ? '' : ': $message'})';
}

/// The MediaPipe Pose Landmarker models the app ships.
enum ModelVariant {
  lite('LITE'),
  full('FULL');

  const ModelVariant(this.code);

  final String code;

  static ModelVariant? fromCode(String? code) {
    for (final variant in values) {
      if (variant.code == code) return variant;
    }
    return null;
  }
}

/// Diseño §11.4 `capabilities`.
class AnalysisCapabilities {
  const AnalysisCapabilities({required this.modelVariant, this.analysisWidth, this.analysisHeight, this.fps});

  final ModelVariant? modelVariant;

  /// Size of the analysed frames, upright; null before the first frame.
  final int? analysisWidth;
  final int? analysisHeight;

  /// The latest measured fps; null before the first measurement.
  final double? fps;
}

/// Diseño §11.4 `stopSet`: the native repetition counts.
class SetSummary {
  const SetSummary({required this.totalRepetitions, required this.correctRepetitions});

  final int totalRepetitions;
  final int correctRepetitions;
}
