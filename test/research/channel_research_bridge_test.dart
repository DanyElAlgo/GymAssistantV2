import 'package:flutter/services.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:gymassistant/research/channel_research_bridge.dart';
import 'package:gymassistant/research/research_bridge.dart';

const methods = MethodChannel('gymassistant/research');

void main() {
  TestWidgetsFlutterBinding.ensureInitialized();
  final messenger = TestDefaultBinaryMessengerBinding.instance.defaultBinaryMessenger;
  final calls = <MethodCall>[];

  setUp(() {
    calls.clear();
    messenger.setMockMethodCallHandler(methods, (call) async {
      calls.add(call);
      return switch (call.method) {
        'settings' => {'recording_enabled': false, 'participant_code': 'P07'},
        'recordings' => [
            {'name': '20261203-101722_P07_LAT_PULLDOWN.csv.gz', 'size_bytes': 524288},
            {'name': '20261202-090000_DEV_LEG_EXTENSION.csv.gz', 'size_bytes': 1200},
          ],
        _ => null,
      };
    });
  });

  tearDown(() => messenger.setMockMethodCallHandler(methods, null));

  test('settings and recordings arrive typed', () async {
    final bridge = ChannelResearchBridge();

    expect(await bridge.settings(), const ResearchSettings(recordingEnabled: false, participantCode: 'P07'));
    expect(await bridge.recordings(), const [
      StoredRecording(name: '20261203-101722_P07_LAT_PULLDOWN.csv.gz', sizeBytes: 524288),
      StoredRecording(name: '20261202-090000_DEV_LEG_EXTENSION.csv.gz', sizeBytes: 1200),
    ]);
  });

  test('saving, sharing and deleting send the contract names and arguments', () async {
    final bridge = ChannelResearchBridge();
    const names = ['20261203-101722_P07_LAT_PULLDOWN.csv.gz'];

    await bridge.saveSettings(const ResearchSettings(recordingEnabled: true, participantCode: 'P-08'));
    await bridge.shareRecordings(names);
    await bridge.deleteRecordings(names);

    expect(calls.map((call) => call.method), ['setSettings', 'shareRecordings', 'deleteRecordings']);
    expect(calls.map((call) => call.arguments), [
      {'recording_enabled': true, 'participant_code': 'P-08'},
      {'names': names},
      {'names': names},
    ]);
  });

  test('a participant code is letters, digits, hyphens or underscores, so never an email', () {
    expect(isValidParticipantCode('DEV'), isTrue);
    expect(isValidParticipantCode('P-07_b'), isTrue);
    expect(isValidParticipantCode(''), isFalse);
    expect(isValidParticipantCode('ana@example.com'), isFalse);
    expect(isValidParticipantCode('Ana Pérez'), isFalse);
    expect(isValidParticipantCode('P' * (maxParticipantCodeLength + 1)), isFalse);
  });
}
