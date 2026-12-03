import 'package:flutter/services.dart';

import 'research_bridge.dart';

/// [ResearchBridge] over MethodChannel `gymassistant/research`, which only the research build's
/// native side registers (ADR-0013).
class ChannelResearchBridge implements ResearchBridge {
  static const _methods = MethodChannel('gymassistant/research');

  @override
  Future<ResearchSettings> settings() async {
    final map = (await _methods.invokeMapMethod<String, Object?>('settings'))!;
    return ResearchSettings(
      recordingEnabled: map['recording_enabled']! as bool,
      participantCode: map['participant_code']! as String,
    );
  }

  @override
  Future<void> saveSettings(ResearchSettings settings) => _methods.invokeMethod<void>('setSettings', {
        'recording_enabled': settings.recordingEnabled,
        'participant_code': settings.participantCode,
      });

  @override
  Future<List<StoredRecording>> recordings() async {
    final list = (await _methods.invokeListMethod<Map<Object?, Object?>>('recordings'))!;
    return [
      for (final map in list) StoredRecording(name: map['name']! as String, sizeBytes: map['size_bytes']! as int),
    ];
  }

  @override
  Future<void> shareRecordings(List<String> names) => _methods.invokeMethod<void>('shareRecordings', {'names': names});

  @override
  Future<void> deleteRecordings(List<String> names) => _methods.invokeMethod<void>('deleteRecordings', {'names': names});
}
