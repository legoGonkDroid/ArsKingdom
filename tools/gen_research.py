#!/usr/bin/env python3
"""Generates Ars Kingdom's University research (Chunk 14) into src/main/resources/data/ars_kingdom/researches/.

Every research sits in Archwood Colonies' existing "Ars Nouveau" branch (archwoodcollective:arsnouveau); we ship no
branch file of our own. Effects live in researches/effects/<name>.json, research in researches/arcana/<name>.json.

  * Hut unlocks. MineColonies locks a hut while some research grants the effect `<ns>:effects/<hut block id>`:
    the four Mage Towers, the Arcanist Workshop and the Artificer's Hall need Archwood's "Ars Crafting Recipes" first
    (it also unlocks Archwood's Arcanist armor). The Imbuement Hall is a root. The Source Sanctum stays unlocked.
  * Battlemage Damage I-III (+15/30/50% damage) and Battlemage Mana I-III (+25/50/100% max mana and regen).
  * Colony Mana Flow I-III (+10/25/50% Ars mana regen) and Colony Mana Well I-III (+10/25/50% max mana) for colony
    members inside their own colony.
  * Sanctum Efficiency I-III (+25/50/100% source per item) and Sanctum Capacity I-III (x1.5/x2/x3 Heart capacity):
    the code that reads them comes with Chunk 11b (M3a).
  * Colony Heraldry: unlocks dyeing decor blocks in the colony color (dye_decor). Machines are dyed without it.

Run from the project root:  python3 tools/gen_research.py
"""
import json
import shutil
from pathlib import Path

ROOT = Path("src/main/resources/data/ars_kingdom/researches")
BRANCH = "archwoodcollective:arsnouveau"
ARCHWOOD_CRAFTING = "archwoodcollective:arsnouveau/arscraftingrecipes"
SANCTUM = "ars_kingdom:sourcesanctum"


def item(id_, count):
    return {"item": id_, "count": count}


GEM = "ars_nouveau:source_gem"
ESSENCE = {
    "red": "ars_nouveau:fire_essence",
    "blue": "ars_nouveau:water_essence",
    "green": "ars_nouveau:earth_essence",
    "purple": "ars_nouveau:manipulation_essence",
}
SCHOOL_NAME = {"red": "Red", "blue": "Blue", "green": "Green", "purple": "Purple"}

# effect name -> levels (strength per effect level)
EFFECTS = {}
# research path -> json
RESEARCH = {}


def effect(name, levels):
    EFFECTS[name] = levels
    return f"ars_kingdom:effects/{name}"


def research(path, name, subtitle, icon, level, costs, effects=(), parent=None, requirements=()):
    data = {"branch": BRANCH, "name": name, "subtitle": subtitle, "icon": icon, "researchLevel": level, "costs": costs}
    if parent:
        data["parentResearch"] = parent
    if effects:
        data["effects"] = [{"id": e, "level": lvl} for e, lvl in effects]
    if requirements:
        data["requirements"] = list(requirements)
    RESEARCH[path] = data
    return f"ars_kingdom:arcana/{path}"


def building(id_, level):
    return {"type": "minecolonies:building", "building": id_, "level": level}


def tiered(base, names, subtitles, icon, effect_id, costs_by_tier, parent=None, first_level=1, requirements=()):
    """A chain of three research, I -> II -> III, each granting the next level of one effect."""
    prev = parent
    for i in range(3):
        prev = research(f"{base}{i + 1}", names[i], subtitles[i], icon, first_level + i, costs_by_tier[i],
                        effects=[(effect_id, i + 1)], parent=prev, requirements=requirements)
    return prev


