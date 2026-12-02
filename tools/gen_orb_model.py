#!/usr/bin/env python3
"""Generates the Orb's GeckoLib model, animation and texture, and the empty orb slot icon.

A gold gyroscope: three studded rings turning on different axes around a floating, pulsing heart. The heart is white in the texture:
OrbItemRenderer tints it with the bound kingdom's color and draws it full bright.

Run from the project root:  python3 tools/gen_orb_model.py
"""
import json
import math
import struct
import zlib
from pathlib import Path

ASSETS = Path("src/main/resources/assets/ars_kingdom")
CENTER = 8                   # model height of the orb's middle
SEGMENTS = 16
SIZE = 32                    # texture size
HEART_U = 16                 # where the heart's pixels start in the texture
HEART_S = 0.6                # model units per heart pixel

HEART = [                    # bottom-up, 9 wide
    "....X....",
    "...XXX...",
    "..XXXXX..",
    ".XXXXXXX.",
    "XXXXXXXXX",
    "XXXXXXXXX",
    "XXXX.XXXX",
    ".XX...XX.",
]
GOLD = [(96, 58, 12), (138, 90, 20), (176, 120, 28), (214, 160, 44), (242, 198, 76), (255, 228, 138), (255, 246, 206)]
# the slot icon's heart (bottom-up, 7 wide)
SLOT_HEART = [
    "...X...",
    "..XXX..",
    ".XXXXX.",
    "XXXXXXX",
    "XXXXXXX",
    ".XX.XX.",
]


def png(path, pixels):
    """Writes rows of (r, g, b, a) as a PNG."""
    raw = b"".join(b"\0" + b"".join(bytes(p) for p in row) for row in pixels)

    def chunk(kind, data):
        return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data))
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", len(pixels[0]), len(pixels), 8, 6, 0, 0, 0))
                     + chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b""))


def texture():
    """32x32. Left half: gold bands, two rows each (lit top row, shaded bottom row), with a little brushed noise.
    Right half: the heart in white and light grays, lit from the top left, so the kingdom tint shows through."""
    rows = [[(0, 0, 0, 0)] * SIZE for _ in range(SIZE)]
    for y in range(16):
        band, lower = divmod(y, 2)
        for x in range(16):
            shade = 5 - band // 2 - lower * 2 + (1 if (x * 7 + y * 3) % 11 == 0 else 0) - (1 if (x * 5 + y) % 13 == 0 else 0)
            rows[y][x] = GOLD[max(0, min(len(GOLD) - 1, shade))] + (255,)
    for r, line in enumerate(HEART):
        y = len(HEART) - 1 - r
        for c, ch in enumerate(line):
            if ch != "X":
                continue
            d = math.hypot(c - 2.2, r - 6.0)
            v = round(255 - d * 11)
            if (c, r) in ((2, 6), (6, 6)):
                v = 255
            rows[y][HEART_U + c] = (v, v, v, 255)
    return rows


def slot_icon():
    """The empty slot: a gray ring around a heart."""
    rows = []
    for y in range(16):
        row = []
        for x in range(16):
            d = math.hypot(x - 7.5, y - 7.5)
            hy, hx = 10 - y, x - 4
            heart = 0 <= hy < len(SLOT_HEART) and 0 <= hx < 7 and SLOT_HEART[hy][hx] == "X"
            row.append((85, 85, 85, 255) if 5.8 <= d <= 7.2 or heart and d < 5 else (0, 0, 0, 0))
        rows.append(row)
    return rows


def faces(u, v, w, h):
    return {f: {"uv": [u, v], "uv_size": [w, h]} for f in ("north", "south", "east", "west", "up", "down")}


