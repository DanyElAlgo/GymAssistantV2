/// A ROM movement (GLOSSARY): one joint motion in one direction that the ROM analyser measures
/// (ADR-0016). Mirrors Kotlin's `RomMovement`.
enum RomMovement {
  elbowFlexion('ELBOW_FLEXION'),
  elbowExtension('ELBOW_EXTENSION');

  const RomMovement(this.code);

  /// The name in the ROM rules file and the native channel.
  final String code;

  static RomMovement? fromCode(String? code) {
    for (final movement in values) {
      if (movement.code == code) return movement;
    }
    return null;
  }
}

/// The camera the native analysis captures from (ADR-0011, amended): the front one for training,
/// the rear one for ROM measurement.
enum CameraLens {
  front('front'),
  rear('rear');

  const CameraLens(this.code);

  /// The name on the native channel.
  final String code;
}
