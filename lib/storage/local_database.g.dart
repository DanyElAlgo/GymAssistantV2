// GENERATED CODE - DO NOT MODIFY BY HAND

part of 'local_database.dart';

// ignore_for_file: type=lint
class $LocalAccountsTable extends LocalAccounts
    with TableInfo<$LocalAccountsTable, LocalAccountRow> {
  @override
  final GeneratedDatabase attachedDatabase;
  final String? _alias;
  $LocalAccountsTable(this.attachedDatabase, [this._alias]);
  static const VerificationMeta _userIdMeta = const VerificationMeta('userId');
  @override
  late final GeneratedColumn<String> userId = GeneratedColumn<String>(
    'user_id',
    aliasedName,
    false,
    type: DriftSqlType.string,
    requiredDuringInsert: true,
  );
  static const VerificationMeta _nameMeta = const VerificationMeta('name');
  @override
  late final GeneratedColumn<String> name = GeneratedColumn<String>(
    'name',
    aliasedName,
    true,
    type: DriftSqlType.string,
    requiredDuringInsert: false,
  );
  static const VerificationMeta _emailMeta = const VerificationMeta('email');
  @override
  late final GeneratedColumn<String> email = GeneratedColumn<String>(
    'email',
    aliasedName,
    true,
    type: DriftSqlType.string,
    requiredDuringInsert: false,
  );
  static const VerificationMeta _roleMeta = const VerificationMeta('role');
  @override
  late final GeneratedColumn<String> role = GeneratedColumn<String>(
    'role',
    aliasedName,
    false,
    type: DriftSqlType.string,
    requiredDuringInsert: true,
  );
  static const VerificationMeta _professionalTypeMeta = const VerificationMeta(
    'professionalType',
  );
  @override
  late final GeneratedColumn<String> professionalType = GeneratedColumn<String>(
    'professional_type',
    aliasedName,
    true,
    type: DriftSqlType.string,
    requiredDuringInsert: false,
  );
  static const VerificationMeta _lastServerCursorMeta = const VerificationMeta(
    'lastServerCursor',
  );
  @override
  late final GeneratedColumn<int> lastServerCursor = GeneratedColumn<int>(
    'last_server_cursor',
    aliasedName,
    true,
    type: DriftSqlType.int,
    requiredDuringInsert: false,
  );
  @override
  List<GeneratedColumn> get $columns => [
    userId,
    name,
    email,
    role,
    professionalType,
    lastServerCursor,
  ];
  @override
  String get aliasedName => _alias ?? actualTableName;
  @override
  String get actualTableName => $name;
  static const String $name = 'local_account';
  @override
  VerificationContext validateIntegrity(
    Insertable<LocalAccountRow> instance, {
    bool isInserting = false,
  }) {
    final context = VerificationContext();
    final data = instance.toColumns(true);
    if (data.containsKey('user_id')) {
      context.handle(
        _userIdMeta,
        userId.isAcceptableOrUnknown(data['user_id']!, _userIdMeta),
      );
    } else if (isInserting) {
      context.missing(_userIdMeta);
    }
    if (data.containsKey('name')) {
      context.handle(
        _nameMeta,
        name.isAcceptableOrUnknown(data['name']!, _nameMeta),
      );
    }
    if (data.containsKey('email')) {
      context.handle(
        _emailMeta,
        email.isAcceptableOrUnknown(data['email']!, _emailMeta),
      );
    }
    if (data.containsKey('role')) {
      context.handle(
        _roleMeta,
        role.isAcceptableOrUnknown(data['role']!, _roleMeta),
      );
    } else if (isInserting) {
      context.missing(_roleMeta);
    }
    if (data.containsKey('professional_type')) {
      context.handle(
        _professionalTypeMeta,
        professionalType.isAcceptableOrUnknown(
          data['professional_type']!,
          _professionalTypeMeta,
        ),
      );
    }
    if (data.containsKey('last_server_cursor')) {
      context.handle(
        _lastServerCursorMeta,
        lastServerCursor.isAcceptableOrUnknown(
          data['last_server_cursor']!,
          _lastServerCursorMeta,
        ),
      );
    }
    return context;
  }

  @override
  Set<GeneratedColumn> get $primaryKey => {userId};
  @override
  LocalAccountRow map(Map<String, dynamic> data, {String? tablePrefix}) {
    final effectivePrefix = tablePrefix != null ? '$tablePrefix.' : '';
    return LocalAccountRow(
      userId: attachedDatabase.typeMapping.read(
        DriftSqlType.string,
        data['${effectivePrefix}user_id'],
      )!,
      name: attachedDatabase.typeMapping.read(
        DriftSqlType.string,
        data['${effectivePrefix}name'],
      ),
      email: attachedDatabase.typeMapping.read(
        DriftSqlType.string,
        data['${effectivePrefix}email'],
      ),
      role: attachedDatabase.typeMapping.read(
        DriftSqlType.string,
        data['${effectivePrefix}role'],
      )!,
      professionalType: attachedDatabase.typeMapping.read(
        DriftSqlType.string,
        data['${effectivePrefix}professional_type'],
      ),
      lastServerCursor: attachedDatabase.typeMapping.read(
        DriftSqlType.int,
        data['${effectivePrefix}last_server_cursor'],
      ),
    );
  }

  @override
  $LocalAccountsTable createAlias(String alias) {
    return $LocalAccountsTable(attachedDatabase, alias);
  }
}

class LocalAccountRow extends DataClass implements Insertable<LocalAccountRow> {
  /// The account's UUID, or [anonymousUserId].
  final String userId;
  final String? name;
  final String? email;
  final String role;
  final String? professionalType;
  final int? lastServerCursor;
  const LocalAccountRow({
    required this.userId,
    this.name,
    this.email,
    required this.role,
    this.professionalType,
    this.lastServerCursor,
  });
  @override
  Map<String, Expression> toColumns(bool nullToAbsent) {
    final map = <String, Expression>{};
    map['user_id'] = Variable<String>(userId);
    if (!nullToAbsent || name != null) {
      map['name'] = Variable<String>(name);
    }
    if (!nullToAbsent || email != null) {
      map['email'] = Variable<String>(email);
    }
    map['role'] = Variable<String>(role);
    if (!nullToAbsent || professionalType != null) {
      map['professional_type'] = Variable<String>(professionalType);
    }
    if (!nullToAbsent || lastServerCursor != null) {
      map['last_server_cursor'] = Variable<int>(lastServerCursor);
    }
    return map;
  }

  LocalAccountsCompanion toCompanion(bool nullToAbsent) {
    return LocalAccountsCompanion(
      userId: Value(userId),
      name: name == null && nullToAbsent ? const Value.absent() : Value(name),
      email: email == null && nullToAbsent
          ? const Value.absent()
          : Value(email),
      role: Value(role),
      professionalType: professionalType == null && nullToAbsent
          ? const Value.absent()
          : Value(professionalType),
      lastServerCursor: lastServerCursor == null && nullToAbsent
          ? const Value.absent()
          : Value(lastServerCursor),
    );
  }

  factory LocalAccountRow.fromJson(
    Map<String, dynamic> json, {
    ValueSerializer? serializer,
  }) {
    serializer ??= driftRuntimeOptions.defaultSerializer;
    return LocalAccountRow(
      userId: serializer.fromJson<String>(json['userId']),
      name: serializer.fromJson<String?>(json['name']),
      email: serializer.fromJson<String?>(json['email']),
      role: serializer.fromJson<String>(json['role']),
      professionalType: serializer.fromJson<String?>(json['professionalType']),
      lastServerCursor: serializer.fromJson<int?>(json['lastServerCursor']),
    );
  }
  @override
  Map<String, dynamic> toJson({ValueSerializer? serializer}) {
    serializer ??= driftRuntimeOptions.defaultSerializer;
    return <String, dynamic>{
      'userId': serializer.toJson<String>(userId),
      'name': serializer.toJson<String?>(name),
      'email': serializer.toJson<String?>(email),
      'role': serializer.toJson<String>(role),
      'professionalType': serializer.toJson<String?>(professionalType),
      'lastServerCursor': serializer.toJson<int?>(lastServerCursor),
    };
  }

  LocalAccountRow copyWith({
    String? userId,
    Value<String?> name = const Value.absent(),
    Value<String?> email = const Value.absent(),
    String? role,
    Value<String?> professionalType = const Value.absent(),
    Value<int?> lastServerCursor = const Value.absent(),
  }) => LocalAccountRow(
    userId: userId ?? this.userId,
    name: name.present ? name.value : this.name,
    email: email.present ? email.value : this.email,
    role: role ?? this.role,
    professionalType: professionalType.present
        ? professionalType.value
        : this.professionalType,
    lastServerCursor: lastServerCursor.present
        ? lastServerCursor.value
        : this.lastServerCursor,
  );
  LocalAccountRow copyWithCompanion(LocalAccountsCompanion data) {
    return LocalAccountRow(
      userId: data.userId.present ? data.userId.value : this.userId,
      name: data.name.present ? data.name.value : this.name,
      email: data.email.present ? data.email.value : this.email,
      role: data.role.present ? data.role.value : this.role,
      professionalType: data.professionalType.present
          ? data.professionalType.value
          : this.professionalType,
      lastServerCursor: data.lastServerCursor.present
          ? data.lastServerCursor.value
          : this.lastServerCursor,
    );
  }

  @override
  String toString() {
    return (StringBuffer('LocalAccountRow(')
          ..write('userId: $userId, ')
          ..write('name: $name, ')
          ..write('email: $email, ')
          ..write('role: $role, ')
          ..write('professionalType: $professionalType, ')
          ..write('lastServerCursor: $lastServerCursor')
          ..write(')'))
        .toString();
  }

  @override
  int get hashCode => Object.hash(
    userId,
    name,
    email,
    role,
    professionalType,
    lastServerCursor,
  );
  @override
  bool operator ==(Object other) =>
      identical(this, other) ||
      (other is LocalAccountRow &&
          other.userId == this.userId &&
          other.name == this.name &&
          other.email == this.email &&
          other.role == this.role &&
          other.professionalType == this.professionalType &&
          other.lastServerCursor == this.lastServerCursor);
}

class LocalAccountsCompanion extends UpdateCompanion<LocalAccountRow> {
  final Value<String> userId;
  final Value<String?> name;
  final Value<String?> email;
  final Value<String> role;
  final Value<String?> professionalType;
  final Value<int?> lastServerCursor;
  final Value<int> rowid;
  const LocalAccountsCompanion({
    this.userId = const Value.absent(),
    this.name = const Value.absent(),
    this.email = const Value.absent(),
    this.role = const Value.absent(),
    this.professionalType = const Value.absent(),
    this.lastServerCursor = const Value.absent(),
    this.rowid = const Value.absent(),
  });
  LocalAccountsCompanion.insert({
    required String userId,
    this.name = const Value.absent(),
    this.email = const Value.absent(),
    required String role,
    this.professionalType = const Value.absent(),
    this.lastServerCursor = const Value.absent(),
    this.rowid = const Value.absent(),
  }) : userId = Value(userId),
       role = Value(role);
  static Insertable<LocalAccountRow> custom({
    Expression<String>? userId,
    Expression<String>? name,
    Expression<String>? email,
    Expression<String>? role,
    Expression<String>? professionalType,
    Expression<int>? lastServerCursor,
    Expression<int>? rowid,
  }) {
    return RawValuesInsertable({
      if (userId != null) 'user_id': userId,
      if (name != null) 'name': name,
      if (email != null) 'email': email,
      if (role != null) 'role': role,
      if (professionalType != null) 'professional_type': professionalType,
      if (lastServerCursor != null) 'last_server_cursor': lastServerCursor,
      if (rowid != null) 'rowid': rowid,
    });
  }

  LocalAccountsCompanion copyWith({
    Value<String>? userId,
    Value<String?>? name,
    Value<String?>? email,
    Value<String>? role,
    Value<String?>? professionalType,
    Value<int?>? lastServerCursor,
    Value<int>? rowid,
  }) {
    return LocalAccountsCompanion(
      userId: userId ?? this.userId,
      name: name ?? this.name,
      email: email ?? this.email,
      role: role ?? this.role,
      professionalType: professionalType ?? this.professionalType,
      lastServerCursor: lastServerCursor ?? this.lastServerCursor,
      rowid: rowid ?? this.rowid,
    );
  }

  @override
  Map<String, Expression> toColumns(bool nullToAbsent) {
    final map = <String, Expression>{};
    if (userId.present) {
      map['user_id'] = Variable<String>(userId.value);
    }
    if (name.present) {
      map['name'] = Variable<String>(name.value);
    }
    if (email.present) {
      map['email'] = Variable<String>(email.value);
    }
    if (role.present) {
      map['role'] = Variable<String>(role.value);
    }
    if (professionalType.present) {
      map['professional_type'] = Variable<String>(professionalType.value);
    }
    if (lastServerCursor.present) {
      map['last_server_cursor'] = Variable<int>(lastServerCursor.value);
    }
    if (rowid.present) {
      map['rowid'] = Variable<int>(rowid.value);
    }
    return map;
  }

  @override
  String toString() {
    return (StringBuffer('LocalAccountsCompanion(')
          ..write('userId: $userId, ')
          ..write('name: $name, ')
          ..write('email: $email, ')
          ..write('role: $role, ')
          ..write('professionalType: $professionalType, ')
          ..write('lastServerCursor: $lastServerCursor, ')
          ..write('rowid: $rowid')
          ..write(')'))
        .toString();
  }
}

class $WorkoutSessionsTable extends WorkoutSessions
    with TableInfo<$WorkoutSessionsTable, WorkoutSession> {
  @override
  final GeneratedDatabase attachedDatabase;
  final String? _alias;
  $WorkoutSessionsTable(this.attachedDatabase, [this._alias]);
  static const VerificationMeta _idMeta = const VerificationMeta('id');
  @override
  late final GeneratedColumn<String> id = GeneratedColumn<String>(
    'id',
    aliasedName,
    false,
    type: DriftSqlType.string,
    requiredDuringInsert: true,
  );
  static const VerificationMeta _userIdMeta = const VerificationMeta('userId');
  @override
  late final GeneratedColumn<String> userId = GeneratedColumn<String>(
    'user_id',
    aliasedName,
    false,
    type: DriftSqlType.string,
    requiredDuringInsert: true,
    defaultConstraints: GeneratedColumn.constraintIsAlways(
      'REFERENCES local_account (user_id)',
    ),
  );
  @override
  late final GeneratedColumnWithTypeConverter<DateTime, int> startedAt =
      GeneratedColumn<int>(
        'started_at',
        aliasedName,
        false,
        type: DriftSqlType.int,
        requiredDuringInsert: true,
      ).withConverter<DateTime>($WorkoutSessionsTable.$converterstartedAt);
  @override
  late final GeneratedColumnWithTypeConverter<DateTime?, int> endedAt =
      GeneratedColumn<int>(
        'ended_at',
        aliasedName,
        true,
        type: DriftSqlType.int,
        requiredDuringInsert: false,
      ).withConverter<DateTime?>($WorkoutSessionsTable.$converterendedAtn);
  static const VerificationMeta _silentModeMeta = const VerificationMeta(
    'silentMode',
  );
  @override
  late final GeneratedColumn<bool> silentMode = GeneratedColumn<bool>(
    'silent_mode',
    aliasedName,
    false,
    type: DriftSqlType.bool,
    requiredDuringInsert: true,
    defaultConstraints: GeneratedColumn.constraintIsAlways(
      'CHECK ("silent_mode" IN (0, 1))',
    ),
  );
  static const VerificationMeta _rulesVersionMeta = const VerificationMeta(
    'rulesVersion',
  );
  @override
  late final GeneratedColumn<String> rulesVersion = GeneratedColumn<String>(
    'rules_version',
    aliasedName,
    false,
    type: DriftSqlType.string,
    requiredDuringInsert: true,
  );
  @override
  late final GeneratedColumnWithTypeConverter<ModelVariant, String> poseModel =
      GeneratedColumn<String>(
        'pose_model',
        aliasedName,
        false,
        type: DriftSqlType.string,
        requiredDuringInsert: true,
      ).withConverter<ModelVariant>($WorkoutSessionsTable.$converterposeModel);
  @override
  late final GeneratedColumnWithTypeConverter<RecordStatus, String> status =
      GeneratedColumn<String>(
        'status',
        aliasedName,
        false,
        type: DriftSqlType.string,
        requiredDuringInsert: true,
      ).withConverter<RecordStatus>($WorkoutSessionsTable.$converterstatus);
  @override
  List<GeneratedColumn> get $columns => [
    id,
    userId,
    startedAt,
    endedAt,
    silentMode,
    rulesVersion,
    poseModel,
    status,
  ];
  @override
  String get aliasedName => _alias ?? actualTableName;
  @override
  String get actualTableName => $name;
  static const String $name = 'workout_session';
  @override
  VerificationContext validateIntegrity(
    Insertable<WorkoutSession> instance, {
    bool isInserting = false,
  }) {
    final context = VerificationContext();
    final data = instance.toColumns(true);
    if (data.containsKey('id')) {
      context.handle(_idMeta, id.isAcceptableOrUnknown(data['id']!, _idMeta));
    } else if (isInserting) {
      context.missing(_idMeta);
    }
    if (data.containsKey('user_id')) {
      context.handle(
        _userIdMeta,
        userId.isAcceptableOrUnknown(data['user_id']!, _userIdMeta),
      );
    } else if (isInserting) {
      context.missing(_userIdMeta);
    }
    if (data.containsKey('silent_mode')) {
      context.handle(
        _silentModeMeta,
        silentMode.isAcceptableOrUnknown(data['silent_mode']!, _silentModeMeta),
      );
    } else if (isInserting) {
      context.missing(_silentModeMeta);
    }
    if (data.containsKey('rules_version')) {
      context.handle(
        _rulesVersionMeta,
        rulesVersion.isAcceptableOrUnknown(
          data['rules_version']!,
          _rulesVersionMeta,
        ),
      );
    } else if (isInserting) {
      context.missing(_rulesVersionMeta);
    }
    return context;
  }

  @override
  Set<GeneratedColumn> get $primaryKey => {id};
  @override
  WorkoutSession map(Map<String, dynamic> data, {String? tablePrefix}) {
    final effectivePrefix = tablePrefix != null ? '$tablePrefix.' : '';
    return WorkoutSession(
      id: attachedDatabase.typeMapping.read(
        DriftSqlType.string,
        data['${effectivePrefix}id'],
      )!,
      userId: attachedDatabase.typeMapping.read(
        DriftSqlType.string,
        data['${effectivePrefix}user_id'],
      )!,
      startedAt: $WorkoutSessionsTable.$converterstartedAt.fromSql(
        attachedDatabase.typeMapping.read(
          DriftSqlType.int,
          data['${effectivePrefix}started_at'],
        )!,
      ),
      endedAt: $WorkoutSessionsTable.$converterendedAtn.fromSql(
        attachedDatabase.typeMapping.read(
          DriftSqlType.int,
          data['${effectivePrefix}ended_at'],
        ),
      ),
      silentMode: attachedDatabase.typeMapping.read(
        DriftSqlType.bool,
        data['${effectivePrefix}silent_mode'],
      )!,
      rulesVersion: attachedDatabase.typeMapping.read(
        DriftSqlType.string,
        data['${effectivePrefix}rules_version'],
      )!,
      poseModel: $WorkoutSessionsTable.$converterposeModel.fromSql(
        attachedDatabase.typeMapping.read(
          DriftSqlType.string,
          data['${effectivePrefix}pose_model'],
        )!,
      ),
      status: $WorkoutSessionsTable.$converterstatus.fromSql(
        attachedDatabase.typeMapping.read(
          DriftSqlType.string,
          data['${effectivePrefix}status'],
        )!,
      ),
    );
  }

  @override
  $WorkoutSessionsTable createAlias(String alias) {
    return $WorkoutSessionsTable(attachedDatabase, alias);
  }

  static TypeConverter<DateTime, int> $converterstartedAt =
      const _UtcMilliseconds();
  static TypeConverter<DateTime, int> $converterendedAt =
      const _UtcMilliseconds();
  static TypeConverter<DateTime?, int?> $converterendedAtn =
      NullAwareTypeConverter.wrap($converterendedAt);
  static TypeConverter<ModelVariant, String> $converterposeModel =
      const _PoseModel();
  static TypeConverter<RecordStatus, String> $converterstatus =
      const _RecordStatus();
}

