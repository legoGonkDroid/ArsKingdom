#!/usr/bin/env python3
"""Generates the Imbuement Hall blueprints (levels 1-3) in the Archwood Collective style. The shell is shared: tools/hallshell.py.

Level N has N machine bays. Each holds an Imbuement Chamber ringed by 8 Arcane Pedestals (Ars uses pedestals within 1 block
of it) and a source jar on each diagonal 2 blocks out (the chamber pulls source from jars within 2 blocks). The bays are 6
apart, so no chamber reaches another's pedestals or jars.

Run from the project root:  python3 tools/gen_imbuement_blueprint.py
"""
from pathlib import Path

import hallshell as hall
from bpgen import JAR, PEDESTAL, save, st

OUT = Path("src/main/resources/blueprints/ars_kingdom/arskingdom/mystic")
CHAMBER = st("ars_nouveau:imbuement_chamber", facing="up")
PAD_Z = 2


def build(level):
    g = hall.build_shell(level, "ars_kingdom:blockhutimbuementhall", PAD_Z)
    f, cz = hall.GROUND + 1, hall.CZ
    for bx in hall.bays(level):
        g.put(bx, f, cz, CHAMBER)
        for dx in (-1, 0, 1):
            for dz in (-1, 0, 1):
                if dx or dz:
                    g.put(bx + dx, f, cz + dz, PEDESTAL)
        for dx in (-2, 2):
            for dz in (-2, 2):
                g.put(bx + dx, f, cz + dz, JAR)
    return hall.finish(g, level, PAD_Z)


def main():
    for level in hall.LEVELS:
        name = f"imbuementhall{level}"
        save(OUT / f"{name}.blueprint", build(level), hall.SIZE, hall.ANCHOR, name, "ars_kingdom:imbuementhall", hall.GROUND)


if __name__ == "__main__":
    main()
