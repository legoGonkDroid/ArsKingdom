#!/usr/bin/env python3
"""Generates the Source Sanctum blueprints (levels 1-5) in the Archwood Collective style.

Plot: 41x40x41 at every level, larger than Archwood Collective's town hall (35x27x36). The design works in an inner 29x29
frame (INNER), OFF blocks inside the plot on each side, and is placed so the hut keeps its position relative to the original
29x23x29 level 1: an already built Sanctum upgrades in place. At levels 1-3 everything outside the inner frame is Structurize's
"leave what is there" placeholder; level 4 builds out to the whole plot.
  * Level 1: a central 11x11 hall (sourcestone base course, log frame, plank walls, tall windows, hip roof with a magelight
    spire), a front porch, four corner source wells, a fenced courtyard with paths and archwood trees.
  * Level 2: the wells become one-storey towers in their corner's colour (the well stays inside); sourcestone bricks rise
    to the window sills of the hall.
  * Level 3: second tower storeys (by ladder), and covered walkways along the west and east sides joining the towers and
    the hall's new side doors. The side trees make room.
  * Level 4: the hall gains an upper floor, a gallery round an opening over the Heart (by ladder). The courtyard grows to
    the whole plot: a crenellated curtain wall with a gatehouse, gardens and trees; smooth sourcestone replaces planks on the
    hall's ground floor walls.
  * Level 5: the hall's roof becomes a clear glass dome on coloured ribs, under a lantern and great central spire; the towers
    get a third storey and tall spires; turrets on the curtain wall's corners.

The Heart of the Kingdom is part of the build: it stands on a dais in the middle of the hall, in the same place at every level,
so upgrades leave it alone (and a Heart already standing there is used as it is).

Logs are never stripped: the final modpack makes archwood logs glow, and stripping removes that.
All four archwood colours are used, one per corner (red NW, blue NE, green SW, purple SE): the hall's corner
posts and roof hip lines, the four corner source wells, and the four garden trees. Purple stays the main
accent (undyed source is purple). Lights are placed lit (light level 15 and a lit block entity, as Archwood
does), so the colony colour applies to them once built.

Run from the project root:  python3 tools/gen_sanctum_blueprint.py
"""
from pathlib import Path

from bpgen import (AIR, ANDESITE, ANY, BOOKSHELF, COBBLE, GLASS, GRASS, Grid, JAR, MAGELIGHT, PLANKS, SMOOTH_SOURCE, SMOOTH_TILES, SOLID_SUB,
                   SOURCE_BRICKS, SOURCE_MOSAIC, STONE_BRICKS, door, ladder, leaves, log, pane, save, sconce, slab, st, stairs)

OUT = Path("src/main/resources/blueprints/ars_kingdom/arskingdom/mystic")
LEVELS = (1, 2, 3, 4, 5)

PLOT = (41, 40, 41)             # the whole plot
OFF = 6                         # the inner frame starts here in the plot (x and z)
SX, SY, SZ = 29, 40, 29         # the inner frame: the coordinates used below
LO, HI = -OFF, SX - 1 + OFF     # the plot's edges in inner coordinates
GROUND = 1                      # layer 1 is ground level; layer 0 is foundation
C = SX // 2                     # centre line (14)
H0, H1 = C - 5, C + 5           # hall walls x 9..19
Z0, Z1 = C - 6, C + 4           # hall walls z 8..18 (pushed back to leave a front courtyard)
WALL_TOP = 7                    # walls y2..7
BAND = WALL_TOP + 1             # log band / ceiling at y8
ANCHOR = (C, 2, Z0 + 1)         # hut block, against the back wall, facing the door (inner frame)
HEART = (C, 3, Z0 + 5)          # the Heart of the Kingdom, on its dais (the same place at every level)
WELLS = [(4, 4), (SX - 5, 4), (4, SZ - 5), (SX - 5, SZ - 5)]

# One archwood colour per corner of the plot.
NW, NE, SW, SE = "red", "blue", "green", "purple"