class WorkoutSessionsCompanion extends UpdateCompanion<WorkoutSession> {
  final Value<String> id;
  final Value<String> userId;
  final Value<DateTime> startedAt;
  final Value<DateTime?> endedAt;
  final Value<bool> silentMode;
  final Value<String> rulesVersion;
  final Value<ModelVariant> poseModel;
  final Value<RecordStatus> status;
  final Value<int> rowid;
  const WorkoutSessionsCompanion({
    this.id = const Value.absent(),
    this.userId = const Value.absent(),
    this.startedAt = const Value.absent(),
    this.endedAt = const Value.absent(),
    this.silentMode = const Value.absent(),
    this.rulesVersion = const Value.absent(),
    this.poseModel = const Value.absent(),
    this.status = const Value.absent(),
    this.rowid = const Value.absent(),
  });
  WorkoutSessionsCompanion.insert({
    required String id,
    required String userId,
    required DateTime startedAt,
    this.endedAt = const Value.absent(),
    required bool silentMode,
    required String rulesVersion,
    required ModelVariant poseModel,
    required RecordStatus status,
    this.rowid = const Value.absent(),
  }) : id = Value(id),
       userId = Value(userId),
       startedAt = Value(startedAt),
       silentMode = Value(silentMode),
       rulesVersion = Value(rulesVersion),
       poseModel = Value(poseModel),
       status = Value(status);
  static Insertable<WorkoutSession> custom({
    Expression<String>? id,
    Expression<String>? userId,
    Expression<int>? startedAt,
    Expression<int>? endedAt,
    Expression<bool>? silentMode,
    Expression<String>? rulesVersion,
    Expression<String>? poseModel,
    Expression<String>? status,
    Expression<int>? rowid,
  }) {
    return RawValuesInsertable({
      if (id != null) 'id': id,
      if (userId != null) 'user_id': userId,
      if (startedAt != null) 'started_at': startedAt,
      if (endedAt != null) 'ended_at': endedAt,
      if (silentMode != null) 'silent_mode': silentMode,
      if (rulesVersion != null) 'rules_version': rulesVersion,
      if (poseModel != null) 'pose_model': poseModel,
      if (status != null) 'status': status,
      if (rowid != null) 'rowid': rowid,
    });
  }

  WorkoutSessionsCompanion copyWith({
    Value<String>? id,
    Value<String>? userId,
    Value<DateTime>? startedAt,
    Value<DateTime?>? endedAt,
    Value<bool>? silentMode,
    Value<String>? rulesVersion,
    Value<ModelVariant>? poseModel,
    Value<RecordStatus>? status,
    Value<int>? rowid,
  }) {
    return WorkoutSessionsCompanion(
      id: id ?? this.id,
      userId: userId ?? this.userId,
      startedAt: startedAt ?? this.startedAt,
      endedAt: endedAt ?? this.endedAt,
      silentMode: silentMode ?? this.silentMode,
      rulesVersion: rulesVersion ?? this.rulesVersion,
      poseModel: poseModel ?? this.poseModel,
      status: status ?? this.status,
      rowid: rowid ?? this.rowid,
    );
  }

  @override
  Map<String, Expression> toColumns(bool nullToAbsent) {
    final map = <String, Expression>{};
    if (id.present) {
      map['id'] = Variable<String>(id.value);
    }
    if (userId.present) {
      map['user_id'] = Variable<String>(userId.value);
    }
    if (startedAt.present) {
      map['started_at'] = Variable<int>(
        $WorkoutSessionsTable.$converterstartedAt.toSql(startedAt.value),
      );
    }
    if (endedAt.present) {
      map['ended_at'] = Variable<int>(
        $WorkoutSessionsTable.$converterendedAtn.toSql(endedAt.value),
      );
    }
    if (silentMode.present) {
      map['silent_mode'] = Variable<bool>(silentMode.value);
    }
    if (rulesVersion.present) {
      map['rules_version'] = Variable<String>(rulesVersion.value);
    }
    if (poseModel.present) {
      map['pose_model'] = Variable<String>(
        $WorkoutSessionsTable.$converterposeModel.toSql(poseModel.value),
      );
    }
    if (status.present) {
      map['status'] = Variable<String>(
        $WorkoutSessionsTable.$converterstatus.toSql(status.value),
      );
    }
    if (rowid.present) {
      map['rowid'] = Variable<int>(rowid.value);
    }
    return map;
  }

  @override
  String toString() {
    return (StringBuffer('WorkoutSessionsCompanion(')
          ..write('id: $id, ')
          ..write('userId: $userId, ')
          ..write('startedAt: $startedAt, ')
          ..write('endedAt: $endedAt, ')
          ..write('silentMode: $silentMode, ')
          ..write('rulesVersion: $rulesVersion, ')
          ..write('poseModel: $poseModel, ')
          ..write('status: $status, ')
          ..write('rowid: $rowid')
          ..write(')'))
        .toString();
  }
}

class _$WorkoutSessionInsertable implements Insertable<WorkoutSession> {
  WorkoutSession _object;
  _$WorkoutSessionInsertable(this._object);
  @override
  Map<String, Expression> toColumns(bool nullToAbsent) {
    return WorkoutSessionsCompanion(
      id: Value(_object.id),
      userId: Value(_object.userId),
      startedAt: Value(_object.startedAt),
      endedAt: Value(_object.endedAt),
      silentMode: Value(_object.silentMode),
      rulesVersion: Value(_object.rulesVersion),
      poseModel: Value(_object.poseModel),
      status: Value(_object.status),
    ).toColumns(false);
  }
}

extension WorkoutSessionToInsertable on WorkoutSession {
  _$WorkoutSessionInsertable toInsertable() {
    return _$WorkoutSessionInsertable(this);
  }
}

class $ExerciseSetsTable extends ExerciseSets
    with TableInfo<$ExerciseSetsTable, ExerciseSet> {
  @override
  final GeneratedDatabase attachedDatabase;
  final String? _alias;
  $ExerciseSetsTable(this.attachedDatabase, [this._alias]);
  static const VerificationMeta _idMeta = const VerificationMeta('id');
  @override
  late final GeneratedColumn<String> id = GeneratedColumn<String>(
    'id',
    aliasedName,
    false,
    type: DriftSqlType.string,
    requiredDuringInsert: true,
  );
  static const VerificationMeta _sessionIdMeta = const VerificationMeta(
    'sessionId',
  );
  @override
  late final GeneratedColumn<String> sessionId = GeneratedColumn<String>(
    'session_id',
    aliasedName,
    false,
    type: DriftSqlType.string,
    requiredDuringInsert: true,
    defaultConstraints: GeneratedColumn.constraintIsAlways(
      'REFERENCES workout_session (id) ON DELETE CASCADE',
    ),
  );
  @override
  late final GeneratedColumnWithTypeConverter<Exercise, String> exercise =
      GeneratedColumn<String>(
        'exercise_code',
        aliasedName,
        false,
        type: DriftSqlType.string,
        requiredDuringInsert: true,
      ).withConverter<Exercise>($ExerciseSetsTable.$converterexercise);
  static const VerificationMeta _positionMeta = const VerificationMeta(
    'position',
  );
  @override
  late final GeneratedColumn<int> position = GeneratedColumn<int>(
    'position',
    aliasedName,
    false,
    type: DriftSqlType.int,
    requiredDuringInsert: true,
  );
  static const VerificationMeta _weightKgMeta = const VerificationMeta(
    'weightKg',
  );
  @override
  late final GeneratedColumn<double> weightKg = GeneratedColumn<double>(
    'weight_kg',
    aliasedName,
    true,
    type: DriftSqlType.double,
    requiredDuringInsert: false,
  );
  static const VerificationMeta _rirMeta = const VerificationMeta('rir');
  @override
  late final GeneratedColumn<int> rir = GeneratedColumn<int>(
    'rir',
    aliasedName,
    true,
    type: DriftSqlType.int,
    requiredDuringInsert: false,
  );
  static const VerificationMeta _discomfortMeta = const VerificationMeta(
    'discomfort',
  );
  @override
  late final GeneratedColumn<int> discomfort = GeneratedColumn<int>(
    'discomfort',
    aliasedName,
    true,
    type: DriftSqlType.int,
    requiredDuringInsert: false,
  );
  static const VerificationMeta _totalRepsMeta = const VerificationMeta(
    'totalReps',
  );
  @override
  late final GeneratedColumn<int> totalReps = GeneratedColumn<int>(
    'total_reps',
    aliasedName,
    false,
    type: DriftSqlType.int,
    requiredDuringInsert: true,
  );
  static const VerificationMeta _correctRepsMeta = const VerificationMeta(
    'correctReps',
  );
  @override
  late final GeneratedColumn<int> correctReps = GeneratedColumn<int>(
    'correct_reps',
    aliasedName,
    false,
    type: DriftSqlType.int,
    requiredDuringInsert: true,
  );
  @override
  late final GeneratedColumnWithTypeConverter<DateTime, int> startedAt =
      GeneratedColumn<int>(
        'started_at',
        aliasedName,
        false,
        type: DriftSqlType.int,
        requiredDuringInsert: true,
      ).withConverter<DateTime>($ExerciseSetsTable.$converterstartedAt);
  @override
  late final GeneratedColumnWithTypeConverter<DateTime?, int> endedAt =
      GeneratedColumn<int>(
        'ended_at',
        aliasedName,
        true,
        type: DriftSqlType.int,
        requiredDuringInsert: false,
      ).withConverter<DateTime?>($ExerciseSetsTable.$converterendedAtn);
  @override
  late final GeneratedColumnWithTypeConverter<RecordStatus, String> status =
      GeneratedColumn<String>(
        'status',
        aliasedName,
        false,
        type: DriftSqlType.string,
        requiredDuringInsert: true,
      ).withConverter<RecordStatus>($ExerciseSetsTable.$converterstatus);
  @override
  List<GeneratedColumn> get $columns => [
    id,
    sessionId,
    exercise,
    position,
    weightKg,
    rir,
    discomfort,
    totalReps,
    correctReps,
    startedAt,
    endedAt,
    status,
  ];
  @override
  String get aliasedName => _alias ?? actualTableName;
  @override
  String get actualTableName => $name;
  static const String $name = 'exercise_set';
  @override
  VerificationContext validateIntegrity(
    Insertable<ExerciseSet> instance, {
    bool isInserting = false,
  }) {
    final context = VerificationContext();
    final data = instance.toColumns(true);
    if (data.containsKey('id')) {
      context.handle(_idMeta, id.isAcceptableOrUnknown(data['id']!, _idMeta));
    } else if (isInserting) {
      context.missing(_idMeta);
    }
    if (data.containsKey('session_id')) {
      context.handle(
        _sessionIdMeta,
        sessionId.isAcceptableOrUnknown(data['session_id']!, _sessionIdMeta),
      );
    } else if (isInserting) {
      context.missing(_sessionIdMeta);
    }
    if (data.containsKey('position')) {
      context.handle(
        _positionMeta,
        position.isAcceptableOrUnknown(data['position']!, _positionMeta),
      );
    } else if (isInserting) {
      context.missing(_positionMeta);
    }
    if (data.containsKey('weight_kg')) {
      context.handle(
        _weightKgMeta,
        weightKg.isAcceptableOrUnknown(data['weight_kg']!, _weightKgMeta),
      );
    }
    if (data.containsKey('rir')) {
      context.handle(
        _rirMeta,
        rir.isAcceptableOrUnknown(data['rir']!, _rirMeta),
      );
    }
    if (data.containsKey('discomfort')) {
      context.handle(
        _discomfortMeta,
        discomfort.isAcceptableOrUnknown(data['discomfort']!, _discomfortMeta),
      );
    }
    if (data.containsKey('total_reps')) {
      context.handle(
        _totalRepsMeta,
        totalReps.isAcceptableOrUnknown(data['total_reps']!, _totalRepsMeta),
      );
    } else if (isInserting) {
      context.missing(_totalRepsMeta);
    }
    if (data.containsKey('correct_reps')) {
      context.handle(
        _correctRepsMeta,
        correctReps.isAcceptableOrUnknown(
          data['correct_reps']!,
          _correctRepsMeta,
        ),
      );
    } else if (isInserting) {
      context.missing(_correctRepsMeta);
    }
    return context;
  }

  @override
  Set<GeneratedColumn> get $primaryKey => {id};
  @override
  ExerciseSet map(Map<String, dynamic> data, {String? tablePrefix}) {
    final effectivePrefix = tablePrefix != null ? '$tablePrefix.' : '';
    return ExerciseSet(
      id: attachedDatabase.typeMapping.read(
        DriftSqlType.string,
        data['${effectivePrefix}id'],
      )!,
      sessionId: attachedDatabase.typeMapping.read(
        DriftSqlType.string,
        data['${effectivePrefix}session_id'],
      )!,
      exercise: $ExerciseSetsTable.$converterexercise.fromSql(
        attachedDatabase.typeMapping.read(
          DriftSqlType.string,
          data['${effectivePrefix}exercise_code'],
        )!,
      ),
      position: attachedDatabase.typeMapping.read(
        DriftSqlType.int,
        data['${effectivePrefix}position'],
      )!,
      weightKg: attachedDatabase.typeMapping.read(
        DriftSqlType.double,
        data['${effectivePrefix}weight_kg'],
      ),
      rir: attachedDatabase.typeMapping.read(
        DriftSqlType.int,
        data['${effectivePrefix}rir'],
      ),
      discomfort: attachedDatabase.typeMapping.read(
        DriftSqlType.int,
        data['${effectivePrefix}discomfort'],
      ),
      totalReps: attachedDatabase.typeMapping.read(
        DriftSqlType.int,
        data['${effectivePrefix}total_reps'],
      )!,
      correctReps: attachedDatabase.typeMapping.read(
        DriftSqlType.int,
        data['${effectivePrefix}correct_reps'],
      )!,
      startedAt: $ExerciseSetsTable.$converterstartedAt.fromSql(
        attachedDatabase.typeMapping.read(
          DriftSqlType.int,
          data['${effectivePrefix}started_at'],
        )!,
      ),
      endedAt: $ExerciseSetsTable.$converterendedAtn.fromSql(
        attachedDatabase.typeMapping.read(
          DriftSqlType.int,
          data['${effectivePrefix}ended_at'],
        ),
      ),
      status: $ExerciseSetsTable.$converterstatus.fromSql(
        attachedDatabase.typeMapping.read(
          DriftSqlType.string,
          data['${effectivePrefix}status'],
        )!,
      ),
    );
  }

  @override
  $ExerciseSetsTable createAlias(String alias) {
    return $ExerciseSetsTable(attachedDatabase, alias);
  }

  static TypeConverter<Exercise, String> $converterexercise =
      const _ExerciseCode();
  static TypeConverter<DateTime, int> $converterstartedAt =
      const _UtcMilliseconds();
  static TypeConverter<DateTime, int> $converterendedAt =
      const _UtcMilliseconds();
  static TypeConverter<DateTime?, int?> $converterendedAtn =
      NullAwareTypeConverter.wrap($converterendedAt);
  static TypeConverter<RecordStatus, String> $converterstatus =
      const _RecordStatus();
}

