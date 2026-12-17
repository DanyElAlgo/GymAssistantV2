import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';
import 'package:intl/intl.dart';

import '../l10n/app_localizations.dart';
import '../routing/app_router.dart';
import '../workout/workout_service.dart';
import 'error_presentation.dart';
import 'exercise_presentation.dart';

/// P10, Fin de la serie: the set summary, and the weight, RIR and discomfort that close the set
/// (HU-17, HU-18). The weight is required, in kilograms with one decimal, and starts with the
/// last set of the same exercise in the workout session; the RIR is required, from 0 to 10,
/// with nothing chosen at first; the discomfort is optional, from 0 to 10, with no default.
///
/// Saving finishes the set and goes back to P06. Until then Android's Back does nothing, so a
/// set with repetitions is never left half closed.
class SetEndScreen extends ConsumerStatefulWidget {
  const SetEndScreen({super.key, required this.setId});

  final String setId;

  @override
  ConsumerState<SetEndScreen> createState() => _SetEndScreenState();
}

class _SetEndScreenState extends ConsumerState<SetEndScreen> {
  final _form = GlobalKey<FormState>();
  final _weight = TextEditingController();
  EndedSet? _endedSet;

  /// Whether Guardar was tapped, so a second tap saves nothing twice.
  var _closing = false;

  // Filled by the form fields when the form is saved.
  late double _weightKg;
  int? _rir;
  int? _discomfort;

  @override
  void initState() {
    super.initState();
    _load();
  }

  @override
  void dispose() {
    _weight.dispose();
    super.dispose();
  }

  Future<void> _load() async {
    final endedSet = await ref.read(workoutServiceProvider).endedSet(widget.setId);
    if (!mounted) return;
    // Already finished or discarded: nothing left to close here.
    if (endedSet == null) return context.go(AppRoutes.train);
    final localeName = AppLocalizations.of(context).localeName;
    setState(() {
      _endedSet = endedSet;
      if (endedSet.lastWeightKg case final weight?) _weight.text = NumberFormat('0.#', localeName).format(weight);
    });
  }

  Future<void> _save() async {
    final form = _form.currentState!;
    if (_closing || !form.validate()) return;
    form.save();
    _closing = true;
    await ref.read(workoutServiceProvider).finishSet(widget.setId, weightKg: _weightKg, rir: _rir!, discomfort: _discomfort);
    if (mounted) context.go(AppRoutes.train);
  }

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    final endedSet = _endedSet;
    return PopScope(
      canPop: false,
      child: Scaffold(
        appBar: AppBar(title: Text(l10n.setEndTitle), automaticallyImplyLeading: false),
        body: endedSet == null
            ? const SizedBox.shrink()
            : Form(
                key: _form,
                autovalidateMode: AutovalidateMode.onUserInteraction,
                child: ListView(
                  padding: const EdgeInsets.all(16),
                  children: [
                    _Summary(endedSet),
                    const SizedBox(height: 24),
                    TextFormField(
                      key: const Key('weight'),
                      controller: _weight,
                      decoration: InputDecoration(labelText: l10n.setEndWeight, border: const OutlineInputBorder()),
                      keyboardType: const TextInputType.numberWithOptions(decimal: true),
                      inputFormatters: [_weightFormat],
                      validator: (text) => text == null || text.isEmpty ? l10n.setEndWeightRequired : null,
                      onSaved: (text) => _weightKg = double.parse(text!.replaceFirst(',', '.')),
                    ),
                    const SizedBox(height: 24),
                    FormField<int>(
                      key: const Key('rir'),
                      validator: (value) => value == null ? l10n.setEndRirRequired : null,
                      onSaved: (value) => _rir = value,
                      builder: (field) => _ZeroToTen(
                        label: l10n.setEndRir,
                        value: field.value,
                        onChanged: field.didChange,
                        clearable: false,
                        errorText: field.errorText,
                      ),
                    ),
                    const SizedBox(height: 24),
                    FormField<int>(
                      key: const Key('discomfort'),
                      onSaved: (value) => _discomfort = value,
                      builder: (field) => _ZeroToTen(
                        label: l10n.setEndDiscomfort,
                        value: field.value,
                        onChanged: field.didChange,
                        clearable: true,
                      ),
                    ),
                    const SizedBox(height: 32),
                    FilledButton(onPressed: _save, child: Text(l10n.setEndSave)),
                  ],
                ),
              ),
      ),
    );
  }
}

/// Up to 9999.9 kg: at most four digits of whole kilograms and one decimal, after a comma or a
/// point. Anything else typed is not taken.
final _weightFormat = TextInputFormatter.withFunction(
  (oldValue, newValue) => RegExp(r'^(\d{1,4}([.,]\d?)?)?$').hasMatch(newValue.text) ? newValue : oldValue,
);

/// The set summary (HU-17): the exercise, its total repetitions, the share of correct ones and
/// its most frequent error, if any.
class _Summary extends StatelessWidget {
  const _Summary(this.endedSet);

  final EndedSet endedSet;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    final text = Theme.of(context).textTheme;
    return Card(
      child: Padding(
        padding: const EdgeInsets.all(16),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Text(endedSet.exercise.localizedName(l10n), style: text.titleMedium),
            const SizedBox(height: 4),
            Text(l10n.setEndRepetitions(endedSet.totalRepetitions), style: text.bodyLarge),
            Text(l10n.setEndCorrect(endedSet.correctRepetitions / endedSet.totalRepetitions), style: text.bodyLarge),
            if (endedSet.mostFrequentError case final error?)
              Text(l10n.setEndMostFrequentError(error.localizedName(l10n)), style: text.bodyLarge),
          ],
        ),
      ),
    );
  }
}

/// A choice from 0 to 10, one tap each. When [clearable], tapping the chosen value again
/// leaves nothing chosen.
class _ZeroToTen extends StatelessWidget {
  const _ZeroToTen({
    required this.label,
    required this.value,
    required this.onChanged,
    required this.clearable,
    this.errorText,
  });

  final String label;
  final int? value;
  final ValueChanged<int?> onChanged;
  final bool clearable;
  final String? errorText;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final errorText = this.errorText;
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Text(label, style: theme.textTheme.bodyLarge),
        const SizedBox(height: 8),
        Wrap(
          spacing: 8,
          runSpacing: 8,
          children: [
            for (var option = 0; option <= 10; option++)
              ChoiceChip(
                label: Text('$option'),
                selected: value == option,
                onSelected: (selected) {
                  if (selected) {
                    onChanged(option);
                  } else if (clearable) {
                    onChanged(null);
                  }
                },
              ),
          ],
        ),
        if (errorText != null) ...[
          const SizedBox(height: 8),
          Text(errorText, style: theme.textTheme.bodySmall?.copyWith(color: theme.colorScheme.error)),
        ],
      ],
    );
  }
}
