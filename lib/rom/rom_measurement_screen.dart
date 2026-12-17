import 'dart:async';

import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../analysis/analysis_bridge.dart';
import '../analysis/analysis_event.dart';
import '../analysis/analysis_providers.dart';
import '../analysis/body.dart';
import '../analysis/camera_permission.dart';
import '../analysis/rom.dart';
import '../analysis/rom_rules_version.dart';
import '../l10n/app_localizations.dart';
import '../training/body_presentation.dart';
import '../training/portrait_lock.dart';
import 'rom_presentation.dart';

/// The ROM analyser's measurement screen, a minimal P29 (ADR-0016), in the research build only:
/// the rear camera, not mirrored, with the skeleton of the measured arm on top (ADR-0011,
/// amended), and what the camera does not see on that side.
///
/// The camera permission is asked with an explanation first; if it is denied, the screen leads
/// to the system settings. The screen stays in portrait and, through the native camera view, on.
/// Leaving it, with Back, stops ROM mode and releases the camera, and the selection screen is
/// underneath.
class RomMeasurementScreen extends ConsumerStatefulWidget {
  const RomMeasurementScreen({super.key, required this.movement, required this.side});

  final RomMovement movement;
  final Side side;

  @override
  ConsumerState<RomMeasurementScreen> createState() => _RomMeasurementScreenState();
}

enum _Stage { checkingPermission, explainingPermission, permissionDenied, camera, cameraUnavailable, analysisUnavailable }

class _RomMeasurementScreenState extends ConsumerState<RomMeasurementScreen> with WidgetsBindingObserver {
  late final AnalysisBridge _bridge;
  late final CameraPermission _permission;
  late final StreamSubscription<AnalysisEvent> _events;
  var _stage = _Stage.checkingPermission;
  var _cameraStarted = false;
  var _romModeStarted = false;

  /// The latest framing result; null until the first one arrives.
  FramingEvent? _framing;

  @override
  void initState() {
    super.initState();
    _bridge = ref.read(analysisBridgeProvider);
    _permission = ref.read(cameraPermissionProvider);
    _events = _bridge.events.listen((event) {
      if (event is FramingEvent && mounted) setState(() => _framing = event);
    });
    WidgetsBinding.instance.addObserver(this);
    _checkPermission();
  }

  @override
  void dispose() {
    _events.cancel();
    WidgetsBinding.instance.removeObserver(this);
    if (_romModeStarted) _bridge.stopRomMode();
    if (_cameraStarted) _bridge.releaseCamera();
    super.dispose();
  }

  @override
  void didChangeAppLifecycleState(AppLifecycleState state) {
    // Back from the system settings, where the professional may have granted the permission.
    if (state == AppLifecycleState.resumed && _stage == _Stage.permissionDenied) _recheckGrant();
  }

  Future<void> _recheckGrant() async {
    final status = await _permission.status();
    if (status == CameraPermissionStatus.granted) _showPermission(status, deniedStage: _Stage.permissionDenied);
  }

  Future<void> _checkPermission() async {
    final status = await _permission.status();
    _showPermission(status, deniedStage: _Stage.explainingPermission);
  }

  Future<void> _requestPermission() async {
    final status = await _permission.request();
    _showPermission(status, deniedStage: _Stage.permissionDenied);
  }

  void _showPermission(CameraPermissionStatus status, {required _Stage deniedStage}) {
    if (!mounted) return;
    setState(() => _stage = switch (status) {
          CameraPermissionStatus.granted => _Stage.camera,
          CameraPermissionStatus.permanentlyDenied => _Stage.permissionDenied,
          CameraPermissionStatus.denied => deniedStage,
        });
  }

  Future<void> _startCamera() async {
    setState(() => _framing = null);
    try {
      await _bridge.startCamera(lens: CameraLens.rear);
      _cameraStarted = true;
    } on AnalysisException catch (e) {
      if (!mounted) return;
      setState(() => _stage =
          e.code == AnalysisErrorCode.cameraPermission ? _Stage.permissionDenied : _Stage.cameraUnavailable);
      return;
    }
    try {
      await _bridge.startRomMode(movement: widget.movement, side: widget.side, romRulesVersion: activeRomRulesVersion);
      _romModeStarted = true;
    } on AnalysisException {
      // An invalid ROM rules file, or a movement the native side does not know: nothing to retry.
      if (mounted) setState(() => _stage = _Stage.analysisUnavailable);
    }
  }

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    return PortraitLock(
      child: Scaffold(
        appBar: AppBar(title: Text('${widget.movement.localizedName(l10n)} · ${widget.side.localizedArm(l10n)}')),
        body: switch (_stage) {
          _Stage.checkingPermission => const SizedBox.shrink(),
          _Stage.explainingPermission => _Notice(
              icon: Icons.videocam_outlined,
              text: l10n.romCameraPermissionExplanation,
              action: l10n.cameraPermissionAllow,
              onAction: _requestPermission,
            ),
          _Stage.permissionDenied => _Notice(
              icon: Icons.videocam_off_outlined,
              text: l10n.cameraPermissionDenied,
              action: l10n.cameraPermissionOpenSettings,
              onAction: _permission.openSettings,
            ),
          _Stage.cameraUnavailable => _Notice(
              icon: Icons.videocam_off_outlined,
              text: l10n.cameraUnavailable,
              action: l10n.retry,
              onAction: () => setState(() => _stage = _Stage.camera),
            ),
          _Stage.analysisUnavailable => Center(
              child: Padding(
                padding: const EdgeInsets.all(24),
                child: Text(l10n.analysisConfigInvalid, textAlign: TextAlign.center),
              ),
            ),
          _Stage.camera => Stack(
              fit: StackFit.expand,
              children: [
                _bridge.cameraView(onCreated: _startCamera),
                if (_framing case final framing?)
                  Positioned(
                    left: 0,
                    right: 0,
                    bottom: 0,
                    child: SafeArea(
                      top: false,
                      minimum: const EdgeInsets.all(16),
                      child: Card(
                        child: Padding(
                          padding: const EdgeInsets.all(16),
                          child: Text(
                            _framingStatus(framing, l10n),
                            key: const Key('rom-framing-status'),
                            textAlign: TextAlign.center,
                            style: Theme.of(context).textTheme.titleMedium,
                          ),
                        ),
                      ),
                    ),
                  ),
              ],
            ),
        },
      ),
    );
  }

  /// What the camera does not see on the measured side, or that it sees the whole arm.
  static String _framingStatus(FramingEvent framing, AppLocalizations l10n) => switch (framing) {
        FramingEvent(personDetected: false) => l10n.romNoPerson,
        FramingEvent(missingPoints: final missing) when missing.isNotEmpty =>
          l10n.framingMissingPoints(missing.map((point) => point.localizedName(l10n)).join(', ')),
        FramingEvent() => l10n.romFramingValid,
      };
}

/// A centred message with one action, for the states without a camera image.
class _Notice extends StatelessWidget {
  const _Notice({required this.icon, required this.text, required this.action, required this.onAction});

  final IconData icon;
  final String text;
  final String action;
  final VoidCallback onAction;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    return Center(
      child: Padding(
        padding: const EdgeInsets.all(24),
        child: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            Icon(icon, size: 64, color: theme.colorScheme.primary),
            const SizedBox(height: 24),
            Text(text, textAlign: TextAlign.center, style: theme.textTheme.bodyLarge),
            const SizedBox(height: 24),
            FilledButton(onPressed: onAction, child: Text(action)),
          ],
        ),
      ),
    );
  }
}