class ExerciseSetsCompanion extends UpdateCompanion<ExerciseSet> {
  final Value<String> id;
  final Value<String> sessionId;
  final Value<Exercise> exercise;
  final Value<int> position;
  final Value<double?> weightKg;
  final Value<int?> rir;
  final Value<int?> discomfort;
  final Value<int> totalReps;
  final Value<int> correctReps;
  final Value<DateTime> startedAt;
  final Value<DateTime?> endedAt;
  final Value<RecordStatus> status;
  final Value<int> rowid;
  const ExerciseSetsCompanion({
    this.id = const Value.absent(),
    this.sessionId = const Value.absent(),
    this.exercise = const Value.absent(),
    this.position = const Value.absent(),
    this.weightKg = const Value.absent(),
    this.rir = const Value.absent(),
    this.discomfort = const Value.absent(),
    this.totalReps = const Value.absent(),
    this.correctReps = const Value.absent(),
    this.startedAt = const Value.absent(),
    this.endedAt = const Value.absent(),
    this.status = const Value.absent(),
    this.rowid = const Value.absent(),
  });
  ExerciseSetsCompanion.insert({
    required String id,
    required String sessionId,
    required Exercise exercise,
    required int position,
    this.weightKg = const Value.absent(),
    this.rir = const Value.absent(),
    this.discomfort = const Value.absent(),
    required int totalReps,
    required int correctReps,
    required DateTime startedAt,
    this.endedAt = const Value.absent(),
    required RecordStatus status,
    this.rowid = const Value.absent(),
  }) : id = Value(id),
       sessionId = Value(sessionId),
       exercise = Value(exercise),
       position = Value(position),
       totalReps = Value(totalReps),
       correctReps = Value(correctReps),
       startedAt = Value(startedAt),
       status = Value(status);
  static Insertable<ExerciseSet> custom({
    Expression<String>? id,
    Expression<String>? sessionId,
    Expression<String>? exercise,
    Expression<int>? position,
    Expression<double>? weightKg,
    Expression<int>? rir,
    Expression<int>? discomfort,
    Expression<int>? totalReps,
    Expression<int>? correctReps,
    Expression<int>? startedAt,
    Expression<int>? endedAt,
    Expression<String>? status,
    Expression<int>? rowid,
  }) {
    return RawValuesInsertable({
      if (id != null) 'id': id,
      if (sessionId != null) 'session_id': sessionId,
      if (exercise != null) 'exercise_code': exercise,
      if (position != null) 'position': position,
      if (weightKg != null) 'weight_kg': weightKg,
      if (rir != null) 'rir': rir,
      if (discomfort != null) 'discomfort': discomfort,
      if (totalReps != null) 'total_reps': totalReps,
      if (correctReps != null) 'correct_reps': correctReps,
      if (startedAt != null) 'started_at': startedAt,
      if (endedAt != null) 'ended_at': endedAt,
      if (status != null) 'status': status,
      if (rowid != null) 'rowid': rowid,
    });
  }

  ExerciseSetsCompanion copyWith({
    Value<String>? id,
    Value<String>? sessionId,
    Value<Exercise>? exercise,
    Value<int>? position,
    Value<double?>? weightKg,
    Value<int?>? rir,
    Value<int?>? discomfort,
    Value<int>? totalReps,
    Value<int>? correctReps,
    Value<DateTime>? startedAt,
    Value<DateTime?>? endedAt,
    Value<RecordStatus>? status,
    Value<int>? rowid,
  }) {
    return ExerciseSetsCompanion(
      id: id ?? this.id,
      sessionId: sessionId ?? this.sessionId,
      exercise: exercise ?? this.exercise,
      position: position ?? this.position,
      weightKg: weightKg ?? this.weightKg,
      rir: rir ?? this.rir,
      discomfort: discomfort ?? this.discomfort,
      totalReps: totalReps ?? this.totalReps,
      correctReps: correctReps ?? this.correctReps,
      startedAt: startedAt ?? this.startedAt,
      endedAt: endedAt ?? this.endedAt,
      status: status ?? this.status,
      rowid: rowid ?? this.rowid,
    );
  }

  @override
  Map<String, Expression> toColumns(bool nullToAbsent) {
    final map = <String, Expression>{};
    if (id.present) {
      map['id'] = Variable<String>(id.value);
    }
    if (sessionId.present) {
      map['session_id'] = Variable<String>(sessionId.value);
    }
    if (exercise.present) {
      map['exercise_code'] = Variable<String>(
        $ExerciseSetsTable.$converterexercise.toSql(exercise.value),
      );
    }
    if (position.present) {
      map['position'] = Variable<int>(position.value);
    }
    if (weightKg.present) {
      map['weight_kg'] = Variable<double>(weightKg.value);
    }
    if (rir.present) {
      map['rir'] = Variable<int>(rir.value);
    }
    if (discomfort.present) {
      map['discomfort'] = Variable<int>(discomfort.value);
    }
    if (totalReps.present) {
      map['total_reps'] = Variable<int>(totalReps.value);
    }
    if (correctReps.present) {
      map['correct_reps'] = Variable<int>(correctReps.value);
    }
    if (startedAt.present) {
      map['started_at'] = Variable<int>(
        $ExerciseSetsTable.$converterstartedAt.toSql(startedAt.value),
      );
    }
    if (endedAt.present) {
      map['ended_at'] = Variable<int>(
        $ExerciseSetsTable.$converterendedAtn.toSql(endedAt.value),
      );
    }
    if (status.present) {
      map['status'] = Variable<String>(
        $ExerciseSetsTable.$converterstatus.toSql(status.value),
      );
    }
    if (rowid.present) {
      map['rowid'] = Variable<int>(rowid.value);
    }
    return map;
  }

  @override
  String toString() {
    return (StringBuffer('ExerciseSetsCompanion(')
          ..write('id: $id, ')
          ..write('sessionId: $sessionId, ')
          ..write('exercise: $exercise, ')
          ..write('position: $position, ')
          ..write('weightKg: $weightKg, ')
          ..write('rir: $rir, ')
          ..write('discomfort: $discomfort, ')
          ..write('totalReps: $totalReps, ')
          ..write('correctReps: $correctReps, ')
          ..write('startedAt: $startedAt, ')
          ..write('endedAt: $endedAt, ')
          ..write('status: $status, ')
          ..write('rowid: $rowid')
          ..write(')'))
        .toString();
  }
}

class _$ExerciseSetInsertable implements Insertable<ExerciseSet> {
  ExerciseSet _object;
  _$ExerciseSetInsertable(this._object);
  @override
  Map<String, Expression> toColumns(bool nullToAbsent) {
    return ExerciseSetsCompanion(
      id: Value(_object.id),
      sessionId: Value(_object.sessionId),
      exercise: Value(_object.exercise),
      position: Value(_object.position),
      weightKg: Value(_object.weightKg),
      rir: Value(_object.rir),
      discomfort: Value(_object.discomfort),
      totalReps: Value(_object.totalReps),
      correctReps: Value(_object.correctReps),
      startedAt: Value(_object.startedAt),
      endedAt: Value(_object.endedAt),
      status: Value(_object.status),
    ).toColumns(false);
  }
}

extension ExerciseSetToInsertable on ExerciseSet {
  _$ExerciseSetInsertable toInsertable() {
    return _$ExerciseSetInsertable(this);
  }
}

class $RepetitionsTable extends Repetitions
    with TableInfo<$RepetitionsTable, Repetition> {
  @override
  final GeneratedDatabase attachedDatabase;
  final String? _alias;
  $RepetitionsTable(this.attachedDatabase, [this._alias]);
  static const VerificationMeta _idMeta = const VerificationMeta('id');
  @override
  late final GeneratedColumn<String> id = GeneratedColumn<String>(
    'id',
    aliasedName,
    false,
    type: DriftSqlType.string,
    requiredDuringInsert: true,
  );
  static const VerificationMeta _setIdMeta = const VerificationMeta('setId');
  @override
  late final GeneratedColumn<String> setId = GeneratedColumn<String>(
    'set_id',
    aliasedName,
    false,
    type: DriftSqlType.string,
    requiredDuringInsert: true,
    defaultConstraints: GeneratedColumn.constraintIsAlways(
      'REFERENCES exercise_set (id) ON DELETE CASCADE',
    ),
  );
  static const VerificationMeta _numberMeta = const VerificationMeta('number');
  @override
  late final GeneratedColumn<int> number = GeneratedColumn<int>(
    'number',
    aliasedName,
    false,
    type: DriftSqlType.int,
    requiredDuringInsert: true,
  );
  static const VerificationMeta _durationMsMeta = const VerificationMeta(
    'durationMs',
  );
  @override
  late final GeneratedColumn<int> durationMs = GeneratedColumn<int>(
    'duration_ms',
    aliasedName,
    false,
    type: DriftSqlType.int,
    requiredDuringInsert: true,
  );
  static const VerificationMeta _isCorrectMeta = const VerificationMeta(
    'isCorrect',
  );
  @override
  late final GeneratedColumn<bool> isCorrect = GeneratedColumn<bool>(
    'is_correct',
    aliasedName,
    false,
    type: DriftSqlType.bool,
    requiredDuringInsert: true,
    defaultConstraints: GeneratedColumn.constraintIsAlways(
      'CHECK ("is_correct" IN (0, 1))',
    ),
  );
  static const VerificationMeta _minAngleMeta = const VerificationMeta(
    'minAngle',
  );
  @override
  late final GeneratedColumn<double> minAngle = GeneratedColumn<double>(
    'min_angle',
    aliasedName,
    false,
    type: DriftSqlType.double,
    requiredDuringInsert: true,
  );
  static const VerificationMeta _maxAngleMeta = const VerificationMeta(
    'maxAngle',
  );
  @override
  late final GeneratedColumn<double> maxAngle = GeneratedColumn<double>(
    'max_angle',
    aliasedName,
    false,
    type: DriftSqlType.double,
    requiredDuringInsert: true,
  );
  @override
  List<GeneratedColumn> get $columns => [
    id,
    setId,
    number,
    durationMs,
    isCorrect,
    minAngle,
    maxAngle,
  ];
  @override
  String get aliasedName => _alias ?? actualTableName;
  @override
  String get actualTableName => $name;
  static const String $name = 'repetition';
  @override
  VerificationContext validateIntegrity(
    Insertable<Repetition> instance, {
    bool isInserting = false,
  }) {
    final context = VerificationContext();
    final data = instance.toColumns(true);
    if (data.containsKey('id')) {
      context.handle(_idMeta, id.isAcceptableOrUnknown(data['id']!, _idMeta));
    } else if (isInserting) {
      context.missing(_idMeta);
    }
    if (data.containsKey('set_id')) {
      context.handle(
        _setIdMeta,
        setId.isAcceptableOrUnknown(data['set_id']!, _setIdMeta),
      );
    } else if (isInserting) {
      context.missing(_setIdMeta);
    }
    if (data.containsKey('number')) {
      context.handle(
        _numberMeta,
        number.isAcceptableOrUnknown(data['number']!, _numberMeta),
      );
    } else if (isInserting) {
      context.missing(_numberMeta);
    }
    if (data.containsKey('duration_ms')) {
      context.handle(
        _durationMsMeta,
        durationMs.isAcceptableOrUnknown(data['duration_ms']!, _durationMsMeta),
      );
    } else if (isInserting) {
      context.missing(_durationMsMeta);
    }
    if (data.containsKey('is_correct')) {
      context.handle(
        _isCorrectMeta,
        isCorrect.isAcceptableOrUnknown(data['is_correct']!, _isCorrectMeta),
      );
    } else if (isInserting) {
      context.missing(_isCorrectMeta);
    }
    if (data.containsKey('min_angle')) {
      context.handle(
        _minAngleMeta,
        minAngle.isAcceptableOrUnknown(data['min_angle']!, _minAngleMeta),
      );
    } else if (isInserting) {
      context.missing(_minAngleMeta);
    }
    if (data.containsKey('max_angle')) {
      context.handle(
        _maxAngleMeta,
        maxAngle.isAcceptableOrUnknown(data['max_angle']!, _maxAngleMeta),
      );
    } else if (isInserting) {
      context.missing(_maxAngleMeta);
    }
    return context;
  }

  @override
  Set<GeneratedColumn> get $primaryKey => {id};
  @override
  List<Set<GeneratedColumn>> get uniqueKeys => [
    {setId, number},
  ];
  @override
  Repetition map(Map<String, dynamic> data, {String? tablePrefix}) {
    final effectivePrefix = tablePrefix != null ? '$tablePrefix.' : '';
    return Repetition(
      id: attachedDatabase.typeMapping.read(
        DriftSqlType.string,
        data['${effectivePrefix}id'],
      )!,
      setId: attachedDatabase.typeMapping.read(
        DriftSqlType.string,
        data['${effectivePrefix}set_id'],
      )!,
      number: attachedDatabase.typeMapping.read(
        DriftSqlType.int,
        data['${effectivePrefix}number'],
      )!,
      durationMs: attachedDatabase.typeMapping.read(
        DriftSqlType.int,
        data['${effectivePrefix}duration_ms'],
      )!,
      isCorrect: attachedDatabase.typeMapping.read(
        DriftSqlType.bool,
        data['${effectivePrefix}is_correct'],
      )!,
      minAngle: attachedDatabase.typeMapping.read(
        DriftSqlType.double,
        data['${effectivePrefix}min_angle'],
      )!,
      maxAngle: attachedDatabase.typeMapping.read(
        DriftSqlType.double,
        data['${effectivePrefix}max_angle'],
      )!,
    );
  }

  @override
  $RepetitionsTable createAlias(String alias) {
    return $RepetitionsTable(attachedDatabase, alias);
  }
}

class RepetitionsCompanion extends UpdateCompanion<Repetition> {
  final Value<String> id;
  final Value<String> setId;
  final Value<int> number;
  final Value<int> durationMs;
  final Value<bool> isCorrect;
  final Value<double> minAngle;
  final Value<double> maxAngle;
  final Value<int> rowid;
  const RepetitionsCompanion({
    this.id = const Value.absent(),
    this.setId = const Value.absent(),
    this.number = const Value.absent(),
    this.durationMs = const Value.absent(),
    this.isCorrect = const Value.absent(),
    this.minAngle = const Value.absent(),
    this.maxAngle = const Value.absent(),
    this.rowid = const Value.absent(),
  });
  RepetitionsCompanion.insert({
    required String id,
    required String setId,
    required int number,
    required int durationMs,
    required bool isCorrect,
    required double minAngle,
    required double maxAngle,
    this.rowid = const Value.absent(),
  }) : id = Value(id),
       setId = Value(setId),
       number = Value(number),
       durationMs = Value(durationMs),
       isCorrect = Value(isCorrect),
       minAngle = Value(minAngle),
       maxAngle = Value(maxAngle);
  static Insertable<Repetition> custom({
    Expression<String>? id,
    Expression<String>? setId,
    Expression<int>? number,
    Expression<int>? durationMs,
    Expression<bool>? isCorrect,
    Expression<double>? minAngle,
    Expression<double>? maxAngle,
    Expression<int>? rowid,
  }) {
    return RawValuesInsertable({
      if (id != null) 'id': id,
      if (setId != null) 'set_id': setId,
      if (number != null) 'number': number,
      if (durationMs != null) 'duration_ms': durationMs,
      if (isCorrect != null) 'is_correct': isCorrect,
      if (minAngle != null) 'min_angle': minAngle,
      if (maxAngle != null) 'max_angle': maxAngle,
      if (rowid != null) 'rowid': rowid,
    });
  }

  RepetitionsCompanion copyWith({
    Value<String>? id,
    Value<String>? setId,
    Value<int>? number,
    Value<int>? durationMs,
    Value<bool>? isCorrect,
    Value<double>? minAngle,
    Value<double>? maxAngle,
    Value<int>? rowid,
  }) {
    return RepetitionsCompanion(
      id: id ?? this.id,
      setId: setId ?? this.setId,
      number: number ?? this.number,
      durationMs: durationMs ?? this.durationMs,
      isCorrect: isCorrect ?? this.isCorrect,
      minAngle: minAngle ?? this.minAngle,
      maxAngle: maxAngle ?? this.maxAngle,
      rowid: rowid ?? this.rowid,
    );
  }

  @override
  Map<String, Expression> toColumns(bool nullToAbsent) {
    final map = <String, Expression>{};
    if (id.present) {
      map['id'] = Variable<String>(id.value);
    }
    if (setId.present) {
      map['set_id'] = Variable<String>(setId.value);
    }
    if (number.present) {
      map['number'] = Variable<int>(number.value);
    }
    if (durationMs.present) {
      map['duration_ms'] = Variable<int>(durationMs.value);
    }
    if (isCorrect.present) {
      map['is_correct'] = Variable<bool>(isCorrect.value);
    }
    if (minAngle.present) {
      map['min_angle'] = Variable<double>(minAngle.value);
    }
    if (maxAngle.present) {
      map['max_angle'] = Variable<double>(maxAngle.value);
    }
    if (rowid.present) {
      map['rowid'] = Variable<int>(rowid.value);
    }
    return map;
  }

  @override
  String toString() {
    return (StringBuffer('RepetitionsCompanion(')
          ..write('id: $id, ')
          ..write('setId: $setId, ')
          ..write('number: $number, ')
          ..write('durationMs: $durationMs, ')
          ..write('isCorrect: $isCorrect, ')
          ..write('minAngle: $minAngle, ')
          ..write('maxAngle: $maxAngle, ')
          ..write('rowid: $rowid')
          ..write(')'))
        .toString();
  }
}

class _$RepetitionInsertable implements Insertable<Repetition> {
  Repetition _object;
  _$RepetitionInsertable(this._object);
  @override
  Map<String, Expression> toColumns(bool nullToAbsent) {
    return RepetitionsCompanion(
      id: Value(_object.id),
      setId: Value(_object.setId),
      number: Value(_object.number),
      durationMs: Value(_object.durationMs),
      isCorrect: Value(_object.isCorrect),
      minAngle: Value(_object.minAngle),
      maxAngle: Value(_object.maxAngle),
    ).toColumns(false);
  }
}

extension RepetitionToInsertable on Repetition {
  _$RepetitionInsertable toInsertable() {
    return _$RepetitionInsertable(this);
  }
}

