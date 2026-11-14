#!/usr/bin/env python3
"""
Makes BoomDroid's menu sounds: app/src/main/res/raw/ui_move.wav, ui_select.wav, ui_back.wav.

Why make them with code? Sound effects found online come with all sorts of licences. These
are built from plain maths (sine and square waves), so they're ours, GPLv3 like the rest of
BoomDroid, and anyone can change them by editing the numbers below and running:

    python3 tools/make_sounds.py

Only Python's standard library is used. The .wav files are committed, so building the app
doesn't need Python.
"""
import math
import struct
import wave
from pathlib import Path

RATE = 22050  # samples per second: plenty for short beeps, and keeps the files tiny
OUT = Path(__file__).resolve().parent.parent / "app/src/main/res/raw"


def tone(start_hz, end_hz, ms, volume=0.5, square=0.0):
    """One beep that slides from start_hz to end_hz, fading out so it doesn't click.
    square (0 to 1) mixes in a square wave, which sounds more 'retro' than a pure sine."""
    n = int(RATE * ms / 1000)
    phase = 0.0
    samples = []
    for i in range(n):
        t = i / n
        hz = start_hz + (end_hz - start_hz) * t
        phase += 2 * math.pi * hz / RATE
        sine = math.sin(phase)
        sq = 1.0 if sine >= 0 else -1.0
        wave_value = (1 - square) * sine + square * sq * 0.6
        attack = min(1.0, i / (RATE * 0.003))   # 3 ms fade-in
        decay = (1 - t) ** 2                     # fade-out
        samples.append(wave_value * volume * attack * decay)
    return samples


def silence(ms):
    return [0.0] * int(RATE * ms / 1000)


def save(name, samples):
    OUT.mkdir(parents=True, exist_ok=True)
    with wave.open(str(OUT / name), "wb") as f:
        f.setnchannels(1)       # mono
        f.setsampwidth(2)       # 16-bit
        f.setframerate(RATE)
        f.writeframes(b"".join(struct.pack("<h", int(max(-1, min(1, s)) * 32767)) for s in samples))
    print("wrote", OUT / name)


# Moving the cursor: a short, quiet tick. You hear it a lot, so it must not get annoying.
save("ui_move.wav", tone(1400, 1100, 35, volume=0.25, square=0.3))
# Selecting (A): two rising notes.
save("ui_select.wav", tone(660, 700, 45, volume=0.4, square=0.5) + silence(10) + tone(990, 1050, 70, volume=0.4, square=0.5))
# Going back (B): one falling note.
save("ui_back.wav", tone(700, 420, 90, volume=0.35, square=0.5))