def corner_color(x, z, cx, cz):
    """The archwood colour of the plot corner nearest (x, z), seen from (cx, cz)."""
    return {(False, False): NW, (True, False): NE, (False, True): SW, (True, True): SE}[(x > cx, z > cz)]


def build(level):
    grid = {}

    def put(x, y, z, state):
        if LO <= x <= HI and 0 <= y < SY and LO <= z <= HI:
            grid[(x, y, z)] = state

    def filled(x, y, z):
        return grid.get((x, y, z), AIR) != AIR

    # ---- ground ------------------------------------------------------------------------------------------
    lo, hi = (LO, HI) if level >= 4 else (0, SX - 1)
    for x in range(lo, hi + 1):
        for z in range(lo, hi + 1):
            put(x, 0, z, SOLID_SUB)
            put(x, GROUND, z, GRASS)

    # Hall plinth: andesite ring, stone bricks under the walls, sourcestone floor with a mosaic ring.
    for x in range(H0 - 1, H1 + 2):
        for z in range(Z0 - 1, Z1 + 2):
            edge = x in (H0 - 1, H1 + 1) or z in (Z0 - 1, Z1 + 1)
            wall = x in (H0, H1) or z in (Z0, Z1)
            put(x, GROUND, z, ANDESITE if edge else STONE_BRICKS if wall else SMOOTH_SOURCE)
    for x in range(H0 + 2, H1 - 1):
        for z in range(Z0 + 2, Z1 - 1):
            if x in (H0 + 2, H1 - 2) or z in (Z0 + 2, Z1 - 2):
                put(x, GROUND, z, SOURCE_MOSAIC)

    # Paths: from the gate to the porch, and a ring round the hall linking the four source wells.
    for z in range(Z1 + 2, hi + 1):
        for x in (C - 1, C, C + 1):
            put(x, GROUND, z, ANDESITE if x == C else COBBLE)
    ring_lo, ring_hi = 4, SX - 5
    for i in range(ring_lo, ring_hi + 1):
        for a, b in [(i, ring_lo), (i, ring_hi), (ring_lo, i), (ring_hi, i)]:
            if grid[(a, GROUND, b)] == GRASS:
                put(a, GROUND, b, COBBLE)

    # ---- front porch -------------------------------------------------------------------------------------
    pz0, pz1 = Z1 + 1, Z1 + 3
    for x in range(C - 2, C + 3):
        for z in range(pz0, pz1 + 1):
            put(x, GROUND, z, STONE_BRICKS)
    for x in (C - 2, C + 2):
        for y in range(2, 6):
            put(x, y, pz1, log())
    for x in range(C - 3, C + 4):
        for z in range(pz0, pz1 + 2):
            put(x, 6, z, slab())
    # Sconces on the hall wall either side of the door, under the canopy.
    put(C - 1, 4, Z1 + 1, sconce("south"))
    put(C + 1, 4, Z1 + 1, sconce("south"))

    # ---- hall walls --------------------------------------------------------------------------------------
    corners = {(H0, Z0), (H0, Z1), (H1, Z0), (H1, Z1)}
    posts = corners | {(C, Z0), (H0, C - 1), (H1, C - 1), (C - 2, Z1), (C + 2, Z1)}
    for y in range(2, WALL_TOP + 1):
        for x in range(H0, H1 + 1):
            for z in range(Z0, Z1 + 1):
                if not (x in (H0, H1) or z in (Z0, Z1)):
                    continue
                if (x, z) in corners:
                    put(x, y, z, log(color=corner_color(x, z, C, (Z0 + Z1) // 2)))
                elif (x, z) in posts:
                    put(x, y, z, log())
                elif y <= (3 if level >= 2 else 2):
                    put(x, y, z, SOURCE_BRICKS)
                else:
                    put(x, y, z, SMOOTH_TILES if level >= 4 else PLANKS)
        if 3 <= y <= 5:  # tall windows
            for x in (H0 + 2, C - 3 + 1, C + 2, H1 - 2):
                if x not in (C - 2, C + 2):
                    put(x, y, Z0, pane("x"))
            for x in (H0 + 2, H1 - 2):
                put(x, y, Z1, pane("x"))
            for z in (Z0 + 2, C - 3, C + 1, Z1 - 2):
                put(H0, y, z, pane("z"))
                put(H1, y, z, pane("z"))
    # Single door on the centre line, framed by plank jambs under a log lintel.
    put(C, 2, Z1, door("lower"))
    put(C, 3, Z1, door("upper"))
    for x in (C - 1, C + 1):
        put(x, 2, Z1, SOURCE_BRICKS)
        put(x, 3, Z1, PLANKS)
    for x in range(C - 1, C + 2):
        put(x, 4, Z1, log("x"))

    # Log band and plank ceiling.
    for x in range(H0, H1 + 1):
        for z in range(Z0, Z1 + 1):
            if (x, z) in corners:
                put(x, BAND, z, log(color=corner_color(x, z, C, (Z0 + Z1) // 2)))
            elif z in (Z0, Z1):
                put(x, BAND, z, log("x"))
            elif x in (H0, H1):
                put(x, BAND, z, log("z"))
            else:
                put(x, BAND, z, PLANKS)

    # ---- hip roof ----------------------------------------------------------------------------------------
    eaves = BAND + 1
    if level >= 4:
        eaves = upper_floor(put)
    ring, y = 0, eaves
    while level < 5:
        lx, hx, lz, hz = H0 - 1 + ring, H1 + 1 - ring, Z0 - 1 + ring, Z1 + 1 - ring
        if lx > hx or lz > hz:
            break
        for x in range(lx, hx + 1):
            for z in range(lz, hz + 1):
                if not (x in (lx, hx) or z in (lz, hz)):
                    continue
                if lx == hx or lz == hz:
                    put(x, y, z, PLANKS)
                elif x in (lx, hx) and z in (lz, hz):
                    put(x, y, z, log(color=corner_color(x, z, C, (Z0 + Z1) // 2)))
                elif z == lz:
                    put(x, y, z, stairs("south"))
                elif z == hz:
                    put(x, y, z, stairs("north"))
                elif x == lx:
                    put(x, y, z, stairs("east"))
                else:
                    put(x, y, z, stairs("west"))
        ring += 1
        y += 1
    if level < 5:
        top = y - 1
        put(C, top + 1, Z0 + 5, log())
        put(C, top + 2, Z0 + 5, log())
        put(C, top + 3, Z0 + 5, MAGELIGHT)
    else:
        dome_and_spire(put, eaves)

    # ---- interior (floor y2) -----------------------------------------------------------------------------
    ax, ay, az = ANCHOR
    put(ax, ay, az, st("ars_kingdom:blockhutsourcesanctum", facing="south"))
    for x in (H0 + 1, H0 + 2, H1 - 2, H1 - 1):          # bookshelves along the back wall
        put(x, 2, Z0 + 1, BOOKSHELF)
        put(x, 3, Z0 + 1, BOOKSHELF)
    for z in (Z0 + 3, Z0 + 5, Z0 + 7):                  # source jars along both side walls
        put(H0 + 1, 2, z, JAR)
        put(H1 - 1, 2, z, JAR)
    cx, cz = C, Z0 + 5                                  # the Heart of the Kingdom on its dais, at every level
    for dx in (-1, 0, 1):
        for dz in (-1, 0, 1):
            put(cx + dx, 2, cz + dz, st("ars_nouveau:sourcestone_slab", type="bottom", waterlogged=False))
    put(cx, 2, cz, SOURCE_BRICKS)
    put(*HEART, st("ars_kingdom:heart_of_the_kingdom", fill=0))
    put(H0 + 1, 2, Z1 - 1, st("minecolonies:blockminecoloniesrack", facing="east", variant="blockrackempty"))
    put(H0 + 2, 2, Z1 - 1, st("minecolonies:blockminecoloniesrack", facing="north", variant="blockrackempty"))
    put(H1 - 1, 2, Z1 - 1, st("ars_nouveau:archwood_chest"))
    for z in (Z0 + 3, Z0 + 7):
        put(H0 + 1, 5, z, sconce("east"))
        put(H1 - 1, 5, z, sconce("west"))
    put(C - 3, 5, Z0 + 1, sconce("south"))
    put(C + 3, 5, Z0 + 1, sconce("south"))

    if level >= 4:                                      # ladder to the gallery, in the back right corner
        for y in range(2, BAND + 1):
            put(H1 - 1, y, Z0 + 1, ladder("west"))

    # ---- four corner source wells (footings for later towers) --------------------------------------------
    for wx, wz in WELLS:
        for x in range(wx - 2, wx + 3):
            for z in range(wz - 2, wz + 3):
                edge = abs(x - wx) == 2 or abs(z - wz) == 2
                put(x, GROUND, z, STONE_BRICKS if edge else SOURCE_BRICKS)
        for y in range(2, 6):
            put(wx, y, wz, log(color=corner_color(wx, wz, C, C)))
        put(wx, 6, wz, MAGELIGHT)
        for dx, dz in [(-2, -2), (2, -2), (-2, 2), (2, 2)]:
            put(wx + dx, 2, wz + dz, st("minecraft:stone_brick_wall", up=True, north="none", south="none",
                                         east="none", west="none", waterlogged=False))
            put(wx + dx, 3, wz + dz, MAGELIGHT)

    # ---- courtyard fence with stone-brick pillars and a gate ---------------------------------------------
    if level < 4:
        ring_cells = [(x, z) for x in range(SX) for z in range(SZ) if x in (0, SX - 1) or z in (0, SZ - 1)]
        gate = {(x, SZ - 1) for x in range(C - 2, C + 3)}
        pillars = {(x, z) for x, z in ring_cells if (x % 7 == 0 and z in (0, SZ - 1)) or (z % 7 == 0 and x in (0, SX - 1))}
        pillars |= {(C - 3, SZ - 1), (C + 3, SZ - 1)}      # gate posts
        fence_cells = set(ring_cells) - gate
        for x, z in fence_cells:
            if (x, z) in pillars:
                put(x, 2, z, STONE_BRICKS)
                put(x, 3, z, STONE_BRICKS)
                put(x, 4, z, MAGELIGHT)
            else:
                n, s_, e, w = ((x, z - 1) in fence_cells, (x, z + 1) in fence_cells,
                               (x + 1, z) in fence_cells, (x - 1, z) in fence_cells)
                put(x, 2, z, st("ars_nouveau:archwood_fence", north=n, south=s_, east=e, west=w, waterlogged=False))
        for x in range(C - 2, C + 3):
            put(x, GROUND, SZ - 1, ANDESITE)
    else:
        curtain_wall(put, level)

    # ---- purple archwood trees in the side gardens --------------------------------------------------------
    def tree(tx, tz, color, height=6, radius=3):
        for y in range(2, 2 + height):
            put(tx, y, tz, log(color=color))
        for y, r in [(height - 1, radius), (height, radius), (height + 1, radius - 1), (height + 2, 1)]:
            yy = y + 1
            for dx in range(-r, r + 1):
                for dz in range(-r, r + 1):
                    if dx * dx + dz * dz > r * r + 1:
                        continue
                    if dx == 0 and dz == 0 and yy < 2 + height:
                        continue
                    if not filled(tx + dx, yy, tz + dz):
                        put(tx + dx, yy, tz + dz, leaves(color))
    if level < 3:
        tree(4, C - 3, NW)                  # side gardens, back half: red (west), blue (east)
        tree(SX - 5, C - 3, NE)
    if level < 2:                           # flanking the front courtyard: green, purple (later: in the towers' way)
        tree(H0 - 2, Z1 + 4, SW, height=4, radius=2)
        tree(H1 + 2, Z1 + 4, SE, height=4, radius=2)
    if level >= 4:                          # the outer gardens, two trees a side in their corner's colour
        for tx, tz in [(-3, C - 6), (SX + 2, C - 6), (-3, C + 6), (SX + 2, C + 6),
                       (C - 6, -3), (C + 6, -3), (C - 7, SZ + 2), (C + 7, SZ + 2)]:
            tree(tx, tz, corner_color(tx, tz, C, C), height=5, radius=2)
    for x, z in [(H0 - 2, Z0 - 2), (H1 + 2, Z0 - 2)]:
        put(x, 2, z, leaves(corner_color(x, z, C, C)))

    if level >= 2:
        for wx, wz in WELLS:
            tower(put, filled, wx, wz, level)
    if level >= 3:
        walkways(put)
    return grid


TOWER_STOREY = 6                # wall height 5 plus the log band / floor above it


def tower(put, filled, wx, wz, level):
    """A 7x7 tower round the source well: one storey at level 2, two at 3-4, three at 5 with a tall spire. Its door faces
    along z towards the middle of the plot, with the ladder on the wall opposite."""
    color = corner_color(wx, wz, C, C)
    inward = 1 if wz < C else -1                        # z direction of the door
    storeys = {2: 1, 3: 2, 4: 2, 5: 3}[level]
    cells = [(dx, dz) for dx in range(-3, 4) for dz in range(-3, 4)]
    for dx, dz in cells:                                # floor: the well's plinth, out to the walls
        if max(abs(dx), abs(dz)) == 3:
            put(wx + dx, GROUND, wz + dz, STONE_BRICKS)
    for n in range(storeys):
        base = 2 + n * TOWER_STOREY
        band = base + TOWER_STOREY - 1
        for dx, dz in cells:
            x, z = wx + dx, wz + dz
            if max(abs(dx), abs(dz)) == 3:
                post = abs(dx) == 3 and abs(dz) == 3
                for y in range(base, band):
                    # Windows: the sides' middle, either side of the ladder, and above the door.
                    glazed = dz == 0 if abs(dx) == 3 else abs(dx) == 1 if dz == -3 * inward else dx == 0 and n > 0
                    window = not post and glazed and base + 1 <= y <= base + 3
                    wall = SOURCE_BRICKS if y == base or n == 0 and y == base + 1 else SMOOTH_TILES if level >= 5 else PLANKS
                    put(x, y, z, log(color=color) if post else pane("z" if abs(dx) == 3 else "x") if window else wall)
                put(x, band, z, log(color=color) if post else log("x" if abs(dz) == 3 else "z", color))
            else:                                       # ceiling, or the next storey's floor
                put(x, band, z, PLANKS)
        for side, name in ((-1, "east"), (1, "west")):   # over the side windows' ends, lit
            put(wx + 2 * side, base + 3, wz - 2, sconce(name))
            put(wx + 2 * side, base + 3, wz + 2, sconce(name))
        if n:                                           # upper storeys: shelves in the corners, a pedestal in the middle
            for dx in (-2, 2):
                put(wx + dx, base, wz + 2, BOOKSHELF)
                put(wx + dx, base, wz - 2, BOOKSHELF)
            put(wx, base, wz, st("ars_nouveau:arcane_pedestal", facing="up", waterlogged=False))
    top = 2 + storeys * TOWER_STOREY                    # first layer above the last band
    for y in range(2, 2 + (storeys - 1) * TOWER_STOREY):  # ladder, up to the top storey's floor
        put(wx, y, wz - 2 * inward, ladder("south" if inward > 0 else "north"))
    doorz = wz + 3 * inward
    put(wx, 2, doorz, door("lower", facing="north" if inward > 0 else "south"))
    put(wx, 3, doorz, door("upper", facing="north" if inward > 0 else "south"))
    put(wx, 4, doorz, log("x", color))
    put(wx - 1, 4, doorz + inward, sconce("south" if inward > 0 else "north"))
    put(wx + 1, 4, doorz + inward, sconce("south" if inward > 0 else "north"))
    # Roof: a hip roof of stairs with log hips; at level 5 twice as steep.
    rise = 2 if level >= 5 else 1
    y = top
    for ring in range(5):
        r = 4 - ring
        for step in range(rise):
            for dx in range(-r, r + 1):
                for dz in range(-r, r + 1):
                    if max(abs(dx), abs(dz)) != r or filled(wx + dx, y, wz + dz):
                        continue
                    if abs(dx) == abs(dz):
                        state = log(color=color)
                    elif step < rise - 1:
                        state = PLANKS
                    elif abs(dz) == r:
                        state = stairs("south" if dz < 0 else "north")
                    else:
                        state = stairs("east" if dx < 0 else "west")
                    put(wx + dx, y, wz + dz, state)
            y += 1
    for i in range(1 if level < 5 else 3):
        put(wx, y, wz, log(color=color))
        y += 1
    put(wx, y, wz, MAGELIGHT)


def walkways(put):
    """Level 3: covered walks along the west and east sides, tower door to tower door, with a spur to a side door of the hall."""
    mid = C - 1                                         # the hall's middle row
    for side in (-1, 1):
        wx = 4 if side < 0 else SX - 5
        wall = H0 if side < 0 else H1
        z0, z1 = 8, SZ - 9                              # between the tower walls
        for z in range(z0, z1 + 1):
            for dx in (-1, 0, 1):
                put(wx + dx, GROUND, z, ANDESITE if dx == 0 else STONE_BRICKS)
                put(wx + dx, 6, z, slab())
            for dx in (-1, 1):
                put(wx + dx, 5, z, log("z", corner_color(wx, z, C, C)))
        for z in (z0 + 1, mid - 2, mid + 2, z1 - 1):
            for dx in (-1, 1):
                for y in range(2, 5):
                    put(wx + dx, y, z, log(color=corner_color(wx, z, C, C)))
        # Spur: from the walk to the hall's side door, under the same slab roof.
        xs = range(wx + 2, wall) if side < 0 else range(wall + 1, wx - 1)
        for x in xs:
            for dz in (-1, 0, 1):
                put(x, GROUND, mid + dz, ANDESITE if dz == 0 else STONE_BRICKS)
                put(x, 6, mid + dz, slab())
            for dz in (-1, 1):
                put(x, 5, mid + dz, log("x"))
        put(wall, 2, mid, door("lower", facing="east" if side < 0 else "west"))
        put(wall, 3, mid, door("upper", facing="east" if side < 0 else "west"))
        for y in (4, 5):
            put(wall, y, mid, log("z") if y == 4 else PLANKS)
        put(wall - side, 2, mid, AIR)                   # the source jar inside makes room for the door
        for dz in (-1, 1):                              # lights hang under the beams' ends, on the hall wall
            put(wall + side, 4, mid + dz, sconce("west" if side < 0 else "east"))


def upper_floor(put):
    """Level 4: a second storey on the hall; its floor is a gallery round a 5x5 opening over the Heart. Returns the eaves."""
    cx, cz = C, Z0 + 5
    top, band = BAND + 5, BAND + 6
    corners = {(H0, Z0), (H0, Z1), (H1, Z0), (H1, Z1)}
    for x in range(H0, H1 + 1):
        for z in range(Z0, Z1 + 1):
            edge = x in (H0, H1) or z in (Z0, Z1)
            color = corner_color(x, z, C, (Z0 + Z1) // 2)
            if edge:
                post = (x, z) in corners or (x == cx and z in (Z0, Z1)) or (z == cz and x in (H0, H1))
                for y in range(BAND + 1, top + 1):
                    window = not post and BAND + 2 <= y <= BAND + 4 and (
                        abs(x - cx) in (2, 3) if z in (Z0, Z1) else abs(z - cz) in (2, 3))
                    if (x, z) in corners:
                        put(x, y, z, log(color=color))
                    elif post:
                        put(x, y, z, log())
                    elif window:
                        put(x, y, z, pane("x" if z in (Z0, Z1) else "z"))
                    else:
                        put(x, y, z, PLANKS)
                put(x, band, z, log(color=color) if (x, z) in corners else log("x" if z in (Z0, Z1) else "z"))
            else:
                dx, dz = abs(x - cx), abs(z - cz)
                if dx <= 2 and dz <= 2:
                    put(x, BAND, z, AIR)
                    put(x, band, z, AIR)                # open to the roof (the dome at level 5)
                elif max(dx, dz) == 3:
                    run_x = dz == 3                     # railing along x on the north/south sides
                    corner = dx == 3 and dz == 3
                    put(x, BAND + 1, z, st("ars_nouveau:archwood_fence", waterlogged=False,
                                           north=(not run_x) or (corner and z > cz), south=(not run_x) or (corner and z < cz),
                                           east=(run_x and not corner) or (corner and x < cx),
                                           west=(run_x and not corner) or (corner and x > cx)))
    for dx, name in ((-4, "east"), (4, "west")):
        for dz in (-1, 1):
            put(cx + dx, BAND + 4, cz + dz, sconce(name))
    for dx in (-1, 1):
        put(cx + dx, BAND + 4, Z0 + 1, sconce("south"))
        put(cx + dx, BAND + 4, Z1 - 1, sconce("north"))
    return band + 1


def dome_and_spire(put, eaves):
    """Level 5: a clear glass dome over the hall, on four coloured corner piers, under a lantern and a tall spire."""
    cx, cz = C, Z0 + 5
    radius = 5.5
    inside = lambda x, y, z: (x - cx) ** 2 + (y - eaves) ** 2 + (z - cz) ** 2 <= radius ** 2
    for x in range(H0, H1 + 1):
        for z in range(Z0, Z1 + 1):
            color = corner_color(x, z, cx, cz)
            if not inside(x, eaves, z):                 # the corners of the square outside the dome's circle
                put(x, eaves - 1, z, PLANKS if (x not in (H0, H1) and z not in (Z0, Z1)) else
                    log(color=color) if x in (H0, H1) and z in (Z0, Z1) else log("x" if z in (Z0, Z1) else "z"))
                put(x, eaves, z, slab())
            for y in range(eaves, eaves + 7):
                if inside(x, y, z) and not all(inside(x + a, max(y + b, eaves), z + c)
                                               for a in (-1, 0, 1) for b in (-1, 0, 1) for c in (-1, 0, 1)):
                    rib = abs(x - cx) == abs(z - cz) and abs(x - cx) >= 1
                    put(x, y, z, log(color=color) if rib else GLASS)
    for px, pz in [(H0, Z0), (H0, Z1), (H1, Z0), (H1, Z1)]:  # corner piers with magelights
        for y in (eaves, eaves + 1):
            put(px, y, pz, log(color=corner_color(px, pz, cx, cz)))
        put(px, eaves + 2, pz, MAGELIGHT)
    # Lantern: a 5x5 deck on the dome, four coloured posts round an open middle, then a steep spire.
    deck = eaves + 6
    for dx in range(-1, 2):
        for dz in range(-1, 2):
            put(cx + dx, deck, cz + dz, SMOOTH_TILES)
            corner = dx and dz
            for y in range(deck + 1, deck + 4):
                if corner:
                    put(cx + dx, y, cz + dz, log(color=corner_color(cx + dx, cz + dz, cx - 0.5, cz - 0.5)))
    put(cx, deck + 1, cz, MAGELIGHT)
    y = deck + 4
    for r in (2, 2, 1, 1):
        for dx in range(-r, r + 1):
            for dz in range(-r, r + 1):
                if max(abs(dx), abs(dz)) == r and not (r == 2 and y == deck + 5):
                    if abs(dx) == abs(dz):
                        put(cx + dx, y, cz + dz, log(color=corner_color(cx + dx, cz + dz, cx - 0.5, cz - 0.5)))
                    elif abs(dz) == r:
                        put(cx + dx, y, cz + dz, stairs("south" if dz < 0 else "north"))
                    else:
                        put(cx + dx, y, cz + dz, stairs("east" if dx < 0 else "west"))
                elif max(abs(dx), abs(dz)) < r:
                    put(cx + dx, y, cz + dz, PLANKS)
        y += 1
    for i in range(6):
        put(cx, y, cz, log())
        y += 1
    put(cx, y, cz, MAGELIGHT)


def curtain_wall(put, level):
    """Level 4: a crenellated stone wall round the whole plot with a gatehouse in the south; level 5 adds corner turrets."""
    for i in range(LO, HI + 1):
        for x, z in ((i, LO), (i, HI), (LO, i), (HI, i)):
            if z == HI and abs(x - C) <= 2:
                put(x, GROUND, z, ANDESITE)             # the gate
                continue
            put(x, GROUND, z, STONE_BRICKS)
            for y in (2, 3):
                put(x, y, z, SOURCE_BRICKS if y == 2 else STONE_BRICKS)
            if (i - LO) % 2 == 0:                       # merlons, every fifth one a lit pillar
                put(x, 4, z, STONE_BRICKS)
                if (i - LO) % 10 == 0:
                    put(x, 5, z, MAGELIGHT)
    for x in (C - 3, C + 3):                            # gatehouse: log posts, a beam and a slab roof over the gate
        for z in (HI - 1, HI):
            for y in range(2, 7):
                put(x, y, z, log(color=corner_color(x, z, C, C)))
    for x in range(C - 3, C + 4):
        for z in (HI - 1, HI):
            put(x, 7, z, log("x", corner_color(x, z, C, C)) if x != C else log("x"))
            put(x, 8, z, slab())
    for x in (C - 2, C + 2):
        put(x, 5, HI - 1, sconce("east" if x < C else "west"))
    if level >= 5:
        for tx, tz in ((LO + 1, LO + 1), (HI - 1, LO + 1), (LO + 1, HI - 1), (HI - 1, HI - 1)):
            color = corner_color(tx, tz, C, C)
            for dx in (-1, 0, 1):
                for dz in (-1, 0, 1):
                    put(tx + dx, GROUND, tz + dz, STONE_BRICKS)
                    for y in range(2, 8):
                        put(tx + dx, y, tz + dz, log(color=color) if dx and dz else SOURCE_BRICKS if y < 5 else SMOOTH_TILES)
                    if (dx, dz) != (0, 0):
                        put(tx + dx, 8, tz + dz, log(color=color) if dx and dz else
                            stairs("south" if dz < 0 else "north") if dz else stairs("east" if dx < 0 else "west"))
            for y in (8, 9, 10):
                put(tx, y, tz, log(color=color))
            put(tx, 11, tz, MAGELIGHT)


def to_plot(grid, level):
    """Inner coordinates to plot coordinates; below level 4 everything outside the inner frame is left as it is."""
    out = Grid(PLOT)
    for (x, y, z), state in grid.items():
        out.put(x + OFF, y, z + OFF, state)
    if level < 4:
        for x in range(LO, HI + 1):
            for z in range(LO, HI + 1):
                if not (0 <= x < SX and 0 <= z < SZ):
                    for y in range(SY):
                        out.put(x + OFF, y, z + OFF, ANY)
    return out


def main():
    ax, ay, az = ANCHOR
    for level in LEVELS:
        name = f"sourcesanctum{level}"
        save(OUT / f"{name}.blueprint", to_plot(build(level), level), PLOT, (ax + OFF, ay, az + OFF), name,
             "ars_kingdom:sourcesanctum", GROUND)


if __name__ == "__main__":
    main()
