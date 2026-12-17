# GymAssistant

An Android assistant that watches a person train on one of three gym machines through the phone camera, counts repetitions, detects posture errors and gives feedback in real time, then tracks progress over weeks. Headwords are the English names used in code; the Spanish term in parentheses is the one the thesis documents use.

## People and roles

**Anonymous user** (Usuario anónimo):
A person using the app without an account; everything they record exists only on their phone.
_Avoid_: guest, offline user

**Registered user** (Usuario registrado):
A person with an account; can do everything an anonymous user can, plus sync, see the full dashboard and link with a professional.

**Professional** (Profesional):
A registered user whose role request was approved, either as an **instructor** or a **physiotherapist**; both have identical permissions.
_Avoid_: coach, trainer (as role names)

**Linked user** (Usuario vinculado):
A registered user who has an active link with a given professional, from that professional's point of view.
_Avoid_: client, patient, student

**Administrator** (Administrador):
The person who approves role requests and exports research data; during the project this is the researcher.

**Role request** (Solicitud de rol):
A registered user's request to become a professional, which the administrator approves or rejects.

**Link code** (Código de vinculación):
A short-lived, single-use code a professional generates so one user can link with them.

**Link** (Vínculo):
The relationship between a professional and a linked user that lets the professional see that user's progress and assign goals; ending it keeps it as history but removes access.
_Avoid_: connection, subscription

## Training

**Exercise** (Ejercicio):
One of the three supported machines: 45° leg press, lat pulldown, or leg extension. Each has its own camera view and governing joint angle.
_Avoid_: machine (when meaning the analysed movement), workout

**Workout session** (Sesión):
One visit to the gym, containing one or more sets of one or more exercises. It starts with its first set and ends when the user finishes it; one the user never finishes ends where its last set ended.
_Avoid_: "session" on its own (collides with a login session), workout, training

**Set** (Serie):
A run of consecutive repetitions of one exercise. The user ends it, never the app, and it is closed by recording its weight, RIR and discomfort.
_Avoid_: series

**Repetition** (Repetición):
One complete cycle of the movement through all four phases; it is the unit every technique metric is built from. Each repetition is either correct or carries one or more detected errors.
_Avoid_: rep (in code and docs)

**Partial repetition** (Rango parcial):
A movement that leaves the start position but returns before reaching the turnaround; it is not counted.

**Phase** (Fase):
One stage of a repetition: **START** (rest position), **OUTWARD** (moving away from the start), **TURNAROUND** (the extreme of the range), **RETURN** (moving back to the start). What each phase means physically depends on the exercise.

**Weight** (Peso):
The load in kilograms the user reports for a set.

**RIR** (Repeticiones en reserva):
Repetitions in reserve: how many more repetitions the user believes they could have done when the set ended.

**Discomfort** (Molestia):
An optional 0–10 rating of pain or discomfort the user reports for a set.

## Analysis

**Pose** (Pose):
The 33 body landmarks estimated from a single camera frame, in the frame's coordinates and in world coordinates (metres, origin between the hips), the ones foot rotation is measured in (Marco Teórico §2.5).

**Landmark** (Punto articular):
One of the 33 points a pose tracks, on a given side where it has one: the left knee, the right heel, the nose.
_Avoid_: keypoint, joint (when meaning the tracked point)