class $DetectedErrorsTable extends DetectedErrors
    with TableInfo<$DetectedErrorsTable, DetectedErrorRow> {
  @override
  final GeneratedDatabase attachedDatabase;
  final String? _alias;
  $DetectedErrorsTable(this.attachedDatabase, [this._alias]);
  static const VerificationMeta _idMeta = const VerificationMeta('id');
  @override
  late final GeneratedColumn<String> id = GeneratedColumn<String>(
    'id',
    aliasedName,
    false,
    type: DriftSqlType.string,
    requiredDuringInsert: true,
  );
  static const VerificationMeta _repetitionIdMeta = const VerificationMeta(
    'repetitionId',
  );
  @override
  late final GeneratedColumn<String> repetitionId = GeneratedColumn<String>(
    'repetition_id',
    aliasedName,
    false,
    type: DriftSqlType.string,
    requiredDuringInsert: true,
    defaultConstraints: GeneratedColumn.constraintIsAlways(
      'REFERENCES repetition (id) ON DELETE CASCADE',
    ),
  );
  static const VerificationMeta _errorCodeMeta = const VerificationMeta(
    'errorCode',
  );
  @override
  late final GeneratedColumn<String> errorCode = GeneratedColumn<String>(
    'error_code',
    aliasedName,
    false,
    type: DriftSqlType.string,
    requiredDuringInsert: true,
  );
  static const VerificationMeta _offsetMsMeta = const VerificationMeta(
    'offsetMs',
  );
  @override
  late final GeneratedColumn<int> offsetMs = GeneratedColumn<int>(
    'offset_ms',
    aliasedName,
    false,
    type: DriftSqlType.int,
    requiredDuringInsert: true,
  );
  @override
  List<GeneratedColumn> get $columns => [id, repetitionId, errorCode, offsetMs];
  @override
  String get aliasedName => _alias ?? actualTableName;
  @override
  String get actualTableName => $name;
  static const String $name = 'detected_error';
  @override
  VerificationContext validateIntegrity(
    Insertable<DetectedErrorRow> instance, {
    bool isInserting = false,
  }) {
    final context = VerificationContext();
    final data = instance.toColumns(true);
    if (data.containsKey('id')) {
      context.handle(_idMeta, id.isAcceptableOrUnknown(data['id']!, _idMeta));
    } else if (isInserting) {
      context.missing(_idMeta);
    }
    if (data.containsKey('repetition_id')) {
      context.handle(
        _repetitionIdMeta,
        repetitionId.isAcceptableOrUnknown(
          data['repetition_id']!,
          _repetitionIdMeta,
        ),
      );
    } else if (isInserting) {
      context.missing(_repetitionIdMeta);
    }
    if (data.containsKey('error_code')) {
      context.handle(
        _errorCodeMeta,
        errorCode.isAcceptableOrUnknown(data['error_code']!, _errorCodeMeta),
      );
    } else if (isInserting) {
      context.missing(_errorCodeMeta);
    }
    if (data.containsKey('offset_ms')) {
      context.handle(
        _offsetMsMeta,
        offsetMs.isAcceptableOrUnknown(data['offset_ms']!, _offsetMsMeta),
      );
    } else if (isInserting) {
      context.missing(_offsetMsMeta);
    }
    return context;
  }

  @override
  Set<GeneratedColumn> get $primaryKey => {id};
  @override
  DetectedErrorRow map(Map<String, dynamic> data, {String? tablePrefix}) {
    final effectivePrefix = tablePrefix != null ? '$tablePrefix.' : '';
    return DetectedErrorRow(
      id: attachedDatabase.typeMapping.read(
        DriftSqlType.string,
        data['${effectivePrefix}id'],
      )!,
      repetitionId: attachedDatabase.typeMapping.read(
        DriftSqlType.string,
        data['${effectivePrefix}repetition_id'],
      )!,
      errorCode: attachedDatabase.typeMapping.read(
        DriftSqlType.string,
        data['${effectivePrefix}error_code'],
      )!,
      offsetMs: attachedDatabase.typeMapping.read(
        DriftSqlType.int,
        data['${effectivePrefix}offset_ms'],
      )!,
    );
  }

  @override
  $DetectedErrorsTable createAlias(String alias) {
    return $DetectedErrorsTable(attachedDatabase, alias);
  }
}

class DetectedErrorRow extends DataClass
    implements Insertable<DetectedErrorRow> {
  final String id;
  final String repetitionId;
  final String errorCode;
  final int offsetMs;
  const DetectedErrorRow({
    required this.id,
    required this.repetitionId,
    required this.errorCode,
    required this.offsetMs,
  });
  @override
  Map<String, Expression> toColumns(bool nullToAbsent) {
    final map = <String, Expression>{};
    map['id'] = Variable<String>(id);
    map['repetition_id'] = Variable<String>(repetitionId);
    map['error_code'] = Variable<String>(errorCode);
    map['offset_ms'] = Variable<int>(offsetMs);
    return map;
  }

  DetectedErrorsCompanion toCompanion(bool nullToAbsent) {
    return DetectedErrorsCompanion(
      id: Value(id),
      repetitionId: Value(repetitionId),
      errorCode: Value(errorCode),
      offsetMs: Value(offsetMs),
    );
  }

  factory DetectedErrorRow.fromJson(
    Map<String, dynamic> json, {
    ValueSerializer? serializer,
  }) {
    serializer ??= driftRuntimeOptions.defaultSerializer;
    return DetectedErrorRow(
      id: serializer.fromJson<String>(json['id']),
      repetitionId: serializer.fromJson<String>(json['repetitionId']),
      errorCode: serializer.fromJson<String>(json['errorCode']),
      offsetMs: serializer.fromJson<int>(json['offsetMs']),
    );
  }
  @override
  Map<String, dynamic> toJson({ValueSerializer? serializer}) {
    serializer ??= driftRuntimeOptions.defaultSerializer;
    return <String, dynamic>{
      'id': serializer.toJson<String>(id),
      'repetitionId': serializer.toJson<String>(repetitionId),
      'errorCode': serializer.toJson<String>(errorCode),
      'offsetMs': serializer.toJson<int>(offsetMs),
    };
  }

  DetectedErrorRow copyWith({
    String? id,
    String? repetitionId,
    String? errorCode,
    int? offsetMs,
  }) => DetectedErrorRow(
    id: id ?? this.id,
    repetitionId: repetitionId ?? this.repetitionId,
    errorCode: errorCode ?? this.errorCode,
    offsetMs: offsetMs ?? this.offsetMs,
  );
  DetectedErrorRow copyWithCompanion(DetectedErrorsCompanion data) {
    return DetectedErrorRow(
      id: data.id.present ? data.id.value : this.id,
      repetitionId: data.repetitionId.present
          ? data.repetitionId.value
          : this.repetitionId,
      errorCode: data.errorCode.present ? data.errorCode.value : this.errorCode,
      offsetMs: data.offsetMs.present ? data.offsetMs.value : this.offsetMs,
    );
  }

  @override
  String toString() {
    return (StringBuffer('DetectedErrorRow(')
          ..write('id: $id, ')
          ..write('repetitionId: $repetitionId, ')
          ..write('errorCode: $errorCode, ')
          ..write('offsetMs: $offsetMs')
          ..write(')'))
        .toString();
  }

  @override
  int get hashCode => Object.hash(id, repetitionId, errorCode, offsetMs);
  @override
  bool operator ==(Object other) =>
      identical(this, other) ||
      (other is DetectedErrorRow &&
          other.id == this.id &&
          other.repetitionId == this.repetitionId &&
          other.errorCode == this.errorCode &&
          other.offsetMs == this.offsetMs);
}

class DetectedErrorsCompanion extends UpdateCompanion<DetectedErrorRow> {
  final Value<String> id;
  final Value<String> repetitionId;
  final Value<String> errorCode;
  final Value<int> offsetMs;
  final Value<int> rowid;
  const DetectedErrorsCompanion({
    this.id = const Value.absent(),
    this.repetitionId = const Value.absent(),
    this.errorCode = const Value.absent(),
    this.offsetMs = const Value.absent(),
    this.rowid = const Value.absent(),
  });
  DetectedErrorsCompanion.insert({
    required String id,
    required String repetitionId,
    required String errorCode,
    required int offsetMs,
    this.rowid = const Value.absent(),
  }) : id = Value(id),
       repetitionId = Value(repetitionId),
       errorCode = Value(errorCode),
       offsetMs = Value(offsetMs);
  static Insertable<DetectedErrorRow> custom({
    Expression<String>? id,
    Expression<String>? repetitionId,
    Expression<String>? errorCode,
    Expression<int>? offsetMs,
    Expression<int>? rowid,
  }) {
    return RawValuesInsertable({
      if (id != null) 'id': id,
      if (repetitionId != null) 'repetition_id': repetitionId,
      if (errorCode != null) 'error_code': errorCode,
      if (offsetMs != null) 'offset_ms': offsetMs,
      if (rowid != null) 'rowid': rowid,
    });
  }

  DetectedErrorsCompanion copyWith({
    Value<String>? id,
    Value<String>? repetitionId,
    Value<String>? errorCode,
    Value<int>? offsetMs,
    Value<int>? rowid,
  }) {
    return DetectedErrorsCompanion(
      id: id ?? this.id,
      repetitionId: repetitionId ?? this.repetitionId,
      errorCode: errorCode ?? this.errorCode,
      offsetMs: offsetMs ?? this.offsetMs,
      rowid: rowid ?? this.rowid,
    );
  }

  @override
  Map<String, Expression> toColumns(bool nullToAbsent) {
    final map = <String, Expression>{};
    if (id.present) {
      map['id'] = Variable<String>(id.value);
    }
    if (repetitionId.present) {
      map['repetition_id'] = Variable<String>(repetitionId.value);
    }
    if (errorCode.present) {
      map['error_code'] = Variable<String>(errorCode.value);
    }
    if (offsetMs.present) {
      map['offset_ms'] = Variable<int>(offsetMs.value);
    }
    if (rowid.present) {
      map['rowid'] = Variable<int>(rowid.value);
    }
    return map;
  }

  @override
  String toString() {
    return (StringBuffer('DetectedErrorsCompanion(')
          ..write('id: $id, ')
          ..write('repetitionId: $repetitionId, ')
          ..write('errorCode: $errorCode, ')
          ..write('offsetMs: $offsetMs, ')
          ..write('rowid: $rowid')
          ..write(')'))
        .toString();
  }
}

class $PreferencesTable extends Preferences
    with TableInfo<$PreferencesTable, PreferenceRow> {
  @override
  final GeneratedDatabase attachedDatabase;
  final String? _alias;
  $PreferencesTable(this.attachedDatabase, [this._alias]);
  static const VerificationMeta _keyMeta = const VerificationMeta('key');
  @override
  late final GeneratedColumn<String> key = GeneratedColumn<String>(
    'key',
    aliasedName,
    false,
    type: DriftSqlType.string,
    requiredDuringInsert: true,
  );
  static const VerificationMeta _valueMeta = const VerificationMeta('value');
  @override
  late final GeneratedColumn<String> value = GeneratedColumn<String>(
    'value',
    aliasedName,
    false,
    type: DriftSqlType.string,
    requiredDuringInsert: true,
  );
  @override
  List<GeneratedColumn> get $columns => [key, value];
  @override
  String get aliasedName => _alias ?? actualTableName;
  @override
  String get actualTableName => $name;
  static const String $name = 'preference';
  @override
  VerificationContext validateIntegrity(
    Insertable<PreferenceRow> instance, {
    bool isInserting = false,
  }) {
    final context = VerificationContext();
    final data = instance.toColumns(true);
    if (data.containsKey('key')) {
      context.handle(
        _keyMeta,
        key.isAcceptableOrUnknown(data['key']!, _keyMeta),
      );
    } else if (isInserting) {
      context.missing(_keyMeta);
    }
    if (data.containsKey('value')) {
      context.handle(
        _valueMeta,
        value.isAcceptableOrUnknown(data['value']!, _valueMeta),
      );
    } else if (isInserting) {
      context.missing(_valueMeta);
    }
    return context;
  }

  @override
  Set<GeneratedColumn> get $primaryKey => {key};
  @override
  PreferenceRow map(Map<String, dynamic> data, {String? tablePrefix}) {
    final effectivePrefix = tablePrefix != null ? '$tablePrefix.' : '';
    return PreferenceRow(
      key: attachedDatabase.typeMapping.read(
        DriftSqlType.string,
        data['${effectivePrefix}key'],
      )!,
      value: attachedDatabase.typeMapping.read(
        DriftSqlType.string,
        data['${effectivePrefix}value'],
      )!,
    );
  }

  @override
  $PreferencesTable createAlias(String alias) {
    return $PreferencesTable(attachedDatabase, alias);
  }
}

class PreferenceRow extends DataClass implements Insertable<PreferenceRow> {
  final String key;
  final String value;
  const PreferenceRow({required this.key, required this.value});
  @override
  Map<String, Expression> toColumns(bool nullToAbsent) {
    final map = <String, Expression>{};
    map['key'] = Variable<String>(key);
    map['value'] = Variable<String>(value);
    return map;
  }

  PreferencesCompanion toCompanion(bool nullToAbsent) {
    return PreferencesCompanion(key: Value(key), value: Value(value));
  }

  factory PreferenceRow.fromJson(
    Map<String, dynamic> json, {
    ValueSerializer? serializer,
  }) {
    serializer ??= driftRuntimeOptions.defaultSerializer;
    return PreferenceRow(
      key: serializer.fromJson<String>(json['key']),
      value: serializer.fromJson<String>(json['value']),
    );
  }
  @override
  Map<String, dynamic> toJson({ValueSerializer? serializer}) {
    serializer ??= driftRuntimeOptions.defaultSerializer;
    return <String, dynamic>{
      'key': serializer.toJson<String>(key),
      'value': serializer.toJson<String>(value),
    };
  }

  PreferenceRow copyWith({String? key, String? value}) =>
      PreferenceRow(key: key ?? this.key, value: value ?? this.value);
  PreferenceRow copyWithCompanion(PreferencesCompanion data) {
    return PreferenceRow(
      key: data.key.present ? data.key.value : this.key,
      value: data.value.present ? data.value.value : this.value,
    );
  }

  @override
  String toString() {
    return (StringBuffer('PreferenceRow(')
          ..write('key: $key, ')
          ..write('value: $value')
          ..write(')'))
        .toString();
  }

  @override
  int get hashCode => Object.hash(key, value);
  @override
  bool operator ==(Object other) =>
      identical(this, other) ||
      (other is PreferenceRow &&
          other.key == this.key &&
          other.value == this.value);
}

class PreferencesCompanion extends UpdateCompanion<PreferenceRow> {
  final Value<String> key;
  final Value<String> value;
  final Value<int> rowid;
  const PreferencesCompanion({
    this.key = const Value.absent(),
    this.value = const Value.absent(),
    this.rowid = const Value.absent(),
  });
  PreferencesCompanion.insert({
    required String key,
    required String value,
    this.rowid = const Value.absent(),
  }) : key = Value(key),
       value = Value(value);
  static Insertable<PreferenceRow> custom({
    Expression<String>? key,
    Expression<String>? value,
    Expression<int>? rowid,
  }) {
    return RawValuesInsertable({
      if (key != null) 'key': key,
      if (value != null) 'value': value,
      if (rowid != null) 'rowid': rowid,
    });
  }

  PreferencesCompanion copyWith({
    Value<String>? key,
    Value<String>? value,
    Value<int>? rowid,
  }) {
    return PreferencesCompanion(
      key: key ?? this.key,
      value: value ?? this.value,
      rowid: rowid ?? this.rowid,
    );
  }

  @override
  Map<String, Expression> toColumns(bool nullToAbsent) {
    final map = <String, Expression>{};
    if (key.present) {
      map['key'] = Variable<String>(key.value);
    }
    if (value.present) {
      map['value'] = Variable<String>(value.value);
    }
    if (rowid.present) {
      map['rowid'] = Variable<int>(rowid.value);
    }
    return map;
  }

  @override
  String toString() {
    return (StringBuffer('PreferencesCompanion(')
          ..write('key: $key, ')
          ..write('value: $value, ')
          ..write('rowid: $rowid')
          ..write(')'))
        .toString();
  }
}

abstract class _$LocalDatabase extends GeneratedDatabase {
  _$LocalDatabase(QueryExecutor e) : super(e);
  $LocalDatabaseManager get managers => $LocalDatabaseManager(this);
  late final $LocalAccountsTable localAccounts = $LocalAccountsTable(this);
  late final $WorkoutSessionsTable workoutSessions = $WorkoutSessionsTable(
    this,
  );
  late final $ExerciseSetsTable exerciseSets = $ExerciseSetsTable(this);
  late final $RepetitionsTable repetitions = $RepetitionsTable(this);
  late final $DetectedErrorsTable detectedErrors = $DetectedErrorsTable(this);
  late final $PreferencesTable preferences = $PreferencesTable(this);
  @override
  Iterable<TableInfo<Table, Object?>> get allTables =>
      allSchemaEntities.whereType<TableInfo<Table, Object?>>();
  @override
  List<DatabaseSchemaEntity> get allSchemaEntities => [
    localAccounts,
    workoutSessions,
    exerciseSets,
    repetitions,
    detectedErrors,
    preferences,
  ];
  @override
  StreamQueryUpdateRules get streamUpdateRules => const StreamQueryUpdateRules([
    WritePropagation(
      on: TableUpdateQuery.onTableName(
        'workout_session',
        limitUpdateKind: UpdateKind.delete,
      ),
      result: [TableUpdate('exercise_set', kind: UpdateKind.delete)],
    ),
    WritePropagation(
      on: TableUpdateQuery.onTableName(
        'exercise_set',
        limitUpdateKind: UpdateKind.delete,
      ),
      result: [TableUpdate('repetition', kind: UpdateKind.delete)],
    ),
    WritePropagation(
      on: TableUpdateQuery.onTableName(
        'repetition',
        limitUpdateKind: UpdateKind.delete,
      ),
      result: [TableUpdate('detected_error', kind: UpdateKind.delete)],
    ),
  ]);
}

typedef $$LocalAccountsTableCreateCompanionBuilder =
    LocalAccountsCompanion Function({
      required String userId,
      Value<String?> name,
      Value<String?> email,
      required String role,
      Value<String?> professionalType,
      Value<int?> lastServerCursor,
      Value<int> rowid,
    });
typedef $$LocalAccountsTableUpdateCompanionBuilder =
    LocalAccountsCompanion Function({
      Value<String> userId,
      Value<String?> name,
      Value<String?> email,
      Value<String> role,
      Value<String?> professionalType,
      Value<int?> lastServerCursor,
      Value<int> rowid,
    });

final class $$LocalAccountsTableReferences
    extends
        BaseReferences<_$LocalDatabase, $LocalAccountsTable, LocalAccountRow> {
  $$LocalAccountsTableReferences(
    super.$_db,
    super.$_table,
    super.$_typedResult,
  );

  static MultiTypedResultKey<$WorkoutSessionsTable, List<WorkoutSession>>
  _workoutSessionsRefsTable(_$LocalDatabase db) =>
      MultiTypedResultKey.fromTable(
        db.workoutSessions,
        aliasName: 'local_account__user_id__workout_session__user_id',
      );

  $$WorkoutSessionsTableProcessedTableManager get workoutSessionsRefs {
    final manager =
        $$WorkoutSessionsTableTableManager($_db, $_db.workoutSessions).filter(
          (f) => f.userId.userId.sqlEquals($_itemColumn<String>('user_id')!),
        );

    final cache = $_typedResult.readTableOrNull(
      _workoutSessionsRefsTable($_db),
    );
    return ProcessedTableManager(
      manager.$state.copyWith(prefetchedData: cache),
    );
  }
}

