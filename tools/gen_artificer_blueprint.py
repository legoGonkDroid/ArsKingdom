#!/usr/bin/env python3
"""Generates the Artificer's Hall blueprint (level 1) in the Archwood Collective style.

The same shell as the Imbuement Hall (tools/gen_imbuement_blueprint.py): a 19x11 hall on a 23x15 plot, long side along
x, sized for the three apparatuses of level 3 (west, centre, east bays):
  * Foundation: sourcestone large bricks round the edge (and a base course on the walls); archwood plank floor, with a
    sourcestone mosaic pad under each chamber bay.
  * Frame: purple archwood log posts every 4 blocks and a log top plate; archwood plank walls; glass windows.
  * Roof: an archwood-stair gable along x with a 1-block overhang, plank gable ends, a log ridge with magelights.
  * Inside (entering through the south door): the hut on the back (north) wall facing the door. Level 1 fills the
    centre bay: an Enchanting Apparatus on an Arcane Core (Ars only lets you use one on a core), ringed 2 blocks out by
    8 Arcane Pedestals (it uses pedestals within 3 blocks), and a source jar on each diagonal 3 blocks out (it takes the
    whole source cost at once from jars within 10 blocks). The empty west and east bays are where the level 2 and 3
    apparatuses go. Bookshelves and chests along the walls, lit sconces.
  * Outside: solid placeholders on the ground, a path to the door with sconces either side.

Logs are never stripped: the final modpack makes archwood logs glow, and stripping removes that.

Run from the project root:  python3 tools/gen_artificer_blueprint.py
"""
from pathlib import Path

from bpgen import (ANDESITE, BOOKSHELF, CHEST, COBBLE, Grid, JAR, MAGELIGHT, PEDESTAL, PLANKS, SOLID_SUB,
                   SOURCE_BRICKS, SOURCE_MOSAIC, door, log, pane, save, sconce, st, stairs)

OUT = Path("src/main/resources/blueprints/ars_kingdom/arskingdom/mystic/artificerhall1.blueprint")
SX, SY, SZ = 23, 14, 15
GROUND = 1
CX = SX // 2                      # 11
X0, X1, Z0, Z1 = 2, 20, 2, 12     # walls
CZ = (Z0 + Z1) // 2               # 7: the chamber row
WALL_TOP = GROUND + 6             # y7: log top plate
ANCHOR = (CX, GROUND + 1, Z0 + 1)  # hut against the back wall, facing the door
COLOR = "purple"                  # the hall serves every school: Ars's own purple
BAYS = (CX - 6, CX, CX + 6)       # apparatus x for levels 2 (west), 1 (centre), 3 (east)
CORE = st("ars_nouveau:arcane_core", facing="up")
APPARATUS = st("ars_nouveau:enchanting_apparatus", facing="up")


