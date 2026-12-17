import 'package:flutter_riverpod/flutter_riverpod.dart';

import 'local_database.dart';

/// The phone's database; tests override it with one in memory.
final localDatabaseProvider = Provider<LocalDatabase>((ref) {
  final database = LocalDatabase.onPhone();
  ref.onDispose(database.close);
  return database;
});
