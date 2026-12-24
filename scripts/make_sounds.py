#!/usr/bin/env python3
"""Make the app's two sounds, or check that they are the ones this gives.

    python3 scripts/make_sounds.py           writes the two files
    python3 scripts/make_sounds.py --check   says whether they are up to date

The sounds are plain tones made for the project, taken from nowhere: no
recording and no sample. They are the iOS app's, byte for byte.

  reached.wav   a circle was reached: 1046.5 Hz for 70 ms
  mistake.wav   a wrong circle: 196 Hz for 220 ms

Each is a sine, mono, 16 bit, 44100 samples a second, at 0.35 of full
scale, with 8 ms to come in and 8 ms to go out.
"""
import io
import math
import struct
import sys
import wave
from pathlib import Path

APP = Path(__file__).resolve().parent.parent
SOUNDS = APP / "app" / "src" / "main" / "res" / "raw"
TONES = {"reached.wav": (1046.5, 70), "mistake.wav": (196.0, 220)}
RATE, VOLUME, FADE_SECONDS = 44100, 0.35, 0.008


def tone(frequency, milliseconds):
    count = int(RATE * milliseconds / 1000)
    fade = int(RATE * FADE_SECONDS)
    frames = bytearray()
    for i in range(count):
        envelope = min(1.0, i / fade, (count - 1 - i) / fade)
        frames += struct.pack("<h", int(32767 * VOLUME * envelope * math.sin(2 * math.pi * frequency * i / RATE)))
    file = io.BytesIO()
    with wave.open(file, "wb") as out:
        out.setnchannels(1)
        out.setsampwidth(2)
        out.setframerate(RATE)
        out.writeframes(bytes(frames))
    return file.getvalue()


def main():
    check = "--check" in sys.argv[1:]
    stale = []
    for name, (frequency, milliseconds) in TONES.items():
        path = SOUNDS / name
        data = tone(frequency, milliseconds)
        if check:
            if not path.exists() or path.read_bytes() != data:
                stale.append(name)
        else:
            path.write_bytes(data)
            print("written ", path.relative_to(APP))
    if stale:
        print("not what the script gives: " + ", ".join(stale) + ". Run scripts/make_sounds.py.")
        return 1
    if check:
        print("The two sounds are the tones scripts/make_sounds.py gives.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
