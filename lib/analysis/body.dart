/// A tracked point of the body named without its side (ADR-0012), as the rules file and the
/// `framing` event name it. Mirrors Kotlin's `BodyPoint`.
///
/// The nose has a single landmark, which serves either side.
enum BodyPoint {
  nose('nose'),
  ear('ear'),
  shoulder('shoulder'),
  elbow('elbow'),
  wrist('wrist'),
  hip('hip'),
  knee('knee'),
  ankle('ankle'),
  heel('heel'),
  footIndex('foot_index');

  const BodyPoint(this.code);

  /// The name in the rules file and the native channel.
  final String code;

  static BodyPoint? fromCode(String code) {
    for (final point in values) {
      if (point.code == code) return point;
    }
    return null;
  }
}

/// A side of the body, from the user's point of view; the measured side is one of them.
enum Side {
  left('left'),
  right('right');

  const Side(this.code);

  final String code;

  static Side? fromCode(String? code) {
    for (final side in values) {
      if (side.code == code) return side;
    }
    return null;
  }
}