def build():
    g = Grid((SX, SY, SZ))
    put = g.put
    accent = lambda axis="y": log(axis, color=COLOR)
    f = GROUND + 1

    # ---- ground, foundation, floor --------------------------------------------------------------------------
    for x in range(SX):
        for z in range(SZ):
            put(x, 0, z, SOLID_SUB)
            inside = X0 <= x <= X1 and Z0 <= z <= Z1
            edge = inside and (x in (X0, X1) or z in (Z0, Z1))
            pad = any(abs(x - bx) <= 2 for bx in BAYS) and abs(z - CZ) <= 3
            put(x, GROUND, z, SOURCE_BRICKS if edge else SOURCE_MOSAIC if inside and pad else PLANKS if inside else SOLID_SUB)
    for z in range(Z1 + 1, SZ):
        for x in (CX - 1, CX, CX + 1):
            put(x, GROUND, z, ANDESITE if x == CX else COBBLE)

    # ---- walls: posts every 4 blocks and at the corners, base course, planks, top plate -----------------------
    post_x = sorted({X0, X1} | set(range(X0, X1 + 1, 4)))
    posts = {(x, z) for x in post_x for z in (Z0, Z1)} | {(x, z) for x in (X0, X1) for z in (Z0, CZ, Z1)}
    for y in range(f, WALL_TOP):
        for x in range(X0, X1 + 1):
            for z in range(Z0, Z1 + 1):
                if x in (X0, X1) or z in (Z0, Z1):
                    put(x, y, z, accent() if (x, z) in posts else SOURCE_BRICKS if y == f else PLANKS)
    for x in range(X0, X1 + 1):
        for z in range(Z0, Z1 + 1):
            if x in (X0, X1) and z in (Z0, Z1):
                put(x, WALL_TOP, z, accent())
            elif z in (Z0, Z1):
                put(x, WALL_TOP, z, accent("x"))
            elif x in (X0, X1):
                put(x, WALL_TOP, z, accent("z"))

    # Windows: two high in the middle of each wall panel between posts (not where the door goes).
    for y in (f + 1, f + 2, f + 3):
        for a, b in zip(post_x, post_x[1:]):
            mid = (a + b) // 2
            if mid != CX:
                put(mid, y, Z1, pane("x"))
            put(mid, y, Z0, pane("x"))
        for z in (CZ - 2, CZ + 2):
            put(X0, y, z, pane("z"))
            put(X1, y, z, pane("z"))

    # Door, under a log lintel.
    put(CX, f, Z1, door("lower"))
    put(CX, f + 1, Z1, door("upper"))
    put(CX, f + 2, Z1, accent("x"))

    # ---- roof: a gable along x, stairs stepping in from both eaves, plank gable ends, a log ridge ------------
    ridge_y = None
    for step in range(0, CZ - Z0 + 2):
        y = WALL_TOP + step
        zn, zs = Z0 - 1 + step, Z1 + 1 - step
        if zn >= zs:
            for x in range(X0 - 1, X1 + 2):
                put(x, y, zn, accent("x"))
            ridge_y = y
            break
        for x in range(X0 - 1, X1 + 2):
            put(x, y, zn, stairs("south"))
            put(x, y, zs, stairs("north"))
        if step >= 1:                                   # gable ends between the roof slopes
            for z in range(zn + 1, zs):
                put(X0, y, z, PLANKS)
                put(X1, y, z, PLANKS)
    for bx in BAYS:
        put(bx, ridge_y + 1, CZ, MAGELIGHT)

    # ---- inside -----------------------------------------------------------------------------------------------
    ax, ay, az = ANCHOR
    put(ax, ay, az, st("ars_kingdom:blockhutartificerhall", facing="south"))

    # Level 1: the centre bay. Apparatus on its core, 8 pedestals 2 out round it, 4 jars on the diagonals 3 out.
    put(CX, f, CZ, CORE)
    put(CX, f + 1, CZ, APPARATUS)
    for dx in (-2, 0, 2):
        for dz in (-2, 0, 2):
            if dx or dz:
                put(CX + dx, f, CZ + dz, PEDESTAL)
    for dx in (-3, 3):
        for dz in (-3, 3):
            put(CX + dx, f, CZ + dz, JAR)

    # Along the walls: bookshelves on the back wall (either side of the hut), chests by the door.
    for x in list(range(X0 + 1, CX - 2)) + list(range(CX + 3, X1)):
        put(x, f, Z0 + 1, BOOKSHELF)
    put(CX - 2, f, Z1 - 1, CHEST)
    put(CX + 2, f, Z1 - 1, CHEST)

    # Lights: sconces on the long walls over each bay, by the door and over the hut.
    for bx in BAYS:
        put(bx, f + 3, Z0 + 1, sconce("south"))
        put(bx, f + 3, Z1 - 1, sconce("north"))
    put(X0 + 1, f + 3, CZ, sconce("east"))
    put(X1 - 1, f + 3, CZ, sconce("west"))

    # ---- outside: sconces by the door ------------------------------------------------------------------------
    put(CX - 1, f + 2, Z1 + 1, sconce("south"))
    put(CX + 1, f + 2, Z1 + 1, sconce("south"))
    return g


def main():
    save(OUT, build(), (SX, SY, SZ), ANCHOR, "artificerhall1", "ars_kingdom:artificerhall", GROUND)


if __name__ == "__main__":
    main()
