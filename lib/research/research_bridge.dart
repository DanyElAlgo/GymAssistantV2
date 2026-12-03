/// Research build only (ADR-0013): the app's way into the native landmark recordings and their
/// settings. [ChannelResearchBridge] talks to Kotlin, and tests use a fake.
///
/// Native failures arrive as [PlatformException]s.
abstract interface class ResearchBridge {
  /// Whether sets are recorded, and the participant code their recordings carry.
  Future<ResearchSettings> settings();

  /// Saves [settings]; the participant code must pass [isValidParticipantCode].
  Future<void> saveSettings(ResearchSettings settings);

  /// The finished recordings on this phone, newest first.
  Future<List<StoredRecording>> recordings();

  /// Opens the Android share sheet with the recordings [names] and returns once it is open.
  Future<void> shareRecordings(List<String> names);

  /// Deletes the recordings [names] from the phone.
  Future<void> deleteRecordings(List<String> names);
}

/// Whether each set is recorded, and the participant code its recordings carry.
class ResearchSettings {
  const ResearchSettings({required this.recordingEnabled, required this.participantCode});

  final bool recordingEnabled;
  final String participantCode;

  ResearchSettings copyWith({bool? recordingEnabled, String? participantCode}) => ResearchSettings(
        recordingEnabled: recordingEnabled ?? this.recordingEnabled,
        participantCode: participantCode ?? this.participantCode,
      );

  @override
  bool operator ==(Object other) =>
      other is ResearchSettings && other.recordingEnabled == recordingEnabled && other.participantCode == participantCode;

  @override
  int get hashCode => Object.hash(recordingEnabled, participantCode);

  @override
  String toString() => 'ResearchSettings($recordingEnabled, $participantCode)';
}

/// A finished landmark recording on the phone.
class StoredRecording {
  const StoredRecording({required this.name, required this.sizeBytes});

  /// The file name, which starts with the set's date and time.
  final String name;
  final int sizeBytes;

  @override
  bool operator ==(Object other) => other is StoredRecording && other.name == name && other.sizeBytes == sizeBytes;

  @override
  int get hashCode => Object.hash(name, sizeBytes);

  @override
  String toString() => 'StoredRecording($name, $sizeBytes)';
}

/// The longest participant code, as the native side accepts it: as long as the account's
/// `research_code` (Diseño §8, `varchar(12)`), which it can become.
const maxParticipantCodeLength = 12;

/// A participant code is letters, digits, hyphens or underscores, so it is never an email and
/// fits in a file name; the native side refuses any other.
bool isValidParticipantCode(String code) => RegExp('^[A-Za-z0-9_-]{1,$maxParticipantCodeLength}\$').hasMatch(code);
