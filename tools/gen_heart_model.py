#!/usr/bin/env python3
"""Generates the Heart of the Kingdom's GeckoLib model and animation (M3a).

A heart-outline frame (10x8 px) spins around a smaller solid heart core (6x5 px) that spins the other way; the whole
Heart bobs like an Ars source relay. Every face is UV-mapped onto Ars's 32x32 source_relay texture (frame faces on the
relay's metal frame, core faces on its gem), so no new texture is drawn and Ars Deco's 16 dyed relay textures apply.

Run from the project root:  python3 tools/gen_heart_model.py
"""
import json
from pathlib import Path

ASSETS = Path("src/main/resources/assets/ars_kingdom")

# Rows bottom-up; each string is one row of cells, X = filled.
FRAME = [            # 10 wide, x -5..5, rows at y 5..12
    "....XX....",
    "...X..X...",
    "..X....X..",
    ".X......X.",
    "X........X",
    "X........X",
    "X...XX...X",
    ".XXX..XXX.",
]
CORE = [             # 6 wide, x -3..3, rows at y 6..10
    "..XX..",
    ".XXXX.",
    "XXXXXX",
    "XXXXXX",
    "XX..XX",
]


def faces(u, v, w, h):
    """Every face takes the same texture patch (u, v, w, h)."""
    patch = {"uv": [u, v], "uv_size": [w, h]}
    return {f: dict(patch) for f in ("north", "south", "east", "west", "up", "down")}


def row_cubes(rows, x0, y0, depth, uv):
    """One cube per run of filled cells in each row."""
    cubes = []
    for r, row in enumerate(rows):
        c = 0
        while c < len(row):
            if row[c] != "X":
                c += 1
                continue
            start = c
            while c < len(row) and row[c] == "X":
                c += 1
            width = c - start
            cubes.append({
                "origin": [x0 + start, y0 + r, -depth / 2],
                "size": [width, 1, depth],
                "uv": uv(r, start, width),
            })
    return cubes


def build():
    frame = row_cubes(FRAME, -5, 5, 2, lambda r, s, w: faces(18, 0, 1, 1))                       # relay frame metal
    core = row_cubes(CORE, -3, 6, 1.5, lambda r, s, w: faces(min(s, 5), 1 + r, min(w, 6 - min(s, 5)), 1))  # relay gem
    geo = {
        "format_version": "1.12.0",
        "minecraft:geometry": [{
            "description": {"identifier": "geometry.heart_of_the_kingdom", "texture_width": 32, "texture_height": 32,
                            "visible_bounds_width": 2, "visible_bounds_height": 2.5, "visible_bounds_offset": [0, 0.75, 0]},
            "bones": [
                {"name": "heart", "pivot": [0, 8.5, 0]},
                {"name": "frame", "parent": "heart", "pivot": [0, 8.5, 0], "cubes": frame},
                {"name": "core", "parent": "heart", "pivot": [0, 8.5, 0], "cubes": core},
            ],
        }],
    }
    anim = {
        "format_version": "1.8.0",
        "animations": {
            "spin": {
                "loop": True,
                "animation_length": 10.4,
                "bones": {
                    "heart": {"position": {"vector": [0, "math.sin(query.anim_time*60)*.50", 0]}},
                    "frame": {"rotation": {"0.0": {"vector": [0, 0, 0]}, "10.4": {"vector": [0, 360, 0]}}},
                    "core": {"rotation": {"0.0": {"vector": [0, 0, 0]}, "10.4": {"vector": [0, -360, 0]}}},
                },
            }
        },
        "geckolib_format_version": 2,
    }
    return geo, anim


def main():
    geo, anim = build()
    (ASSETS / "geo").mkdir(parents=True, exist_ok=True)
    (ASSETS / "animations").mkdir(parents=True, exist_ok=True)
    (ASSETS / "geo/heart_of_the_kingdom.geo.json").write_text(json.dumps(geo, indent=2) + "\n")
    (ASSETS / "animations/heart_of_the_kingdom_animations.json").write_text(json.dumps(anim, indent=2) + "\n")
    print(f"wrote the Heart model: {len(geo['minecraft:geometry'][0]['bones'][1]['cubes'])} frame cubes, "
          f"{len(geo['minecraft:geometry'][0]['bones'][2]['cubes'])} core cubes")


if __name__ == "__main__":
    main()