class $$LocalAccountsTableFilterComposer
    extends Composer<_$LocalDatabase, $LocalAccountsTable> {
  $$LocalAccountsTableFilterComposer({
    required super.$db,
    required super.$table,
    super.joinBuilder,
    super.$addJoinBuilderToRootComposer,
    super.$removeJoinBuilderFromRootComposer,
  });
  ColumnFilters<String> get userId => $composableBuilder(
    column: $table.userId,
    builder: (column) => ColumnFilters(column),
  );

  ColumnFilters<String> get name => $composableBuilder(
    column: $table.name,
    builder: (column) => ColumnFilters(column),
  );

  ColumnFilters<String> get email => $composableBuilder(
    column: $table.email,
    builder: (column) => ColumnFilters(column),
  );

  ColumnFilters<String> get role => $composableBuilder(
    column: $table.role,
    builder: (column) => ColumnFilters(column),
  );

  ColumnFilters<String> get professionalType => $composableBuilder(
    column: $table.professionalType,
    builder: (column) => ColumnFilters(column),
  );

  ColumnFilters<int> get lastServerCursor => $composableBuilder(
    column: $table.lastServerCursor,
    builder: (column) => ColumnFilters(column),
  );

  Expression<bool> workoutSessionsRefs(
    Expression<bool> Function($$WorkoutSessionsTableFilterComposer f) f,
  ) {
    final $$WorkoutSessionsTableFilterComposer composer = $composerBuilder(
      composer: this,
      getCurrentColumn: (t) => t.userId,
      referencedTable: $db.workoutSessions,
      getReferencedColumn: (t) => t.userId,
      builder:
          (
            joinBuilder, {
            $addJoinBuilderToRootComposer,
            $removeJoinBuilderFromRootComposer,
          }) => $$WorkoutSessionsTableFilterComposer(
            $db: $db,
            $table: $db.workoutSessions,
            $addJoinBuilderToRootComposer: $addJoinBuilderToRootComposer,
            joinBuilder: joinBuilder,
            $removeJoinBuilderFromRootComposer:
                $removeJoinBuilderFromRootComposer,
          ),
    );
    return f(composer);
  }
}

class $$LocalAccountsTableOrderingComposer
    extends Composer<_$LocalDatabase, $LocalAccountsTable> {
  $$LocalAccountsTableOrderingComposer({
    required super.$db,
    required super.$table,
    super.joinBuilder,
    super.$addJoinBuilderToRootComposer,
    super.$removeJoinBuilderFromRootComposer,
  });
  ColumnOrderings<String> get userId => $composableBuilder(
    column: $table.userId,
    builder: (column) => ColumnOrderings(column),
  );

  ColumnOrderings<String> get name => $composableBuilder(
    column: $table.name,
    builder: (column) => ColumnOrderings(column),
  );

  ColumnOrderings<String> get email => $composableBuilder(
    column: $table.email,
    builder: (column) => ColumnOrderings(column),
  );

  ColumnOrderings<String> get role => $composableBuilder(
    column: $table.role,
    builder: (column) => ColumnOrderings(column),
  );

  ColumnOrderings<String> get professionalType => $composableBuilder(
    column: $table.professionalType,
    builder: (column) => ColumnOrderings(column),
  );

  ColumnOrderings<int> get lastServerCursor => $composableBuilder(
    column: $table.lastServerCursor,
    builder: (column) => ColumnOrderings(column),
  );
}

class $$LocalAccountsTableAnnotationComposer
    extends Composer<_$LocalDatabase, $LocalAccountsTable> {
  $$LocalAccountsTableAnnotationComposer({
    required super.$db,
    required super.$table,
    super.joinBuilder,
    super.$addJoinBuilderToRootComposer,
    super.$removeJoinBuilderFromRootComposer,
  });
  GeneratedColumn<String> get userId =>
      $composableBuilder(column: $table.userId, builder: (column) => column);

  GeneratedColumn<String> get name =>
      $composableBuilder(column: $table.name, builder: (column) => column);

  GeneratedColumn<String> get email =>
      $composableBuilder(column: $table.email, builder: (column) => column);

  GeneratedColumn<String> get role =>
      $composableBuilder(column: $table.role, builder: (column) => column);

  GeneratedColumn<String> get professionalType => $composableBuilder(
    column: $table.professionalType,
    builder: (column) => column,
  );

  GeneratedColumn<int> get lastServerCursor => $composableBuilder(
    column: $table.lastServerCursor,
    builder: (column) => column,
  );

  Expression<T> workoutSessionsRefs<T extends Object>(
    Expression<T> Function($$WorkoutSessionsTableAnnotationComposer a) f,
  ) {
    final $$WorkoutSessionsTableAnnotationComposer composer = $composerBuilder(
      composer: this,
      getCurrentColumn: (t) => t.userId,
      referencedTable: $db.workoutSessions,
      getReferencedColumn: (t) => t.userId,
      builder:
          (
            joinBuilder, {
            $addJoinBuilderToRootComposer,
            $removeJoinBuilderFromRootComposer,
          }) => $$WorkoutSessionsTableAnnotationComposer(
            $db: $db,
            $table: $db.workoutSessions,
            $addJoinBuilderToRootComposer: $addJoinBuilderToRootComposer,
            joinBuilder: joinBuilder,
            $removeJoinBuilderFromRootComposer:
                $removeJoinBuilderFromRootComposer,
          ),
    );
    return f(composer);
  }
}

class $$LocalAccountsTableTableManager
    extends
        RootTableManager<
          _$LocalDatabase,
          $LocalAccountsTable,
          LocalAccountRow,
          $$LocalAccountsTableFilterComposer,
          $$LocalAccountsTableOrderingComposer,
          $$LocalAccountsTableAnnotationComposer,
          $$LocalAccountsTableCreateCompanionBuilder,
          $$LocalAccountsTableUpdateCompanionBuilder,
          (LocalAccountRow, $$LocalAccountsTableReferences),
          LocalAccountRow,
          PrefetchHooks Function({bool workoutSessionsRefs})
        > {
  $$LocalAccountsTableTableManager(
    _$LocalDatabase db,
    $LocalAccountsTable table,
  ) : super(
        TableManagerState(
          db: db,
          table: table,
          createFilteringComposer: () =>
              $$LocalAccountsTableFilterComposer($db: db, $table: table),
          createOrderingComposer: () =>
              $$LocalAccountsTableOrderingComposer($db: db, $table: table),
          createComputedFieldComposer: () =>
              $$LocalAccountsTableAnnotationComposer($db: db, $table: table),
          updateCompanionCallback:
              ({
                Value<String> userId = const Value.absent(),
                Value<String?> name = const Value.absent(),
                Value<String?> email = const Value.absent(),
                Value<String> role = const Value.absent(),
                Value<String?> professionalType = const Value.absent(),
                Value<int?> lastServerCursor = const Value.absent(),
                Value<int> rowid = const Value.absent(),
              }) => LocalAccountsCompanion(
                userId: userId,
                name: name,
                email: email,
                role: role,
                professionalType: professionalType,
                lastServerCursor: lastServerCursor,
                rowid: rowid,
              ),
          createCompanionCallback:
              ({
                required String userId,
                Value<String?> name = const Value.absent(),
                Value<String?> email = const Value.absent(),
                required String role,
                Value<String?> professionalType = const Value.absent(),
                Value<int?> lastServerCursor = const Value.absent(),
                Value<int> rowid = const Value.absent(),
              }) => LocalAccountsCompanion.insert(
                userId: userId,
                name: name,
                email: email,
                role: role,
                professionalType: professionalType,
                lastServerCursor: lastServerCursor,
                rowid: rowid,
              ),
          withReferenceMapper: (p0) => p0
              .map(
                (e) => (
                  e.readTable<$LocalAccountsTable, LocalAccountRow>(table),
                  $$LocalAccountsTableReferences(db, table, e),
                ),
              )
              .toList(),
          prefetchHooksCallback: ({workoutSessionsRefs = false}) {
            return PrefetchHooks(
              db: db,
              explicitlyWatchedTables: [
                if (workoutSessionsRefs) db.workoutSessions,
              ],
              addJoins: null,
              getPrefetchedDataCallback: (items) async {
                return [
                  if (workoutSessionsRefs)
                    await $_getPrefetchedDataByColumns<
                      LocalAccountRow,
                      $LocalAccountsTable,
                      WorkoutSession,
                      $WorkoutSessionsTable
                    >(
                      currentTable: table,
                      referencedTable: $$LocalAccountsTableReferences
                          ._workoutSessionsRefsTable(db),
                      managerFromTypedResult: (p0) =>
                          $$LocalAccountsTableReferences(
                            db,
                            table,
                            p0,
                          ).workoutSessionsRefs,
                      currentColumn: 'user_id',
                      referencedColumn: 'user_id',
                      typedResults: items,
                    ),
                ];
              },
            );
          },
        ),
      );
}

typedef $$LocalAccountsTableProcessedTableManager =
    ProcessedTableManager<
      _$LocalDatabase,
      $LocalAccountsTable,
      LocalAccountRow,
      $$LocalAccountsTableFilterComposer,
      $$LocalAccountsTableOrderingComposer,
      $$LocalAccountsTableAnnotationComposer,
      $$LocalAccountsTableCreateCompanionBuilder,
      $$LocalAccountsTableUpdateCompanionBuilder,
      (LocalAccountRow, $$LocalAccountsTableReferences),
      LocalAccountRow,
      PrefetchHooks Function({bool workoutSessionsRefs})
    >;
typedef $$WorkoutSessionsTableCreateCompanionBuilder =
    WorkoutSessionsCompanion Function({
      required String id,
      required String userId,
      required DateTime startedAt,
      Value<DateTime?> endedAt,
      required bool silentMode,
      required String rulesVersion,
      required ModelVariant poseModel,
      required RecordStatus status,
      Value<int> rowid,
    });
typedef $$WorkoutSessionsTableUpdateCompanionBuilder =
    WorkoutSessionsCompanion Function({
      Value<String> id,
      Value<String> userId,
      Value<DateTime> startedAt,
      Value<DateTime?> endedAt,
      Value<bool> silentMode,
      Value<String> rulesVersion,
      Value<ModelVariant> poseModel,
      Value<RecordStatus> status,
      Value<int> rowid,
    });

final class $$WorkoutSessionsTableReferences
    extends
        BaseReferences<_$LocalDatabase, $WorkoutSessionsTable, WorkoutSession> {
  $$WorkoutSessionsTableReferences(
    super.$_db,
    super.$_table,
    super.$_typedResult,
  );

  static $LocalAccountsTable _userIdTable(_$LocalDatabase db) => db
      .localAccounts
      .createAlias('workout_session__user_id__local_account__user_id');

  $$LocalAccountsTableProcessedTableManager get userId {
    final $_column = $_itemColumn<String>('user_id')!;

    final manager = $$LocalAccountsTableTableManager(
      $_db,
      $_db.localAccounts,
    ).filter((f) => f.userId.sqlEquals($_column));
    final item = $_typedResult.readTableOrNull(_userIdTable($_db));
    if (item == null) return manager;
    return ProcessedTableManager(
      manager.$state.copyWith(prefetchedData: [item]),
    );
  }

  static MultiTypedResultKey<$ExerciseSetsTable, List<ExerciseSet>>
  _exerciseSetsRefsTable(_$LocalDatabase db) => MultiTypedResultKey.fromTable(
    db.exerciseSets,
    aliasName: 'workout_session__id__exercise_set__session_id',
  );

  $$ExerciseSetsTableProcessedTableManager get exerciseSetsRefs {
    final manager = $$ExerciseSetsTableTableManager(
      $_db,
      $_db.exerciseSets,
    ).filter((f) => f.sessionId.id.sqlEquals($_itemColumn<String>('id')!));

    final cache = $_typedResult.readTableOrNull(_exerciseSetsRefsTable($_db));
    return ProcessedTableManager(
      manager.$state.copyWith(prefetchedData: cache),
    );
  }
}

class $$WorkoutSessionsTableFilterComposer
    extends Composer<_$LocalDatabase, $WorkoutSessionsTable> {
  $$WorkoutSessionsTableFilterComposer({
    required super.$db,
    required super.$table,
    super.joinBuilder,
    super.$addJoinBuilderToRootComposer,
    super.$removeJoinBuilderFromRootComposer,
  });
  ColumnFilters<String> get id => $composableBuilder(
    column: $table.id,
    builder: (column) => ColumnFilters(column),
  );

  ColumnWithTypeConverterFilters<DateTime, DateTime, int> get startedAt =>
      $composableBuilder(
        column: $table.startedAt,
        builder: (column) => ColumnWithTypeConverterFilters(column),
      );

  ColumnWithTypeConverterFilters<DateTime?, DateTime, int> get endedAt =>
      $composableBuilder(
        column: $table.endedAt,
        builder: (column) => ColumnWithTypeConverterFilters(column),
      );

  ColumnFilters<bool> get silentMode => $composableBuilder(
    column: $table.silentMode,
    builder: (column) => ColumnFilters(column),
  );

  ColumnFilters<String> get rulesVersion => $composableBuilder(
    column: $table.rulesVersion,
    builder: (column) => ColumnFilters(column),
  );

  ColumnWithTypeConverterFilters<ModelVariant, ModelVariant, String>
  get poseModel => $composableBuilder(
    column: $table.poseModel,
    builder: (column) => ColumnWithTypeConverterFilters(column),
  );

  ColumnWithTypeConverterFilters<RecordStatus, RecordStatus, String>
  get status => $composableBuilder(
    column: $table.status,
    builder: (column) => ColumnWithTypeConverterFilters(column),
  );

  $$LocalAccountsTableFilterComposer get userId {
    final $$LocalAccountsTableFilterComposer composer = $composerBuilder(
      composer: this,
      getCurrentColumn: (t) => t.userId,
      referencedTable: $db.localAccounts,
      getReferencedColumn: (t) => t.userId,
      builder:
          (
            joinBuilder, {
            $addJoinBuilderToRootComposer,
            $removeJoinBuilderFromRootComposer,
          }) => $$LocalAccountsTableFilterComposer(
            $db: $db,
            $table: $db.localAccounts,
            $addJoinBuilderToRootComposer: $addJoinBuilderToRootComposer,
            joinBuilder: joinBuilder,
            $removeJoinBuilderFromRootComposer:
                $removeJoinBuilderFromRootComposer,
          ),
    );
    return composer;
  }

  Expression<bool> exerciseSetsRefs(
    Expression<bool> Function($$ExerciseSetsTableFilterComposer f) f,
  ) {
    final $$ExerciseSetsTableFilterComposer composer = $composerBuilder(
      composer: this,
      getCurrentColumn: (t) => t.id,
      referencedTable: $db.exerciseSets,
      getReferencedColumn: (t) => t.sessionId,
      builder:
          (
            joinBuilder, {
            $addJoinBuilderToRootComposer,
            $removeJoinBuilderFromRootComposer,
          }) => $$ExerciseSetsTableFilterComposer(
            $db: $db,
            $table: $db.exerciseSets,
            $addJoinBuilderToRootComposer: $addJoinBuilderToRootComposer,
            joinBuilder: joinBuilder,
            $removeJoinBuilderFromRootComposer:
                $removeJoinBuilderFromRootComposer,
          ),
    );
    return f(composer);
  }
}

class $$WorkoutSessionsTableOrderingComposer
    extends Composer<_$LocalDatabase, $WorkoutSessionsTable> {
  $$WorkoutSessionsTableOrderingComposer({
    required super.$db,
    required super.$table,
    super.joinBuilder,
    super.$addJoinBuilderToRootComposer,
    super.$removeJoinBuilderFromRootComposer,
  });
  ColumnOrderings<String> get id => $composableBuilder(
    column: $table.id,
    builder: (column) => ColumnOrderings(column),
  );

  ColumnOrderings<int> get startedAt => $composableBuilder(
    column: $table.startedAt,
    builder: (column) => ColumnOrderings(column),
  );

  ColumnOrderings<int> get endedAt => $composableBuilder(
    column: $table.endedAt,
    builder: (column) => ColumnOrderings(column),
  );

  ColumnOrderings<bool> get silentMode => $composableBuilder(
    column: $table.silentMode,
    builder: (column) => ColumnOrderings(column),
  );

  ColumnOrderings<String> get rulesVersion => $composableBuilder(
    column: $table.rulesVersion,
    builder: (column) => ColumnOrderings(column),
  );

  ColumnOrderings<String> get poseModel => $composableBuilder(
    column: $table.poseModel,
    builder: (column) => ColumnOrderings(column),
  );

  ColumnOrderings<String> get status => $composableBuilder(
    column: $table.status,
    builder: (column) => ColumnOrderings(column),
  );

  $$LocalAccountsTableOrderingComposer get userId {
    final $$LocalAccountsTableOrderingComposer composer = $composerBuilder(
      composer: this,
      getCurrentColumn: (t) => t.userId,
      referencedTable: $db.localAccounts,
      getReferencedColumn: (t) => t.userId,
      builder:
          (
            joinBuilder, {
            $addJoinBuilderToRootComposer,
            $removeJoinBuilderFromRootComposer,
          }) => $$LocalAccountsTableOrderingComposer(
            $db: $db,
            $table: $db.localAccounts,
            $addJoinBuilderToRootComposer: $addJoinBuilderToRootComposer,
            joinBuilder: joinBuilder,
            $removeJoinBuilderFromRootComposer:
                $removeJoinBuilderFromRootComposer,
          ),
    );
    return composer;
  }
}