def build():
    # ---- hut unlocks -------------------------------------------------------------------------------------------
    hut = lambda block: effect(block, [1.0])
    research("arcanistworkshop", "Arcanist Workshop", "Unlocks the Arcanist Workshop, where spellbooks are crafted for source.",
             "ars_kingdom:blockhutarcanistworkshop", 2, [item(GEM, 16), item("minecraft:book", 8)],
             effects=[(hut("blockhutarcanistworkshop"), 1)], parent=ARCHWOOD_CRAFTING)
    for school, essence in ESSENCE.items():
        research(f"magetower{school}", f"{SCHOOL_NAME[school]} Mage Tower",
                 f"Unlocks the {SCHOOL_NAME[school]} Mage Tower and its battlemages.",
                 f"ars_kingdom:blockhutmagetower{school}", 2, [item(GEM, 16), item(essence, 4)],
                 effects=[(hut(f"blockhutmagetower{school}"), 1)], parent=ARCHWOOD_CRAFTING)
    research("artificerhall", "Artificer's Hall", "Unlocks the Artificer's Hall, which runs Enchanting Apparatuses.",
             "ars_kingdom:blockhutartificerhall", 2, [item(GEM, 32), item("ars_nouveau:manipulation_essence", 4)],
             effects=[(hut("blockhutartificerhall"), 1)], parent=ARCHWOOD_CRAFTING)
    research("imbuementhall", "Imbuement Hall", "Unlocks the Imbuement Hall, which runs Imbuement Chambers.",
             "ars_kingdom:blockhutimbuementhall", 1, [item(GEM, 16), item("minecraft:lapis_lazuli", 16)],
             effects=[(hut("blockhutimbuementhall"), 1)])

    # ---- battlemages --------------------------------------------------------------------------------------------
    tiered("battlemagedamage", ["Battlemage Damage I", "Battlemage Damage II", "Battlemage Damage III"],
           ["Battlemages' spells deal 15% more damage.", "Battlemages' spells deal 30% more damage.",
            "Battlemages' spells deal 50% more damage."],
           "ars_nouveau:glyph_harm", effect("battlemagedamage", [0.15, 0.3, 0.5]),
           [[item(GEM, 32), item("ars_nouveau:fire_essence", 4)],
            [item(GEM, 64), item("ars_nouveau:fire_essence", 8), item("minecraft:blaze_rod", 8)],
            [item(GEM, 128), item("ars_nouveau:fire_essence", 16), item("minecraft:nether_star", 1)]],
           parent=ARCHWOOD_CRAFTING, first_level=2)
    tiered("battlemagemana", ["Battlemage Mana I", "Battlemage Mana II", "Battlemage Mana III"],
           ["Battlemages have 25% more max mana and regenerate it 25% faster.",
            "Battlemages have 50% more max mana and regenerate it 50% faster.",
            "Battlemages have double max mana and regenerate it twice as fast."],
           GEM, effect("battlemagemana", [0.25, 0.5, 1.0]),
           [[item(GEM, 32), item("ars_nouveau:manipulation_essence", 4)],
            [item(GEM, 64), item("ars_nouveau:manipulation_essence", 8), item("minecraft:ender_pearl", 8)],
            [item(GEM, 128), item("ars_nouveau:manipulation_essence", 16), item("minecraft:nether_star", 1)]],
           parent=ARCHWOOD_CRAFTING, first_level=2)

    # ---- colony mana (players) ----------------------------------------------------------------------------------
    tiered("colonymanaregen", ["Colony Mana Flow I", "Colony Mana Flow II", "Colony Mana Flow III"],
           ["Colony members regenerate mana 10% faster inside the colony.",
            "Colony members regenerate mana 25% faster inside the colony.",
            "Colony members regenerate mana 50% faster inside the colony."],
           "ars_nouveau:sourceberry_bush", effect("colonymanaregen", [0.1, 0.25, 0.5]),
           [[item(GEM, 16), item("ars_nouveau:sourceberry_bush", 16)],
            [item(GEM, 48), item("ars_nouveau:sourceberry_bush", 32)],
            [item(GEM, 96), item("ars_nouveau:sourceberry_bush", 64), item("minecraft:diamond", 4)]],
           requirements=[building(SANCTUM, 1)])
    tiered("colonymaxmana", ["Colony Mana Well I", "Colony Mana Well II", "Colony Mana Well III"],
           ["Colony members have 10% more max mana inside the colony.",
            "Colony members have 25% more max mana inside the colony.",
            "Colony members have 50% more max mana inside the colony."],
           "ars_nouveau:source_jar", effect("colonymaxmana", [0.1, 0.25, 0.5]),
           [[item(GEM, 16), item("minecraft:glass_bottle", 16)],
            [item(GEM, 48), item("minecraft:amethyst_shard", 32)],
            [item(GEM, 96), item("ars_nouveau:source_gem_block", 8), item("minecraft:diamond", 4)]],
           requirements=[building(SANCTUM, 1)])

    # ---- Sanctum (read by Chunk 11b) ----------------------------------------------------------------------------
    tiered("sanctumefficiency", ["Sanctum Efficiency I", "Sanctum Efficiency II", "Sanctum Efficiency III"],
           ["The Source Keeper makes 25% more source from each item.",
            "The Source Keeper makes 50% more source from each item.",
            "The Source Keeper makes twice the source from each item."],
           "ars_nouveau:volcanic_sourcelink", effect("sanctumefficiency", [0.25, 0.5, 1.0]),
           [[item(GEM, 16), item("minecraft:coal", 32)],
            [item(GEM, 48), item("minecraft:coal_block", 16)],
            [item(GEM, 96), item("minecraft:blaze_rod", 16), item("minecraft:diamond", 4)]],
           requirements=[building(SANCTUM, 1)])
    tiered("sanctumcapacity", ["Sanctum Capacity I", "Sanctum Capacity II", "Sanctum Capacity III"],
           ["The Heart of the Kingdom holds 50% more source.", "The Heart of the Kingdom holds twice the source.",
            "The Heart of the Kingdom holds three times the source."],
           "ars_nouveau:source_jar", effect("sanctumcapacity", [0.5, 1.0, 2.0]),
           [[item(GEM, 16), item("ars_nouveau:source_jar", 2)],
            [item(GEM, 48), item("ars_nouveau:source_jar", 4)],
            [item(GEM, 96), item("ars_nouveau:source_gem_block", 8), item("minecraft:diamond", 4)]],
           requirements=[building(SANCTUM, 1)])

    # ---- Colony Heraldry ----------------------------------------------------------------------------------------
    research("heraldry", "Colony Heraldry",
             "The colony's color reaches its decor: sourcestone, archwood, sconces and lanterns take the colony color. "
             "Ars machines are dyed without it.",
             "minecraft:white_banner", 1, [item(GEM, 8), item("minecraft:white_banner", 4), item("minecraft:lapis_lazuli", 16)],
             effects=[(effect("colonyheraldry", [1.0]), 1)], requirements=[building(SANCTUM, 1)])


def main():
    build()
    if ROOT.exists():
        shutil.rmtree(ROOT)
    (ROOT / "effects").mkdir(parents=True)
    (ROOT / "arcana").mkdir(parents=True)
    for name, levels in EFFECTS.items():
        (ROOT / "effects" / f"{name}.json").write_text(json.dumps({"effect": True, "levels": levels}, indent=2) + "\n")
    for path, data in RESEARCH.items():
        (ROOT / "arcana" / f"{path}.json").write_text(json.dumps(data, indent=2) + "\n")
    print(f"wrote {len(RESEARCH)} research and {len(EFFECTS)} effects under {ROOT}")


if __name__ == "__main__":
    main()
