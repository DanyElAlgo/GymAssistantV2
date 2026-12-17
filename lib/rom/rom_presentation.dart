import '../analysis/body.dart';
import '../analysis/rom.dart';
import '../l10n/app_localizations.dart';

/// How a [RomMovement] is named on screen.
extension RomMovementPresentation on RomMovement {
  String localizedName(AppLocalizations l10n) => switch (this) {
        RomMovement.elbowFlexion => l10n.romMovementElbowFlexion,
        RomMovement.elbowExtension => l10n.romMovementElbowExtension,
      };
}

/// How the measured side is named in the ROM analyser: the patient's arm on that side.
extension RomSidePresentation on Side {
  String localizedArm(AppLocalizations l10n) => switch (this) {
        Side.left => l10n.romArmLeft,
        Side.right => l10n.romArmRight,
      };
}