**Body point** (Punto corporal):
A tracked point of the body named without its side, such as the hip, knee, ear or heel. Most have a left and a right landmark, and the measured side picks which one is analysed; the nose has only one.
_Avoid_: joint (ears, noses and heels aren't joints), landmark (when no side is meant)

**Joint angle** (Ángulo articular):
The angle at a joint (hip, knee, elbow, shoulder) between the two body segments that meet there, 180° when the limb is straight. Thresholds and recorded angles use it; Marco Teórico writes some thresholds as flexion, which is 180° minus the joint angle.
_Avoid_: flexion (for a joint angle; the value that reads as flexion is the clinical angle)

**Camera position** (Posición de cámara):
Where the phone stands relative to the user and the machine: **side** (0°, perpendicular to the user's side), **oblique** (diagonal, 30° from the side) or **front**. Each exercise has a recommended camera position: oblique for the leg press, side for the lat pulldown and the leg extension.
_Avoid_: camera angle (collides with joint angles)

**Primary angle** (Ángulo principal):
The joint angle that drives an exercise's phases: the knee for the leg press and the leg extension, the elbow for the lat pulldown.

**Measured side** (Lado medido):
The body side, left or right, whose landmarks an exercise or a ROM movement is analysed on. In training it is chosen when framing becomes valid and stays fixed for the set; in ROM measurement the professional picks it before the trial.

**Framing** (Encuadre):
Whether every body point an exercise needs, for its primary angle and for each of its posture rules, is visible to the camera. A set can only start after framing has been valid for a short continuous period. During a set a short loss is tolerated; a longer one discards the repetition in progress, and counting resumes once framing returns.

**Start hold** (Espera en posición):
Holding the exercise's start position, with framing valid, for a few seconds without a break after tapping to start a set. When the hold completes, the set starts by itself, so the user never has to reach the phone from the machine; if it doesn't happen within a minute, the attempt is given up.
_Avoid_: countdown (that is only what the screen shows during the hold)

**Posture rule** (Regla postural):
A detectable error for one exercise, defined by a threshold and a priority. A **frame rule** is checked on every frame of the phases it applies to and is confirmed once it has held for its persistence. A **repetition rule** is judged once per repetition, at a fixed point of the movement, over what the whole repetition did, such as how far the trunk swung or how fast the knee straightened.

**Detected error** (Error detectado):
An occurrence of a posture rule during a specific repetition.
_Avoid_: mistake, fault, violation

**Torso swing** (Inclinación o balanceo del tronco):
The lat-pulldown error in which the user leans the trunk back to help pull the bar down. It covers both a static lean past about 30° and a change of trunk angle beyond a threshold during the repetition; calibration tunes both limits.
_Avoid_: tilting

**Threshold** (Umbral):
The angle, distance or speed limit at which a posture rule or a phase change fires.

**Persistence** (Persistencia):
How long a frame rule's condition must hold without interruption before a detected error is confirmed. It is a time, not a number of frames, so it means the same whatever the set frame rate.

**Hysteresis** (Histéresis):
The margin an angle must cross beyond a threshold before the phase changes, so jitter around the threshold doesn't produce false repetitions.

**Priority** (Prioridad):
The rank that decides which alert to show when several errors are detected at once; 1 is the highest. Priority 1 is for errors with a risk of injury, which sound an alert tone; priority 2 errors sound a soft tone.

**Rules version** (Versión de reglas):
The identifier of the set of thresholds a workout session was measured with. Versions 0.x are **provisional** (uncalibrated values for development); 1.0.0 is the first calibrated version.

**Calibration** (Calibración):
Fitting thresholds to labelled recordings from the gym so each posture rule reaches its target accuracy.

**Landmark recording** (Grabación de puntos):
A file with one row per frame for one set or one ROM trial: timestamp, the raw landmarks and their world coordinates, the angle analysed (a set's primary angle or a trial's clinical angle), the phase, the errors confirmed on that frame, and the context needed to interpret them, such as whether the workout session was silent. It never contains images.
_Avoid_: video, capture, log

**Reference phone** (Teléfono de referencia):
A researcher-owned phone on which calibration recordings, pilot measurements and performance targets are taken, so differences between participants' phones don't affect results.

**Set frame rate** (Fluidez):
The frames analysed per second during one set, measured as the set's mean: frames analysed divided by the set's duration. Seconds below the target are reported alongside it, not judged one by one.
_Avoid_: fps (alone, without saying over what span)

## Feedback

**Alert** (Alerta):
The on-screen message and sound shown when an error is confirmed. Only one is visible at a time: a new error replaces it only if its priority is higher.

**Alert latency** (Latencia de la alerta):
The time from the capture of the frame that confirms an error to the moment the app starts its alert. Persistence happens before that frame, so it isn't part of the alert latency.
_Avoid_: latency (alone, without saying from where to where)

**Cooldown** (Tiempo mínimo entre mensajes):
The minimum wait before the same alert can be shown again.

**Silent mode** (Modo silencioso):
A way of training in which errors are detected and recorded but no alerts or error summaries are shown; it exists for the research pretest and posttest measurements. It is chosen for a whole workout session, before its first set.
_Avoid_: mute (that only turns off the sound)

**Set summary** (Resumen de la serie):
Shown when a set ends: total repetitions, correct percentage and most frequent error.

**Session summary** (Resumen de la sesión):
Shown when a workout session ends: duration, number of sets, correct percentage and volume per exercise.

## Progress and goals

**Correct percentage** (Porcentaje de repeticiones correctas):
The share of repetitions with no detected error.
_Avoid_: accuracy, score

**Volume** (Volumen):
Weight × repetitions, summed over the sets of one exercise in a period.

**Effective set** (Serie efectiva):
A set finished with RIR ≤ 3.

**Estimated 1RM** (1RM estimada):
The estimated maximum weight for one repetition, computed only from sets of 10 repetitions or fewer.

**Technical decline** (Deterioro técnico):
The drop in correct percentage between the first and last set of the same exercise within one workout session.
_Avoid_: fatigue

**Goal** (Meta):
A measurable target made of an exercise, a metric, a condition (≥ or ≤), a value and a period (week or month). A goal is either **personal** (created and editable by the user) or **assigned** (created by a professional, read-only for the user).
_Avoid_: objective, target

**Goal progress** (Avance de la meta):
How far a goal has been met, from 0 to 100 %. A load goal only counts workout sessions whose correct percentage meets the minimum technique level.

## Data and sync

**Anonymous data** (Datos anónimos):
Workout sessions recorded before the user had an account. When the user registers or logs in for the first time, they can attach this data to the account; otherwise it is deleted.

**Partial dashboard** (Dashboard parcial):
The progress view built only from data stored on the phone; shown offline or to anonymous users.

**Full dashboard** (Dashboard completo):
The progress view built from synced cloud data, with weekly, monthly and per-exercise trends.

**Outbox entry** (Registro de sincronización):
A workout session waiting to be sent to the cloud, together with its delivery state.
_Avoid_: queue item, sync job

**Sync** (Sincronización):
Sending outbox entries to the cloud so each record arrives exactly once, and fetching goals and settings changed elsewhere.

## Range of motion

**ROM** (Rango de movimiento):
The arc, in degrees, through which a joint moves in one direction, as a clinician's goniometer reads it.
_Avoid_: mobility, flexibility

**ROM analyser** (Analizador de ROM):
The part of the app a professional uses to measure a patient's ROM with the rear camera, as opposed to training analysis.

**Patient** (Paciente):
A person whose ROM a professional measures. In the full ROM analyser they have a patient file that can later be associated with a linked user.
_Avoid_: user, client (for the person being measured)

**ROM movement** (Movimiento):
One joint motion in one direction that the ROM analyser measures, such as elbow flexion or elbow extension. Each has its own body points, camera view and clinical-angle convention.
_Avoid_: exercise, movement (alone, when an exercise's motion could be meant)

**Clinical angle** (Ángulo clínico):
A joint's position in the goniometer's convention: for the elbow, 0° with the arm straight, growing with flexion and negative in hyperextension. It is derived from the joint angle.
_Avoid_: joint angle, ROM (for a single reading)

**Trial** (Intento):
One measurement of a ROM movement on one side: the patient moves to the limit and holds it, and the trial ends with a recorded angle or fails.
_Avoid_: attempt, repetition

**Plateau** (Meseta):
The stretch of a trial in which the clinical angle stays within a margin for a minimum time after moving far enough from where the trial began; the median of its angles is the trial's result.
_Avoid_: peak, maximum (the plateau is held, not touched)

**Plateau frame** (Cuadro de la meseta):
The camera frame of the plateau whose angle is closest to the trial's result, shown with its skeleton and angle until the next trial. It is never saved.
_Avoid_: photo, snapshot, screenshot

**Goniometer reading** (Lectura del goniómetro):
The angle a researcher reads on a manual goniometer for the position held in a trial; it is the reference the clinical angle is validated against.
_Avoid_: ground truth, real angle, manual angle

**Level** (Nivelado):
The phone held upright, its pitch and roll each within a small tilt of vertical, as a trial requires before it may start.
_Avoid_: calibrated, aligned
