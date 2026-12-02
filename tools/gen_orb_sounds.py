#!/usr/bin/env python3
"""Synthesizes the Orb's and the beam's sounds (all original) and encodes them to .ogg with oggenc.

  charge_loop  a humming drone while charging (seamless 2 s loop)
  tier         a bright chime when a tier is reached
  fire         the burst when the beam fires
  beam_loop    the beam's crackling hum while it fires (seamless 2 s loop)
  cancel       a falling fizzle when a charge is called off
  swing        the sword's whoosh (the game lowers its pitch for bigger swords)
  rain_release the rain's opening: a deep rumble under a fall of small chimes

The files are kept quiet (peaks well below full scale); the game raises their volume with the tier, up to 1.0
(HeartBeamEntity.loudness), so even the biggest beam is never louder than these files at full volume.

Needs oggenc (vorbis-tools). Run from the project root:  python3 tools/gen_orb_sounds.py [name ...]
With names, only those are written: oggenc's output differs from run to run, so this keeps the others' files as they are.
"""
import math
import random
import struct
import subprocess
import sys
import tempfile
import wave
from pathlib import Path

OUT = Path("src/main/resources/assets/ars_kingdom/sounds/orb")
RATE = 44100
TAU = 2 * math.pi


def write(name, samples, peak):
    """Normalizes to `peak` (0..1), writes a WAV and encodes it to OUT/name.ogg."""
    top = max(abs(s) for s in samples) or 1.0
    data = b"".join(struct.pack("<h", int(max(-1.0, min(1.0, s / top * peak)) * 32767)) for s in samples)
    OUT.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory() as tmp:
        wav = Path(tmp) / f"{name}.wav"
        with wave.open(str(wav), "wb") as w:
            w.setnchannels(1)
            w.setsampwidth(2)
            w.setframerate(RATE)
            w.writeframes(data)
        subprocess.run(["oggenc", "-Q", "-q", "5", "-o", str(OUT / f"{name}.ogg"), str(wav)], check=True)


def lowpass(samples, cutoff):
    """One-pole low-pass; cutoff may be a function of the sample index."""
    out, y = [], 0.0
    for i, x in enumerate(samples):
        c = cutoff(i) if callable(cutoff) else cutoff
        a = 1 - math.exp(-TAU * c / RATE)
        y += a * (x - y)
        out.append(y)
    return out


def looped_noise(n, rng, fade):
    """Noise whose end crossfades into its start, so it loops without a click."""
    raw = [rng.uniform(-1, 1) for _ in range(n + fade)]
    out = raw[:n]
    for i in range(fade):
        t = i / fade
        out[i] = raw[n + i] * (1 - t) + raw[i] * t
    return out


def charge_loop():
    # Every frequency is a whole number of cycles in 2 s (a multiple of 0.5 Hz), so the loop is seamless.
    n = 2 * RATE
    parts = [(110, 1.0), (111.5, 0.7), (165, 0.45), (220, 0.3), (440, 0.12), (441, 0.1), (660, 0.05)]
    noise = lowpass(looped_noise(n, random.Random(1), 4000), 900)
    out = []
    for i in range(n):
        t = i / RATE
        swell = 0.8 + 0.2 * math.sin(TAU * 1.5 * t)
        tone = sum(a * math.sin(TAU * f * t) for f, a in parts)
        out.append(swell * tone + 0.25 * noise[i])
    return out


def tier():
    n = int(0.9 * RATE)
    out = []
    for i in range(n):
        t = i / RATE
        bell = sum(a * math.exp(-t * d) * math.sin(TAU * f * t)
                   for f, a, d in ((784, 1.0, 5), (1176, 0.5, 7), (1568, 0.35, 9), (2352, 0.15, 12), (3136, 0.08, 16)))
        sparkle = 0.25 * math.exp(-max(0, t - 0.06) * 10) * math.sin(TAU * 2093 * t) if t > 0.06 else 0
        attack = min(1.0, t / 0.004)
        out.append(attack * (bell + sparkle))
    return out


