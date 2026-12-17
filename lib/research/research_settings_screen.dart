import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:go_router/go_router.dart';

import '../l10n/app_localizations.dart';
import '../routing/app_router.dart';
import 'research_bridge.dart';

/// Research build only (ADR-0013): whether each set is recorded, the participant code its
/// landmark recordings carry, and the recordings on the phone (HU-33). It also opens the ROM
/// analyser, which exists only in this build (ADR-0016).
///
/// Exporting opens the Android share sheet with every recording. Once the researcher is back
/// in the app, it offers to delete the exported recordings, and deletes them only if they
/// confirm.
class ResearchSettingsScreen extends StatefulWidget {
  const ResearchSettingsScreen({super.key, required this.bridge});

  final ResearchBridge bridge;

  @override
  State<ResearchSettingsScreen> createState() => _ResearchSettingsScreenState();
}

class _ResearchSettingsScreenState extends State<ResearchSettingsScreen> with WidgetsBindingObserver {
  final _participantCode = TextEditingController();

  /// Null until the native side answers.
  ResearchSettings? _settings;

  /// Whether the participant code typed is one the native side accepts.
  var _codeValid = true;

  /// Null until the native side answers.
  List<StoredRecording>? _recordings;

  /// The recordings in the share sheet, while the researcher has not come back from it.
  List<String>? _exporting;

  /// Whether the app left the foreground for the share sheet since [_exporting] was set.
  var _leftForShareSheet = false;

  @override
  void initState() {
    super.initState();
    WidgetsBinding.instance.addObserver(this);
    _load();
  }

  @override
  void dispose() {
    WidgetsBinding.instance.removeObserver(this);
    _participantCode.dispose();
    super.dispose();
  }

  Future<void> _load() async {
    final settings = await widget.bridge.settings();
    final recordings = await widget.bridge.recordings();
    if (!mounted) return;
    setState(() {
      _settings = settings;
      _recordings = recordings;
      _participantCode.text = settings.participantCode;
    });
  }

  Future<void> _reloadRecordings() async {
    final recordings = await widget.bridge.recordings();
    if (mounted) setState(() => _recordings = recordings);
  }

  Future<void> _export(List<String> names) async {
    _exporting = names;
    _leftForShareSheet = false;
    try {
      await widget.bridge.shareRecordings(names);
    } on PlatformException {
      _exporting = null;
      if (!mounted) return;
      final l10n = AppLocalizations.of(context);
      ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(l10n.researchExportFailed)));
    }
  }

  @override
  void didChangeAppLifecycleState(AppLifecycleState state) {
    final exported = _exporting;
    if (exported == null) return;
    if (state != AppLifecycleState.resumed) {
      _leftForShareSheet = true;
    } else if (_leftForShareSheet) {
      _exporting = null;
      _offerDeletion(exported);
    }
  }

  Future<void> _offerDeletion(List<String> names) async {
    if (!mounted) return;
    final l10n = AppLocalizations.of(context);
    final delete = await showDialog<bool>(
      context: context,
      builder: (context) => AlertDialog(
        title: Text(l10n.researchDeleteTitle),
        content: Text(l10n.researchDeleteBody(names.length)),
        actions: [
          TextButton(onPressed: () => Navigator.pop(context, false), child: Text(l10n.researchDeleteKeep)),
          TextButton(onPressed: () => Navigator.pop(context, true), child: Text(l10n.researchDeleteConfirm)),
        ],
      ),
    );
    if (delete != true) return;
    await widget.bridge.deleteRecordings(names);
    await _reloadRecordings();
  }

  Future<void> _save(ResearchSettings settings) async {
    setState(() => _settings = settings);
    await widget.bridge.saveSettings(settings);
  }

  /// Saves each valid code as it is typed; an invalid one is shown but never saved.
  void _onCodeChanged(String code) {
    final valid = isValidParticipantCode(code);
    setState(() => _codeValid = valid);
    if (valid) _save(_settings!.copyWith(participantCode: code));
  }

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    final settings = _settings;
    final recordings = _recordings;
    return Scaffold(
      appBar: AppBar(title: Text(l10n.researchSettingsTitle)),
      body: settings == null || recordings == null
          ? const Center(child: CircularProgressIndicator())
          : ListView(
              children: [
                ListTile(
                  leading: const Icon(Icons.straighten),
                  title: Text(l10n.romAnalyzerEntry),
                  subtitle: Text(l10n.romAnalyzerEntryHint),
                  trailing: const Icon(Icons.chevron_right),
                  onTap: () => context.push(AppRoutes.romSelection),
                ),
                const Divider(),
                SwitchListTile(
                  title: Text(l10n.researchRecordingSwitch),
                  subtitle: Text(l10n.researchRecordingSwitchHint),
                  value: settings.recordingEnabled,
                  onChanged: (enabled) => _save(settings.copyWith(recordingEnabled: enabled)),
                ),
                Padding(
                  padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 8),
                  child: TextField(
                    controller: _participantCode,
                    maxLength: maxParticipantCodeLength,
                    onChanged: _onCodeChanged,
                    decoration: InputDecoration(
                      labelText: l10n.researchParticipantCode,
                      errorText: _codeValid ? null : l10n.researchParticipantCodeInvalid(maxParticipantCodeLength),
                    ),
                  ),
                ),
                const Divider(),
                ListTile(title: Text(l10n.researchRecordingsTitle, style: Theme.of(context).textTheme.titleMedium)),
                if (recordings.isEmpty)
                  ListTile(title: Text(l10n.researchNoRecordings))
                else
                  for (final recording in recordings)
                    ListTile(
                      title: Text(recording.name),
                      subtitle: Text(l10n.researchRecordingSize(recording.sizeBytes / 1024)),
                    ),
                Padding(
                  padding: const EdgeInsets.all(16),
                  child: FilledButton.icon(
                    icon: const Icon(Icons.share),
                    label: Text(l10n.researchExport),
                    onPressed: recordings.isEmpty ? null : () => _export([for (final r in recordings) r.name]),
                  ),
                ),
              ],
            ),
    );
  }
}
