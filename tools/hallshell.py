"""The shell shared by the Imbuement Hall and the Artificer's Hall: a 19x11 hall on a 23x14x15 plot, long side along x, with
three machine bays (level 1 fills the centre, level 2 the west, level 3 the east). Materials follow the Mage Towers:
  * Level 1: sourcestone large-brick foundation and base course, purple archwood log posts every 6 blocks (one panel per bay, with a pair
    of windows each; everything mirrors about the door) and a log top
    plate, archwood plank walls and floor, a mosaic pad under each bay, an archwood-stair gable roof with a log ridge.
  * Level 2: sourcestone bricks up to the window tops; purple carpet on the free floor outside the machine pads.
  * Level 3: smooth sourcestone tiles replace the remaining planks (upper walls, gable ends, floor), and the top of the
    roof becomes a clear glass skylight between log ribs.
Entering through the south door, the hut is on the back wall facing the door; bookshelves and chests along the walls.
Logs are never stripped: the final modpack makes archwood logs glow, and stripping removes that.
"""
from bpgen import (ANDESITE, BOOKSHELF, CHEST, COBBLE, GLASS, Grid, MAGELIGHT, PLANKS, SMOOTH_TILES, SOLID_SUB, SOURCE_BRICKS,
                   SOURCE_MOSAIC, carpet, door, log, pane, sconce, st, stairs)

SX, SY, SZ = 23, 14, 15
SIZE = (SX, SY, SZ)
GROUND = 1
CX = SX // 2                      # 11
X0, X1, Z0, Z1 = 2, 20, 2, 12     # walls
CZ = (Z0 + Z1) // 2               # 7: the machine row
WALL_TOP = GROUND + 6             # y7: log top plate
ANCHOR = (CX, GROUND + 1, Z0 + 1)  # hut against the back wall, facing the door
COLOR = "purple"                  # the halls serve every school: Ars's own purple
BAYS = (CX - 6, CX, CX + 6)       # machine x: west, centre, east
LEVELS = (1, 2, 3)


def bays(level):
    """The bays with a machine: centre, then west, then east."""
    return (BAYS[1], BAYS[0], BAYS[2])[:level]


def on_pad(x, z, pad_z):
    return any(abs(x - bx) <= 2 for bx in BAYS) and abs(z - CZ) <= pad_z


def build_shell(level, hut, pad_z):
    """The hall with its hut and furniture, but no machines (call finish() after adding those)."""
    g = Grid(SIZE)
    put = g.put
    accent = lambda axis="y": log(axis, color=COLOR)
    f = GROUND + 1
    wood = SMOOTH_TILES if level >= 3 else PLANKS
    base_top = f + 3 if level >= 2 else f               # the sourcestone part of the walls

    # ---- ground, foundation, floor --------------------------------------------------------------------------
    for x in range(SX):
        for z in range(SZ):
            put(x, 0, z, SOLID_SUB)
            inside = X0 <= x <= X1 and Z0 <= z <= Z1
            edge = inside and (x in (X0, X1) or z in (Z0, Z1))
            pad = on_pad(x, z, pad_z)
            put(x, GROUND, z, SOURCE_BRICKS if edge else SOURCE_MOSAIC if inside and pad else wood if inside else SOLID_SUB)
    for z in range(Z1 + 1, SZ):
        for x in (CX - 1, CX, CX + 1):
            put(x, GROUND, z, ANDESITE if x == CX else COBBLE)

    # ---- walls: posts every 6 blocks, so each panel is one bay, base course, planks, top plate -----------------------
    post_x = list(range(X0, X1 + 1, 6))                 # 2, 8, 14, 20: one panel per bay, mirrored about the door
    posts = {(x, z) for x in post_x for z in (Z0, Z1)} | {(x, z) for x in (X0, X1) for z in (Z0, CZ, Z1)}
    for y in range(f, WALL_TOP):
        for x in range(X0, X1 + 1):
            for z in range(Z0, Z1 + 1):
                if x in (X0, X1) or z in (Z0, Z1):
                    put(x, y, z, accent() if (x, z) in posts else SOURCE_BRICKS if y <= base_top else wood)
    for x in range(X0, X1 + 1):
        for z in range(Z0, Z1 + 1):
            if x in (X0, X1) and z in (Z0, Z1):
                put(x, WALL_TOP, z, accent())
            elif z in (Z0, Z1):
                put(x, WALL_TOP, z, accent("x"))
            elif x in (X0, X1):
                put(x, WALL_TOP, z, accent("z"))

    # Windows: a pair in each panel, mirrored about the panel's middle (front centre: either side of the door).
    for y in (f + 1, f + 2, f + 3):
        for bx in BAYS:
            for dx in (-2, 2) if bx == CX else (-1, 1):
                put(bx + dx, y, Z1, pane("x"))
                put(bx + dx, y, Z0, pane("x"))
        for z in (CZ - 2, CZ + 2):
            put(X0, y, z, pane("z"))
            put(X1, y, z, pane("z"))

    # Door, under a log lintel.
    put(CX, f, Z1, door("lower"))
    put(CX, f + 1, Z1, door("upper"))
    for x in (CX - 1, CX, CX + 1):
        put(x, f + 2, Z1, accent("x"))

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
                put(X0, y, z, wood)
                put(X1, y, z, wood)
    for bx in BAYS:
        put(bx, ridge_y + 1, CZ, MAGELIGHT)

    if level >= 3:                                      # skylight: the top two steps of the roof, between log ribs
        ribs = set(post_x) | {X0 - 1, X1 + 1}
        for x in range(X0 - 1, X1 + 2):
            if x not in ribs:
                put(x, ridge_y, CZ, GLASS)
                for z in (CZ - 1, CZ + 1):
                    put(x, ridge_y - 1, z, GLASS)

    # ---- inside -----------------------------------------------------------------------------------------------
    put(*ANCHOR, st(hut, facing="south"))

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


def finish(g, level, pad_z):
    """Level 2+: carpet on the free floor off the machine pads."""
    if level >= 2:
        for x in range(X0 + 1, X1):
            for z in range(Z0 + 1, Z1):
                if not on_pad(x, z, pad_z) and not g.filled(x, GROUND + 1, z):
                    g.put(x, GROUND + 1, z, carpet(COLOR))
    return g