def fire():
    n = int(1.3 * RATE)
    rng = random.Random(2)
    noise = lowpass([rng.uniform(-1, 1) for _ in range(n)], lambda i: 6000 * math.exp(-i / RATE * 3) + 300)
    out, phase = [], 0.0
    for i in range(n):
        t = i / RATE
        f = 70 + 330 * math.exp(-t * 9)
        phase += TAU * f / RATE
        thump = math.exp(-t * 4) * math.sin(phase)
        rise = 0.35 * math.exp(-t * 3) * math.sin(TAU * (440 + 220 * t) * t)
        attack = min(1.0, t / 0.01)
        out.append(attack * (0.9 * thump + 0.8 * math.exp(-t * 3.5) * noise[i] + rise))
    return out


def beam_loop():
    n = 2 * RATE
    rng = random.Random(3)
    hiss = lowpass(looped_noise(n, rng, 4000), 2500)
    crackle_src = looped_noise(n, rng, 2000)
    out = []
    for i in range(n):
        t = i / RATE
        buzz = sum(math.sin(TAU * 82 * k * t) / k for k in range(1, 9))        # a soft sawtooth at 82 Hz
        hum = 0.5 * math.sin(TAU * 164.5 * t) + 0.3 * math.sin(TAU * 329 * t)
        wobble = 0.85 + 0.15 * math.sin(TAU * 3 * t)
        crackle = crackle_src[i] if abs(crackle_src[i]) > 0.985 else 0.0       # sparse pops
        out.append(wobble * (0.45 * buzz + hum) + 0.35 * hiss[i] + 1.2 * crackle)
    return lowpass(out, 5000)


def cancel():
    n = int(0.8 * RATE)
    rng = random.Random(4)
    noise = lowpass([rng.uniform(-1, 1) for _ in range(n)], 1500)
    out, phase = [], 0.0
    for i in range(n):
        t = i / RATE
        f = 620 * math.exp(-t * 2.2) + 90
        phase += TAU * f / RATE
        flutter = 0.7 + 0.3 * math.sin(TAU * 18 * t)
        env = math.exp(-t * 4) * min(1.0, t / 0.01)
        out.append(env * (flutter * math.sin(phase) + 0.4 * noise[i] * math.exp(-t * 6)))
    return out


def swing():
    """A whoosh: noise through a filter that opens and closes as the blade passes, over a low swell."""
    n = int(0.75 * RATE)
    rng = random.Random(5)
    raw = [rng.uniform(-1, 1) for _ in range(n)]

    def shape(t):                                   # rises fast, falls slower, peaking a third of the way in
        return math.sin(math.pi * min(1.0, t / 0.75) ** 0.6) ** 2

    bright = lowpass(raw, lambda i: 300 + 2600 * shape(i / RATE))
    body = lowpass(bright, lambda i: 200 + 1200 * shape(i / RATE))
    out, phase = [], 0.0
    for i in range(n):
        t = i / RATE
        f = 95 - 35 * t
        phase += TAU * f / RATE
        out.append(shape(t) * (0.9 * bright[i] - 0.4 * body[i] + 0.5 * math.sin(phase)))
    return out


def rain_release():
    n = int(1.6 * RATE)
    rng = random.Random(6)
    rumble = lowpass(lowpass([rng.uniform(-1, 1) for _ in range(n)], 160), 220)
    pings = [(rng.uniform(0.05, 1.1), rng.choice((1046, 1175, 1319, 1568, 1760, 2093))) for _ in range(14)]
    out = []
    for i in range(n):
        t = i / RATE
        swell = min(1.0, t / 0.15) * math.exp(-max(0.0, t - 0.3) * 2.2)
        chimes = sum(0.18 * math.exp(-(t - at) * 14) * math.sin(TAU * f * (t - at)) for at, f in pings if t >= at)
        out.append(2.4 * swell * rumble[i] + 0.35 * swell * math.sin(TAU * 55 * t) + chimes)
    return out


SOUNDS = {"charge_loop": (charge_loop, 0.45), "tier": (tier, 0.55), "fire": (fire, 0.6), "beam_loop": (beam_loop, 0.45),
          "cancel": (cancel, 0.5), "swing": (swing, 0.6),
          "rain_release": (rain_release, 0.6)}


def main():
    names = sys.argv[1:] or list(SOUNDS)
    for name in names:
        make, peak = SOUNDS[name]
        write(name, make(), peak)
    print("wrote", ", ".join(sorted(p.name for p in OUT.glob("*.ogg"))))


if __name__ == "__main__":
    main()