def ring(radius, thick, band, studs):
    """A ring in the XY plane made of straight segments, with gold studs evenly around it."""
    cubes = []
    length = 2 * radius * math.tan(math.pi / SEGMENTS) + 0.1
    for i in range(SEGMENTS):
        cubes.append({
            "origin": [round(-length / 2, 3), CENTER + radius - thick / 2, -thick / 2],
            "size": [round(length, 3), thick, thick],
            "pivot": [0, CENTER, 0],
            "rotation": [0, 0, 360 * i / SEGMENTS],
            "uv": faces((i % 4) * 4, band * 2, 4, 2),
        })
    stud = thick + 0.5
    for i in range(studs):
        cubes.append({
            "origin": [-stud / 2, CENTER + radius - stud / 2, -stud / 2],
            "size": [stud, stud, stud],
            "pivot": [0, CENTER, 0],
            "rotation": [0, 0, 360 * i / studs + 180 / SEGMENTS],
            "uv": faces(12, 0, 2, 2),
        })
    return cubes


def spans(cells):
    """Runs of filled cells per row: (row, start, end)."""
    for r, row in enumerate(cells):
        c = 0
        while c < len(row):
            if not row[c]:
                c += 1
                continue
            start = c
            while c < len(row) and row[c]:
                c += 1
            yield r, start, c


def heart():
    """The heart, puffed: the full shape, then each layer inset by one pixel and thicker, so it bulges in the middle."""
    cells = [[ch == "X" for ch in line] for line in HEART]
    cubes = []
    depth = 1.2
    while any(any(row) for row in cells):
        for r, a, b in spans(cells):
            cubes.append({
                "origin": [round((a - 4.5) * HEART_S, 3), round(CENTER + (r - 4) * HEART_S, 3), -depth / 2],
                "size": [round((b - a) * HEART_S, 3), HEART_S, depth],
                "uv": faces(HEART_U + a, len(HEART) - 1 - r, b - a, 1),
            })

        def inner(r, c):
            return all(0 <= r + dr < len(cells) and 0 <= c + dc < len(cells[0]) and cells[r + dr][c + dc]
                       for dr, dc in ((0, 0), (1, 0), (-1, 0), (0, 1), (0, -1)))
        cells = [[inner(r, c) for c in range(len(cells[0]))] for r in range(len(cells))]
        depth += 0.8
    return cubes


def build():
    def bone(name, cubes=None, parent="orb", rotation=None):
        b = {"name": name, "pivot": [0, CENTER, 0]}
        if parent:
            b["parent"] = parent
        if cubes:
            b["cubes"] = cubes
        if rotation:
            b["rotation"] = rotation
        return b
    geo = {
        "format_version": "1.12.0",
        "minecraft:geometry": [{
            "description": {"identifier": "geometry.heart_orb", "texture_width": SIZE, "texture_height": SIZE,
                            "visible_bounds_width": 2, "visible_bounds_height": 2, "visible_bounds_offset": [0, 0.5, 0]},
            "bones": [
                bone("orb", parent=None),
                bone("outer", ring(7, 0.9, 1, 4)),
                bone("middle", ring(5.9, 0.8, 3, 2)),
                bone("inner", ring(4.8, 0.7, 5, 0)),
                bone("heart", heart()),
            ],
        }],
    }

    def spin(x, y, z):
        return {"rotation": {"0.0": {"vector": [0, 0, 0]}, "8.0": {"vector": [x, y, z]}}}
    anim = {
        "format_version": "1.8.0",
        "animations": {"spin": {
            "loop": True,
            "animation_length": 8.0,
            "bones": {
                "outer": spin(0, 360, 0),
                "middle": spin(720, 0, 0),
                "inner": spin(360, -720, 0),
                "heart": {"rotation": {"0.0": {"vector": [0, 0, 0]}, "8.0": {"vector": [0, -360, 0]}},
                          "position": {"vector": [0, "math.sin(query.anim_time*90)*0.4", 0]},
                          "scale": {"vector": ["1+math.sin(query.anim_time*180)*0.06"] * 3}},
            },
        }},
        "geckolib_format_version": 2,
    }
    return geo, anim


def main():
    geo, anim = build()
    (ASSETS / "geo/heart_orb.geo.json").write_text(json.dumps(geo, indent=2) + "\n")
    (ASSETS / "animations/heart_orb_animations.json").write_text(json.dumps(anim, indent=2) + "\n")
    png(ASSETS / "textures/item/heart_orb.png", texture())
    png(ASSETS / "textures/slot/empty_orb_slot.png", slot_icon())
    print("wrote the Orb's model, animation, texture and slot icon")


if __name__ == "__main__":
    main()
