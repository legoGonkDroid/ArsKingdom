#!/usr/bin/env python3
"""Generates our citizen status icons (32x32, like MineColonies' own), all original pixel art.

  battlemage_unequipped  a purple spellbook with a gold clasp and a red "missing" badge: the battlemage lacks its gear

Run from the project root:  python3 tools/gen_status_icons.py
"""
from gen_orb_model import ASSETS, png

SIZE = 32
OUTLINE = (34, 20, 44, 255)
COVER = [(92, 40, 140, 255), (122, 58, 178, 255), (156, 86, 214, 255)]   # dark, mid, light
PAGES = [(214, 200, 168, 255), (240, 230, 204, 255)]
GOLD = [(176, 120, 28, 255), (250, 208, 84, 255)]
RED = [(150, 24, 24, 255), (214, 48, 40, 255)]
WHITE = (250, 246, 240, 255)


def unequipped():
    px = [[(0, 0, 0, 0)] * SIZE for _ in range(SIZE)]

    def put(x, y, c):
        if 0 <= x < SIZE and 0 <= y < SIZE:
            px[y][x] = c

    # The book: a cover from (5,4) to (24,27), the page block showing on the right, a spine on the left.
    for y in range(4, 28):
        for x in range(5, 25):
            edge = x in (5, 24) or y in (4, 27)
            if edge:
                put(x, y, OUTLINE)
            elif x >= 21:
                put(x, y, PAGES[(y % 2)] if x < 23 else PAGES[0])
            elif x <= 7:
                put(x, y, COVER[0])
            else:
                put(x, y, COVER[2] if y < 8 or x < 10 else COVER[1])
    for y in range(5, 27):
        put(21, y, OUTLINE)          # the cover's edge over the pages
    # A gold rune on the cover and the clasp.
    for x, y in ((14, 10), (13, 11), (15, 11), (12, 12), (16, 12), (13, 13), (15, 13), (14, 14), (14, 12)):
        put(x, y, GOLD[1])
    for y in range(11, 15):
        for x in range(20, 24):
            put(x, y, GOLD[1] if (x + y) % 3 else GOLD[0])
        put(24, y, OUTLINE)
    # The badge: a red disc with a white bar, lower right.
    cx, cy, r = 24.0, 24.0, 6.6
    for y in range(SIZE):
        for x in range(SIZE):
            d = ((x + 0.5 - cx) ** 2 + (y + 0.5 - cy) ** 2) ** 0.5
            if d <= r:
                put(x, y, OUTLINE if d > r - 1.3 else RED[1] if y < cy else RED[0])
    for y in (23, 24):
        for x in range(20, 28):
            put(x, y, WHITE)
    return px


def main():
    png(ASSETS / "textures/icons/battlemage_unequipped.png", unequipped())
    print("wrote the status icons")


if __name__ == "__main__":
    main()
