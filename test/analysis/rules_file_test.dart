import 'dart:io';

import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:gymassistant/analysis/repetition.dart';
import 'package:gymassistant/analysis/rules_file.dart';
import 'package:gymassistant/analysis/rules_version.dart';
import 'package:gymassistant/training/exercise.dart';

void main() {
  TestWidgetsFlutterBinding.ensureInitialized();

  test('the app reads the shipped rules file of a version from its assets', () async {
    final container = ProviderContainer();
    addTearDown(container.dispose);

    final rules = await container.read(rulesFileProvider(activeRulesVersion).future);

    expect(rules.version, activeRulesVersion);
  });

  test('the active rules file ranks the lat pulldown errors by priority', () {
    final rules = RulesFile.parse(File('assets/rules/rules_v$activeRulesVersion.json').readAsStringSync());

    expect(rules.version, activeRulesVersion);
    expect(rules.mostFrequentError(Exercise.latPulldown, [ErrorCode.lpdTorsoSwing, ErrorCode.lpdBehindNeck]), ErrorCode.lpdBehindNeck);
  });

  test('the most frequent error wins, then the higher priority, then the earlier rule in the file', () {
    final rules = RulesFile.parse('''
      {
        "version": "9.9.9",
        "exercises": [
          {
            "code": "LEG_PRESS_45",
            "rules": [
              { "error_code": "LP_FOOT_ROTATION", "priority": 2 },
              { "error_code": "LP_KNEE_LOCKOUT", "priority": 1 },
              { "error_code": "LP_KNEE_VALGUS", "priority": 1 }
            ]
          }
        ]
      }
    ''');
    const press = Exercise.legPress45;

    expect(rules.mostFrequentError(press, [ErrorCode.lpFootRotation, ErrorCode.lpFootRotation, ErrorCode.lpKneeValgus]), ErrorCode.lpFootRotation);
    expect(rules.mostFrequentError(press, [ErrorCode.lpFootRotation, ErrorCode.lpKneeValgus]), ErrorCode.lpKneeValgus);
    expect(rules.mostFrequentError(press, [ErrorCode.lpKneeValgus, ErrorCode.lpKneeLockout]), ErrorCode.lpKneeLockout);
    expect(rules.mostFrequentError(press, const []), isNull);
  });
}
