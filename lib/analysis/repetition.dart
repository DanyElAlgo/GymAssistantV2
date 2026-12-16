/// A phase of the repetition state machine (DE-01), as the `phase` event names it. Mirrors
/// Kotlin's `Phase`.
enum Phase {
  /// Waiting for the start position, at the start of a set or after a long framing loss.
  idle('IDLE'),

  /// In the start position.
  start('START'),

  /// Moving away from the start position.
  outward('OUTWARD'),

  /// At the extreme of the range.
  turnaround('TURNAROUND'),

  /// Moving back to the start position.
  returning('RETURN');

  const Phase(this.code);

  /// The name on the native channel.
  final String code;

  static Phase? fromCode(String? code) {
    for (final phase in values) {
      if (phase.code == code) return phase;
    }
    return null;
  }
}

/// A posture error (Diseño §12.1, `error_code`). Mirrors Kotlin's `ErrorCode`.
enum ErrorCode {
  lpKneeLockout('LP_KNEE_LOCKOUT'),
  lpKneeValgus('LP_KNEE_VALGUS'),
  lpFootRotation('LP_FOOT_ROTATION'),
  lpdBehindNeck('LPD_BEHIND_NECK'),
  lpdTorsoSwing('LPD_TORSO_SWING'),
  leEndRangeMomentum('LE_END_RANGE_MOMENTUM'),
  leHipLift('LE_HIP_LIFT');

  const ErrorCode(this.code);

  /// The name on the native channel and in the database.
  final String code;

  static ErrorCode? fromCode(String? code) {
    for (final error in values) {
      if (error.code == code) return error;
    }
    return null;
  }
}
