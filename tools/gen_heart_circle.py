#!/usr/bin/env python3
"""Generates the beam's rune circle for when Ars Zero isn't installed: our own drawing, white so the game can tint it.

Two rings with strokes of made-up runes between them, a ring of small hearts and a hexagram.

Run from the project root:  python3 tools/gen_heart_circle.py
"""
import math
import random
from gen_orb_model import ASSETS, HEART, png

N = 128
C = (N - 1) / 2
px = [[0] * N for _ in range(N)]


def dot(x, y):
    x, y = round(x), round(y)
    if 0 <= x < N and 0 <= y < N:
        px[y][x] = 255


def line(x0, y0, x1, y1):
    steps = int(max(abs(x1 - x0), abs(y1 - y0)) * 2) + 1
    for i in range(steps + 1):
        dot(x0 + (x1 - x0) * i / steps, y0 + (y1 - y0) * i / steps)


def polar(r, a):
    return C + r * math.sin(a), C - r * math.cos(a)


for r in (63, 62, 48, 30):
    for i in range(2000):
        dot(*polar(r, math.tau * i / 2000))

rng = random.Random(7)
for k in range(20):                                         # runes between the outer rings: strokes on a 3x3 grid
    a = math.tau * k / 20
    grid = [(gr, ga) for gr in (51, 55, 59) for ga in (-0.06, 0, 0.06)]
    for _ in range(3):
        (r0, a0), (r1, a1) = rng.sample(grid, 2)
        line(*polar(r0, a + a0), *polar(r1, a + a1))

for k in range(6):                                          # hearts, then the hexagram
    cx, cy = polar(39, math.tau * (k + 0.5) / 6)
    cx, cy = math.floor(cx), math.floor(cy)
    for j, row in enumerate(HEART):
        for i, cell in enumerate(row):
            if cell == "X":
                dot(cx + i - 3, cy + 2 - j)
    line(*polar(48, math.tau * k / 6), *polar(48, math.tau * (k + 2) / 6))

png(ASSETS / "textures/entity/heart_circle.png", [[(255, 255, 255, a) for a in row] for row in px])