class $$WorkoutSessionsTableAnnotationComposer
    extends Composer<_$LocalDatabase, $WorkoutSessionsTable> {
  $$WorkoutSessionsTableAnnotationComposer({
    required super.$db,
    required super.$table,
    super.joinBuilder,
    super.$addJoinBuilderToRootComposer,
    super.$removeJoinBuilderFromRootComposer,
  });
  GeneratedColumn<String> get id =>
      $composableBuilder(column: $table.id, builder: (column) => column);

  GeneratedColumnWithTypeConverter<DateTime, int> get startedAt =>
      $composableBuilder(column: $table.startedAt, builder: (column) => column);

  GeneratedColumnWithTypeConverter<DateTime?, int> get endedAt =>
      $composableBuilder(column: $table.endedAt, builder: (column) => column);

  GeneratedColumn<bool> get silentMode => $composableBuilder(
    column: $table.silentMode,
    builder: (column) => column,
  );

  GeneratedColumn<String> get rulesVersion => $composableBuilder(
    column: $table.rulesVersion,
    builder: (column) => column,
  );

  GeneratedColumnWithTypeConverter<ModelVariant, String> get poseModel =>
      $composableBuilder(column: $table.poseModel, builder: (column) => column);

  GeneratedColumnWithTypeConverter<RecordStatus, String> get status =>
      $composableBuilder(column: $table.status, builder: (column) => column);

  $$LocalAccountsTableAnnotationComposer get userId {
    final $$LocalAccountsTableAnnotationComposer composer = $composerBuilder(
      composer: this,
      getCurrentColumn: (t) => t.userId,
      referencedTable: $db.localAccounts,
      getReferencedColumn: (t) => t.userId,
      builder:
          (
            joinBuilder, {
            $addJoinBuilderToRootComposer,
            $removeJoinBuilderFromRootComposer,
          }) => $$LocalAccountsTableAnnotationComposer(
            $db: $db,
            $table: $db.localAccounts,
            $addJoinBuilderToRootComposer: $addJoinBuilderToRootComposer,
            joinBuilder: joinBuilder,
            $removeJoinBuilderFromRootComposer:
                $removeJoinBuilderFromRootComposer,
          ),
    );
    return composer;
  }

  Expression<T> exerciseSetsRefs<T extends Object>(
    Expression<T> Function($$ExerciseSetsTableAnnotationComposer a) f,
  ) {
    final $$ExerciseSetsTableAnnotationComposer composer = $composerBuilder(
      composer: this,
      getCurrentColumn: (t) => t.id,
      referencedTable: $db.exerciseSets,
      getReferencedColumn: (t) => t.sessionId,
      builder:
          (
            joinBuilder, {
            $addJoinBuilderToRootComposer,
            $removeJoinBuilderFromRootComposer,
          }) => $$ExerciseSetsTableAnnotationComposer(
            $db: $db,
            $table: $db.exerciseSets,
            $addJoinBuilderToRootComposer: $addJoinBuilderToRootComposer,
            joinBuilder: joinBuilder,
            $removeJoinBuilderFromRootComposer:
                $removeJoinBuilderFromRootComposer,
          ),
    );
    return f(composer);
  }
}

class $$WorkoutSessionsTableTableManager
    extends
        RootTableManager<
          _$LocalDatabase,
          $WorkoutSessionsTable,
          WorkoutSession,
          $$WorkoutSessionsTableFilterComposer,
          $$WorkoutSessionsTableOrderingComposer,
          $$WorkoutSessionsTableAnnotationComposer,
          $$WorkoutSessionsTableCreateCompanionBuilder,
          $$WorkoutSessionsTableUpdateCompanionBuilder,
          (WorkoutSession, $$WorkoutSessionsTableReferences),
          WorkoutSession,
          PrefetchHooks Function({bool userId, bool exerciseSetsRefs})
        > {
  $$WorkoutSessionsTableTableManager(
    _$LocalDatabase db,
    $WorkoutSessionsTable table,
  ) : super(
        TableManagerState(
          db: db,
          table: table,
          createFilteringComposer: () =>
              $$WorkoutSessionsTableFilterComposer($db: db, $table: table),
          createOrderingComposer: () =>
              $$WorkoutSessionsTableOrderingComposer($db: db, $table: table),
          createComputedFieldComposer: () =>
              $$WorkoutSessionsTableAnnotationComposer($db: db, $table: table),
          updateCompanionCallback:
              ({
                Value<String> id = const Value.absent(),
                Value<String> userId = const Value.absent(),
                Value<DateTime> startedAt = const Value.absent(),
                Value<DateTime?> endedAt = const Value.absent(),
                Value<bool> silentMode = const Value.absent(),
                Value<String> rulesVersion = const Value.absent(),
                Value<ModelVariant> poseModel = const Value.absent(),
                Value<RecordStatus> status = const Value.absent(),
                Value<int> rowid = const Value.absent(),
              }) => WorkoutSessionsCompanion(
                id: id,
                userId: userId,
                startedAt: startedAt,
                endedAt: endedAt,
                silentMode: silentMode,
                rulesVersion: rulesVersion,
                poseModel: poseModel,
                status: status,
                rowid: rowid,
              ),
          createCompanionCallback:
              ({
                required String id,
                required String userId,
                required DateTime startedAt,
                Value<DateTime?> endedAt = const Value.absent(),
                required bool silentMode,
                required String rulesVersion,
                required ModelVariant poseModel,
                required RecordStatus status,
                Value<int> rowid = const Value.absent(),
              }) => WorkoutSessionsCompanion.insert(
                id: id,
                userId: userId,
                startedAt: startedAt,
                endedAt: endedAt,
                silentMode: silentMode,
                rulesVersion: rulesVersion,
                poseModel: poseModel,
                status: status,
                rowid: rowid,
              ),
          withReferenceMapper: (p0) => p0
              .map(
                (e) => (
                  e.readTable<$WorkoutSessionsTable, WorkoutSession>(table),
                  $$WorkoutSessionsTableReferences(db, table, e),
                ),
              )
              .toList(),
          prefetchHooksCallback: ({userId = false, exerciseSetsRefs = false}) {
            return PrefetchHooks(
              db: db,
              explicitlyWatchedTables: [if (exerciseSetsRefs) db.exerciseSets],
              addJoins:
                  <
                    T extends TableManagerState<
                      dynamic,
                      dynamic,
                      dynamic,
                      dynamic,
                      dynamic,
                      dynamic,
                      dynamic,
                      dynamic,
                      dynamic,
                      dynamic,
                      dynamic
                    >
                  >(state) {
                    if (userId) {
                      state = state.withJoin(
                        currentTable: table,
                        currentColumn: table.userId,
                        referencedTable: $$WorkoutSessionsTableReferences
                            ._userIdTable(db),
                        referencedColumn: $$WorkoutSessionsTableReferences
                            ._userIdTable(db)
                            .userId,
                      ) as T;
                    }

                    return state;
                  },
              getPrefetchedDataCallback: (items) async {
                return [
                  if (exerciseSetsRefs)
                    await $_getPrefetchedDataByColumns<
                      WorkoutSession,
                      $WorkoutSessionsTable,
                      ExerciseSet,
                      $ExerciseSetsTable
                    >(
                      currentTable: table,
                      referencedTable: $$WorkoutSessionsTableReferences
                          ._exerciseSetsRefsTable(db),
                      managerFromTypedResult: (p0) =>
                          $$WorkoutSessionsTableReferences(
                            db,
                            table,
                            p0,
                          ).exerciseSetsRefs,
                      currentColumn: 'id',
                      referencedColumn: 'session_id',
                      typedResults: items,
                    ),
                ];
              },
            );
          },
        ),
      );
}

typedef $$WorkoutSessionsTableProcessedTableManager =
    ProcessedTableManager<
      _$LocalDatabase,
      $WorkoutSessionsTable,
      WorkoutSession,
      $$WorkoutSessionsTableFilterComposer,
      $$WorkoutSessionsTableOrderingComposer,
      $$WorkoutSessionsTableAnnotationComposer,
      $$WorkoutSessionsTableCreateCompanionBuilder,
      $$WorkoutSessionsTableUpdateCompanionBuilder,
      (WorkoutSession, $$WorkoutSessionsTableReferences),
      WorkoutSession,
      PrefetchHooks Function({bool userId, bool exerciseSetsRefs})
    >;
typedef $$ExerciseSetsTableCreateCompanionBuilder =
    ExerciseSetsCompanion Function({
      required String id,
      required String sessionId,
      required Exercise exercise,
      required int position,
      Value<double?> weightKg,
      Value<int?> rir,
      Value<int?> discomfort,
      required int totalReps,
      required int correctReps,
      required DateTime startedAt,
      Value<DateTime?> endedAt,
      required RecordStatus status,
      Value<int> rowid,
    });
typedef $$ExerciseSetsTableUpdateCompanionBuilder =
    ExerciseSetsCompanion Function({
      Value<String> id,
      Value<String> sessionId,
      Value<Exercise> exercise,
      Value<int> position,
      Value<double?> weightKg,
      Value<int?> rir,
      Value<int?> discomfort,
      Value<int> totalReps,
      Value<int> correctReps,
      Value<DateTime> startedAt,
      Value<DateTime?> endedAt,
      Value<RecordStatus> status,
      Value<int> rowid,
    });

final class $$ExerciseSetsTableReferences
    extends BaseReferences<_$LocalDatabase, $ExerciseSetsTable, ExerciseSet> {
  $$ExerciseSetsTableReferences(super.$_db, super.$_table, super.$_typedResult);

  static $WorkoutSessionsTable _sessionIdTable(_$LocalDatabase db) => db
      .workoutSessions
      .createAlias('exercise_set__session_id__workout_session__id');

  $$WorkoutSessionsTableProcessedTableManager get sessionId {
    final $_column = $_itemColumn<String>('session_id')!;

    final manager = $$WorkoutSessionsTableTableManager(
      $_db,
      $_db.workoutSessions,
    ).filter((f) => f.id.sqlEquals($_column));
    final item = $_typedResult.readTableOrNull(_sessionIdTable($_db));
    if (item == null) return manager;
    return ProcessedTableManager(
      manager.$state.copyWith(prefetchedData: [item]),
    );
  }

  static MultiTypedResultKey<$RepetitionsTable, List<Repetition>>
  _repetitionsRefsTable(_$LocalDatabase db) => MultiTypedResultKey.fromTable(
    db.repetitions,
    aliasName: 'exercise_set__id__repetition__set_id',
  );

  $$RepetitionsTableProcessedTableManager get repetitionsRefs {
    final manager = $$RepetitionsTableTableManager(
      $_db,
      $_db.repetitions,
    ).filter((f) => f.setId.id.sqlEquals($_itemColumn<String>('id')!));

    final cache = $_typedResult.readTableOrNull(_repetitionsRefsTable($_db));
    return ProcessedTableManager(
      manager.$state.copyWith(prefetchedData: cache),
    );
  }
}

class $$ExerciseSetsTableFilterComposer
    extends Composer<_$LocalDatabase, $ExerciseSetsTable> {
  $$ExerciseSetsTableFilterComposer({
    required super.$db,
    required super.$table,
    super.joinBuilder,
    super.$addJoinBuilderToRootComposer,
    super.$removeJoinBuilderFromRootComposer,
  });
  ColumnFilters<String> get id => $composableBuilder(
    column: $table.id,
    builder: (column) => ColumnFilters(column),
  );

  ColumnWithTypeConverterFilters<Exercise, Exercise, String> get exercise =>
      $composableBuilder(
        column: $table.exercise,
        builder: (column) => ColumnWithTypeConverterFilters(column),
      );

  ColumnFilters<int> get position => $composableBuilder(
    column: $table.position,
    builder: (column) => ColumnFilters(column),
  );

  ColumnFilters<double> get weightKg => $composableBuilder(
    column: $table.weightKg,
    builder: (column) => ColumnFilters(column),
  );

  ColumnFilters<int> get rir => $composableBuilder(
    column: $table.rir,
    builder: (column) => ColumnFilters(column),
  );

  ColumnFilters<int> get discomfort => $composableBuilder(
    column: $table.discomfort,
    builder: (column) => ColumnFilters(column),
  );

  ColumnFilters<int> get totalReps => $composableBuilder(
    column: $table.totalReps,
    builder: (column) => ColumnFilters(column),
  );

  ColumnFilters<int> get correctReps => $composableBuilder(
    column: $table.correctReps,
    builder: (column) => ColumnFilters(column),
  );

  ColumnWithTypeConverterFilters<DateTime, DateTime, int> get startedAt =>
      $composableBuilder(
        column: $table.startedAt,
        builder: (column) => ColumnWithTypeConverterFilters(column),
      );

  ColumnWithTypeConverterFilters<DateTime?, DateTime, int> get endedAt =>
      $composableBuilder(
        column: $table.endedAt,
        builder: (column) => ColumnWithTypeConverterFilters(column),
      );

  ColumnWithTypeConverterFilters<RecordStatus, RecordStatus, String>
  get status => $composableBuilder(
    column: $table.status,
    builder: (column) => ColumnWithTypeConverterFilters(column),
  );

  $$WorkoutSessionsTableFilterComposer get sessionId {
    final $$WorkoutSessionsTableFilterComposer composer = $composerBuilder(
      composer: this,
      getCurrentColumn: (t) => t.sessionId,
      referencedTable: $db.workoutSessions,
      getReferencedColumn: (t) => t.id,
      builder:
          (
            joinBuilder, {
            $addJoinBuilderToRootComposer,
            $removeJoinBuilderFromRootComposer,
          }) => $$WorkoutSessionsTableFilterComposer(
            $db: $db,
            $table: $db.workoutSessions,
            $addJoinBuilderToRootComposer: $addJoinBuilderToRootComposer,
            joinBuilder: joinBuilder,
            $removeJoinBuilderFromRootComposer:
                $removeJoinBuilderFromRootComposer,
          ),
    );
    return composer;
  }

  Expression<bool> repetitionsRefs(
    Expression<bool> Function($$RepetitionsTableFilterComposer f) f,
  ) {
    final $$RepetitionsTableFilterComposer composer = $composerBuilder(
      composer: this,
      getCurrentColumn: (t) => t.id,
      referencedTable: $db.repetitions,
      getReferencedColumn: (t) => t.setId,
      builder:
          (
            joinBuilder, {
            $addJoinBuilderToRootComposer,
            $removeJoinBuilderFromRootComposer,
          }) => $$RepetitionsTableFilterComposer(
            $db: $db,
            $table: $db.repetitions,
            $addJoinBuilderToRootComposer: $addJoinBuilderToRootComposer,
            joinBuilder: joinBuilder,
            $removeJoinBuilderFromRootComposer:
                $removeJoinBuilderFromRootComposer,
          ),
    );
    return f(composer);
  }
}

class $$ExerciseSetsTableOrderingComposer
    extends Composer<_$LocalDatabase, $ExerciseSetsTable> {
  $$ExerciseSetsTableOrderingComposer({
    required super.$db,
    required super.$table,
    super.joinBuilder,
    super.$addJoinBuilderToRootComposer,
    super.$removeJoinBuilderFromRootComposer,
  });
  ColumnOrderings<String> get id => $composableBuilder(
    column: $table.id,
    builder: (column) => ColumnOrderings(column),
  );

  ColumnOrderings<String> get exercise => $composableBuilder(
    column: $table.exercise,
    builder: (column) => ColumnOrderings(column),
  );

  ColumnOrderings<int> get position => $composableBuilder(
    column: $table.position,
    builder: (column) => ColumnOrderings(column),
  );

  ColumnOrderings<double> get weightKg => $composableBuilder(
    column: $table.weightKg,
    builder: (column) => ColumnOrderings(column),
  );

  ColumnOrderings<int> get rir => $composableBuilder(
    column: $table.rir,
    builder: (column) => ColumnOrderings(column),
  );

  ColumnOrderings<int> get discomfort => $composableBuilder(
    column: $table.discomfort,
    builder: (column) => ColumnOrderings(column),
  );

  ColumnOrderings<int> get totalReps => $composableBuilder(
    column: $table.totalReps,
    builder: (column) => ColumnOrderings(column),
  );

  ColumnOrderings<int> get correctReps => $composableBuilder(
    column: $table.correctReps,
    builder: (column) => ColumnOrderings(column),
  );

  ColumnOrderings<int> get startedAt => $composableBuilder(
    column: $table.startedAt,
    builder: (column) => ColumnOrderings(column),
  );

  ColumnOrderings<int> get endedAt => $composableBuilder(
    column: $table.endedAt,
    builder: (column) => ColumnOrderings(column),
  );

  ColumnOrderings<String> get status => $composableBuilder(
    column: $table.status,
    builder: (column) => ColumnOrderings(column),
  );

  $$WorkoutSessionsTableOrderingComposer get sessionId {
    final $$WorkoutSessionsTableOrderingComposer composer = $composerBuilder(
      composer: this,
      getCurrentColumn: (t) => t.sessionId,
      referencedTable: $db.workoutSessions,
      getReferencedColumn: (t) => t.id,
      builder:
          (
            joinBuilder, {
            $addJoinBuilderToRootComposer,
            $removeJoinBuilderFromRootComposer,
          }) => $$WorkoutSessionsTableOrderingComposer(
            $db: $db,
            $table: $db.workoutSessions,
            $addJoinBuilderToRootComposer: $addJoinBuilderToRootComposer,
            joinBuilder: joinBuilder,
            $removeJoinBuilderFromRootComposer:
                $removeJoinBuilderFromRootComposer,
          ),
    );
    return composer;
  }
}

class $$ExerciseSetsTableAnnotationComposer
    extends Composer<_$LocalDatabase, $ExerciseSetsTable> {
  $$ExerciseSetsTableAnnotationComposer({
    required super.$db,
    required super.$table,
    super.joinBuilder,
    super.$addJoinBuilderToRootComposer,
    super.$removeJoinBuilderFromRootComposer,
  });
  GeneratedColumn<String> get id =>
      $composableBuilder(column: $table.id, builder: (column) => column);

  GeneratedColumnWithTypeConverter<Exercise, String> get exercise =>
      $composableBuilder(column: $table.exercise, builder: (column) => column);

  GeneratedColumn<int> get position =>
      $composableBuilder(column: $table.position, builder: (column) => column);

  GeneratedColumn<double> get weightKg =>
      $composableBuilder(column: $table.weightKg, builder: (column) => column);

  GeneratedColumn<int> get rir =>
      $composableBuilder(column: $table.rir, builder: (column) => column);

  GeneratedColumn<int> get discomfort => $composableBuilder(
    column: $table.discomfort,
    builder: (column) => column,
  );

  GeneratedColumn<int> get totalReps =>
      $composableBuilder(column: $table.totalReps, builder: (column) => column);

  GeneratedColumn<int> get correctReps => $composableBuilder(
    column: $table.correctReps,
    builder: (column) => column,
  );

  GeneratedColumnWithTypeConverter<DateTime, int> get startedAt =>
      $composableBuilder(column: $table.startedAt, builder: (column) => column);

  GeneratedColumnWithTypeConverter<DateTime?, int> get endedAt =>
      $composableBuilder(column: $table.endedAt, builder: (column) => column);

  GeneratedColumnWithTypeConverter<RecordStatus, String> get status =>
      $composableBuilder(column: $table.status, builder: (column) => column);

  $$WorkoutSessionsTableAnnotationComposer get sessionId {
    final $$WorkoutSessionsTableAnnotationComposer composer = $composerBuilder(
      composer: this,
      getCurrentColumn: (t) => t.sessionId,
      referencedTable: $db.workoutSessions,
      getReferencedColumn: (t) => t.id,
      builder:
          (
            joinBuilder, {
            $addJoinBuilderToRootComposer,
            $removeJoinBuilderFromRootComposer,
          }) => $$WorkoutSessionsTableAnnotationComposer(
            $db: $db,
            $table: $db.workoutSessions,
            $addJoinBuilderToRootComposer: $addJoinBuilderToRootComposer,
            joinBuilder: joinBuilder,
            $removeJoinBuilderFromRootComposer:
                $removeJoinBuilderFromRootComposer,
          ),
    );
    return composer;
  }

  Expression<T> repetitionsRefs<T extends Object>(
    Expression<T> Function($$RepetitionsTableAnnotationComposer a) f,
  ) {
    final $$RepetitionsTableAnnotationComposer composer = $composerBuilder(
      composer: this,
      getCurrentColumn: (t) => t.id,
      referencedTable: $db.repetitions,
      getReferencedColumn: (t) => t.setId,
      builder:
          (
            joinBuilder, {
            $addJoinBuilderToRootComposer,
            $removeJoinBuilderFromRootComposer,
          }) => $$RepetitionsTableAnnotationComposer(
            $db: $db,
            $table: $db.repetitions,
            $addJoinBuilderToRootComposer: $addJoinBuilderToRootComposer,
            joinBuilder: joinBuilder,
            $removeJoinBuilderFromRootComposer:
                $removeJoinBuilderFromRootComposer,
          ),
    );
    return f(composer);
  }
}

