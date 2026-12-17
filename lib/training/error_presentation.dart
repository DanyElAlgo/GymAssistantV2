import '../analysis/repetition.dart';
import '../l10n/app_localizations.dart';

/// How a posture error is named to the user.
extension ErrorCodePresentation on ErrorCode {
  /// The error's name, in lowercase to read inside a sentence (Marco Teórico §2.5).
  String localizedName(AppLocalizations l10n) => switch (this) {
        ErrorCode.lpKneeLockout => l10n.errorLpKneeLockout,
        ErrorCode.lpKneeValgus => l10n.errorLpKneeValgus,
        ErrorCode.lpFootRotation => l10n.errorLpFootRotation,
        ErrorCode.lpdBehindNeck => l10n.errorLpdBehindNeck,
        ErrorCode.lpdTorsoSwing => l10n.errorLpdTorsoSwing,
        ErrorCode.leEndRangeMomentum => l10n.errorLeEndRangeMomentum,
        ErrorCode.leHipLift => l10n.errorLeHipLift,
      };
}
