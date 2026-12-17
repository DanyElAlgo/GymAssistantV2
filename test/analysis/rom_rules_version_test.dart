import 'dart:io';

import 'package:flutter_test/flutter_test.dart';
import 'package:gymassistant/analysis/rom_rules_version.dart';
import 'package:gymassistant/analysis/rules_version.dart';

void main() {
  test('the active ROM rules version is a ROM rules file the app ships', () {
    expect(File('assets/rules/rom_v$activeRomRulesVersion.json').existsSync(), isTrue);
  });

  test('the ROM rules version is its own constant, apart from the training rules', () {
    expect(File('assets/rules/rules_v$activeRomRulesVersion.json').existsSync(), activeRomRulesVersion == activeRulesVersion);
  });
}