class $$ExerciseSetsTableTableManager
    extends
        RootTableManager<
          _$LocalDatabase,
          $ExerciseSetsTable,
          ExerciseSet,
          $$ExerciseSetsTableFilterComposer,
          $$ExerciseSetsTableOrderingComposer,
          $$ExerciseSetsTableAnnotationComposer,
          $$ExerciseSetsTableCreateCompanionBuilder,
          $$ExerciseSetsTableUpdateCompanionBuilder,
          (ExerciseSet, $$ExerciseSetsTableReferences),
          ExerciseSet,
          PrefetchHooks Function({bool sessionId, bool repetitionsRefs})
        > {
  $$ExerciseSetsTableTableManager(_$LocalDatabase db, $ExerciseSetsTable table)
    : super(
        TableManagerState(
          db: db,
          table: table,
          createFilteringComposer: () =>
              $$ExerciseSetsTableFilterComposer($db: db, $table: table),
          createOrderingComposer: () =>
              $$ExerciseSetsTableOrderingComposer($db: db, $table: table),
          createComputedFieldComposer: () =>
              $$ExerciseSetsTableAnnotationComposer($db: db, $table: table),
          updateCompanionCallback:
              ({
                Value<String> id = const Value.absent(),
                Value<String> sessionId = const Value.absent(),
                Value<Exercise> exercise = const Value.absent(),
                Value<int> position = const Value.absent(),
                Value<double?> weightKg = const Value.absent(),
                Value<int?> rir = const Value.absent(),
                Value<int?> discomfort = const Value.absent(),
                Value<int> totalReps = const Value.absent(),
                Value<int> correctReps = const Value.absent(),
                Value<DateTime> startedAt = const Value.absent(),
                Value<DateTime?> endedAt = const Value.absent(),
                Value<RecordStatus> status = const Value.absent(),
                Value<int> rowid = const Value.absent(),
              }) => ExerciseSetsCompanion(
                id: id,
                sessionId: sessionId,
                exercise: exercise,
                position: position,
                weightKg: weightKg,
                rir: rir,
                discomfort: discomfort,
                totalReps: totalReps,
                correctReps: correctReps,
                startedAt: startedAt,
                endedAt: endedAt,
                status: status,
                rowid: rowid,
              ),
          createCompanionCallback:
              ({
                required String id,
                required String sessionId,
                required Exercise exercise,
                required int position,
                Value<double?> weightKg = const Value.absent(),
                Value<int?> rir = const Value.absent(),
                Value<int?> discomfort = const Value.absent(),
                required int totalReps,
                required int correctReps,
                required DateTime startedAt,
                Value<DateTime?> endedAt = const Value.absent(),
                required RecordStatus status,
                Value<int> rowid = const Value.absent(),
              }) => ExerciseSetsCompanion.insert(
                id: id,
                sessionId: sessionId,
                exercise: exercise,
                position: position,
                weightKg: weightKg,
                rir: rir,
                discomfort: discomfort,
                totalReps: totalReps,
                correctReps: correctReps,
                startedAt: startedAt,
                endedAt: endedAt,
                status: status,
                rowid: rowid,
              ),
          withReferenceMapper: (p0) => p0
              .map(
                (e) => (
                  e.readTable<$ExerciseSetsTable, ExerciseSet>(table),
                  $$ExerciseSetsTableReferences(db, table, e),
                ),
              )
              .toList(),
          prefetchHooksCallback:
              ({sessionId = false, repetitionsRefs = false}) {
                return PrefetchHooks(
                  db: db,
                  explicitlyWatchedTables: [
                    if (repetitionsRefs) db.repetitions,
                  ],
                  addJoins:
                      <
                        T extends TableManagerState<
                          dynamic,
                          dynamic,
                          dynamic,
                          dynamic,
                          dynamic,
                          dynamic,
                          dynamic,
                          dynamic,
                          dynamic,
                          dynamic,
                          dynamic
                        >
                      >(state) {
                        if (sessionId) {
                          state = state.withJoin(
                            currentTable: table,
                            currentColumn: table.sessionId,
                            referencedTable: $$ExerciseSetsTableReferences
                                ._sessionIdTable(db),
                            referencedColumn: $$ExerciseSetsTableReferences
                                ._sessionIdTable(db)
                                .id,
                          ) as T;
                        }

                        return state;
                      },
                  getPrefetchedDataCallback: (items) async {
                    return [
                      if (repetitionsRefs)
                        await $_getPrefetchedDataByColumns<
                          ExerciseSet,
                          $ExerciseSetsTable,
                          Repetition,
                          $RepetitionsTable
                        >(
                          currentTable: table,
                          referencedTable: $$ExerciseSetsTableReferences
                              ._repetitionsRefsTable(db),
                          managerFromTypedResult: (p0) =>
                              $$ExerciseSetsTableReferences(
                                db,
                                table,
                                p0,
                              ).repetitionsRefs,
                          currentColumn: 'id',
                          referencedColumn: 'set_id',
                          typedResults: items,
                        ),
                    ];
                  },
                );
              },
        ),
      );
}

typedef $$ExerciseSetsTableProcessedTableManager =
    ProcessedTableManager<
      _$LocalDatabase,
      $ExerciseSetsTable,
      ExerciseSet,
      $$ExerciseSetsTableFilterComposer,
      $$ExerciseSetsTableOrderingComposer,
      $$ExerciseSetsTableAnnotationComposer,
      $$ExerciseSetsTableCreateCompanionBuilder,
      $$ExerciseSetsTableUpdateCompanionBuilder,
      (ExerciseSet, $$ExerciseSetsTableReferences),
      ExerciseSet,
      PrefetchHooks Function({bool sessionId, bool repetitionsRefs})
    >;
typedef $$RepetitionsTableCreateCompanionBuilder =
    RepetitionsCompanion Function({
      required String id,
      required String setId,
      required int number,
      required int durationMs,
      required bool isCorrect,
      required double minAngle,
      required double maxAngle,
      Value<int> rowid,
    });
typedef $$RepetitionsTableUpdateCompanionBuilder =
    RepetitionsCompanion Function({
      Value<String> id,
      Value<String> setId,
      Value<int> number,
      Value<int> durationMs,
      Value<bool> isCorrect,
      Value<double> minAngle,
      Value<double> maxAngle,
      Value<int> rowid,
    });

final class $$RepetitionsTableReferences
    extends BaseReferences<_$LocalDatabase, $RepetitionsTable, Repetition> {
  $$RepetitionsTableReferences(super.$_db, super.$_table, super.$_typedResult);

  static $ExerciseSetsTable _setIdTable(_$LocalDatabase db) =>
      db.exerciseSets.createAlias('repetition__set_id__exercise_set__id');

  $$ExerciseSetsTableProcessedTableManager get setId {
    final $_column = $_itemColumn<String>('set_id')!;

    final manager = $$ExerciseSetsTableTableManager(
      $_db,
      $_db.exerciseSets,
    ).filter((f) => f.id.sqlEquals($_column));
    final item = $_typedResult.readTableOrNull(_setIdTable($_db));
    if (item == null) return manager;
    return ProcessedTableManager(
      manager.$state.copyWith(prefetchedData: [item]),
    );
  }

  static MultiTypedResultKey<$DetectedErrorsTable, List<DetectedErrorRow>>
  _detectedErrorsRefsTable(_$LocalDatabase db) => MultiTypedResultKey.fromTable(
    db.detectedErrors,
    aliasName: 'repetition__id__detected_error__repetition_id',
  );

  $$DetectedErrorsTableProcessedTableManager get detectedErrorsRefs {
    final manager = $$DetectedErrorsTableTableManager(
      $_db,
      $_db.detectedErrors,
    ).filter((f) => f.repetitionId.id.sqlEquals($_itemColumn<String>('id')!));

    final cache = $_typedResult.readTableOrNull(_detectedErrorsRefsTable($_db));
    return ProcessedTableManager(
      manager.$state.copyWith(prefetchedData: cache),
    );
  }
}

class $$RepetitionsTableFilterComposer
    extends Composer<_$LocalDatabase, $RepetitionsTable> {
  $$RepetitionsTableFilterComposer({
    required super.$db,
    required super.$table,
    super.joinBuilder,
    super.$addJoinBuilderToRootComposer,
    super.$removeJoinBuilderFromRootComposer,
  });
  ColumnFilters<String> get id => $composableBuilder(
    column: $table.id,
    builder: (column) => ColumnFilters(column),
  );

  ColumnFilters<int> get number => $composableBuilder(
    column: $table.number,
    builder: (column) => ColumnFilters(column),
  );

  ColumnFilters<int> get durationMs => $composableBuilder(
    column: $table.durationMs,
    builder: (column) => ColumnFilters(column),
  );

  ColumnFilters<bool> get isCorrect => $composableBuilder(
    column: $table.isCorrect,
    builder: (column) => ColumnFilters(column),
  );

  ColumnFilters<double> get minAngle => $composableBuilder(
    column: $table.minAngle,
    builder: (column) => ColumnFilters(column),
  );

  ColumnFilters<double> get maxAngle => $composableBuilder(
    column: $table.maxAngle,
    builder: (column) => ColumnFilters(column),
  );

  $$ExerciseSetsTableFilterComposer get setId {
    final $$ExerciseSetsTableFilterComposer composer = $composerBuilder(
      composer: this,
      getCurrentColumn: (t) => t.setId,
      referencedTable: $db.exerciseSets,
      getReferencedColumn: (t) => t.id,
      builder:
          (
            joinBuilder, {
            $addJoinBuilderToRootComposer,
            $removeJoinBuilderFromRootComposer,
          }) => $$ExerciseSetsTableFilterComposer(
            $db: $db,
            $table: $db.exerciseSets,
            $addJoinBuilderToRootComposer: $addJoinBuilderToRootComposer,
            joinBuilder: joinBuilder,
            $removeJoinBuilderFromRootComposer:
                $removeJoinBuilderFromRootComposer,
          ),
    );
    return composer;
  }

  Expression<bool> detectedErrorsRefs(
    Expression<bool> Function($$DetectedErrorsTableFilterComposer f) f,
  ) {
    final $$DetectedErrorsTableFilterComposer composer = $composerBuilder(
      composer: this,
      getCurrentColumn: (t) => t.id,
      referencedTable: $db.detectedErrors,
      getReferencedColumn: (t) => t.repetitionId,
      builder:
          (
            joinBuilder, {
            $addJoinBuilderToRootComposer,
            $removeJoinBuilderFromRootComposer,
          }) => $$DetectedErrorsTableFilterComposer(
            $db: $db,
            $table: $db.detectedErrors,
            $addJoinBuilderToRootComposer: $addJoinBuilderToRootComposer,
            joinBuilder: joinBuilder,
            $removeJoinBuilderFromRootComposer:
                $removeJoinBuilderFromRootComposer,
          ),
    );
    return f(composer);
  }
}

class $$RepetitionsTableOrderingComposer
    extends Composer<_$LocalDatabase, $RepetitionsTable> {
  $$RepetitionsTableOrderingComposer({
    required super.$db,
    required super.$table,
    super.joinBuilder,
    super.$addJoinBuilderToRootComposer,
    super.$removeJoinBuilderFromRootComposer,
  });
  ColumnOrderings<String> get id => $composableBuilder(
    column: $table.id,
    builder: (column) => ColumnOrderings(column),
  );

  ColumnOrderings<int> get number => $composableBuilder(
    column: $table.number,
    builder: (column) => ColumnOrderings(column),
  );

  ColumnOrderings<int> get durationMs => $composableBuilder(
    column: $table.durationMs,
    builder: (column) => ColumnOrderings(column),
  );

  ColumnOrderings<bool> get isCorrect => $composableBuilder(
    column: $table.isCorrect,
    builder: (column) => ColumnOrderings(column),
  );

  ColumnOrderings<double> get minAngle => $composableBuilder(
    column: $table.minAngle,
    builder: (column) => ColumnOrderings(column),
  );

  ColumnOrderings<double> get maxAngle => $composableBuilder(
    column: $table.maxAngle,
    builder: (column) => ColumnOrderings(column),
  );

  $$ExerciseSetsTableOrderingComposer get setId {
    final $$ExerciseSetsTableOrderingComposer composer = $composerBuilder(
      composer: this,
      getCurrentColumn: (t) => t.setId,
      referencedTable: $db.exerciseSets,
      getReferencedColumn: (t) => t.id,
      builder:
          (
            joinBuilder, {
            $addJoinBuilderToRootComposer,
            $removeJoinBuilderFromRootComposer,
          }) => $$ExerciseSetsTableOrderingComposer(
            $db: $db,
            $table: $db.exerciseSets,
            $addJoinBuilderToRootComposer: $addJoinBuilderToRootComposer,
            joinBuilder: joinBuilder,
            $removeJoinBuilderFromRootComposer:
                $removeJoinBuilderFromRootComposer,
          ),
    );
    return composer;
  }
}

class $$RepetitionsTableAnnotationComposer
    extends Composer<_$LocalDatabase, $RepetitionsTable> {
  $$RepetitionsTableAnnotationComposer({
    required super.$db,
    required super.$table,
    super.joinBuilder,
    super.$addJoinBuilderToRootComposer,
    super.$removeJoinBuilderFromRootComposer,
  });
  GeneratedColumn<String> get id =>
      $composableBuilder(column: $table.id, builder: (column) => column);

  GeneratedColumn<int> get number =>
      $composableBuilder(column: $table.number, builder: (column) => column);

  GeneratedColumn<int> get durationMs => $composableBuilder(
    column: $table.durationMs,
    builder: (column) => column,
  );

  GeneratedColumn<bool> get isCorrect =>
      $composableBuilder(column: $table.isCorrect, builder: (column) => column);

  GeneratedColumn<double> get minAngle =>
      $composableBuilder(column: $table.minAngle, builder: (column) => column);

  GeneratedColumn<double> get maxAngle =>
      $composableBuilder(column: $table.maxAngle, builder: (column) => column);

  $$ExerciseSetsTableAnnotationComposer get setId {
    final $$ExerciseSetsTableAnnotationComposer composer = $composerBuilder(
      composer: this,
      getCurrentColumn: (t) => t.setId,
      referencedTable: $db.exerciseSets,
      getReferencedColumn: (t) => t.id,
      builder:
          (
            joinBuilder, {
            $addJoinBuilderToRootComposer,
            $removeJoinBuilderFromRootComposer,
          }) => $$ExerciseSetsTableAnnotationComposer(
            $db: $db,
            $table: $db.exerciseSets,
            $addJoinBuilderToRootComposer: $addJoinBuilderToRootComposer,
            joinBuilder: joinBuilder,
            $removeJoinBuilderFromRootComposer:
                $removeJoinBuilderFromRootComposer,
          ),
    );
    return composer;
  }

  Expression<T> detectedErrorsRefs<T extends Object>(
    Expression<T> Function($$DetectedErrorsTableAnnotationComposer a) f,
  ) {
    final $$DetectedErrorsTableAnnotationComposer composer = $composerBuilder(
      composer: this,
      getCurrentColumn: (t) => t.id,
      referencedTable: $db.detectedErrors,
      getReferencedColumn: (t) => t.repetitionId,
      builder:
          (
            joinBuilder, {
            $addJoinBuilderToRootComposer,
            $removeJoinBuilderFromRootComposer,
          }) => $$DetectedErrorsTableAnnotationComposer(
            $db: $db,
            $table: $db.detectedErrors,
            $addJoinBuilderToRootComposer: $addJoinBuilderToRootComposer,
            joinBuilder: joinBuilder,
            $removeJoinBuilderFromRootComposer:
                $removeJoinBuilderFromRootComposer,
          ),
    );
    return f(composer);
  }
}

