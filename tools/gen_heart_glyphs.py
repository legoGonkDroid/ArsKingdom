#!/usr/bin/env python3
"""Generates the Beam, Sword, Rain and Charge glyph icons: our own hearts of parchment with a colored rim (purple: form, amber: augment).

Run from the project root:  python3 tools/gen_heart_glyphs.py
"""
from gen_orb_model import ASSETS, png

SHAPE = [
    "...XXX....XXX...",
    "..XXXXX..XXXXX..",
    ".XXXXXXXXXXXXXX.",
    "XXXXXXXXXXXXXXXX",
    "XXXXXXXXXXXXXXXX",
    "XXXXXXXXXXXXXXXX",
    "XXXXXXXXXXXXXXXX",
    "XXXXXXXXXXXXXXXX",
    ".XXXXXXXXXXXXXX.",
    ".XXXXXXXXXXXXXX.",
    "..XXXXXXXXXXXX..",
    "...XXXXXXXXXX...",
    "....XXXXXXXX....",
    ".....XXXXXX.....",
    "......XXXX......",
    ".......XX.......",
]
BEAM = {(4, 9), (5, 8), (5, 9), (6, 7), (6, 8), (7, 6), (7, 7), (8, 5), (8, 6), (9, 4), (9, 5), (10, 4), (4, 7), (6, 10), (4, 10), (3, 8), (5, 10)}
SWORD = {(12, 3), (11, 4), (10, 5), (9, 6), (8, 7), (6, 7), (7, 8), (8, 9), (6, 9), (5, 10)}
RAIN = {(5, 3), (6, 3), (7, 3), (8, 3), (9, 3), (10, 3), (4, 4), (11, 4), (5, 6), (5, 7), (8, 6), (8, 7), (8, 8), (11, 6), (11, 7), (6, 9), (6, 10), (10, 9), (10, 10), (8, 11)}
CHARGE = {(9, 3), (8, 4), (8, 5), (7, 5), (7, 6), (6, 6), (6, 7), (7, 7), (8, 7), (9, 7), (8, 8), (8, 9), (7, 9), (7, 10), (6, 11)}


def inside(x, y):
    return 0 <= x < 16 and 0 <= y < 16 and SHAPE[y][x] == "X"


def icon(rim, symbol):
    """rim: light, mid, dark."""
    rows = []
    for y in range(16):
        row = []
        for x in range(16):
            if not inside(x, y):
                row.append((0, 0, 0, 0))
                continue
            depth = 0
            while depth < 4 and all(inside(x + dx, y + dy) for dx in range(-depth - 1, depth + 2) for dy in range(-depth - 1, depth + 2)
                                    if abs(dx) + abs(dy) <= depth + 1):
                depth += 1
            if depth == 0:
                row.append((rim[0] if y < 4 else rim[2] if y > 9 else rim[1]) + (255,))
            elif (x, y) in symbol:
                row.append((44, 40, 52, 255))
            else:
                row.append(((196, 172, 124), (214, 194, 148), (232, 214, 172), (232, 214, 172))[depth - 1] + (255,))
        rows.append(row)
    return rows


png(ASSETS / "textures/item/heart_beam.png", icon([(206, 120, 255), (160, 62, 214), (112, 38, 150)], BEAM))
png(ASSETS / "textures/item/heart_sword.png", icon([(206, 120, 255), (160, 62, 214), (112, 38, 150)], SWORD))
png(ASSETS / "textures/item/heart_rain.png", icon([(206, 120, 255), (160, 62, 214), (112, 38, 150)], RAIN))
png(ASSETS / "textures/item/heart_charge.png", icon([(255, 206, 84), (222, 152, 28), (160, 92, 18)], CHARGE))
