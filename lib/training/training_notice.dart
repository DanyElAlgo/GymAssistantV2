import 'package:flutter_riverpod/flutter_riverpod.dart';

/// A message for P06 from a training screen that gave up and went back there. P06 shows it in a
/// dialog the user closes by hand, so it is not missed by someone walking back to the phone.
enum TrainingNotice {
  /// The start hold's minute ran out without the set starting (HU-34).
  startHoldTimedOut,
}

/// The notice waiting for P06 to show it, if any.
class PendingTrainingNotice extends Notifier<TrainingNotice?> {
  @override
  TrainingNotice? build() => null;

  void post(TrainingNotice notice) => state = notice;

  /// The pending notice, which is no longer pending.
  TrainingNotice? take() {
    final notice = state;
    state = null;
    return notice;
  }
}

final pendingTrainingNoticeProvider =
    NotifierProvider<PendingTrainingNotice, TrainingNotice?>(PendingTrainingNotice.new);
