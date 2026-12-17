"""Generates the app's tones into assets/tones/, as the F2 spec (SCRUM-60) decided.

The tones are synthesised here from sine waves, so the app ships no third-party sounds and needs
no licence for them. Only the Python standard library is used, and the output is the same on
every run: regenerate after changing a tone, and commit the script and the WAV files together.

    python tools/tones/generate_tones.py

Each tone is a list of notes played one after the other. A note is a sine at its frequency plus
a quieter second harmonic, which carries better on a phone speaker, with a 5 ms attack and an
exponential decay so it ends without a click. Files are 16-bit mono PCM at 44.1 kHz, peaking at
-1 dBFS.

- start.wav: the set starts (HU-34, SCRUM-69). Two rising notes, C6 then G6, 300 ms in all.
"""

import math
import struct
import wave
from pathlib import Path

SAMPLE_RATE = 44_100
PEAK = 10 ** (-1 / 20)  # -1 dBFS
ATTACK_S = 0.005
SECOND_HARMONIC = 0.3

# Each tone: its file name and its notes as (frequency in Hz, duration in seconds).
TONES = {
    "start.wav": [(1046.50, 0.12), (1567.98, 0.18)],
}

OUTPUT = Path(__file__).resolve().parents[2] / "assets" / "tones"


def note(frequency: float, duration: float) -> list[float]:
    """One note's samples, between -1 and 1."""
    count = round(duration * SAMPLE_RATE)
    samples = []
    for i in range(count):
        t = i / SAMPLE_RATE
        attack = min(1.0, t / ATTACK_S)
        # Down to about -40 dB at the note's end.
        decay = math.exp(-4.6 * t / duration)
        wave_value = math.sin(2 * math.pi * frequency * t) + SECOND_HARMONIC * math.sin(4 * math.pi * frequency * t)
        samples.append(attack * decay * wave_value / (1 + SECOND_HARMONIC))
    return samples


def write(path: Path, samples: list[float]) -> None:
    loudest = max(abs(s) for s in samples)
    frames = b"".join(struct.pack("<h", round(s / loudest * PEAK * 32767)) for s in samples)
    with wave.open(str(path), "wb") as file:
        file.setnchannels(1)
        file.setsampwidth(2)
        file.setframerate(SAMPLE_RATE)
        file.writeframes(frames)


def main() -> None:
    OUTPUT.mkdir(parents=True, exist_ok=True)
    for name, notes in TONES.items():
        write(OUTPUT / name, [s for frequency, duration in notes for s in note(frequency, duration)])
        print(f"wrote {OUTPUT / name}")


if __name__ == "__main__":
    main()
