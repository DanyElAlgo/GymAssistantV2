import '../analysis/analysis_event.dart';
import '../analysis/body.dart';
import '../l10n/app_localizations.dart';

/// How a [BodyPoint] is named on screen.
extension BodyPointPresentation on BodyPoint {
  String localizedName(AppLocalizations l10n) => switch (this) {
        BodyPoint.nose => l10n.bodyPointNose,
        BodyPoint.ear => l10n.bodyPointEar,
        BodyPoint.shoulder => l10n.bodyPointShoulder,
        BodyPoint.elbow => l10n.bodyPointElbow,
        BodyPoint.wrist => l10n.bodyPointWrist,
        BodyPoint.hip => l10n.bodyPointHip,
        BodyPoint.knee => l10n.bodyPointKnee,
        BodyPoint.ankle => l10n.bodyPointAnkle,
        BodyPoint.heel => l10n.bodyPointHeel,
        BodyPoint.footIndex => l10n.bodyPointFootIndex,
      };
}

/// What a [FramingEvent] tells the user is wrong.
extension FramingPresentation on FramingEvent {
  /// That no one is in view, or which body parts are out of it; null when every required
  /// body point is seen.
  String? problem(AppLocalizations l10n) => switch (this) {
        FramingEvent(personDetected: false) => l10n.framingNoPerson,
        FramingEvent(missingPoints: final missing) when missing.isNotEmpty =>
          l10n.framingMissingPoints(missing.map((point) => point.localizedName(l10n)).join(', ')),
        FramingEvent() => null,
      };
}

/// How a [Side] is named on screen.
extension SidePresentation on Side {
  String localizedName(AppLocalizations l10n) => switch (this) {
        Side.left => l10n.sideLeft,
        Side.right => l10n.sideRight,
      };
}