class $$RepetitionsTableTableManager
    extends
        RootTableManager<
          _$LocalDatabase,
          $RepetitionsTable,
          Repetition,
          $$RepetitionsTableFilterComposer,
          $$RepetitionsTableOrderingComposer,
          $$RepetitionsTableAnnotationComposer,
          $$RepetitionsTableCreateCompanionBuilder,
          $$RepetitionsTableUpdateCompanionBuilder,
          (Repetition, $$RepetitionsTableReferences),
          Repetition,
          PrefetchHooks Function({bool setId, bool detectedErrorsRefs})
        > {
  $$RepetitionsTableTableManager(_$LocalDatabase db, $RepetitionsTable table)
    : super(
        TableManagerState(
          db: db,
          table: table,
          createFilteringComposer: () =>
              $$RepetitionsTableFilterComposer($db: db, $table: table),
          createOrderingComposer: () =>
              $$RepetitionsTableOrderingComposer($db: db, $table: table),
          createComputedFieldComposer: () =>
              $$RepetitionsTableAnnotationComposer($db: db, $table: table),
          updateCompanionCallback:
              ({
                Value<String> id = const Value.absent(),
                Value<String> setId = const Value.absent(),
                Value<int> number = const Value.absent(),
                Value<int> durationMs = const Value.absent(),
                Value<bool> isCorrect = const Value.absent(),
                Value<double> minAngle = const Value.absent(),
                Value<double> maxAngle = const Value.absent(),
                Value<int> rowid = const Value.absent(),
              }) => RepetitionsCompanion(
                id: id,
                setId: setId,
                number: number,
                durationMs: durationMs,
                isCorrect: isCorrect,
                minAngle: minAngle,
                maxAngle: maxAngle,
                rowid: rowid,
              ),
          createCompanionCallback:
              ({
                required String id,
                required String setId,
                required int number,
                required int durationMs,
                required bool isCorrect,
                required double minAngle,
                required double maxAngle,
                Value<int> rowid = const Value.absent(),
              }) => RepetitionsCompanion.insert(
                id: id,
                setId: setId,
                number: number,
                durationMs: durationMs,
                isCorrect: isCorrect,
                minAngle: minAngle,
                maxAngle: maxAngle,
                rowid: rowid,
              ),
          withReferenceMapper: (p0) => p0
              .map(
                (e) => (
                  e.readTable<$RepetitionsTable, Repetition>(table),
                  $$RepetitionsTableReferences(db, table, e),
                ),
              )
              .toList(),
          prefetchHooksCallback: ({setId = false, detectedErrorsRefs = false}) {
            return PrefetchHooks(
              db: db,
              explicitlyWatchedTables: [
                if (detectedErrorsRefs) db.detectedErrors,
              ],
              addJoins:
                  <
                    T extends TableManagerState<
                      dynamic,
                      dynamic,
                      dynamic,
                      dynamic,
                      dynamic,
                      dynamic,
                      dynamic,
                      dynamic,
                      dynamic,
                      dynamic,
                      dynamic
                    >
                  >(state) {
                    if (setId) {
                      state = state.withJoin(
                        currentTable: table,
                        currentColumn: table.setId,
                        referencedTable: $$RepetitionsTableReferences
                            ._setIdTable(db),
                        referencedColumn: $$RepetitionsTableReferences
                            ._setIdTable(db)
                            .id,
                      ) as T;
                    }

                    return state;
                  },
              getPrefetchedDataCallback: (items) async {
                return [
                  if (detectedErrorsRefs)
                    await $_getPrefetchedDataByColumns<
                      Repetition,
                      $RepetitionsTable,
                      DetectedErrorRow,
                      $DetectedErrorsTable
                    >(
                      currentTable: table,
                      referencedTable: $$RepetitionsTableReferences
                          ._detectedErrorsRefsTable(db),
                      managerFromTypedResult: (p0) =>
                          $$RepetitionsTableReferences(
                            db,
                            table,
                            p0,
                          ).detectedErrorsRefs,
                      currentColumn: 'id',
                      referencedColumn: 'repetition_id',
                      typedResults: items,
                    ),
                ];
              },
            );
          },
        ),
      );
}

typedef $$RepetitionsTableProcessedTableManager =
    ProcessedTableManager<
      _$LocalDatabase,
      $RepetitionsTable,
      Repetition,
      $$RepetitionsTableFilterComposer,
      $$RepetitionsTableOrderingComposer,
      $$RepetitionsTableAnnotationComposer,
      $$RepetitionsTableCreateCompanionBuilder,
      $$RepetitionsTableUpdateCompanionBuilder,
      (Repetition, $$RepetitionsTableReferences),
      Repetition,
      PrefetchHooks Function({bool setId, bool detectedErrorsRefs})
    >;
typedef $$DetectedErrorsTableCreateCompanionBuilder =
    DetectedErrorsCompanion Function({
      required String id,
      required String repetitionId,
      required String errorCode,
      required int offsetMs,
      Value<int> rowid,
    });
typedef $$DetectedErrorsTableUpdateCompanionBuilder =
    DetectedErrorsCompanion Function({
      Value<String> id,
      Value<String> repetitionId,
      Value<String> errorCode,
      Value<int> offsetMs,
      Value<int> rowid,
    });

final class $$DetectedErrorsTableReferences
    extends
        BaseReferences<
          _$LocalDatabase,
          $DetectedErrorsTable,
          DetectedErrorRow
        > {
  $$DetectedErrorsTableReferences(
    super.$_db,
    super.$_table,
    super.$_typedResult,
  );

  static $RepetitionsTable _repetitionIdTable(_$LocalDatabase db) => db
      .repetitions
      .createAlias('detected_error__repetition_id__repetition__id');

  $$RepetitionsTableProcessedTableManager get repetitionId {
    final $_column = $_itemColumn<String>('repetition_id')!;

    final manager = $$RepetitionsTableTableManager(
      $_db,
      $_db.repetitions,
    ).filter((f) => f.id.sqlEquals($_column));
    final item = $_typedResult.readTableOrNull(_repetitionIdTable($_db));
    if (item == null) return manager;
    return ProcessedTableManager(
      manager.$state.copyWith(prefetchedData: [item]),
    );
  }
}

class $$DetectedErrorsTableFilterComposer
    extends Composer<_$LocalDatabase, $DetectedErrorsTable> {
  $$DetectedErrorsTableFilterComposer({
    required super.$db,
    required super.$table,
    super.joinBuilder,
    super.$addJoinBuilderToRootComposer,
    super.$removeJoinBuilderFromRootComposer,
  });
  ColumnFilters<String> get id => $composableBuilder(
    column: $table.id,
    builder: (column) => ColumnFilters(column),
  );

  ColumnFilters<String> get errorCode => $composableBuilder(
    column: $table.errorCode,
    builder: (column) => ColumnFilters(column),
  );

  ColumnFilters<int> get offsetMs => $composableBuilder(
    column: $table.offsetMs,
    builder: (column) => ColumnFilters(column),
  );

  $$RepetitionsTableFilterComposer get repetitionId {
    final $$RepetitionsTableFilterComposer composer = $composerBuilder(
      composer: this,
      getCurrentColumn: (t) => t.repetitionId,
      referencedTable: $db.repetitions,
      getReferencedColumn: (t) => t.id,
      builder:
          (
            joinBuilder, {
            $addJoinBuilderToRootComposer,
            $removeJoinBuilderFromRootComposer,
          }) => $$RepetitionsTableFilterComposer(
            $db: $db,
            $table: $db.repetitions,
            $addJoinBuilderToRootComposer: $addJoinBuilderToRootComposer,
            joinBuilder: joinBuilder,
            $removeJoinBuilderFromRootComposer:
                $removeJoinBuilderFromRootComposer,
          ),
    );
    return composer;
  }
}

class $$DetectedErrorsTableOrderingComposer
    extends Composer<_$LocalDatabase, $DetectedErrorsTable> {
  $$DetectedErrorsTableOrderingComposer({
    required super.$db,
    required super.$table,
    super.joinBuilder,
    super.$addJoinBuilderToRootComposer,
    super.$removeJoinBuilderFromRootComposer,
  });
  ColumnOrderings<String> get id => $composableBuilder(
    column: $table.id,
    builder: (column) => ColumnOrderings(column),
  );

  ColumnOrderings<String> get errorCode => $composableBuilder(
    column: $table.errorCode,
    builder: (column) => ColumnOrderings(column),
  );

  ColumnOrderings<int> get offsetMs => $composableBuilder(
    column: $table.offsetMs,
    builder: (column) => ColumnOrderings(column),
  );

  $$RepetitionsTableOrderingComposer get repetitionId {
    final $$RepetitionsTableOrderingComposer composer = $composerBuilder(
      composer: this,
      getCurrentColumn: (t) => t.repetitionId,
      referencedTable: $db.repetitions,
      getReferencedColumn: (t) => t.id,
      builder:
          (
            joinBuilder, {
            $addJoinBuilderToRootComposer,
            $removeJoinBuilderFromRootComposer,
          }) => $$RepetitionsTableOrderingComposer(
            $db: $db,
            $table: $db.repetitions,
            $addJoinBuilderToRootComposer: $addJoinBuilderToRootComposer,
            joinBuilder: joinBuilder,
            $removeJoinBuilderFromRootComposer:
                $removeJoinBuilderFromRootComposer,
          ),
    );
    return composer;
  }
}

class $$DetectedErrorsTableAnnotationComposer
    extends Composer<_$LocalDatabase, $DetectedErrorsTable> {
  $$DetectedErrorsTableAnnotationComposer({
    required super.$db,
    required super.$table,
    super.joinBuilder,
    super.$addJoinBuilderToRootComposer,
    super.$removeJoinBuilderFromRootComposer,
  });
  GeneratedColumn<String> get id =>
      $composableBuilder(column: $table.id, builder: (column) => column);

  GeneratedColumn<String> get errorCode =>
      $composableBuilder(column: $table.errorCode, builder: (column) => column);

  GeneratedColumn<int> get offsetMs =>
      $composableBuilder(column: $table.offsetMs, builder: (column) => column);

  $$RepetitionsTableAnnotationComposer get repetitionId {
    final $$RepetitionsTableAnnotationComposer composer = $composerBuilder(
      composer: this,
      getCurrentColumn: (t) => t.repetitionId,
      referencedTable: $db.repetitions,
      getReferencedColumn: (t) => t.id,
      builder:
          (
            joinBuilder, {
            $addJoinBuilderToRootComposer,
            $removeJoinBuilderFromRootComposer,
          }) => $$RepetitionsTableAnnotationComposer(
            $db: $db,
            $table: $db.repetitions,
            $addJoinBuilderToRootComposer: $addJoinBuilderToRootComposer,
            joinBuilder: joinBuilder,
            $removeJoinBuilderFromRootComposer:
                $removeJoinBuilderFromRootComposer,
          ),
    );
    return composer;
  }
}

class $$DetectedErrorsTableTableManager
    extends
        RootTableManager<
          _$LocalDatabase,
          $DetectedErrorsTable,
          DetectedErrorRow,
          $$DetectedErrorsTableFilterComposer,
          $$DetectedErrorsTableOrderingComposer,
          $$DetectedErrorsTableAnnotationComposer,
          $$DetectedErrorsTableCreateCompanionBuilder,
          $$DetectedErrorsTableUpdateCompanionBuilder,
          (DetectedErrorRow, $$DetectedErrorsTableReferences),
          DetectedErrorRow,
          PrefetchHooks Function({bool repetitionId})
        > {
  $$DetectedErrorsTableTableManager(
    _$LocalDatabase db,
    $DetectedErrorsTable table,
  ) : super(
        TableManagerState(
          db: db,
          table: table,
          createFilteringComposer: () =>
              $$DetectedErrorsTableFilterComposer($db: db, $table: table),
          createOrderingComposer: () =>
              $$DetectedErrorsTableOrderingComposer($db: db, $table: table),
          createComputedFieldComposer: () =>
              $$DetectedErrorsTableAnnotationComposer($db: db, $table: table),
          updateCompanionCallback:
              ({
                Value<String> id = const Value.absent(),
                Value<String> repetitionId = const Value.absent(),
                Value<String> errorCode = const Value.absent(),
                Value<int> offsetMs = const Value.absent(),
                Value<int> rowid = const Value.absent(),
              }) => DetectedErrorsCompanion(
                id: id,
                repetitionId: repetitionId,
                errorCode: errorCode,
                offsetMs: offsetMs,
                rowid: rowid,
              ),
          createCompanionCallback:
              ({
                required String id,
                required String repetitionId,
                required String errorCode,
                required int offsetMs,
                Value<int> rowid = const Value.absent(),
              }) => DetectedErrorsCompanion.insert(
                id: id,
                repetitionId: repetitionId,
                errorCode: errorCode,
                offsetMs: offsetMs,
                rowid: rowid,
              ),
          withReferenceMapper: (p0) => p0
              .map(
                (e) => (
                  e.readTable<$DetectedErrorsTable, DetectedErrorRow>(table),
                  $$DetectedErrorsTableReferences(db, table, e),
                ),
              )
              .toList(),
          prefetchHooksCallback: ({repetitionId = false}) {
            return PrefetchHooks(
              db: db,
              explicitlyWatchedTables: [],
              addJoins:
                  <
                    T extends TableManagerState<
                      dynamic,
                      dynamic,
                      dynamic,
                      dynamic,
                      dynamic,
                      dynamic,
                      dynamic,
                      dynamic,
                      dynamic,
                      dynamic,
                      dynamic
                    >
                  >(state) {
                    if (repetitionId) {
                      state = state.withJoin(
                        currentTable: table,
                        currentColumn: table.repetitionId,
                        referencedTable: $$DetectedErrorsTableReferences
                            ._repetitionIdTable(db),
                        referencedColumn: $$DetectedErrorsTableReferences
                            ._repetitionIdTable(db)
                            .id,
                      ) as T;
                    }

                    return state;
                  },
              getPrefetchedDataCallback: (items) async {
                return [];
              },
            );
          },
        ),
      );
}

typedef $$DetectedErrorsTableProcessedTableManager =
    ProcessedTableManager<
      _$LocalDatabase,
      $DetectedErrorsTable,
      DetectedErrorRow,
      $$DetectedErrorsTableFilterComposer,
      $$DetectedErrorsTableOrderingComposer,
      $$DetectedErrorsTableAnnotationComposer,
      $$DetectedErrorsTableCreateCompanionBuilder,
      $$DetectedErrorsTableUpdateCompanionBuilder,
      (DetectedErrorRow, $$DetectedErrorsTableReferences),
      DetectedErrorRow,
      PrefetchHooks Function({bool repetitionId})
    >;
typedef $$PreferencesTableCreateCompanionBuilder =
    PreferencesCompanion Function({
      required String key,
      required String value,
      Value<int> rowid,
    });
typedef $$PreferencesTableUpdateCompanionBuilder =
    PreferencesCompanion Function({
      Value<String> key,
      Value<String> value,
      Value<int> rowid,
    });

class $$PreferencesTableFilterComposer
    extends Composer<_$LocalDatabase, $PreferencesTable> {
  $$PreferencesTableFilterComposer({
    required super.$db,
    required super.$table,
    super.joinBuilder,
    super.$addJoinBuilderToRootComposer,
    super.$removeJoinBuilderFromRootComposer,
  });
  ColumnFilters<String> get key => $composableBuilder(
    column: $table.key,
    builder: (column) => ColumnFilters(column),
  );

  ColumnFilters<String> get value => $composableBuilder(
    column: $table.value,
    builder: (column) => ColumnFilters(column),
  );
}

class $$PreferencesTableOrderingComposer
    extends Composer<_$LocalDatabase, $PreferencesTable> {
  $$PreferencesTableOrderingComposer({
    required super.$db,
    required super.$table,
    super.joinBuilder,
    super.$addJoinBuilderToRootComposer,
    super.$removeJoinBuilderFromRootComposer,
  });
  ColumnOrderings<String> get key => $composableBuilder(
    column: $table.key,
    builder: (column) => ColumnOrderings(column),
  );

  ColumnOrderings<String> get value => $composableBuilder(
    column: $table.value,
    builder: (column) => ColumnOrderings(column),
  );
}

class $$PreferencesTableAnnotationComposer
    extends Composer<_$LocalDatabase, $PreferencesTable> {
  $$PreferencesTableAnnotationComposer({
    required super.$db,
    required super.$table,
    super.joinBuilder,
    super.$addJoinBuilderToRootComposer,
    super.$removeJoinBuilderFromRootComposer,
  });
  GeneratedColumn<String> get key =>
      $composableBuilder(column: $table.key, builder: (column) => column);

  GeneratedColumn<String> get value =>
      $composableBuilder(column: $table.value, builder: (column) => column);
}

class $$PreferencesTableTableManager
    extends
        RootTableManager<
          _$LocalDatabase,
          $PreferencesTable,
          PreferenceRow,
          $$PreferencesTableFilterComposer,
          $$PreferencesTableOrderingComposer,
          $$PreferencesTableAnnotationComposer,
          $$PreferencesTableCreateCompanionBuilder,
          $$PreferencesTableUpdateCompanionBuilder,
          (
            PreferenceRow,
            BaseReferences<_$LocalDatabase, $PreferencesTable, PreferenceRow>,
          ),
          PreferenceRow,
          PrefetchHooks Function()
        > {
  $$PreferencesTableTableManager(_$LocalDatabase db, $PreferencesTable table)
    : super(
        TableManagerState(
          db: db,
          table: table,
          createFilteringComposer: () =>
              $$PreferencesTableFilterComposer($db: db, $table: table),
          createOrderingComposer: () =>
              $$PreferencesTableOrderingComposer($db: db, $table: table),
          createComputedFieldComposer: () =>
              $$PreferencesTableAnnotationComposer($db: db, $table: table),
          updateCompanionCallback: ({
            Value<String> key = const Value.absent(),
            Value<String> value = const Value.absent(),
            Value<int> rowid = const Value.absent(),
          }) => PreferencesCompanion(key: key, value: value, rowid: rowid),
          createCompanionCallback:
              ({
                required String key,
                required String value,
                Value<int> rowid = const Value.absent(),
              }) => PreferencesCompanion.insert(
                key: key,
                value: value,
                rowid: rowid,
              ),
          withReferenceMapper: (p0) => p0
              .map(
                (e) => (
                  e.readTable<$PreferencesTable, PreferenceRow>(table),
                  BaseReferences<
                    _$LocalDatabase,
                    $PreferencesTable,
                    PreferenceRow
                  >(db, table, e),
                ),
              )
              .toList(),
          prefetchHooksCallback: null,
        ),
      );
}

typedef $$PreferencesTableProcessedTableManager =
    ProcessedTableManager<
      _$LocalDatabase,
      $PreferencesTable,
      PreferenceRow,
      $$PreferencesTableFilterComposer,
      $$PreferencesTableOrderingComposer,
      $$PreferencesTableAnnotationComposer,
      $$PreferencesTableCreateCompanionBuilder,
      $$PreferencesTableUpdateCompanionBuilder,
      (
        PreferenceRow,
        BaseReferences<_$LocalDatabase, $PreferencesTable, PreferenceRow>,
      ),
      PreferenceRow,
      PrefetchHooks Function()
    >;

class $LocalDatabaseManager {
  final _$LocalDatabase _db;
  $LocalDatabaseManager(this._db);
  $$LocalAccountsTableTableManager get localAccounts =>
      $$LocalAccountsTableTableManager(_db, _db.localAccounts);
  $$WorkoutSessionsTableTableManager get workoutSessions =>
      $$WorkoutSessionsTableTableManager(_db, _db.workoutSessions);
  $$ExerciseSetsTableTableManager get exerciseSets =>
      $$ExerciseSetsTableTableManager(_db, _db.exerciseSets);
  $$RepetitionsTableTableManager get repetitions =>
      $$RepetitionsTableTableManager(_db, _db.repetitions);
  $$DetectedErrorsTableTableManager get detectedErrors =>
      $$DetectedErrorsTableTableManager(_db, _db.detectedErrors);
  $$PreferencesTableTableManager get preferences =>
      $$PreferencesTableTableManager(_db, _db.preferences);
}
