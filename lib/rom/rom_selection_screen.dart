import 'package:flutter/material.dart';
import 'package:go_router/go_router.dart';

import '../analysis/body.dart';
import '../analysis/rom.dart';
import '../l10n/app_localizations.dart';
import '../routing/app_router.dart';
import '../training/portrait_lock.dart';
import 'rom_presentation.dart';

/// The ROM analyser's selection screen, a minimal P27 and P28 (ADR-0016), in the research build
/// only: the professional chooses elbow flexion or extension and the measured side, which is
/// never chosen automatically, and sees how to place the phone. «Abrir cámara» opens the
/// measurement screen, and going back from it returns here to measure another movement or arm.
class RomSelectionScreen extends StatefulWidget {
  const RomSelectionScreen({super.key});

  @override
  State<RomSelectionScreen> createState() => _RomSelectionScreenState();
}

class _RomSelectionScreenState extends State<RomSelectionScreen> {
  var _movement = RomMovement.elbowFlexion;
  var _side = Side.right;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    final theme = Theme.of(context);
    return PortraitLock(
      child: Scaffold(
        appBar: AppBar(title: Text(l10n.romSelectionTitle)),
        body: SafeArea(
          child: Column(
            children: [
              Expanded(
                child: SingleChildScrollView(
                  padding: const EdgeInsets.all(24),
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.stretch,
                    children: [
                      Text(l10n.romMovementLabel, style: theme.textTheme.titleMedium),
                      const SizedBox(height: 8),
                      SegmentedButton<RomMovement>(
                        segments: [
                          for (final movement in RomMovement.values)
                            ButtonSegment(value: movement, label: Text(movement.localizedName(l10n))),
                        ],
                        selected: {_movement},
                        onSelectionChanged: (selected) => setState(() => _movement = selected.single),
                      ),
                      const SizedBox(height: 24),
                      Text(l10n.romSideLabel, style: theme.textTheme.titleMedium),
                      const SizedBox(height: 8),
                      SegmentedButton<Side>(
                        segments: [
                          for (final side in Side.values)
                            ButtonSegment(value: side, label: Text(side.localizedArm(l10n))),
                        ],
                        selected: {_side},
                        onSelectionChanged: (selected) => setState(() => _side = selected.single),
                      ),
                      const SizedBox(height: 32),
                      Text(l10n.romGuideTitle, style: theme.textTheme.titleMedium),
                      const SizedBox(height: 16),
                      _Instruction(icon: Icons.flip_camera_android, text: l10n.romGuideRearCamera),
                      _Instruction(icon: Icons.rotate_right, text: l10n.romGuideSideView),
                      _Instruction(icon: Icons.height, text: l10n.romGuideElbowHeight),
                      _Instruction(icon: Icons.checkroom, text: l10n.romGuideClothing),
                    ],
                  ),
                ),
              ),
              Padding(
                padding: const EdgeInsets.fromLTRB(24, 8, 24, 24),
                child: SizedBox(
                  width: double.infinity,
                  child: FilledButton(
                    onPressed: () => context.push(AppRoutes.romMeasurement(_movement, _side)),
                    child: Text(l10n.romOpenCamera),
                  ),
                ),
              ),
            ],
          ),
        ),
      ),
    );
  }
}

class _Instruction extends StatelessWidget {
  const _Instruction({required this.icon, required this.text});

  final IconData icon;
  final String text;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    return Padding(
      padding: const EdgeInsets.only(bottom: 16),
      child: Row(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Icon(icon, color: theme.colorScheme.primary),
          const SizedBox(width: 16),
          Expanded(child: Text(text, style: theme.textTheme.bodyLarge)),
        ],
      ),
    );
  }
}
