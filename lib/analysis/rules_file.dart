import 'dart:convert';

import 'package:flutter/services.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../training/exercise.dart';
import 'repetition.dart';

/// What Dart reads of a shipped rules file (ADR-0006): each exercise's posture rules, by error
/// code with their priority, in the file's order. The native analysis reads and validates the
/// thresholds; Dart only needs to rank errors for the set summary.
class RulesFile {
  RulesFile._(this.version, this._ranks);

  /// Reads the rules file [json]; it is trusted, since the native analysis refuses an invalid one.
  factory RulesFile.parse(String json) {
    final root = jsonDecode(json) as Map<String, Object?>;
    final ranks = <Exercise, List<({ErrorCode errorCode, int priority})>>{};
    for (final entry in (root['exercises']! as List<Object?>).cast<Map<String, Object?>>()) {
      final exercise = Exercise.fromCode(entry['code']! as String);
      if (exercise == null) continue;
      ranks[exercise] = [
        for (final rule in (entry['rules']! as List<Object?>).cast<Map<String, Object?>>())
          if (ErrorCode.fromCode(rule['error_code'] as String?) case final errorCode?)
            (errorCode: errorCode, priority: rule['priority']! as int),
      ];
    }
    return RulesFile._(root['version']! as String, ranks);
  }

  final String version;
  final Map<Exercise, List<({ErrorCode errorCode, int priority})>> _ranks;

  /// The most frequent error among [errors] of a set of [exercise] (HU-17): a tie goes to the
  /// higher priority (1 the highest), then to the rule that comes first in the file. Null when
  /// there are no errors.
  ErrorCode? mostFrequentError(Exercise exercise, Iterable<ErrorCode> errors) {
    final counts = <ErrorCode, int>{};
    for (final error in errors) {
      counts[error] = (counts[error] ?? 0) + 1;
    }
    if (counts.isEmpty) return null;
    final rules = _ranks[exercise] ?? const [];
    // An error the file doesn't list for the exercise ranks after those it does.
    int position(ErrorCode error) => switch (rules.indexWhere((rule) => rule.errorCode == error)) { -1 => rules.length, final i => i };
    int priority(ErrorCode error) => switch (position(error)) { final i when i < rules.length => rules[i].priority, _ => 1 << 30 };
    return (counts.keys.toList()
          ..sort((a, b) {
            final byCount = counts[b]!.compareTo(counts[a]!);
            if (byCount != 0) return byCount;
            final byPriority = priority(a).compareTo(priority(b));
            return byPriority != 0 ? byPriority : position(a).compareTo(position(b));
          }))
        .first;
  }
}

/// The shipped rules file of a version, from the app's assets.
final rulesFileProvider = FutureProvider.family<RulesFile, String>(
  (ref, version) async => RulesFile.parse(await rootBundle.loadString('assets/rules/rules_v$version.json')),
);
