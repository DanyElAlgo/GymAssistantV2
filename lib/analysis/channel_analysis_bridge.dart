import 'package:flutter/services.dart';
import 'package:flutter/widgets.dart';

import '../training/exercise.dart';
import 'analysis_bridge.dart';
import 'analysis_event.dart';
import 'body.dart';
import 'repetition.dart';
import 'rom.dart';

/// [AnalysisBridge] over the native channels of Diseño §11.4.
class ChannelAnalysisBridge implements AnalysisBridge {
  static const _methods = MethodChannel('gymassistant/analysis');
  static const _events = EventChannel('gymassistant/analysis/events');
  static const _cameraViewType = 'gymassistant/camera-view';

  /// One native subscription shared by every listener: Kotlin keeps a single event sink, so a
  /// second channel subscription would replace the first.
  @override
  late final Stream<AnalysisEvent> events =
      _events.receiveBroadcastStream().map(_parseEvent).where((event) => event != null).cast<AnalysisEvent>();

  @override
  Widget cameraView({required VoidCallback onCreated}) => AndroidView(
        viewType: _cameraViewType,
        onPlatformViewCreated: (_) => onCreated(),
      );

  @override
  Future<void> startCamera({CameraLens lens = CameraLens.front}) => _invoke('startCamera', {'lens': lens.code});

  @override
  Future<void> checkFraming({required Exercise exercise, required String rulesVersion}) =>
      _invoke('checkFraming', {'exercise': exercise.code, 'rulesVersion': rulesVersion});

  @override
  Future<void> startSet({required Exercise exercise, required bool silentMode, required String rulesVersion}) =>
      _invoke('startSet', {'exercise': exercise.code, 'silentMode': silentMode, 'rulesVersion': rulesVersion});

  @override
  Future<SetSummary> stopSet() async {
    final summary = await _invoke<Map<Object?, Object?>>('stopSet');
    return SetSummary(totalRepetitions: summary!['total_repetitions']! as int, correctRepetitions: summary['correct_repetitions']! as int);
  }

  @override
  Future<void> startRomMode({required RomMovement movement, required Side side, required String romRulesVersion}) =>
      _invoke('startRomMode', {'movement': movement.code, 'side': side.code, 'romRulesVersion': romRulesVersion});

  @override
  Future<void> stopRomMode() => _invoke('stopRomMode');

  @override
  Future<void> releaseCamera() => _invoke('releaseCamera');

  @override
  Future<AnalysisCapabilities> capabilities() async {
    final map = await _invoke<Map<Object?, Object?>>('capabilities');
    return AnalysisCapabilities(
      modelVariant: ModelVariant.fromCode(map!['model_variant'] as String?),
      analysisWidth: map['analysis_width'] as int?,
      analysisHeight: map['analysis_height'] as int?,
      fps: (map['fps'] as num?)?.toDouble(),
    );
  }

  Future<T?> _invoke<T>(String method, [Map<String, Object?>? arguments]) async {
    try {
      return await _methods.invokeMethod<T>(method, arguments);
    } on PlatformException catch (e) {
      throw AnalysisException(AnalysisErrorCode.fromCode(e.code), e.message);
    }
  }

  /// The typed event, or null for a type this version of the app doesn't handle yet.
  static AnalysisEvent? _parseEvent(Object? raw) {
    final map = raw! as Map<Object?, Object?>;
    final emittedAtMs = map['t']! as int;
    return switch (map['type']) {
      'framing' => FramingEvent(
          emittedAtMs: emittedAtMs,
          personDetected: map['person_detected']! as bool,
          isValid: map['is_valid']! as bool,
          // Both sides list the same body points; one this version doesn't know is left out.
          missingPoints: (map['missing_points']! as List<Object?>).map((code) => BodyPoint.fromCode(code! as String)).nonNulls.toList(),
          measuredSide: Side.fromCode(map['measured_side'] as String?),
          inStartPosition: map['in_start_position']! as bool,
        ),
      'phase' => switch (Phase.fromCode(map['phase'] as String?)) {
          final phase? => PhaseEvent(emittedAtMs: emittedAtMs, phase: phase),
          null => null,
        },
      'repetition' => RepetitionEvent(
          emittedAtMs: emittedAtMs,
          number: map['number']! as int,
          durationMs: map['duration_ms']! as int,
          isCorrect: map['is_correct']! as bool,
          errors: _detectedErrors(map['errors']! as List<Object?>, map['error_offsets_ms']! as List<Object?>),
          minAngle: (map['min_angle']! as num).toDouble(),
          maxAngle: (map['max_angle']! as num).toDouble(),
        ),
      'error' => switch (ErrorCode.fromCode(map['error_code'] as String?)) {
          final errorCode? => ErrorEvent(
              emittedAtMs: emittedAtMs,
              errorCode: errorCode,
              priority: map['priority']! as int,
              capturedAtMs: map['captured_at_ms']! as int,
            ),
          // An error this version doesn't know is left out.
          null => null,
        },
      'performance' => PerformanceEvent(
          emittedAtMs: emittedAtMs,
          fps: (map['fps']! as num).toDouble(),
          captureToAnalysisMs: map['latency_ms'] as int?,
        ),
      _ => null,
    };
  }

  /// A repetition's errors, from its codes and their offsets, one per code. An error this
  /// version doesn't know is left out, with its offset.
  static List<DetectedError> _detectedErrors(List<Object?> codes, List<Object?> offsetsMs) => [
        for (final (index, code) in codes.indexed)
          if (ErrorCode.fromCode(code! as String) case final errorCode?)
            DetectedError(errorCode, offsetMs: offsetsMs[index]! as int),
      ];
}
