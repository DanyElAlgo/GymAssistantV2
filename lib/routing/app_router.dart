import 'package:flutter/widgets.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../analysis/body.dart';
import '../analysis/rom.dart';
import '../home/home_shell.dart';
import '../research/research_build.dart';
import '../rom/rom_measurement_screen.dart';
import '../rom/rom_selection_screen.dart';
import '../training/camera_guide_screen.dart';
import '../training/choose_exercise_screen.dart';
import '../training/exercise.dart';
import '../training/framing_screen.dart';
import '../training/set_end_screen.dart';
import '../training/set_screen.dart';

/// Route paths, kept in one place so screens never spell them out.
abstract final class AppRoutes {
  /// P06, the Train tab of P05.
  static const train = '/train';

  /// P07 for [exercise].
  static String cameraGuide(Exercise exercise) => '$train/${exercise.code}/guide';

  /// P08 for [exercise].
  static String framing(Exercise exercise) => '$train/${exercise.code}/framing';

  /// P09 for [exercise].
  static String set(Exercise exercise) => '$train/${exercise.code}/set';

  /// P10 for the ended set [setId].
  static String setEnd(String setId) => '$train/sets/$setId/end';

  /// The research settings, in the research build only (ADR-0013).
  static const researchSettings = '$train/research';

  /// The ROM analyser's selection screen, reached from the research settings (ADR-0016).
  static const romSelection = '$researchSettings/rom';

  /// The ROM analyser's measurement screen for [movement] on [side].
  static String romMeasurement(RomMovement movement, Side side) => '$romSelection/${movement.code}/${side.code}';
}

/// The app's navigation (Diseño §10.1).
///
/// The app opens straight on the Train tab of P05 without an account
/// (ADR-0002); P01 and the role-based redirects arrive with accounts in F3.
/// Training screens from P07 on cover the whole screen, without the bottom bar
/// (Diseño §10.3).
final appRouterProvider = Provider<GoRouter>((ref) {
  final rootNavigatorKey = GlobalKey<NavigatorState>();
  final router = GoRouter(
    navigatorKey: rootNavigatorKey,
    initialLocation: AppRoutes.train,
    routes: [
      StatefulShellRoute.indexedStack(
        builder: (context, state, navigationShell) => HomeShell(navigationShell: navigationShell),
        branches: [
          StatefulShellBranch(
            routes: [
              GoRoute(
                path: AppRoutes.train,
                builder: (context, state) => const ChooseExerciseScreen(),
                routes: [
                  GoRoute(
                    path: 'research',
                    parentNavigatorKey: rootNavigatorKey,
                    redirect: (context, state) => ref.read(researchSettingsProvider) == null ? AppRoutes.train : null,
                    builder: (context, state) => ref.read(researchSettingsProvider)!(),
                    // The ROM analyser exists only in the research build, behind its settings (ADR-0016).
                    routes: [
                      GoRoute(
                        path: 'rom',
                        parentNavigatorKey: rootNavigatorKey,
                        redirect: (context, state) => ref.read(researchSettingsProvider) == null ? AppRoutes.train : null,
                        builder: (context, state) => const RomSelectionScreen(),
                        routes: [
                          GoRoute(
                            path: ':movement/:side',
                            parentNavigatorKey: rootNavigatorKey,
                            redirect: (context, state) => ref.read(researchSettingsProvider) == null
                                ? AppRoutes.train
                                : _romFromPath(state) == null
                                    ? AppRoutes.romSelection
                                    : null,
                            builder: (context, state) {
                              final (movement, side) = _romFromPath(state)!;
                              return RomMeasurementScreen(movement: movement, side: side);
                            },
                          ),
                        ],
                      ),
                    ],
                  ),
                  GoRoute(
                    path: ':exercise/guide',
                    parentNavigatorKey: rootNavigatorKey,
                    redirect: (context, state) =>
                        _exerciseFromPath(state) == null ? AppRoutes.train : null,
                    builder: (context, state) => CameraGuideScreen(exercise: _exerciseFromPath(state)!),
                  ),
                  GoRoute(
                    path: ':exercise/framing',
                    parentNavigatorKey: rootNavigatorKey,
                    redirect: (context, state) =>
                        _exerciseFromPath(state) == null ? AppRoutes.train : null,
                    builder: (context, state) => FramingScreen(exercise: _exerciseFromPath(state)!),
                  ),
                  GoRoute(
                    path: ':exercise/set',
                    parentNavigatorKey: rootNavigatorKey,
                    redirect: (context, state) =>
                        _exerciseFromPath(state) == null ? AppRoutes.train : null,
                    builder: (context, state) => SetScreen(exercise: _exerciseFromPath(state)!),
                  ),
                  GoRoute(
                    path: 'sets/:setId/end',
                    parentNavigatorKey: rootNavigatorKey,
                    builder: (context, state) => SetEndScreen(setId: state.pathParameters['setId']!),
                  ),
                ],
              ),
            ],
          ),
        ],
      ),
    ],
  );
  ref.onDispose(router.dispose);
  return router;
});

Exercise? _exerciseFromPath(GoRouterState state) => Exercise.fromCode(state.pathParameters['exercise']!);

(RomMovement, Side)? _romFromPath(GoRouterState state) => switch ((
      RomMovement.fromCode(state.pathParameters['movement']),
      Side.fromCode(state.pathParameters['side']),
    )) {
      (final movement?, final side?) => (movement, side),
      _ => null,
    };
