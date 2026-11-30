#!/usr/bin/env python3
"""Generates the Artificer's Hall blueprints (levels 1-3) in the Archwood Collective style. The shell is shared: tools/hallshell.py.

Level N has N machine bays. Each holds an Enchanting Apparatus on an Arcane Core (Ars only lets you use one on a core), ringed
2 blocks out by 8 Arcane Pedestals (it uses pedestals within 3 blocks; the next bay's start 4 away), with jars on the
diagonals 3 out, moved in by one where a wall is in the way (it takes the whole cost at once from jars within 10 blocks, so
neighbouring bays share theirs).

Run from the project root:  python3 tools/gen_artificer_blueprint.py
"""
from pathlib import Path

import hallshell as hall
from bpgen import JAR, PEDESTAL, save, st

OUT = Path("src/main/resources/blueprints/ars_kingdom/arskingdom/mystic")
CORE = st("ars_nouveau:arcane_core", facing="up")
APPARATUS = st("ars_nouveau:enchanting_apparatus", facing="up")
PAD_Z = 3


def build(level):
    g = hall.build_shell(level, "ars_kingdom:blockhutartificerhall", PAD_Z)
    f, cz = hall.GROUND + 1, hall.CZ
    for bx in hall.bays(level):
        g.put(bx, f, cz, CORE)
        g.put(bx, f + 1, cz, APPARATUS)
        for dx in (-2, 0, 2):
            for dz in (-2, 0, 2):
                if dx or dz:
                    g.put(bx + dx, f, cz + dz, PEDESTAL)
        for dx in (-3, 3):
            for dz in (-3, 3):
                g.put(min(max(bx + dx, hall.X0 + 1), hall.X1 - 1), f, cz + dz, JAR)
    return hall.finish(g, level, PAD_Z)


def main():
    for level in hall.LEVELS:
        name = f"artificerhall{level}"
        save(OUT / f"{name}.blueprint", build(level), hall.SIZE, hall.ANCHOR, name, "ars_kingdom:artificerhall", hall.GROUND)


if __name__ == "__main__":
    main()
