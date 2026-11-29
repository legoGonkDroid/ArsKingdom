# Ars Kingdom (`ars_kingdom`): implementation plan

## Context
This is a new NeoForge 1.21.1 mod that ties Ars Nouveau into MineColonies for the MagicMod pack. It adds:
- **Battlemage towers:** four schools of battlemage, each with its own tower.
- **Source economy:** a source economy run by citizens, around one colony-wide source store held by the Heart of the Kingdom (M3a).
- **Arcana research:** an Ars research branch.
- **Wilden raids:** raids made of Ars Nouveau's Wilden mobs.
- **Colony dye:** every block that Ars Deco can dye is dyed in the colony's color when it is inside the colony.

Everything was checked against the installed jars and is feasible:
- MineColonies 1.1.1420
- Structurize 1.0.840
- Ars Nouveau 5.13.5
- Ars Deco 5.0.0

The working proofs that show it can be done:
- Trade Post (`armele/mctradepost-retro`) adds its own huts.
- Spell Colonies (`ch1335/Spell-Colonies`) adds a magic guard.
- `archwoodcolonies` ships a style pack inside its jar.

Scope chosen by the user:
- **Colony color:** comes from the MineColonies **team color**, mapped to one of the 16 dye colors.
- **Colony dye (Ars Deco):** every block Ars Deco can dye that sits inside a colony is dyed in the colony color, exactly as if a player had dyed it with Ars Deco. This includes source jars, relays, sourcelinks, ritual braziers, other machines, and sourcestone and archwood decor.
- **Particles:** source transfer particles and ritual particles follow the dyed block's color. Player spells are not recolored.
- **Battlemages:** four schools, each with its own color: **Red, Blue, Green and Purple**.
  - Each school has its own Mage Tower hut and its own blueprints. The school is chosen when the player picks which tower to build.
  - The towers have **3 tiers, which are building levels 1–3**. Each level allows a higher tier of spellbook and Arcanist armor.
  - A battlemage **will not work** without a spellbook and a full set of Arcanist armor. When equipped, its book and armor take on its tower's color.
  - There is **no tinting, repainting or hue masking** anywhere. All colors come from Ars Nouveau's and Ars Deco's own 16-color dye textures.
- **Also in scope:** source economy huts, an Arcana research branch and Wilden raids.
- **Building style: Archwood Colonies.** The colony uses the **Archwood Collective** style pack from the Archwood Colonies mod for every hut it provides. Our own huts get blueprints built to look like part of that pack. Anything else Archwood Colonies already provides (crafter recipes, its Ars research branch) is used, not duplicated. See "Building style" below.
- **Not in scope:** a full style pack of our own. We only make blueprints for our own huts.

## Key findings that shape the design
- **Ars items already come in 16 dye colors.** Spellbooks and all Ars armor store their color in vanilla `DataComponents.BASE_COLOR` (a `DyeColor`).
  - Ars renders each color with its own pre-made texture. Books use `spellbook_<color>.png`. Armor uses `textures/item/medium_armor/arcanists_armor_<color>.png`.
  - So setting `stack.set(BASE_COLOR, dye)` (or calling `IDyeable.onDye`) recolors an item with no tinting.
  - Colors are limited to the 16 `DyeColor`s, so each school's color is a `DyeColor`.
  - Ars Deco adds nothing for items; Ars Nouveau already handles item dyeing.
- **Ars Deco dyes placed blocks.**
  - The blocks it can dye are listed in `DyeableArsBlocks.TARGETS`. They include every sourcelink, relay, splitter, collector, deposit and warp relay, plus source jars, the ritual brazier, brazier relay, turrets, apparatus, imbuement chamber, pedestals, scribes table, potion melder, wixie cauldron, repository, sconces, archwood and sourcestone decor, and the `ars_additions` blocks.
  - We can dye a block from code with `DyeBlockColorApplier.apply(Level, BlockPos, DyeTarget, DyeColor)`, and undye it with `DyeBlockColorApplier.clear(ServerLevel, BlockPos, DyeTarget)`. `DyeableArsBlocks.target(block)` returns the `DyeTarget`.
  - To read a block's color: for a block with a block entity, `DyeableArsBlocks.placedColor(level, pos)`, which reads the `ars_deco_color` field added by mixin. For other blocks, `PlacedDyeColors.get(serverLevel).getColor(pos, id)`, a SavedData synced to clients.
  - Ars Deco already makes relay and sourcelink particles match their dye, through `AbstractSourceMachineDyeColorMixin` on `getColor`.
  - Places it does **not** reach:
    - Jar-to-machine transfers (`SourceUtil`), which hardcode 255,25,180.
    - Ritual particles.
    - **Light colors.** Magelight torches (`ars_nouveau:magelight_torch`, used widely by Archwood Collective) and spell-placed mage lights (`light_block`) aren't Ars Deco targets at all. For sconces, Ars Deco dyes the block but not the flame. Magelight lanterns *are* targets and are already covered.
- **Ars Nouveau lights have their own native color.** `SconceTile` (magelight torches use `MagelightTorchTile extends SconceTile`) and `LightTile` (`light_block`) store a `ParticleColor color`.
  - Ars sets it from the spell that lit or placed the light, through `setColor(ParticleColor)`. That call syncs to clients (`updateBlock()`), and the tiles implement `IWololoable` for recoloring.
  - The default is `ParticleColor.defaultParticleColor()`, Ars's purple.
  - Setting this color is Ars's own mechanism, the same as lighting with a colored spell, so it is **not tinting**.
  - **Found in Chunk 1:** Ars Deco's `DyeBlockColorApplier.clear` only clears its `PlacedDyeColors` SavedData. Block-entity colors (jars, relays…) are never cleared by it, so `ArsDecoBridge.clear` also calls `arsDeco$setColor(null)` on the block entity and sends a block update. The client drops the color because Ars Deco's load mixin resets it when `ars_deco_color` is missing.
  - Dyed blocks keep their color when broken (`onBlockDrops`). Dyed items placed by a player apply their color (`BlockItemPlacementMixin`).
  - Ars Deco has no maven; the code lives in package `lambdamagus.ars_deco.*`, which is not a public API.
- **MineColonies equipment gating:** this works with a registry. `CommonMinecoloniesAPIImpl.EQUIPMENT_TYPES` is a synced registry, and an addon can add types with `EquipmentTypeEntry.Builder().setRegistryName().setDisplayName().setIsEquipment((stack,type)->…).setEquipmentLevel((stack,type)->…).build()`.
  - Once a type is registered, all of these apply to it:
    - `Tool(type, min, max)` requests;
    - `AbstractEntityAIBasic.checkForToolOrWeapon`, which blocks work and sets `JobStatus.STUCK`;
    - `ItemStackUtils.hasEquipmentLevel`;
    - the cap from `getMaxEquipmentLevel()`;
    - the "I need …" request interaction.
  - Guards (`AbstractEntityAIFight`) have public mutable `toolsNeeded`, which blocks in `prepare()`, and `itemsNeeded`, which holds armor `GuardGear` requested in the background.
  - Ars armor is an `ArmorItem`, so it goes into the citizen's armor slots. It renders through `CitizenArmorLayer extends HumanoidArmorLayer`. That class uses `IClientItemExtensions`, so geckolib armor should render. This is **not tested yet** (see risks).
- **Ars tiers:**
  - Spellbooks are fixed per item: `novice_spell_book` = 1, `apprentice_spell_book` = 2, `archmage_spell_book` = 3. `creative_spell_book` is not accepted.
  - Arcanist armor (`arcanist_hood`, `arcanist_robes`, `arcanist_leggings`, `arcanist_boots`; the medium set) stores its tier per stack. `ArmorPerkHolder.getTier()` returns 0..2 (shown as 1..3) through `PerkUtil.getPerkHolder(stack)`. The tier is raised with the apparatus armor-upgrade recipes.
- **The default team color is `WHITE`.** It dyes blocks white like any other color. The "undyed" team color is **Dark Purple**, because undyed Ars blocks already look purple (configurable).
- **Cheap colony lookup:** `IColonyManager.getClaimData(dim, ChunkPos).getOwningColony()` → `getColonyByDimension`. Avoid `getIColony` and `getColonyView`; they load chunks.
- **MineColonies events don't go through NeoForge.** They use their own bus, through `IMinecoloniesAPI.getInstance().getEventBus().subscribe(ExactClass, handler)`, and none can be cancelled. We use:
  - `ColonyTeamColorChangedModEvent`
  - `ColonyDeletedModEvent`
  - `BuildingConstructionModEvent`
  - `BuildingAddedModEvent`
- **Guards already fight Wilden.** All Wilden extend `Monster`, so guards target them with no extra work.
- **The Druid is a ready template for the battlemage.** Use `JobDruid`, `EntityAIDruid` and `DruidCombatAI extends AttackMoveAI` as the model for a ranged mana guard.
- **Hut gotchas:**
  - Override `getRegistryName()`, which defaults to the `minecolonies` namespace.
  - Register our own `BlockEntityType` with a `TileEntityColonyBuilding` subclass.
  - `ModuleProducer` keys must be unique across all mods, so prefix them with our mod id.
  - The crafter key drops the namespace, so job paths must be unique.
  - Blueprints are named `<name>1..N.blueprint`, and the hut block is the anchor.
- **Colony settings:** the town hall settings window is hardcoded, so the rule toggles go on our own hut's `SettingsModule`. All the keys must be added when the module is constructed.
- **Archwood Colonies 1.04** (mod id `archwoodcolonies`, CurseForge project 1628280, file 9232961; installed in MagicMod). It is data only, with no Java classes, and its license is **All Rights Reserved**. It provides:
  - **The Archwood Collective style pack** (`blueprints/archwoodcolonies/archwoodcollective/`). It needs `minecolonies`, `ars_nouveau` and `biomesoplenty`. It has blueprints for almost every MineColonies hut: town hall, builder, residences, every crafter, the mystic huts, education, military (guard tower, barracks, archery, combat academy, gatehouse), mineshafts, roads and decorations. Only the dyer and florist are missing.
    - Categories: `agriculture`, `craftsmanship`, `decorations`, `education`, `fundamentals`, `infrastructure`, `military`, `mystic` and `walls`, each with `icon.png`/`icon_disabled.png`.
    - Its blocks: archwood planks, stairs, slabs, fences and doors; the **four colored archwood logs** (red, blue, green and purple, plus stripped versions) and archwood leaves; stone brick, andesite, cobblestone and deepslate tile foundations; Domum Ornamentum panels, shingles and paper walls; sconces, magelight torches, lanterns, arcane pedestals, sourcestone, spell turrets and bookshelves; and a few Biomes O' Plenty blocks.
  - **Crafter recipes** (`data/archwoodcollective/crafterrecipes/`), gated behind its research `archwoodcollective:arsnouveau/arscraftingrecipes`:
    - The Arcanist, Battlemage and Sorcerer armor sets, at the Fletcher (level 3).
    - Relays, turrets, the wand, spell bow and crossbow, enchanter's tools, flasks, jars and Wilden processing, at the Fletcher, Mechanic, Blacksmith, Crusher, Glassblower and others.
  - **An "Ars Nouveau" research branch** (`archwoodcollective:arsnouveau`) with Ars Crafting Recipes, Ars Wilden Processing and Advanced Ars Wilden Processing.
  - **Citizen names** (`archwood_mages`) and MineColonies item and block tags.
- **Style packs can't be merged.** Structurize stores packs in a map keyed by pack name (`StructurePacks.discoverPackAtPath` → `Map.put`), so a second pack with the same name *replaces* the first instead of adding to it. Our huts therefore go in our own pack, which sits next to Archwood Collective in the build tool.
- **Archwood blueprints as a basis (user decision, 2026-11-23):** the user chose to set Archwood's All Rights Reserved license aside for this project. Archwood blueprints may be used as inspiration and as a basis for ours. In practice, our blueprints are generated by scripts in `tools/` that follow Archwood's layouts and block palette.

## Project: `mods/ArsKingdom`
- **Setup:** copy ArsReSources' setup: ModDevGradle 2.0.148, the Gradle wrapper, the `generateModMetadata` template task, the `gameTestServer` run, `.gitignore` and the `tools/` style.
- **Names:** group `fun.dungeon.debauchery`, package `fun.dungeon.debauchery.arskingdom`, archive `ars_kingdom-1.21.1`.
- **Repositories:**
  - `https://ldtteam.jfrog.io/ldtteam/modding/`, limited to the `com.ldtteam` group.
  - `https://cursemaven.com`, limited to the `curse.maven` group, for Ars Deco.
- **Dependencies:** all non-transitive, and matching the jars installed in MagicMod.
  - `com.ldtteam:minecolonies:1.1.1420-1.21.1`
  - `structurize:1.0.840-1.21.1`
  - `blockui:1.0.212-1.21.1-snapshot`
  - `domum-ornamentum:1.0.237-snapshot`. Try classifier `main` if it doesn't resolve.
  - `localRuntime multipiston:1.2.58-1.21.1`
  - **Ars Deco 5.0.0, now required.**
    - Use `implementation "curse.maven:ars-deco-1557102:8162375"` (the 1.21.1-5.0.0 file; verified in Chunk 0).
    - Fallback: commit the jar to `libs/` and add it as `compileOnly files(...)` plus `localRuntime`, the way ArsReSources already loads Ars Deco from `libs/`.
  - Ars Nouveau, GeckoLib and Curios exactly as in ArsReSources.
  - **Archwood Colonies 1.04, required:** `localRuntime "curse.maven:archwood-colonies-1628280:9232961"`. It has no code, so we never compile against it. It is only needed at runtime so dev clients show its pack and recipes.
  - `localRuntime` Biomes O' Plenty and TerraBlender, matching MagicMod's jars. Without them Structurize disables the Archwood pack, because the pack lists `biomesoplenty` as required.
- **`neoforge.mods.toml`:** required dependencies, all with ordering `AFTER`:
  - `ars_nouveau` `[5.13,)`
  - **`ars_deco` `[5.0,)`**
  - `minecolonies` `[1.1.1400,)`
  - `structurize`
  - **`archwoodcolonies` `[1.04,)`**
- **Mixins:** `ars_kingdom.mixins.json`. Only two, both into Ars Nouveau; none into MineColonies or Ars Deco.
- **One class talks to Ars Deco:** all Ars Deco calls go through `compat/ArsDecoBridge`. It wraps `DyeableArsBlocks.target`, `DyeBlockColorApplier.apply`/`clear`, the color reads and `DyeParticleColors.particleColor`. If an Ars Deco update moves things around, only this file changes.

## Building style: Archwood Collective
**Rule:** for every hut that Archwood Colonies' **Archwood Collective** pack provides, we use its blueprint; we never ship our own version of a hut it covers. Every hut this mod adds gets blueprints that look like they belong in Archwood Collective.

**Using the pack:**
- `archwoodcolonies` is a required dependency (see above), so the pack is always present.
- The player picks Archwood Collective in the build tool for the town hall and all standard huts. Our huts sit in our own pack, **"Ars Kingdom (Archwood Collective)"**, because Structurize can't merge packs. Its `desc` tells players to use Archwood Collective for everything else.
- Anything else Archwood Colonies provides is used rather than duplicated:
  - Its crafter recipes for Ars gear (see M3 and M3b).
  - Its "Ars Nouveau" research branch (see M4).
- **Colony dye works on Archwood buildings too.** Their sconces, pedestals, turrets, sourcestone and archwood decor are Ars Deco targets, so M1 dyes them in the colony color when a builder finishes them. That needs no extra code.

**Style guide for our blueprints** (taken from Archwood Collective's block palette; all native blocks, with no tinting):
- **Frame and walls:** archwood planks, stairs, slabs and fences, with colored archwood logs (bark on) as posts and beams.
- **Never use stripped archwood logs** (user requirement): the final pack adds a mod that makes archwood logs glow, and stripping a log removes the glow.
- **Plot size:** every level of a hut shares one plot size, so a hut's plot must leave room for its higher levels to grow. Archwood's town hall does this: all five levels are 35×27×36, and level 1 uses part of the plot. The Source Sanctum is **29×23×29**, a step below the town hall, and its level 1 uses the middle.
- **Foundations:** stone bricks, polished andesite, cobblestone and deepslate tiles, with cobblestone and andesite walls.
- **Roofs and detail:** Domum Ornamentum shingles, panels and paper walls; archwood and fancy doors; archwood trapdoors and glass panes.
- **Lighting:** sconces, magelight torches and lanterns. Bookshelves, archwood chests and arcane pedestals for interiors.
- **Planting:** archwood leaves and a little greenery (glow lichen, cave vines), as the pack does.
- **Category folders and icons:** the same as Archwood's. The Mage Towers go in `military/`; the Source Sanctum, Imbuement Hall, Artificer's Hall and Arcanist Workshop go in `mystic/`. Icons are drawn in the same style as Archwood's category icons.
- **Footprints and heights** are similar to the matching Archwood hut. For example, a Mage Tower is close to Archwood's `guardtower` and `barrackstower` in size, and the halls are close to its `enchanter` and `alchemist`.
- **School color for Mage Towers:** each tower uses the **colored archwood log of its school**: `red_archwood_log` for Red, `blue_archwood_log` for Blue, `green_archwood_log` for Green and `purple_archwood_log` for Purple, plus their leaf variants (never the stripped logs). Archwood Collective already uses all four, so the towers fit in. The M1 zone dye then dyes the Ars Deco targets inside the tower in the school's `DyeColor`.
- **Use only blocks from mods the pack depends on:** MineColonies, Ars Nouveau, Ars Deco, Domum Ornamentum and vanilla. Biomes O' Plenty blocks are allowed but avoided, so our pack's `mods` list stays `["minecolonies","ars_nouveau","ars_deco","archwoodcolonies"]`.
- **Scanning:** build each blueprint in a dev client that has Archwood Colonies loaded, with an Archwood building of the same category placed next to it as a visual reference. Scan only our own build.

### Package layout
```
arskingdom/ArsKingdom.java               @Mod, DeferredRegisters, MC-bus subscriptions in common setup
config/AKConfig                          SERVER (rule defaults, team-color→dye map, dark purple=undyed, sweep budget, raid chance, skip_archwood_duplicates)
compat/ArsDecoBridge                     the ONLY class that touches lambdamagus.ars_deco.* (also registers our own targets, e.g. the Heart, by reflection)
compat/ArsLightBridge                    reads/sets the native ParticleColor of SconceTile/MagelightTorchTile/LightTile
colony/dye/AutoLitData                   SavedData per dimension: pos → dye whose light color WE applied (ownership record)
colony/ColonyLookup                      claim-data lookup + per-tick chunk memo
colony/ColonyDye                         team color → DyeColor; zone color (mage tower bounds → school dye, else colony dye)
colony/ColonyRules                       reads Sanctum SettingsModule, config fallback
colony/dye/ColonyDyer                    decides + applies/clears Ars Deco dye on one position (pure decision in DyeDecider)
colony/dye/DyeSweepQueue                 chunk-incremental sweeps with a per-tick budget
colony/dye/AutoDyedData                  SavedData per dimension: pos → dye WE applied (ownership record)
colony/dye/ColonyDyeEvents               place/break/drops/chunk-load/colony-event hooks
data/ArsKingdomSavedData                 per (dim, colonyId) state (sweep version, raid nights, colony source store: amount + heartPos)
source/ ColonySourceStore SourceQueue SourceDraw SourceStatus   colony-wide source store and its FIFO queue (M3a)
heart/ HeartBlock HeartTile HeartEvents  Heart of the Kingdom: colony-backed source jar, placement/break rules (M3a)
client/HeartModel                        GeckoLib model for the Heart (model + animation only; texture left to Ars Deco's dye mixin)
building/modules/SourceStoreModule       Sanctum tab: amount, capacity, rates, queue (M3a)
registry/ AKBlocks AKItems AKBlockEntities AKJobs AKGuardTypes AKBuildings AKModules AKEquipmentTypes AKColonyEvents AKCreativeTab
hut/AKBlockHut, AKTileEntityColonyBuilding, blocks/BlockHutMageTower (one class, 4 instances), BlockHut{ArcanistWorkshop,SourceSanctum,ImbuementHall,ArtificerHall}
building/ BuildingMageTower (school-parameterized), Building{ArcanistWorkshop,SourceSanctum,ImbuementHall,ArtificerHall}
building/modules/ ArsMachineModule, ImbuerCustomModule, ArtificerCustomModule
crafting/ ArsRecipeImporter (Ars imbuement/apparatus recipes → MineColonies CustomRecipes)
battlemage/ MageSchool (enum RED/BLUE/GREEN/PURPLE: DyeColor, glyphs, skills, ids), SchoolSpells, BattlemageGear
job/ JobBattlemage (abstract) + JobBattlemage{Red,Blue,Green,Purple}, JobArcanist, JobSourceKeeper, JobImbuer, JobArtificer
ai/ EntityAIBattlemage BattlemageCombatAI EntityAIWorkArcanist EntityAIWorkSourceKeeper EntityAIWorkImbuer EntityAIWorkArtificer
raid/ WildenRaidEvent WildenRaidScheduler WildenRaidEntityTracker
research/ AKResearchEffects ManaBonusHandler
mixin/ EntityFollowProjectileMixin RitualBrazierTileMixin
gametest/
```

## Milestones (each one can be tested in game on its own)

### M0: skeleton
Set up the build with the dependencies above (including Ars Deco) and a trivial gametest.

**Done when:**
- `./gradlew build` and `runGameTestServer` pass.
- `runClient` starts with MineColonies, Ars Nouveau and Ars Deco loaded.

### M1: colony dye (Ars Deco)
**Goal:** every block Ars Deco can dye that sits inside a colony's claimed chunks is dyed in the colony color, exactly as if a player had used Ars Deco on it. Rendering, the dyed textures and relay/sourcelink particle colors are all handled by Ars Deco itself. We only decide **which** blocks get dyed and **when**.

**Colony color.** `ColonyDye.colonyDye(colony)` maps the team color `ChatFormatting` to a `DyeColor`. The mapping is configurable. **DARK_PURPLE means "undyed"** by default: Ars blocks keep their native purple look, and every other team color, WHITE included, applies a real dye.

| Team color | Dye |
|---|---|
| BLACK | BLACK |
| DARK_BLUE | BLUE |
| DARK_GREEN | GREEN |
| DARK_AQUA | CYAN |
| DARK_RED | RED |
| DARK_PURPLE | undyed (native Ars purple) |
| GOLD | ORANGE |
| GRAY | LIGHT_GRAY |
| DARK_GRAY | GRAY |
| BLUE | LIGHT_BLUE |
| GREEN | LIME |
| AQUA | LIGHT_BLUE |
| RED | PINK |
| LIGHT_PURPLE | MAGENTA |
| YELLOW | YELLOW |
| WHITE | WHITE |

The pairs are open to tuning: RED→PINK avoids two team colors both becoming RED.

**Zone color.** `ColonyDye.zoneDye(level, pos)`:
- Inside the bounds of a Mage Tower (`building.getCorners()`), the color is the **tower's school dye**.
- Anywhere else in the colony, it is the colony dye.

This keeps each school's tower in its own color, even though colony sweeps would otherwise recolor it.

**Colored buildings (extensible).** Mage Towers are the first entry of `colony/BuildingColors`, a list of building types with a color of their own. Each entry is an id plus `IBuilding → Optional<DyeColor>`, and gets its own toggle in the Source Sanctum's rules tab (setting key `ars_kingdom:building_color/<id>`; the server config's `building_colors` lists the types that start on, default `ars_kingdom:mage_towers`). `zoneDye` uses the color of the smallest switched-on colored building containing the position, else the colony dye; whether a block is dyed at all still follows `dye_machines` / `dye_decor` / `dye_lights`. To add a building type later: `BuildingColors.register(id, building -> color)` during mod construction, plus lang for its label and tooltip.

**Ownership: who chose the color.** `AutoDyedData` records `pos → dye` for every block **we** dyed. `DyeDecider` (pure and gametested) decides what to do with each target block:
- **Undyed:** apply the zone dye and record it.
- **Dyed by us** (the current color equals our record): if the zone dye changed, re-apply it; otherwise leave it.
- **Dyed by a player** (dyed but not recorded, or the color differs from our record): leave it and drop any stale record. The exception is `override_custom_colors`, which repaints these too.
- **The position left the colony**, or the colony was deleted, and `undye_on_leave` is on: `clear` the dye and drop the record.

**When we dye** (`ColonyDyeEvents`):
1. **Placing a block:** `BlockEvent.EntityPlaceEvent` at LOW priority, which runs after Ars Deco's own placement handling. An item a player dyed before placing it counts as player-dyed.
2. **Builders finishing:** MineColonies builders place blocks through Structurize, which does not fire place events. So on `BuildingConstructionModEvent` (build, upgrade or repair finished), we queue a sweep of that building's bounds.
3. **Colony color change** (`ColonyTeamColorChangedModEvent`): bump the colony's `dyeVersion` and queue a sweep of all its claimed chunks.
4. **Chunk load:** if the chunk is inside a colony and its stored `dyeVersion` is older than the colony's, queue it. Tower blueprints may carry their own Ars Deco colors (stored on the block entity); the sweep treats those as player choices.
5. **New claims** (`BuildingAddedModEvent`): queue the newly claimed chunks.
6. **Colony deleted** (`ColonyDeletedModEvent`): if `undye_on_leave` is on, clear every recorded position. Otherwise just drop the records.
7. **Breaking a block:** `BlockDropsEvent` at LOWEST priority. If the position is in `AutoDyedData`, remove `BASE_COLOR` from the drop and drop the record. That way the colony's color doesn't follow the item out of the colony; player-chosen dyes still do, as in normal Ars Deco.
8. **Backstop:** a slow periodic sweep of loaded colony chunks every N minutes (configurable) catches anything missed.

**`DyeSweepQueue`:** processes a few chunks per server tick (the budget is configurable).
- For each chunk it checks the chunk's block entities against the Ars Deco targets.
- It only scans a chunk section for non-block-entity targets (sourcestone, archwood) when `LevelChunkSection.maybeHas(state -> ArsDecoBridge.isTarget(state.getBlock()))` says the section might contain one.

**Rule toggles** (on the Source Sanctum's settings tab, see M3; config defaults apply until a Sanctum exists):
- `dye_machines`: functional Ars blocks such as jars, relays, sourcelinks, braziers, turrets and apparatus. Default on.
- `dye_decor`: sourcestone, archwood, sconces and grates. Default on.
- `override_custom_colors`: repaint blocks players dyed. Default off.
- `undye_on_leave`: undo our dye when a block leaves the colony or the colony is deleted. Default on.
- `recolor_transfer_particles`: see M1b. Default on.
- `recolor_rituals`: see M1c. Default on.
- `dye_lights`: see M1d. Recolors magelight torches, sconce flames and mage lights. Default on.
- `wilden_raids`: see M5. Default on.

**M1b: the gap in transfer particles.** Ars Deco recolors relay and sourcelink particles, but not jar-to-machine transfers, which hardcode 255,25,180.
- `EntityFollowProjectileMixin` wraps the static 6-arg `EntityFollowProjectile.spawn` on the server. It uses `@WrapMethod`, or a HEAD cancel with a re-entry guard.
- If the incoming color is the default and the block at `from` is Ars Deco-dyed, it calls the original with `DyeParticleColors.particleColor(dye)`. That is the same color Ars Deco gives dyed relays.
- This covers jars feeding the apparatus, imbuement chamber and similar machines, and the battlemage's own mana refill.

**M1c: the gap in ritual particles.** `RitualBrazierTileMixin` uses `@WrapOperation` on both `makeParticle` calls in `RitualBrazierTile.tick()`, client side. If the brazier is Ars Deco-dyed (its block-entity `ars_deco_color`, synced through the block-entity update packet), it uses that dye's particle color for both the center and outer particles.

**M1d: light colors (magelights, sconce flames, mage lights).** These blocks keep a native Ars light color, so the colony dye sets that color instead of a texture.
- **Which blocks:** `magelight_torch` and every sconce (`SconceTile`/`MagelightTorchTile`), plus `light_block` (`LightTile`). `temporary_light_block` is skipped, since it expires on its own.
- **The color:** the zone dye's `DyeParticleColors.particleColor(dye)`, the same color Ars Deco gives dyed relays, so lights match the dyed blocks around them. It is written with the tile's own `setColor`, which syncs to clients.
- **Ownership:** this follows the same rules as block dye. `AutoLitData` records `pos → dye` for every light we recolored, and `DyeDecider` makes the decision.
  - "Undyed" means the flame the light **draws** is still Ars's default purple (`defaultParticleColor()`), so we may color it. This is judged by the timeline's particle-type color, not the tile's `color` field. **Found after Chunk 5:** Archwood Collective's blueprints save `color` as white while the flame draws the default, so judging by `color` left every Archwood light alone.
  - "Ours" means its color equals the particle color of the dye we recorded.
  - Any other color is a player's choice, such as a light lit or placed with a colored spell, and is left alone unless `override_custom_colors` is on.
- **Undyeing:** on leave, colony deletion or `dye_lights` turned off, our lights are reset to `defaultParticleColor()`, if `undye_on_leave` is on.
- **Unlit sconces:** only the stored color changes. We never light or unlight anything, so an unlit sconce shows the colony color once a player lights it.
- **Drops:** the light color lives in the block entity, not the item, so drops need no handling.
- **Triggers:** the same as block dye. On placement, the magelight torch is placed as a block. All sweeps include these tiles, which are found in the block-entity scan.
- **Found in Chunk 4:** the flame is drawn by the tile's particle emitter from its saved `LightTimeline`, and the `color` field is only a copy. Every light saves a timeline, and the timeline has two colors: a top-level color property and the particle type's own sub-color, which is what `colorProp()` returns. `ArsLightBridge.setColor` writes `color`, drops `timeline`, and reloads the tile, so Ars rebuilds the timeline from the color. It then also sets the particle type's color, and calls the tile's `setColor`, which syncs to clients. The client rebuilds its emitter from the synced data.

**Removed from the earlier draft:** the jar-liquid tint, the grey textures, `ClientColonyColorCache`, and the colony-color particle lookup. Ars Deco's own dyed textures replace all of them. If Ars Deco's dyed jar texture doesn't recolor the liquid itself, we accept that; there is no tinting.

### Shared hut infrastructure (needed by M2 and M3)
Follow Trade Post's `MCTPBaseBlockHut` and `ModBuildingsInitializer`.
- **`AKBlockHut`:**
  - overrides `getRegistryName()` to return `ars_kingdom:<hutName>`;
  - overrides `newBlockEntity`, which uses `AKBlockEntities.BUILDING` and sets `registryName`;
  - overrides `onBlockPlacedByBuildTool`.
- **Registration:**
  - Buildings: `CommonMinecoloniesAPIImpl.BUILDINGS` with `BuildingEntry.Builder`.
  - Jobs: `CommonMinecoloniesAPIImpl.JOBS` with `JobEntry.Builder`. Check whether 1420 still needs `ModJobs.jobs.add`.
- **Translations:** `com.ars_kingdom.building.<path>` and `com.ars_kingdom.job.<path>`.
- **Hut block look:** no new or repainted textures.
  - Each Mage Tower hut block model points at Ars Deco's existing texture for its school, e.g. `ars_deco:block/<sourcestone key>/red.png`, along with Ars Nouveau's own textures.
  - The Workshop and Sanctum huts use plain Ars Nouveau textures.
- **Blueprints** (you scan these in game). **All of them follow the Archwood Collective style guide above.**
  - They ship at `blueprints/ars_kingdom/arskingdom/{military,mystic}/<name><N>.blueprint`. The `pack.json` has `name: "Ars Kingdom (Archwood Collective)"`, `pack-format: "1"` and `mods: ["minecolonies","ars_nouveau","ars_deco","archwoodcolonies"]`, plus a pack icon and category icons in Archwood's style.
  - **Mage Towers:** four sets in `military/`, `magetower<school>1..3`, for **12 blueprints**. Each is anchored on its school's hut block.
    - Build them in the Archwood Collective style, with the school's colored archwood logs as the accent color, plus Ars Deco targets such as sconces, pedestals, sourcestone and jars.
    - **Redesign (2026-11-25):** one round design for every school, differing only in the school's color. Level 1 is an 11-block-wide circular tower with two storeys 8 blocks tall: school archwood log frame, sourcestone large brick foundation, archwood plank walls. Ground floor, entering by the door: the hut on the left wall, a ladder straight across from the door, and on the right a source jar, a scribe's table and an arcane pedestal. Upper floor: the battlemage's bed in the school color. Levels 2–3 and the other schools are built up from this design next.
    - The M1 zone rule re-applies the school dye inside the tower's bounds after each build or upgrade. So Ars Deco colors on blocks without a block entity, which a blueprint doesn't store, still come out right.
  - Other huts start with `getMaxBuildingLevel() = 1`. Raise it only when the next-level blueprints exist.
  - To make each blueprint: either generate it with a script in `tools/` (as `tools/gen_sanctum_blueprint.py` does for the Sanctum, modelled on Archwood's buildings), or build it in game around the hut block, scan it with the Structurize scan tool, and copy the file into resources.
  - **Never ship a blueprint for a hut that Archwood Collective already covers.**

### M2: Mage Towers and the four battlemage schools
**The school is chosen at build time.** There are four separate hut blocks and `BuildingEntry`s, one per school. Each is its own hut in the build tool, has its own blueprints, and hires only its own school. A tower's school never changes.

**`MageSchool` enum:** the single source of truth for each school. It holds the school's id, its **`DyeColor`**, its glyphs, its skills, and its registry ids.

| School | Hut / guard type id | DyeColor | Spell (MethodProjectile + …) | Role |
|---|---|---|---|---|
| Red | `magetowerred` / `battlemage_red` | RED | EffectIgnite + EffectHarm | fire damage over time |
| Blue | `magetowerblue` / `battlemage_blue` | BLUE | EffectFreeze + EffectHarm (Snare costs 100 mana alone) | slows enemies |
| Green | `magetowergreen` / `battlemage_green` | GREEN | EffectKnockback + EffectHarm; EffectCrush (tier 2) added from tower level 2 | earth damage, crowd control |
| Purple | `magetowerpurple` / `battlemage_purple` | PURPLE | EffectHarm + Amplify | highest raw arcane damage |

The glyphs are a starting point to tune.

**One school, one color.** The school's `DyeColor` is applied to everything:

| Thing | How it gets the color |
|---|---|
| **Hut block** | Its model uses Ars Deco's existing `<school color>` texture. |
| **Tower build** | Built in the Archwood Collective style with the school's colored archwood logs (red, blue, green or purple). The Ars Deco targets inside are dyed with the school dye, which the M1 zone rule keeps in place. |
| **Robes** (Arcanist armor) | `BASE_COLOR` is set to the school dye when the armor is equipped. Ars renders its own `arcanists_armor_<color>` texture. |
| **Spellbook** | `BASE_COLOR` is set to the school dye when the book is equipped. Ars renders its own `spellbook_<color>` texture. |
| **Spells** | Every particle slot in the cached `Spell`'s timeline is set to the school dye's particle color (`DyeParticleColors.particleColor(dye)`). That is the same color mapping Ars Deco uses, so spells match dyed blocks. |
| **Mana refill particles** | Taken from the dyed jar's color (M1b). These are source transfers, not spells. |

**Tiers = tower building levels 1–3.** `getMaxBuildingLevel()` returns 3, and each level has its own blueprint.

| Tower level | Spellbook allowed (max) | Arcanist armor tier allowed (max) | Spell tier |
|---|---|---|---|
| 1 | Novice | tier 1 | 1 |
| 2 | Apprentice | tier 2 | 2 |
| 3 | Archmage | tier 3 | 3 |

**Equipment types** (`AKEquipmentTypes`; a `DeferredRegister` on `CommonMinecoloniesAPIImpl.EQUIPMENT_TYPES`):
- `ars_kingdom:spellbook`
  - Matches: `stack.getItem() instanceof SpellBook`, excluding the creative book. Accepted items come from the tag `#ars_kingdom:battlemage/spellbooks`.
  - Level: `SpellTier` 1..3.
- `ars_kingdom:arcanist_hood`, `arcanist_robes`, `arcanist_leggings`, `arcanist_boots`
  - Matches: the item tag `#ars_kingdom:battlemage/<slot>`, which by default contains the Arcanist piece. Pack makers can add the Sorcerer or Battlemage sets to the tag.
  - Level: `PerkUtil.getPerkHolder(stack).getTier() + 1`, which is 1..3.
- `BuildingMageTower.getMaxEquipmentLevel()` is overridden to return exactly the building level. The default returns MAX at the building's max level, which would allow anything.
- Every request is `Tool(type, 1, buildingLevel)`. Gear above the tower's tier is never requested or accepted. Upgrading the tower raises the cap, and the battlemage then picks up better gear from the hut or asks for it.

**"Not allowed to work" gating** (`EntityAIBattlemage` constructor and `prepare`):
- **Clear the default guard gear:** empty the inherited `itemsNeeded`, which holds the default leather-to-diamond `GuardGear`, so no vanilla armor is ever requested. Also empty the default `toolsNeeded`.
- **Add our five types to `toolsNeeded`:** `spellbook` plus the four armor types. `AbstractEntityAIFight.prepare()` checks each with `checkForToolOrWeapon`. If anything is missing, the citizen:
  - stays blocked (`JobStatus.STUCK`), so it does not patrol or fight;
  - creates a `Tool` request, which shows the normal "I need …" request interaction and lets couriers or players deliver it.
- **Show a clear status:** while blocked, also show our own BLOCKING `StandardInteraction` with the text "I'm not allowed to work without a spellbook and a full set of Arcanist armor (tier ≤ N)". Show a custom `VisibleCitizenStatus` too, `ars_kingdom:unequipped`, whose icon reuses an Ars Nouveau texture.
- **Equip:** once everything is present, put the four armor pieces into the armor slots with `InventoryCitizen.transferArmorToSlot`, and the book into the main hand with `setItemSlot(MAINHAND)`.
  - `BattlemageGear.applySchoolColor(stack, school)` sets `BASE_COLOR` at that moment. That is the "hut color applied when equipped" rule. The color stays on the item afterwards, as with any dye.
- **Re-check every cycle in `prepare`:** if a piece is removed, the work stops again.

**The rest of M2:**
- **Guard types:** registered under the path `battlemage_<school>`. Skills are Mana and Focus, the sound is `druid`, and the job entry is the school's job.
- **Jobs:** `JobBattlemage extends AbstractJobGuard` is abstract and has `getSchool()`. There are four one-line subclasses, because `GuardType.setClazz` needs a distinct class for each type.
  - The model is `ModModelTypes.DRUID_ID`; the Arcanist armor renders over it.
  - They store `storedMana` in their saved data.
- **`EntityAIBattlemage extends AbstractEntityAIGuard`** (modeled on `EntityAIDruid`):
  - At the hut it refills mana. Chunk 8 used `SourceUtil.takeSourceMultipleWithParticles` from the tower's jars. From Chunk 11b the refill comes from the colony store at the tower's hut block, without queuing and ahead of the crafting queue (M3a).
  - The mana cap scales with the book tier and with research.
- **`BattlemageCombatAI extends AttackMoveAI<EntityCitizen>`:**
  - It casts `SchoolSpells.get(school, bookTier)`, a cached `Spell` per school and tier. Tier 1 is the base spell; tiers 2 and 3 add Amplify, AOE or Extend Time. Only glyphs valid for that book tier are used.
  - Spells are fired through `SpellContext(level, spell, citizen, LivingCaster.from(citizen))`, a silent `SpellResolver` and `EntityProjectileSpell`.
  - Targeting uses `AbstractEntityAIGuard.isAttackableTarget`.
  - Fallback: an "emulated bolt" (Ars particles in the school color plus `indirectMagic` damage plus the school's effect).
- **`BuildingMageTower extends AbstractBuildingGuards`:** one class that takes the school.
  - The schematic is `magetower<school>`, max level 3.
  - The module key is `ars_kingdom_battlemage_<school>_work`.
  - Modules:
    - `GuardBuildingModule(<school guard type>, true, b -> level)`
    - `GUARD_ENTITY_LIST`
    - `GUARD_SETTINGS`
    - `MIN_STOCK`
    - `BED`
    - `STATS_MODULE`
    - No `GUARD_TOOL`: our equipment types replace it.

    The view is `AbstractBuildingGuards.View`.
- **Hardcoded guard checks:** the `instanceof JobKnight/JobRanger` checks in `EntityCitizen` don't apply to us, the same as for the Druid. No mixin.

### M3: Source economy
- **Arcanist Workshop** (job `arcanist`, a crafter):
  - `AbstractJobCrafter` with `AbstractEntityAICrafting`.
  - It pays each output's source cost, from `data/ars_kingdom/arcanist_source_costs/*.json`. Chunk 11 paid from the jars near the hut. From Chunk 11b it draws from the colony store through the FIFO queue (M3a), showing "needs source" while it waits and a blocked message once the wait gets long.
  - Modules: `WorkerBuildingModule(ARCANIST, Mana, Focus, false, b->1)`, `ArcanistCustomModule` (crafter key `arcanist_custom`), `CRAFT_TASK_VIEW`, `MIN_STOCK` and `STATS_MODULE`.
  - Recipes live in `data/ars_kingdom/crafterrecipes/arcanist/*.json`.
  - **No duplicates of Archwood Colonies recipes.** Archwood already lets the Fletcher (level 3, after its "Ars Crafting Recipes" research) craft the Arcanist, Battlemage and Sorcerer armor, so the battlemages' armor comes from there. Its Fletcher, Mechanic, Blacksmith and other crafters also cover relays, turrets, wands and more.
    - The Arcanist only crafts Ars items that no Archwood recipe covers, starting with the **spellbooks**.
    - `tools/check_archwood_overlap.py` lists every output in Archwood's `crafterrecipes` and fails the build if one of our Arcanist recipes makes the same item.
  - **Ars Deco:** spellbooks the Arcanist crafts, and armor from Archwood's Fletcher, come out undyed. The school color is applied only when a battlemage equips them.
- **Source Sanctum** (job `sourcekeeper`; this is also the rules hut):
  - The keeper turns fuel into source. Chunk 6 put it into the jars inside the building. From Chunk 11b it burns fuel **and food** into the colony's Heart of the Kingdom (M3a).
  - Max level is 5. Capacity and generation grow with level, population and research (M3a).
  - It carries the `ars_kingdom_rules` `SettingsModule` with the M1 toggles, and the `ars_kingdom_source_store` tab (M3a).
  - **Ars Deco:** the Heart (an Ars Deco target through `ArsDecoBridge`) and the Sanctum's jars are colony-dyed through M1. Transfer particles follow the dye through M1b.
  - **Superseded by M3a (2026-11-27):** the colony source store replaces the old stretch goal, a colony reservoir through `SourceManager.INSTANCE.addInterface`, and the keeper topping up the halls' jars. Every hut now draws from one colony-wide store, held by the Heart of the Kingdom.

### M3a: Colony source store and the Heart of the Kingdom
**User design request (2026-11-27).** Source used to sit in each hut's own jars:
- the keeper filled the Sanctum's jars;
- the Arcanist paid from the workshop's jars;
- battlemages refilled from their tower's jars;
- the halls would have been topped up by the keeper.

Nothing connected those jars. Now the colony has **one source value** that every hut draws from. It is held by a single new block, the **Heart of the Kingdom**.
- **Crafting huts** wait for source in a FIFO queue.
- **Battlemage refills** don't queue.
- **The Sanctum keeper** makes the source from fuel and food.
- **Capacity and generation** grow with Sanctum level (1–5), the colony's population and University research.

**User decisions (2026-11-27):**
- **Breaking the Heart:** a Heart broken inside a colony leaves its source **with the colony** (in saved data) and drops empty. A newly placed Heart reconnects to that source.
- **Placement:** inside a colony, the Heart can only be placed **inside the Source Sanctum's bounds**, and there is **one per colony**. Any other placement inside a colony is refused with a message. Outside any colony it is a normal 10,000-source jar.
- **Capacity:** each citizen adds capacity on top of the Sanctum's baseline. How much each citizen adds goes up with Sanctum level.
- **Look:** heart-shaped, floating and spinning like a source relay, with a heart-shaped core inside. It is dyed as an Ars Deco target.
- **Battlemages:** their **whole mana refill**, which pays for both spells and armor repair, comes from the colony store at the tower's hut block. It **is not queued**, and **battlemages come first**: they take whatever is there, even while a crafter is waiting.

**The store (single source of truth).**
- `ArsKingdomSavedData` (already kept per dimension and per colony) gains, for each colony:
  - `source`, an int;
  - `heartPos`, a BlockPos or none.

  The value lives in saved data, not in the block entity, so huts can draw from it even while the Heart's chunk is unloaded.
- **Capacity is computed, not stored:** `(baseCapacity(level) + citizens × perCitizen(level)) × (1 + research capacity bonus)`.
  - `citizens` is `colony.getCitizenManager().getCurrentCitizenCount()`. Visitors don't count.
  - The citizen share comes **on top of** the Sanctum's baseline, and each citizen's share grows with Sanctum level (table below).
  - Capacity is read live; caching it for one tick is fine.
  - A lower capacity (Sanctum downgraded or removed, citizens dead or gone) never deletes source. The store just stops accepting more until it drops below the new capacity.
- **Colony deleted:** `ColonyDeletedModEvent` drops the colony's entry.
- **Code:** `source/ColonySourceStore`, a facade over the saved data with `amount`, `capacity`, `add`, `tryTake` and `heart`. Gametests call it directly.

**Sanctum level tables.** All values live in the config; these are starting values to tune.

| Sanctum level | Base capacity | Per citizen | With 50 citizens | Generation multiplier |
|---|---|---|---|---|
| 0 (no Sanctum) | 10,000 | 0 | 10,000 | — |
| 1 | 25,000 | 500 | 50,000 | ×1.0 |
| 2 | 100,000 | 1,500 | 175,000 | ×1.5 |
| 3 | 500,000 | 5,000 | 750,000 | ×2.0 |
| 4 | 2,500,000 | 20,000 | 3,500,000 | ×3.0 |
| 5 | 25,000,000 | 100,000 | 30,000,000 ("massive") | ×5.0 |

- The generation multiplier replaces Chunk 6's `× level`.
- Capacity stays an `int`, because Ars's `ISourceTile` is int-based. It is capped at `Integer.MAX_VALUE`.
- The Sanctum's max level becomes 5. Until the blueprints for levels 2–5 exist, `getMaxBuildingLevel()` returns `BLUEPRINT_LEVELS`, as `BuildingMageTower` does.

**Making source (the keeper).**
- **What it burns:** any **fuel** (`SourceKeeping.isFuel`, worth `burnTime / 12`) or any **food**. Food is worth what Ars's Mycelial Sourcelink gives for it: `11 × nutrition + 60 × saturation`.
- **Sourceberry foods are worth ×3.** They are the item tag `#ars_kingdom:sanctum/sourceberry_foods`, which by default holds `#ars_nouveau:magic_food` (source berry pie and roll) and `ars_nouveau:sourceberry_bush`.
- **Per item:** `base × level multiplier × (1 + Mana/50) × (1 + research efficiency) × keeper_efficiency`.
- **Loop:**
  1. Take fuel or food from the Sanctum.
  2. Walk to the Heart.
  3. Add one item's worth per action.

  The pacing is unchanged: Focus shortens the pause, and each item gives 0.5 XP. Particles fly into the Heart in its dye color.
- **When it stops:**
  - The store is full: it idles.
  - There is no Heart: a BLOCKING interaction says "This Sanctum needs a Heart of the Kingdom".
  - There is nothing to burn: it requests `Burnable(16)` as now. Players can stock sourceberry pies through `MIN_STOCK`.
- The Sanctum's blueprint jars become decoration; the keeper no longer fills them.

**The Heart of the Kingdom** (block and item `ars_kingdom:heart_of_the_kingdom`).
- **Classes:** `HeartBlock extends SourceJar`, and `HeartTile extends SourceJarTile implements GeoBlockEntity`.
- **Storage:** `createDefaultStorage()` returns a `SourceStorage` subclass.
  - **Bound** (its position is the colony's `heartPos`): every get, set, receive and extract goes to `ColonySourceStore`, using the colony's capacity.
  - **Unbound:** a plain `SourceStorage(10000, 10000)`, so it is exactly a normal jar.
  - Ars relays, sourcelinks and machines treat a bound Heart as a jar too. Players can feed it with normal Ars logistics, and Ars blocks next to it can draw from it without queuing, just as battlemages do.
- **Client display:**
  - The jar's `fill` blockstate isn't drawn, so `updateBlock()` doesn't compute Ars's `source / 1000` fill.
  - `getTooltip` shows the amount and the capacity.
  - The client gets the value from the block-entity update tag. A store change re-sends it for a loaded Heart, at most once per second.
- **Placement** (`BlockEvent.EntityPlaceEvent`, colony from `ColonyLookup`):
  - **Outside a colony:** placed unbound.
  - **Inside a colony:** allowed only within a Source Sanctum's corners, and only if the colony has no live Heart. The Heart then registers as `heartPos`, and any source the item carries is added, up to capacity.
  - **Anything else:** placement is cancelled with a chat message.
- **Breaking:** clears `heartPos`. The source stays in the colony, and the drop's source data is cleared, so it drops empty.
- **Recipe:** Enchanting Apparatus, `data/ars_kingdom/recipe/heart_of_the_kingdom.json`, type `ars_nouveau:enchanting_apparatus` (copy the format from Ars's generated `jar_of_light.json`).
  - Reagent: `ars_nouveau:source_jar`.
  - Pedestals: one of each of the 7 Ars essences (abjuration, air, conjuration, earth, fire, manipulation, water).
  - Source: 5,000.
  - The Artificer's Hall importer (M3b) picks this recipe up too, which is fine.
- **Look:** a floating, spinning heart like a source relay: a heart-shaped outer frame turning around a smaller heart-shaped core. It is **dyed as an Ars Deco target**: in the colony color through M1, or by a player with Ars Deco.
  - **Rendering:**
    - `HeartTile` is a `GeoBlockEntity` (as `RelayTile` is), and the block's render shape is `ENTITYBLOCK_ANIMATED`.
    - It is drawn by Ars's `GenericTileRenderer`, registered the way Ars's `ClientHandler` registers the relay, but with our `client/HeartModel extends GenericModel`.
    - `HeartModel` overrides **only** `getModelResource` and `getAnimationResource`, which point at `ars_kingdom:geo/heart_of_the_kingdom.geo.json` and `ars_kingdom:animations/heart_of_the_kingdom_animations.json`. It must **not** override `getTextureResource`: that is where Ars Deco's `GenericModelDyeTextureMixin` swaps in the dyed texture.
  - **Model and animation:**
    - Make them in Blockbench, modelled on `reference/ArsNouveau`'s `geo/source_relay.geo.json` and `animations/source_relay_animations.json`.
    - The outer heart is built from frame cubes around a solid inner heart. The core spins the opposite way to the frame, and the whole Heart bobs gently.
    - **The UVs map onto Ars's `source_relay` texture**, so no new textures are drawn. Undyed, the Heart uses Ars's own `ars_nouveau:textures/block/source_relay.png`.
  - **Dyeing:**
    - `ArsDecoBridge.registerTarget(block, item, "source_relay")` adds `DyeTarget(heartBlock, heartItem, "source_relay", ars_kingdom:heart_of_the_kingdom)` to Ars Deco's target maps.
    - Reflection is needed because `DyeableArsBlocks` only registers `ars_nouveau` and `ars_additions` blocks, and its `BY_BLOCK`/`BY_ITEM` maps and `registerTarget` are private. The bridge first calls `DyeableArsBlocks.target(...)` once, which runs Ars Deco's lazy `initialize()`, then adds the entry to both maps. This runs in common setup, and again on the client.
    - Ars Deco's own 16 textures, `ars_deco:textures/block/source_relay/<color>.png`, then apply, so the Heart matches dyed relays exactly. These are native dye textures, not tinting.
    - The `ars_deco_color` field is already on every block entity (Ars Deco's `BlockEntityDyeMixin`). M1 handles who owns the color, sweeps, undyeing and drops.
    - In `ArsDecoBridge`'s split, the Heart is a **machine** (`dye_machines`).
    - Only `ArsDecoBridge` touches Ars Deco, so the rule still holds.
  - **Item:** a GeckoLib item renderer with the same model. Ars Deco's `GeoItemRendererDyeTextureMixin` should color dyed items; check that it reaches our renderer.
  - **Particles:** the Heart is an `AbstractSourceMachine`, so Ars Deco's `AbstractSourceMachineDyeColorMixin` colors its transfer particles.

**Drawing source: the FIFO queue** (`source/SourceQueue`). The queue is kept in memory, per colony; citizens simply queue again after a restart.
- **The call:** `SourceDraw.tryDraw(colony, citizenId, amount)` returns one of:
  - `GRANTED`: the source was taken atomically;
  - `WAITING(position)`;
  - `NO_HEART`;
  - `TOO_BIG`: the amount is more than the store can ever hold.
- **Strict FIFO:** only the head of the queue can be granted, even if a smaller request behind it would fit. Callers poll again about every 5 s.
- **Stale entries:** an entry not polled for 30 s, or whose citizen lost its job, is dropped, so a stuck citizen can't block the queue.
- **Blocked message:**
  - Once a citizen has waited longer than `source_wait_blocked_seconds` (config, default 60), it shows a BLOCKING `StandardInteraction`: "Not enough source: waiting for N source from the Heart of the Kingdom (queue position P)". The interaction's validator clears it once the draw is granted.
  - `NO_HEART` and `TOO_BIG` block straight away ("…the Heart holds at most Y; upgrade the Sanctum").
  - While waiting, the citizen shows the `NEEDS_SOURCE` status. `arcanist/ArcanistStatus` is generalized into `source/SourceStatus`.
- **Who queues:**
  - the Arcanist, for its output's source cost (this replaces `ArcanistSource`'s workshop jars);
  - the Imbuement Hall, for `recipe.source`;
  - the Artificer's Hall, for the apparatus cost.

**Hall machines.** A granted draw goes into the hall's **staging jars**:
- jars within 2 blocks of an imbuement chamber;
- jars within 10 blocks of an apparatus.

Only then does the worker insert the reagent, and the real Ars machines keep pulling from jars as before.

**Battlemages.** `BattlemageUpkeep.refill` takes the missing mana straight from `ColonySourceStore.tryTake`, without queuing and ahead of the queue. This happens while the battlemage is within 10 blocks of its tower's hut block, and the particles go from the hut block to the battlemage. The tower's jars are no longer used.

**Sanctum window.** A `SourceStoreModule` tab (`ars_kingdom_source_store`, via `serializeToView`) shows:
- the amount and the capacity;
- the source made per coal and per source berry pie, at the current level, skill and research;
- the queue length;
- whether there is a Heart.

**Research.** Two effects, read with `colony.getResearchManager().getResearchEffects().getEffectStrength(id)`, which is 0 until researched:
- `ars_kingdom:effects/sanctumefficiency`: +25%, +50%, +100%;
- `ars_kingdom:effects/sanctumcapacity`: a bonus of +0.5, +1, +2, which is ×1.5, ×2, ×3.

The research JSON comes with Chunk 14.

### M3b: Ars machine halls (Imbuement Chamber and Enchanting Apparatus)
None of the earlier buildings can make imbuement or apparatus recipes; the Arcanist Workshop only does MineColonies' own crafter recipes. These two halls add that. Their citizens use the **real Ars blocks** placed by the blueprint, the same way MineColonies' Alchemist uses real brewing stands.

**What we found in the Ars and MineColonies jars:**
- **Both Ars machines can be run from code without a player.**
  - Imbuement Chamber (`ImbuementTile`):
    - Pedestals within 1 block (3×3×3) act as catalysts and are **not consumed**.
    - The chamber only accepts a reagent (`canPlaceItem`) if the pedestals around it already match a recipe, so pedestals go first.
    - `setItem(0, reagent)` starts the craft: 100 ticks, plus pulling `recipe.source` from jars within 2 blocks at 200 per second. With no jars it makes 10 source per second on its own.
    - The output replaces the input in slot 0.
  - Enchanting Apparatus (`EnchantingApparatusTile`):
    - Uses pedestals within 3 blocks (7×7×7).
    - `setItem(0, reagent)` calls `attemptCraft(reagent, null)`, which takes the **whole** source cost up front from jars within 10 blocks (`SourceUtil.takeSourceMultipleWithParticles`).
    - The craft takes 210 ticks. The result appears in the core, and the pedestal items are consumed down to their crafting remainders (buckets and the like).
    - `craftingPossible(reagent, null)` checks the recipe and the source before inserting.
- **Recipe counts:**
  - 13 `ars_nouveau:imbuement` recipes: the essences, amethyst, lapis and the arrows.
  - 82 plain `ars_nouveau:enchanting_apparatus` recipes. In 22 of them the result keeps the reagent's data (`keepNbtOfReagent`), but the output item is still fixed.
  - The dynamic apparatus types are separate recipe types: `enchantment` (96), `reactive_enchantment`, `spell_write` and `armor_upgrade`.
- **MineColonies' recipe screen can't teach these.** It can only teach crafting-grid, furnace and brewing recipes.
  - The supported way to give a crafter custom recipes is `CustomRecipeManager`: datapack `crafterrecipes` JSON, or adding them in code with `addRecipe`. The building's crafting module then learns them automatically (`checkForWorkerSpecificRecipes`).
  - `IGenericRecipe` has no field for a source cost. The AI enforces it at the machine instead.
- **Precedent:** the Alchemist overrides `craft()` when the recipe's `intermediate` block is `BREWING_STAND`, and runs the real brewing stands registered on its building. Blocks placed by a blueprint are reported to modules that implement `IModuleWithExternalBlocks.onBlockPlacedInBuilding`; that is how the Smelter's furnace module finds its furnaces.
- **Correction to the earlier draft:** `minecolonies-emi-integration` does **not** show crafter recipes. These halls' recipes, and the Arcanist's, show in the hut's own recipe list, not in EMI. The Chunk 11 test is updated below.

**Shared pieces:**
- **`ArsMachineModule implements IModuleWithExternalBlocks, IPersistentModule`:** records the positions of `ImbuementBlock`, `EnchantingApparatusBlock`, `ArcanePedestal`/`ArcanePlatform` and source jars that the builder places, and saves them. When a position no longer holds that block, it is dropped (the Alchemist's `removeBrewingStand` pattern).
- **`ArsRecipeImporter`:** on MineColonies' `CustomRecipesReloadedEvent`, which runs after every datapack reload, it reads Ars recipes from the `RecipeManager` and adds one `CustomRecipe` for each through `CustomRecipeManager.addRecipe`.
  - Imbuement recipes go to crafter key `imbuer_custom` with intermediate `BlockRegistry.IMBUEMENT_BLOCK`. The inputs are the reagent plus the pedestal catalysts, and the catalysts come back as secondary outputs because they aren't consumed.
  - Plain apparatus recipes (including the keep-data ones) go to `artificer_custom` with intermediate `ENCHANTING_APP_BLOCK`. The inputs are the reagent plus the pedestal items, and any crafting remainders come back as secondary outputs.
  - The minimum building level comes from the recipe's source cost, using configurable thresholds. Pedestal count also matters: a recipe needing more pedestals than the hut level has is skipped for that level.
  - **Check:** that `CustomRecipesReloadedEvent` fires before the recipe sync to clients, so the GUI lists them. If not, write the recipes out as generated datapack JSON with `tools/gen_ars_crafter_recipes.py` instead.
- **Reading recipes from other mods:** this also picks up imbuement and apparatus recipes added by other Ars addons (Ars Elemental, Ars Additions and others), because it reads the live `RecipeManager`.
- **Archwood Colonies comes first:** when an Archwood Colonies crafter recipe already makes the same item (for example Arcanist armor at the Fletcher), the importer skips it, so the item is made where Archwood puts it. It finds these by looking for `CustomRecipe`s whose id is in the `archwoodcollective` namespace. The config option `skip_archwood_duplicates` (default on) controls this.
- **Job names:** `imbuer` and `artificer`. They must not clash with MineColonies' own job paths (it already has `enchanter`), because the crafter key drops the namespace.

**Imbuement Hall** (hut `blockhutimbuementhall`, job `imbuer`, max level 3):
- **Classes:** `JobImbuer extends AbstractJobCrafter`. `EntityAIWorkImbuer extends AbstractEntityAICrafting` overrides `craft()`; when the recipe's intermediate isn't `IMBUEMENT_BLOCK` it falls through to the normal craft.
- **A craft, step by step:**
  1. Pick a free chamber from `ArsMachineModule`. Building level N allows N chambers to run at once.
  2. Walk there and place each catalyst on an empty pedestal next to the chamber.
  3. Draw `recipe.source` from the colony store through the queue (M3a) into the staging jars within 2 blocks of the chamber. While waiting, the worker shows the queue's status and, after a long wait, its blocked message.
  4. Check `canPlaceItem`, then insert the reagent.
  5. Leave it; the worker can start other chambers meanwhile.
  6. Come back when `getStack()` equals the recipe output.
  7. Take the result, take the catalysts back, and do the delivery bookkeeping by hand, as the Alchemist does (`addDelivery`, the craft counter, `finishRequest`).
- **If it can't run:**
  - No chamber registered: a BLOCKING `StandardInteraction`, "This hall has no Imbuement Chamber".
  - Not enough pedestals: an interaction saying how many pedestals are free and how many the recipe needs.
- **Modules:** `WorkerBuildingModule(IMBUER, Mana, Knowledge, false, b->1)`, `ImbuerCustomModule extends AbstractCraftingBuildingModule.Custom` (crafter key `imbuer_custom`), `ArsMachineModule`, `CRAFT_TASK_VIEW`, `MIN_STOCK` and `STATS_MODULE`.
- **Blueprints:** `imbuementhall1..3`. Level N has N chambers, each ringed by 8 pedestals and with jars within 2 blocks.

**Artificer's Hall** (hut `blockhutartificerhall`, job `artificer`, max level 3):
- **Classes:** `JobArtificer extends AbstractJobCrafter`. `EntityAIWorkArtificer` overrides `craft()` for recipes whose intermediate is `ENCHANTING_APP_BLOCK`.
- **A craft, step by step:**
  1. Pick a free apparatus.
  2. Fill its pedestals with the recipe's pedestal items.
  3. Draw the recipe's source cost from the colony store through the queue (M3a) into the staging jars within 10 blocks of the apparatus. While waiting, the worker shows the queue's status and, after a long wait, its blocked message. This replaces the old "not enough source near the apparatus" interaction.
  4. Check `craftingPossible(reagent, null)`.
  5. Insert the reagent; the craft starts by itself.
  6. Wait while `isCrafting`, about 10.5 seconds.
  7. Take the result from the core and collect the pedestal remainders.
  8. Do the delivery bookkeeping.
- **Modules:** `WorkerBuildingModule(ARTIFICER, Mana, Dexterity, false, b->1)`, `ArtificerCustomModule` (crafter key `artificer_custom`), `ArsMachineModule`, `CRAFT_TASK_VIEW`, `MIN_STOCK` and `STATS_MODULE`.
- **Blueprints:** `artificerhall1..3`. Level N has N apparatuses with 8 pedestals each, and the levels 2 and 3 builds also have more jars within 10 blocks.
- **Stretch: dynamic apparatus recipes**, as a later chunk.
  - **Battlemage armor upgrades** (`armor_upgrade`): a special order in the hut for "upgrade Arcanist piece to tier N". It runs the real `ArmorUpgradeRecipe` on the apparatus, so the colony can make tier-2 and tier-3 battlemage gear itself.
  - **Enchanting** (`enchantment`): "add enchantment X level N to item Y" orders.
  - These can't be plain custom recipes, because their inputs depend on the item's data.

**Ars Deco and the colony rules:**
- Chambers, apparatuses, pedestals and jars are all Ars Deco targets, so M1 dyes them in the colony color. The machine particles follow the jar's dye through M1b.
- M1 dyeing is purely cosmetic and never changes machine behavior.

### M4: Arcana research
- **Branch: Archwood Colonies' existing "Ars Nouveau" branch** (`archwoodcollective:arsnouveau`), instead of a new branch. Its subtitle says it is meant to be shared ("Used by Archwood Collective (and potentially others)").
  - Our research files go in `data/ars_kingdom/researches/arcana/*.json`, with `"branch": "archwoodcollective:arsnouveau"`. We don't ship a branch file of our own.
  - Research that unlocks gear-related huts (the Mage Towers, Arcanist Workshop and Artificer's Hall) has `archwoodcollective:arsnouveau/arscraftingrecipes` as its parent, because that research also unlocks Archwood's Arcanist armor recipes.
  - We don't recreate anything already in the branch (crafting recipes, Wilden processing).
  - **Check:** that MineColonies accepts research files from another namespace in that branch, with a parent from Archwood's namespace. If it doesn't, fall back to our own `ars_kingdom:arcana` branch, with no parents from Archwood.
- **Effects:**
  - Hut unlocks, one per school tower (`ars_kingdom:effects/blockhutmagetower<school>`), plus `…/blockhutarcanistworkshop`, `…/blockhutimbuementhall` and `…/blockhutartificerhall`. The Sanctum stays unlocked.
  - `battlemagedamage` and `battlemagemana`. The old `battlemagetier` effect is dropped, because the tier now comes from the book and tower level.
  - `colonymanaregen` and `colonymaxmana`, applied by `ManaBonusHandler` through `ManaRegenCalcEvent` and `MaxManaCalcEvent` to colony members inside their own colony.
  - `sanctumefficiency` (Sanctum Efficiency I–III: +25%, +50%, +100% source per item) and `sanctumcapacity` (Sanctum Capacity I–III: ×1.5, ×2, ×3 Heart capacity). The code reading them comes in Chunk 11b (M3a).
  - Optional: a "Colony Heraldry" research that unlocks `dye_decor`, while `dye_machines` is always available.

### M5: Wilden raids
- **Registration:** `ColonyEventTypeRegistryEntry(WildenRaidEvent::loadFromNBT, ars_kingdom:wilden_raid, true)`.
- **`WildenRaidEvent implements IColonyRaidEvent`:** it spawns Hunters, Stalkers and Guardians, plus the Chimera at a high raid level. Mobs are tagged with event and colony ids and registered with `registerEntity`. It ends when all are dead or it times out, and it is saved through NBT.
- **`WildenRaidEntityTracker`:** forwards `LivingDeathEvent` to `onEntityDeath`, and re-registers mobs on `EntityJoinLevelEvent`.
- **`WildenRaidScheduler`:** a chance at each night start. It runs only when:
  - `canHaveRaiderEvents` is true;
  - the colony is not already raided;
  - no Wilden raid is active;
  - the `wilden_raids` rule is on;
  - enough nights have passed.

  There is also a test command, `/arskingdom raid <colonyId>`.
- **Ars Deco:** nothing to change. Blocks broken in a raid lose only the colony dye (M1 drop rule).

## Verification
- **Gametests** (`./gradlew runGameTestServer`):
  - `DyeDecider`: undyed, our dye, player dye, override, leaving the colony.
  - The team color → dye map.
  - Zone dye (inside a tower's bounds vs. outside).
  - `BattlemageGear`: equipment-level lambdas for each book and armor tier, max level = tower level, and the creative book rejected.
  - `MageSchool` ↔ `DyeColor`, the source-cost table and the raid-scheduler gating.
  - JSON and tag parsing.
  - One gametest places Ars Deco target blocks and calls `ColonyDyer` directly, to check that `ArsDecoBridge` applies and clears the dye. It runs with Ars Deco on the gametest classpath.
- **In-game checks** (dev client, then MagicMod):
  - **M1:** set the team color to GREEN (which becomes LIME).
    - Source jars, relays, sourcelinks, braziers and other machines, plus sourcestone and archwood decor inside the borders, look exactly like Ars Deco LIME-dyed blocks. Outside the borders they are untouched.
    - Relay, sourcelink and jar-to-machine particles and ritual particles are LIME.
    - Pre-placed magelight torches, sconce flames and mage lights in the colony glow LIME. A light a player lit with a red spell stays red.
    - A block a player dyed RED stays RED.
    - Changing the team color re-dyes only our blocks.
    - Blocks finished by a builder are dyed once the build completes.
    - Breaking a colony-dyed jar drops an undyed jar.
    - Deleting the colony undyes our blocks.
    - Unloaded chunks catch up when they load.
    - No TPS spikes during a large sweep (check with `/neoforge tps`).
  - **M2:**
    - The build tool lists four Mage Towers. Each one hires only its own school.
    - A battlemage without a book and four Arcanist pieces shows "not allowed to work", posts requests and does not patrol.
    - At tower level 1, an apprentice book or tier-2 armor is refused. After upgrading to level 2 it is accepted.
    - Once equipped, the book and armor take the school color (Ars textures). The armor renders on the citizen. The spells are in the school color.
    - The tower blocks stay in the school color even with a different team color.
    - Removing a piece stops work. Battlemages drain jars, kill zombies and Wilden without hurting citizens, and the rally banner works.
  - **M3:** the Arcanist and keeper work, and the rules tab toggles the M1 behavior live.
  - **M3a:**
    - The Heart floats, spins and is colony-dyed, and it works as a plain jar outside a colony.
    - The keeper fills it from fuel and food, with sourceberry foods worth more.
    - Capacity grows with Sanctum level, citizens and research.
    - Crafting huts queue FIFO and show a blocked message after a long wait.
    - Battlemages refill from it without queuing.
    - Breaking and re-placing the Heart keeps the colony's amount.
  - **M3b:** the Imbuement Hall and Artificer's Hall list every Ars imbuement and apparatus recipe, including addon recipes, in their recipe screens. A request for an essence or an apparatus item is crafted on the real machines, with visible pedestal use and source drain. Catalysts come back to the worker, and remainders are collected. A missing machine or missing source shows an interaction.
  - **Style:** the build tool shows Archwood Collective and "Ars Kingdom (Archwood Collective)" side by side. An Archwood town hall, builder and guard tower next to our towers and halls look like one consistent style. Archwood buildings' Ars blocks (sconces, pedestals, turrets) are colony-dyed once built.
  - **M4:** our research shows up in Archwood's "Ars Nouveau" branch, the towers unlock, and the mana bonuses work.
  - **M5:** `/arskingdom raid` works, the raid survives a relog, and it doesn't overlap a MineColonies raid.
- **Testing in MagicMod:** copy the built jar into `minecraft/mods/`. Ars Deco 5.0.0, Archwood Colonies 1.04 and Biomes O' Plenty are already installed there. For release, publish on CurseForge and add it through Prism.
- **Docs:** add an Ars Kingdom row to the root `CLAUDE.md`, and write `mods/ArsKingdom/CLAUDE.md`.

## Risks / open items
- **Geckolib Ars armor and spellbooks on citizens.** That they render through `CitizenArmorLayer`/`ItemInHandLayer` is inferred from the code, not tested. **Spike this first in M2.** If it fails, fix it with a small client render layer for battlemages. That is still not tinting: it renders Ars's own dyed textures.
- **Ars Deco's internal API** (`lambdamagus.ars_deco.*`) is not a public API. Mitigations: pin `[5.0,)`, isolate it in `ArsDecoBridge`, and use the gametest above as a canary. The CurseMaven ids for Ars Deco still need looking up; the fallback is a jar in `libs/`.
- **Sweep cost** on large colonies with lots of decor: use the per-tick budget, the `maybeHas` section filter, and `dye_decor` can be turned off.
- **Builders don't fire place events:** this relies on `BuildingConstructionModEvent` plus the periodic backstop. Partly-built blocks stay undyed until the build completes.
- **The team-color → dye map** collapses 16 chat colors onto 16 dyes imperfectly; it is configurable.
- **Item colors are permanent:** equipping recolors a player's book or armor for good, the same as dyeing it. Say so in the tower's tooltip or GUI.
- **Battlemage friendly fire** and Ars mana checks for non-player casters: prototype early, with the emulated-bolt fallback ready.
- **Unverified details:**
  - whether `ModJobs.jobs.add` is still needed;
  - the MixinExtras version needed for `@WrapMethod`;
  - ~~the Domum artifact name~~ (resolved in Chunk 0: `domum-ornamentum:1.0.237-snapshot:main`);
  - the "no colony" id being 0;
  - whether Ars Deco syncs `ars_deco_color` to the client in block-entity update tags (needed by M1c);
  - ~~whether sconce and magelight flames render from `SconceTile.color` or from its `LightTimeline`~~ (resolved in Chunk 4: the timeline; both of its colors are set);
  - whether the flame visibly changes in game: the gametests check the saved data, not the rendering.
- **MineColonies internals:** much of what we use is in `core.*`, not the public API. Pin `[1.1.1400,)` and retest on updates.
- **Machine halls:**
  - Whether recipes added in `CustomRecipesReloadedEvent` reach clients. The fallback is generated datapack JSON.
  - Hoppers or other mods pulling items out of a chamber mid-craft. Imbuement `removeItem` is never locked, so tell players not to automate the halls' machines.
  - Apparatus source is spent up front, so a recipe that stops matching mid-craft wastes it. The worker never touches the pedestals during a craft.
- **Colony source store (M3a):**
  - **Registering the Heart as an Ars Deco target uses reflection** into `DyeableArsBlocks`' private maps. An Ars Deco update that renames them breaks it. The canary gametest catches that, and the failure is soft: the Heart just shows undyed. A public registration API from the Ars Deco author would remove the hack.
  - Check whether Ars Deco's `GeoItemRendererDyeTextureMixin` reaches our GeckoLib item renderer.
  - The keeper may eat the food it is meant to burn. Check this, and keep the food with `keepX` / `isOkayToEat` if needed.
  - Ars blocks next to a bound Heart can draw from it without queuing. This is accepted: it behaves like a jar.
  - The store lives in saved data while Ars treats the Heart as a jar. Watch for client/server desync on chunk reload.
  - The Sanctum plot (29×23×29) was sized for 3 levels. Levels 4–5 must fit in it, or the plot has to grow; decide this when designing the blueprints with the user.
- **Blueprints:** none exist yet. The towers need 12 (4 schools × 3 levels), and the other huts need at least a level-1 blueprint each.
- **Archwood Colonies:**
  - **License (All Rights Reserved):** the user chose to set this aside and use Archwood's blueprints as a basis (2026-11-23). This matters again if Ars Kingdom is published: check before a public release.
  - **Two packs in the build tool:** players switch to our pack to place our huts. MineColonies saves each building's pack, so upgrades still use the right blueprints.
  - **Archwood updates** could rename its research ids or recipe namespaces. The M4 parent links and the duplicate check depend on them; pin `[1.04,)` and recheck on updates.
  - **Biomes O' Plenty** is needed for the Archwood pack to load. MagicMod already has it.

## Implementation & testing checklist
Each chunk below can be built and tested on its own. Do them in order, and finish a chunk's **Test** items before starting the next chunk. **Every future addition to this plan must also be added here**, either as new items in an existing chunk or as a new chunk in the right place.

### Chunk 0: project skeleton
- [x] Create `mods/ArsKingdom` from the ArsReSources setup: Gradle wrapper, ModDevGradle 2.0.148, `generateModMetadata`, `.gitignore`, `CLAUDE.md`.
- [x] Add the repositories (ldtteam, cursemaven) and the dependencies: MineColonies, Structurize, BlockUI, Domum, Multipiston (runtime), Ars Nouveau, GeckoLib, Curios and **Ars Deco**. Fall back to `libs/` for Ars Deco if CurseMaven doesn't work.
- [x] Add `localRuntime` **Archwood Colonies** (`curse.maven:archwood-colonies-1628280:9232961`), Biomes O' Plenty and TerraBlender.
- [x] `neoforge.mods.toml` with required `ars_nouveau`, `ars_deco`, `minecolonies`, `structurize` and `archwoodcolonies` (all AFTER). Add an empty `ars_kingdom.mixins.json`.
- [x] `ArsKingdom` main class, `AKConfig` (server config, with placeholders), and a trivial gametest.
- [x] **Test:** `./gradlew build` passes, and `runGameTestServer` passes.
- [x] **Test:** `runClient` reaches the title screen, and the mod list shows ars_kingdom, MineColonies, Ars Nouveau, Ars Deco and Archwood Colonies.
- [x] **Test:** in a dev world, the Structurize build tool lists the Archwood Collective pack, and the log has no "pack disabled, missing mod" warning for it.

### Chunk 1: Ars Deco bridge and colony lookup
- [x] `compat/ArsDecoBridge`: `isTarget(block)`, `target(block)`, `getColor(level,pos)`, `apply(level,pos,dye)`, `clear(level,pos)` and `particleColor(dye)`. It also splits targets into machine and decor categories.
- [x] `colony/ColonyLookup` (claim-data lookup plus a per-tick memo). Confirmed: the "no colony" id is 0 (`ChunkClaimData.owningColony` defaults to 0; colony ids start at 1).
- [x] `colony/ColonyDye`: team color → dye map (from config; DARK_PURPLE means undyed, WHITE dyes white). A config still holding the old default table, where WHITE was unset, is migrated automatically. Zone dye is a stub for now and returns the colony dye.
- [x] **Test (gametest):** place a source jar, a relay and a sourcestone block, then apply and clear the dye through the bridge. The color reads back correctly; this test also catches breaking changes in an Ars Deco update.
- [x] **Test (gametest):** the team color → dye mapping table.
- [x] **Test (in game, MagicMod):** a debug command `/arskingdom where` (op level 2) prints the colony id and dye at the player's position, inside and outside a colony.

### Chunk 2: colony dye, event-driven
- [x] `DyeDecider` (pure), covering: undyed, our dye, player dye, override and leaving the colony.
- [x] `AutoDyedData` (pos → dye ownership record) and `ColonyDyer.process(level,pos)`.
- [x] `ColonyDyeEvents`: `EntityPlaceEvent` (LOW priority) and `BlockDropsEvent` (LOWEST priority; strips `BASE_COLOR` from colony-dyed drops).
- [x] Rule toggles read from config: `dye_machines`, `dye_decor`, `override_custom_colors`, `undye_on_leave`. They go through `colony/ColonyRules`, which Chunk 5 points at the Sanctum's settings. A disabled category is treated like "no colony dye here", so our dye is removed when `undye_on_leave` is on.
- [x] **Test (gametest):** every `DyeDecider` case, plus `ColonyDyer` on a real jar and on sourcestone (dye, recolor, player dye kept, undye).
- [x] **Test (in game):**
  - [x] Blocks placed inside a colony are dyed in the colony color; blocks outside are not.
  - [x] A block the player dyed before placing keeps its color.
  - [x] Breaking a colony-dyed jar drops an undyed jar, while a player-dyed jar keeps its dye.
  - [x] Turning `dye_decor` off leaves sourcestone undyed.

### Chunk 3: colony dye, sweeps
- [x] `DyeSweepQueue`: a per-tick budget, a scan of block entities, and a scan of chunk sections filtered with `maybeHas`. It also revisits every position recorded in `AutoDyedData` for the chunk (now indexed per chunk). Queue entries are either *checks* (sweep only if the chunk's stamp is stale, up to 512 per tick) or *forced* sweeps; unloaded chunks are skipped and caught when they load.
- [x] A per-colony `dyeVersion` in `ArsKingdomSavedData`. Re-sweep on team color change, on chunk load when the chunk is out of date, on `BuildingAddedModEvent` (new claims) and `BuildingRemovedModEvent` (claims shrinking), and on `BuildingConstructionModEvent` (the building's bounds). Each swept chunk is stamped with (owning colony, version); a config epoch, bumped when the dye config's hash changes (checked at server start and on config reload), is added to every colony's version.
- [x] When a colony is deleted, undye the blocks we dyed (if `undye_on_leave`) and drop the records. Add the periodic backstop sweep. Config: `sweep_chunks_per_tick` (default 2) and `backstop_sweep_minutes` (default 30, 0 = off). Debug command `/arskingdom sweep` force-sweeps the colony you stand in.
- [x] **Test (gametest):** a chunk sweep outside any colony undyes our jar (block entity) and sourcestone (found by the section scan), drops the records, and leaves a player-dyed relay alone; the stamps follow colony versions.
- [x] **Test (in game):**
  - [x] Changing the team color re-dyes our blocks only; player-dyed blocks stay.
  - [x] After a builder finishes a hut that contains Ars blocks, they are dyed. Test this with an Archwood Collective hut, such as its guard tower or enchanter: its sconces, pedestals and sourcestone take the colony color. (Its lights failed at first; fixed in Chunk 4's "Fix (after Chunk 5 testing)" and confirmed in game.)
  - [x] Chunks that were unloaded during a color change catch up when they load.
  - [x] Deleting the colony undyes our blocks.
- [x] **Test (performance):** sweep a colony with a large amount of sourcestone and check that `/neoforge tps` shows no spike.

### Chunk 4: particle gaps
- [x] `EntityFollowProjectileMixin`: default-colored particles leaving an Ars Deco-dyed source block use the dye's particle color. Uses `@WrapMethod` (NeoForge ships MixinExtras 0.5.5).
- [x] `RitualBrazierTileMixin`: ritual particles follow the brazier's dye. It wraps `makeParticle`, which also draws a decorative brazier's flame and is how a brazier makes its brazier relays mimic it, so each relay uses its own dye. A decorative brazier that a player gave an explicit color keeps it. The client reads the dye from the block entity, which is synced: Ars Deco's dyed block-entity textures already render on clients.
- [x] Rule toggles: `recolor_transfer_particles` and `recolor_rituals` (through `ColonyRules`).
- [x] **Light colors (M1d):** `compat/ArsLightBridge` (is-light, read, set and reset `ParticleColor` on `SconceTile`/`MagelightTorchTile`/`LightTile`) and `AutoLitData` (ownership record). Route lights through `DyeDecider`, where "undyed" means `defaultParticleColor()`. Hook them into the place event, the chunk sweep's block-entity scan, colony deletion and undye-on-leave. Add the `dye_lights` toggle and include it in the config hash.
- [x] First check which field drives the flame render (`color` or the `LightTimeline`), and set both if needed. Answer: the timeline, and both of its colors are now set (see M1d).
- [x] **Fix (after Chunk 5 testing):** lights are judged by the colour they draw, not the `color` field, so Archwood Collective's lights (white `color` field, default flame) now take the colony colour. Gametest `archwoodStyleLightIsUncolored` covers this. `ColonyDyeSweeps.SWEEP_LOGIC_VERSION` (now 2) is part of the config hash, so a fix like this re-sweeps existing colonies on the next start; bump it whenever sweep behaviour changes.
- [x] **Test (gametest):** a magelight torch, an archwood sconce and a `light_block` with the default color get the dye's particle color and are recorded, and the saved timeline no longer holds the default color. A fresh light is unaffected, so no color objects are shared. A light with a non-default (player) color is left alone. Undye restores `defaultParticleColor()`. Both mixin targets are force-loaded in the smoke test, so a mixin that doesn't apply fails the run.
- [x] **Test (in game):**
  - [x] A dyed jar feeding an apparatus or imbuement chamber shows particles in the dye color, and an undyed jar shows purple.
  - [x] A ritual on a dyed brazier shows particles in the dye color.
  - [x] Relays keep using Ars Deco's own colors.
  - [x] Pre-placed magelight torches and sconces in an Archwood Collective building glow in the colony color after a sweep, and newly placed ones do so at once.
  - [x] A sconce lit with a colored spell keeps the spell's color.
  - [x] Switching the team color to Dark Purple, or turning `dye_lights` off, returns our lights to Ars purple.

### Chunk 5: hut infrastructure, with the Source Sanctum as the first hut
- [x] `AKBlockHut`, `AKTileEntityColonyBuilding`, the `AKBlockEntities.BUILDING` type, and the building registration (`AKBlocks`, `AKItems` with an "Ars Kingdom" creative tab and `ItemBlockHut` items, `AKBuildings` on `CommonMinecoloniesAPIImpl.BUILDINGS`). Job registration comes with the first worker (Chunk 6). Each new hut block must be added to the valid blocks of `AKBlockEntities.BUILDING`.
- [x] Blueprint pack skeleton: `blueprints/ars_kingdom/arskingdom/pack.json` (name "Ars Kingdom (Archwood Collective)", `mods` including `archwoodcolonies`, and a `desc` pointing players to Archwood Collective for the standard huts), plus `military/` and `mystic/` folders with icons in Archwood's style. The icons are original pixel art drawn by `tools/gen_pack_icons.py` (400×400 pack icon, 20×20 category icons plus greyed `_disabled` versions, the same sizes as Archwood's). Structurize logs "Registered structure pack: Ars Kingdom (Archwood Collective)".
- [x] Write the Archwood Collective style guide (block palette, foundations, roofs, lighting and the school-log colors) into `mods/ArsKingdom/CLAUDE.md`, so every later blueprint follows it.
- [x] Source Sanctum: hut block, building and an empty worker module. Its settings module `ars_kingdom_rules` holds every rule toggle. `ColonyRules` reads the Sanctum's settings and falls back to the config.
  - The worker module is deferred to Chunk 6: a `WorkerBuildingModule` needs a registered job, and a hired citizen with no AI would idle.
  - The hut model is a cube of plain Ars Nouveau textures: sourcestone large bricks on the sides, gilded sourcestone mosaic on top.
  - The building id is `ars_kingdom:sourcesanctum`, so the blueprint is `sourcesanctum1.blueprint`. Max level is 1 for now.
  - Rules use `RulesSettingsModule`, seeded from the config. A new Sanctum starts with the server config's values.
  - Editing a rule, or a Sanctum being built or removed, calls `ColonyDyeSweeps.rulesChanged`, which bumps the colony's dye version and re-sweeps its chunks.
  - `recolor_rituals` stays config-only, because ritual particles are drawn client side, where colony data isn't available.
- [x] **Blueprint:** `sourcesanctum1` is generated by `tools/gen_sanctum_blueprint.py` (`tools/nbt.py` reads and writes Structurize's gzipped NBT). It's a 29×23×29 plot, a step below Archwood's 35×27×36 town hall. Like the town hall, level 1 uses the middle of the plot and leaves room for levels 2–3. It's modelled on Archwood Collective's buildings:
  - a fenced courtyard with stone-brick pillars topped by magelights, a gate and cobble/andesite paths, including a ring path;
  - an 11×11 central hall with a sourcestone base course, an archwood **log** frame (bark on, never stripped), archwood plank walls, tall windows and a single centred door under a log lintel;
  - an archwood-stair hip roof with log hip lines and a magelight spire, plus a front porch with a slab canopy on log posts and sconces on the hall wall beside the door;
  - four corner "source wells" (each a sourcestone plinth with a log post, magelights and four jars) as footings for the corner towers of later levels;
  - **all four archwood colours, one per corner** (red NW, blue NE, green SW, purple SE): the hall's corner posts and roof hip lines, the corner wells, and four trees (red and blue in the back gardens, green and purple flanking the front). Other frame logs are purple;
  - inside: the hut on the back wall, bookshelves, 6 source jars, a ritual brazier ringed by 4 pedestals standing up (`facing=up`), 2 racks, a chest and sconces.
  - Lights are placed lit, as Archwood's are: block state `level=15` plus a block entity with `lit: 1` and the default colour. The colony colour then applies to them after the build.
  - The hut entry carries `type: ars_kingdom:sourcesanctum`, the pack, the corners and a `groundlevel` tag at layer 1. Block-entity positions are `Short`, as in Archwood's files. The generator refuses stripped logs.
- [x] **Fixes from the first in-game build:** removed the path stairs that left a quarter-block gap, removed the unattached porch sconces, made the door a single door (the building is centred on one block), added all four archwood colours, placed the lights lit, and stood the pedestals up.
- [x] **Rules tab text:** settings labels are one line of about 20 characters, so the labels are now short ("Dye machines:", "Undye on leaving:", ...). The full wording is in MineColonies' tooltip key `com.minecolonies.coremod.setting.tooltip.ars_kingdom:<key>`.
- [x] **Test (gametest):** Structurize loads `mystic/sourcesanctum1.blueprint` from our pack; it is anchored on the Sanctum hut, no palette entry resolved to air, the plot is 29×29, it has no stripped logs, every sconce and magelight is at level 15 with lit block entities, pedestals stand up, and red, blue, green and purple archwood logs are all used.
- [ ] **Blueprints for levels 2–5** (later; the Sanctum's max level is 5 since M3a, 2026-11-27): grow into the same 29×23×29 plot, for example by turning the corner wells into towers, adding wings and a taller spire. Levels 4–5 may need a bigger plot; decide while designing them. Then raise `BLUEPRINT_LEVELS`.
- [x] **Test (gametest):** the building is in MineColonies' registry with the rules module, the hut has our registry name and blueprint name `sourcesanctum`, the item is an `ItemBlockHut`, a placed hut gets our block entity tagged `ars_kingdom:sourcesanctum`, and a new rules module is seeded from the config.
- [x] **Test (in game):**
  - [x] The Sanctum appears in the build tool under the "Ars Kingdom (Archwood Collective)" pack, and a builder builds it.
  - [x] Placed next to an Archwood Collective town hall and enchanter, the Sanctum looks like it is part of the same pack.
  - [x] The hut window opens, the rules tab is shown, and toggling `dye_decor` there changes the dyeing behavior live.
  - [x] Breaking and replacing the hut causes no crashes, and the world reloads cleanly.

### Chunk 6: Source Sanctum keeper
- [x] `JobSourceKeeper` and `EntityAIWorkSourceKeeper`: request fuel through `MIN_STOCK` and turn it into source in the jars inside the building. The rate is building level × Mana skill.
  - **Fuel** is any furnace fuel that leaves nothing behind (no lava buckets). One item gives `burnTime / 12` source, the same rate as Ars's Volcanic Sourcelink (coal = 133). That is multiplied by Sanctum level × (1 + Mana ÷ 50) × `keeper_efficiency` (config, default 1.0). Rules are in `building/SourceKeeping`.
  - **Loop** (`DECIDE → GET_FUEL → FILL_JAR`): if no jar inside the building's bounds has room, idle. With fuel in hand, keep burning into the current target jar until it is full (or gone), then pick the emptiest jar with room. One item is burned per action. Otherwise take up to a stack of fuel from the Sanctum's storage. If there is none, request `Burnable(16)` ("any fuel") from couriers once. A blocking interaction says when the Sanctum has no jars at all.
  - Focus (secondary skill) shortens the pause between fuel items (60 → 20 ticks). Each fuel item gives 0.5 XP.
  - The building keeps up to 64 fuel in the keeper's hands (`keepX`), so it isn't dumped back into storage. Its modules are: worker (`ars_kingdom_sourcekeeper_work`: Mana/Focus, 1 worker), rules tab, `MIN_STOCK` (players can set a fuel stock) and `STATS_MODULE`.
  - Particles fly from the keeper into the jar in the jar's dye colour, when the colony's `recolor_transfer_particles` rule allows it.
  - The job is `ars_kingdom:sourcekeeper` (`AKJobs`, `DefaultJobView`). No extra job-list registration is needed in 1420.
- [x] **Test (gametest):** the fuel rules (coal and logs are fuel, lava buckets and dirt are not; coal = 133, doubled by Mana 50 or by level 2), the jar finder (only jars with room inside the box, emptiest first), and the job and worker-module registration.
- [x] **Test (in game):**
  - [x] The keeper is hired and requests fuel; delivered fuel fills the jars.
  - [x] The transfer particles follow the jar's dye.
  - [x] The keeper's Mana skill goes up.
- [x] **Fix (after in-game testing):** MineColonies keys citizen voice lines by job path in `ModSoundEvents.CITIZEN_SOUND_EVENTS`, built only from its own jobs, so a skill level-up NPE'd and paused the keeper for 100 s. `AKJobs.registerCitizenSounds()` (common setup) gives every job of ours the Enchanter's voice set. Gametest `keeperHasVoice` covers this.

### Chunk 7: battlemage equipment types and gear rules
- [x] `AKEquipmentTypes`: `spellbook` (excluding the creative book) and `arcanist_hood/robes/leggings/boots`, with level lambdas (book tier, and `ArmorPerkHolder` tier + 1).
  - Registered on `CommonMinecoloniesAPIImpl.EQUIPMENT_TYPES`; display names `com.ars_kingdom.equipment.<type>`. An item that doesn't match a type gets level -1.
  - The creative book is rejected in code (`SpellTier.CREATIVE`), so adding it to the tag doesn't let it through. Armor without perk data counts as level 1.
- [x] Item tags `#ars_kingdom:battlemage/{spellbooks,hood,robes,leggings,boots}` (the Arcanist pieces by default).
  - `spellbooks` holds the novice, apprentice and archmage books. Pack makers can add the Sorcerer or Battlemage sets to the armor tags (`replace: false`).
- [x] `MageSchool` enum (RED/BLUE/GREEN/PURPLE, with `DyeColor`, ids and skills) and `BattlemageGear.applySchoolColor`.
  - Ids come from the school: `hutId()` = `magetower<school>`, `guardTypeId()` = `battlemage_<school>` (also the job path), `workModuleKey()` = `ars_kingdom_battlemage_<school>_work`. Every school uses Mana and Focus for now; the per-school skill accessors let them diverge later. `byDye` maps a colour back to its school.
  - `applySchoolColor` sets vanilla `DataComponents.BASE_COLOR` on Ars armor (`AnimatedMagicArmor`) and spellbooks, which Ars's renderers read (default purple). Ars's `IDyeable` is deprecated for removal, so it isn't used.
- [x] **Test (gametest):** `BattlemageGearTests`
  - [x] Equipment levels for each book and armor tier (and all five types registered).
  - [x] The creative book is rejected, and non-Arcanist armor (diamond, Sorcerer, Battlemage) is rejected; each Arcanist piece matches only its own slot.
  - [x] `applySchoolColor` sets `BASE_COLOR` for every school on the book and all four pieces; non-Ars items are left alone.
  - [x] The `MageSchool` ↔ `DyeColor` mapping (unique, round-trips through `byDye`), plus the derived ids.

### Chunk 8: one Mage Tower (Red), gating only
- [x] Hut block for the Red tower; its model uses Ars Deco's red texture.
  - `BlockHutMageTower.create(school)` (`blockhutmagetower<school>`): MineColonies' block constructor calls `getHutName()` before a subclass field is set, so the school is handed over through a static during construction. Model: Ars Deco's red `sourcestone_large_bricks` sides, red `gilded_sourcestone_mosaic` top, red `smooth_sourcestone` bottom.
  - Schools are registered from `BattlemageSchools.REGISTERED` (Red only for now; Chunk 10 adds the rest there). Blocks, items, buildings, jobs and guard types are `EnumMap`s keyed by `MageSchool`.
- [x] `BuildingMageTower` (school-parameterized, max level 3; `getMaxEquipmentLevel()` returns the building level).
  - Building id `ars_kingdom:magetower<school>`, claim radius 2/3/4. Like the guard tower it reports itself to `guardBuildingChangedAt` on upgrade and destruction. View: `AbstractBuildingGuards.View`.
  - Modules: `ars_kingdom_battlemage_<school>_work` (one battlemage per tower level), `GUARD_ENTITY_LIST`, `GUARD_SETTINGS`, `MIN_STOCK`, `BED`, `STATS_MODULE`. No `GUARD_TOOL`.
  - The work module is `BattlemageBuildingModule`: MineColonies' `GuardBuildingModule` only auto-hires when `random.nextInt(<guard modules>) != 0`, which never holds for a tower with one guard type, so it does the plain worker hiring itself.
- [x] `battlemage_red` guard type, `JobBattlemageRed`, and an `EntityAIBattlemage` with no combat yet.
  - `JobBattlemage<J>` (abstract, `getSchool()`, druid model, health from Mana like the druid) with a one-line subclass per school. Guard type: Mana/Focus, `druid` worker sound, translation keys `com.ars_kingdom.job.battlemage_<school>` and `com.ars_kingdom.gui.workerhuts.battlemage_<school>`. The job also gets the Enchanter's citizen voice lines (`AKJobs.registerCitizenSounds`).
  - Until Chunk 9 adds combat, an `ATTACKING → NO_TARGET` transition keeps the battlemage from standing in the attack state.
- [x] Remove the default guard gear (`itemsNeeded` and `toolsNeeded`) and add our five equipment types. Requests are `Tool(type, 1, level)`. Add the BLOCKING "not allowed to work" interaction and the `ars_kingdom:unequipped` status.
  - Armor is in MineColonies' own guard gear list: `itemsNeeded` holds, for each tower level L, the four Arcanist types at levels 1..L. That reuses MineColonies' take-from-hut, request, equip and upgrade logic. Equipped armor leaves the citizen's item handler, so armor can't go in `toolsNeeded`.
  - The spellbook isn't a weapon to MineColonies (`GuardGear` only puts swords in the main hand), so `EntityAIBattlemage.atBuildingActions` takes it from the hut or requests it, and requests any armor piece still missing.
  - The gate is `BattlemageEquipment.isFullyEquipped` (book in the inventory, all four pieces worn, each ≤ tower level). `hasTool()` and `decide()` use it: while it fails the battlemage walks back to the tower to prepare, shows the BLOCKING interaction ("...tier N or lower") and the `UNEQUIPPED` status (Ars's purple spellbook icon), and doesn't patrol. The interaction's validator (registered in common setup) clears it once equipped.
  - `BattlemageStatus.UNEQUIPPED` is created during mod construction: MineColonies numbers statuses in creation order.
- [x] Equip the gear: armor goes into the armor slots and the book into the main hand, and `applySchoolColor` runs when it's equipped. Recheck every cycle.
  - Every `decide` and every preparing pass holds the best allowed book and recolours the book and worn armor if their `BASE_COLOR` isn't the school's. The worn stacks are changed in place; vanilla resends equipment whose components changed.
- [x] **Blueprint:** scan the `magetowerred1` blueprint, in the Archwood Collective style with red archwood logs as the accent color. Use Archwood's `guardtower` as a size and style reference only.
  - Generated by `tools/gen_magetower_blueprint.py [school ...]` (shared helpers in `tools/bpgen.py`, also used by the Sanctum generator, whose output is unchanged). Plot 13×26×13 (Archwood's guard tower is 9×20×9 at every level; ours is wider for up to three battlemages and tall enough for levels 2–3).
  - A 7×7 two-storey tower on a stone-brick plinth: sourcestone base course, archwood plank walls, red log corner posts and floor bands, a hip roof with red log hip lines, a log spire and a magelight. Ground floor: hut on the back wall, one red bed, rack, archwood chest, two source jars, sconces, a ladder up. Upper floor: bookshelves, a pedestal standing up, a jar, windows, sconces. Outside: ring path, door path with sconces, magelight lamp posts on the corners, red archwood shrubs. Lights placed lit.
- [x] **Fix (after in-game testing):** missing gear now shows in the battlemage's request tab. A guard's `startWorkingAtOwnBuilding` returns straight to `DECIDE` without walking or preparing, so an unequipped battlemage looped and never reached `atBuildingActions`. Now `decide` posts a `Tool(type, 1, towerLevel)` request for each missing piece (the book and any armor that isn't worn, carried or in the tower) wherever the battlemage is, then walks to the tower and prepares there.
- [x] **Armor repair (requested after in-game testing):** worn Arcanist armor regenerates durability as on a player. Ars does it from the armor's `inventoryTick` in a player's armor slots, paid from the player's mana, neither of which a citizen has. `BattlemageUpkeep` (server `EntityTickEvent.Post`, citizens with a `JobBattlemage` only) runs Ars's rule every 200 ticks per damaged worn piece: repair `BASE_ARMOR_REPAIR_RATE` + the highest Repairing perk level among the worn pieces (read from the citizen's armor inventory), for 20 mana; no mana, no repair.
  - This pulls Chunk 9's mana pool forward: `JobBattlemage.storedMana` (saved as `ars_kingdom_mana`), refilled every 100 ticks while the battlemage is within 10 blocks of the hut, from source jars within 6 blocks of the hut (Ars transfer particles, the jar's dye colour).
  - **Revised after Chunk 9 testing** (battlemages kept walking home: no regen, a 100 cap, 40-mana spells and repairs draining the pool): the pool is now a player's for the same gear, from Ars's server config and the worn stacks (citizens have no Ars mana capability or attributes): max = `baseMax` + `tierMax` × book tier + the armor's `MAX_MANA` modifiers (Arcanist: 30 × (tier + 1) per piece); regen every second = `baseRegen` + `tierRegen` × book tier + the armor's `MANA_REGEN_BONUS` modifiers (tier + 1 per piece). A novice battlemage in a tier-1 set: 270 max, 10/s. No book, no mana. Repairs only spend mana above a reserve of two attacks (`RESERVE_ATTACKS`), so combat comes first. Gametests: `manaLikeAPlayer`, `repairKeepsCombatReserve`.
  - Gametests: `armorRepairCostsMana` (base rate per piece, 20 mana each, nothing below 20 or for undamaged armor) and `manaCapFollowsBook`.
  - **Changing in Chunk 11b (2026-11-27):** the refill moves from the tower's jars to the colony source store (M3a), at the tower's hut block, without queuing.
- [x] **Colored buildings (requested):** Mage Towers keep their school color under the colony dye sweep, toggled in the Source Sanctum ("Towers keep color:", one toggle for all schools, on by default). Built as an extensible list (`colony/BuildingColors`): each entry is a building type with its own color and its own Sanctum toggle; `ColonyDye.zoneDye` uses the smallest switched-on colored building containing the position (memoized per colony per tick). A colored building being built, upgraded or removed, or a toggle change, bumps the colony's dye version and re-sweeps; `building_colors` is in the config hash and `SWEEP_LOGIC_VERSION` is 3, so existing towers recolor on the next start. `/arskingdom where` reports the building color. Gametests: `BuildingColorTests` (zone picking incl. nesting, Mage Tower entry and default, a Sanctum toggle per entry, a new entry registered at runtime).
- [x] **Test (in game, colored buildings):**
  - [x] With a non-purple team color, a Red Mage Tower's jars, lights and sourcestone turn red while the rest of the colony stays in the colony color; `/arskingdom where` inside and outside the tower agrees.
  - [x] Turning "Towers keep color" off in the Sanctum gives the tower the colony color; on again gives red.
  - [x] A block a player dyed inside the tower is left alone.
  - [x] Removing the tower returns its leftover blocks to the colony color.
- [x] **Spike:** check that geckolib Ars armor and the spellbook render on the citizen. If they don't, add the client render layer here.
  - In game, only a garbled hood showed. GeckoLib renders its armor from a mixin on vanilla `HumanoidArmorLayer.render`, but MineColonies' `CitizenArmorLayer` overrides `render` and calls `renderArmorPiece` itself, so vanilla drew its plain armor cubes with the GeckoLib texture. Client mixin `CitizenArmorLayerMixin` (HEAD of `CitizenArmorLayer.renderArmorPiece`) now hands GeckoLib armor to `InternalUtil.tryRenderGeoArmorPiece`, as GeckoLib's own mixin does; other armor goes on to MineColonies' path. Its signature is the same in GeckoLib 4.6.6 (compiled against) and 4.9.3 (MagicMod). The held book uses the standard `ItemInHandLayer` and GeckoLib's item renderer, so it needs nothing.
- [x] **Test (gametest):** `MageTowerTests`: registration (building, modules, no `GUARD_TOOL`, guard type → job, voice lines, hut name and blueprint name, item, block entity), the hut's block entity, the gear gate (nothing; no book; creative book; apprentice book or tier-2 armor at level 1 refused but fine at level 2/3; each missing slot; a diamond helmet), and the `magetowerred1` blueprint (loads, anchored on the red hut, 13×13, no unresolved or stripped blocks, lit lights, pedestals up, red logs, a bed).
- [x] **Test (in game):**
  - [x] A battlemage hired with nothing shows "not allowed to work" and posts the requests, and it doesn't patrol.
  - [x] After you deliver a novice book and tier-1 Arcanist armor, it equips them and they turn red, both on the citizen and when inspected as items.
  - [x] At level 1, an apprentice book or tier-2 armor is refused.
  - [x] Removing one piece blocks it again.

### Chunk 9: battlemage combat
- [x] `SchoolSpells` (a cached spell per school and tier, with timeline colors set from the school dye) and `BattlemageCombatAI` (projectile spell, with the emulated-bolt fallback ready).
  - Spells (tier = held book tier, capped by the tower): Red Ignite + Harm, Blue Snare + Harm, Green Crush + Harm, Purple Harm + Amplify; higher tiers add Extend Time on the status effect and Amplify on the damage. No AOE. Glyphs that are disabled in Ars's config or above the tier are dropped (an effect takes its augments with it; without Projectile the spell is empty). The spell's default color and all four stages of its `ProjectileTimeline` use the school dye's Ars Deco particle color. Cache cleared on server start.
  - Casting goes through Ars's own `SpellResolver.onCast` with `BattlemageCaster` (an `IWrappedCaster` around `LivingCaster` whose mana is the battlemage's `storedMana`; `LivingCaster` needs the player mana capability). The citizen is turned to face the target's middle first, since Ars launches along the caster's look.
  - `BattlemageCombatAI extends AttackMoveAI<EntityCitizen>` follows MineColonies' druid/ranger AIs for targeting, movement, persecution and waking sleeping guards. Range 10 + tower level (+ Mana), delay 60 ticks minus Focus/2 (min 30). XP 0.05 per cast, 15 per kill. Can only attack fully equipped and with mana for one cast.
  - Fallback (spell empty, or Ars refuses the cast): an emulated bolt costing 10 mana: school-coloured `PropertyParticleOptions` particles along the line, `indirectMagic` damage 4 + 2 × tier (+2 Purple) and the school's effect (Red fire, Blue slowness, Green weakness).
  - `BattlemageSpellGuard` (Ars `SpellResolveEvent.Pre`): a battlemage's spell never resolves on blocks (no fires from Ignite, no walls crushed) or on citizens, players, villagers and owned pets that MineColonies doesn't count as attackers.
  - Out of mana it simply can't attack (`canAttack`) until its player-like regen (or the tower's jars) covers a cast; it no longer walks home. (The first version sent it home whenever it was below one cast, which with no regen meant constantly.)
- [x] Mana refill from jars at the hut, plus `storedMana` and the mana cap. (Done early, in Chunk 8's armor repair: `BattlemageUpkeep`. Research scaling of the cap comes with Chunk 14; spellcasting spends from the same pool.)
- [x] **Test (in game):**
  - [x] The battlemage kills zombies and Wilden with red spells and doesn't hurt citizens or players (and sets no fires).
  - [x] It refills from jars, and the particles follow the jar's dye.
  - [x] It keeps patrolling and fighting without running home; with an empty pool it pauses attacking until regen covers a cast.
  - [x] Patrol, follow and the rally banner work.
  - [x] Its XP rises.
- [x] **Test (gametest):** the spells for each tier are built only from glyphs valid for that tier, and every timeline color equals the school's particle color. (`SchoolSpellTests`: every school/tier is a valid projectile + Harm spell of allowed glyphs, coloured on all timeline stages, cached, stronger at tier 3; the glyph filter; a real cast through `BattlemageCaster` fails without mana and with mana spends it and launches an Ars projectile.)

### Chunk 10: all four schools and three tiers
- [x] Register the Blue, Green and Purple schools in a loop: hut blocks, buildings, jobs, guard types and models.
  - `JobBattlemageBlue/Green/Purple` added to `BattlemageSchools.REGISTERED`; every registry (blocks, items, buildings, work modules, jobs, guard types, voice lines) already looped over it. Hut models use Ars Deco's `<school>` sourcestone textures; lang for each hut, building, job and guard button.
  - Spells revised: Blue uses Freeze (15 mana, tier 1) instead of Snare (100 mana); Green uses Knockback + Harm at tier 1 (Crush is a tier-2 glyph) and adds Crush from tier 2.
- [x] Tower levels 2–3 raise the gear cap and the spell tier. (Already in place: `getMaxEquipmentLevel()` = tower level caps gear and requests; the spell tier is the held book's tier capped by it; one battlemage per level. Levels 2–3 are now buildable with their blueprints.)
- [x] Mage Tower zone dye: positions inside a tower's bounds use the school dye, in `ColonyDye.zoneDye`. (Done in Chunk 8 as `BuildingColors.MAGE_TOWERS`, which covers every school's tower.)
- [x] **Blueprints:** scan the remaining 11 tower blueprints (`magetower<school>1..3`), in the Archwood Collective style with each school's colored archwood logs (blue, green or purple).
  - All 12 generated by `tools/gen_magetower_blueprint.py` (default: all schools, levels 1–3). One design for every school; the school's color is used for every colored block: archwood logs and leaves, beds, carpets, the banner over the door, stained-glass windows and the hut. 13×26×13 plot at every level.
  - Level 1: the two-storey tower (now with a carpet ring round the study's pedestal and a school banner over the door). Level 2: a third storey (barracks: second bed, chest, carpet runner, stained-glass windows) under the same roof. Level 3: a fourth barracks storey (third bed) and a lookout top instead of the roof: a parapet of school-log posts and archwood fences, corner magelights, a small central roof and spire. The ladder runs through every floor (onto the deck at level 3).
- [x] **Test (gametest):** `MageTowerTests.allTowersRegistered` (every school: building, modules, guard type → its own job, voice lines, hut, item, block entity) and `towerBlueprintsLoad` (all 12 load, anchored on their hut, 13×26×13, no unresolved or stripped blocks, lit lights, standing pedestals, the school's logs, one bed per level, and every color-named block in the school's color).
- [x] **Test (gametest):** zone dye inside a tower's bounds versus outside. (`BuildingColorTests.zonePicking`.)
- [x] **Mage Tower redesign** (user request, 2026-11-25): the earlier 12 square-tower blueprints are removed; the towers are rebuilt from a new round design, level by level.
  - [x] `magetowerred1`: an 11-wide round tower (now a 19×24×19 plot, shared with levels 2–3), two 8-block storeys: red archwood log posts and bands, sourcestone large brick foundation/floor, archwood plank walls. On top, a flat open-air roof deck (archwood planks) with a red-log railing round the edge and magelights on the four diagonal posts; the ladder runs up through both floors onto the deck (user request: no sloped roof). Ground floor from the south door: hut on the left (west) wall, ladder on the far (north) wall, and on the right (east), from the door inwards, a source jar, a scribe's table and an arcane pedestal in the back nook. Upper floor: a red bed. Windows: west and east on both floors and the front upstairs; the back (north) wall is solid planks on both floors because the ladder hangs on it (user request: a ladder can't hang on glass, so the upstairs back window broke it). The ladder is one continuous column from the ground floor through the upper floor and the deck to the railing. Outside the tower, the ground layer is Structurize's Solid Placeholder (`structurize:blocksolidsubstitution`) instead of grass (user request): the builder keeps solid terrain and fills gaps with a solid block; only the door path is placed. Lighting (user request): on each floor, lit archwood sconces on both interior faces of the four diagonal log posts (the posts that stand into the room), 3 and 6 blocks above the floor, 16 per floor; two more outside the door. Generated by `tools/gen_magetower_blueprint.py` (default: red).
  - [x] `BuildingMageTower.getMaxBuildingLevel()` returns `BLUEPRINT_LEVELS` (1) until the level 2–3 blueprints exist, so the upgrade button never asks for a missing blueprint. `MAX_LEVEL` (3) still drives gear tiers.
  - [x] **Test (gametest):** `towerBlueprintsLoad` checks only the blueprints that exist (Red, up to `BLUEPRINT_LEVELS`), plot 19×24×19.
  - [x] **Test (in game):** the Red tower builds as described (circle, two floors, hut left, ladder ahead, jar/table/pedestal right, red bed upstairs, ladder onto the railed roof deck) and its battlemage still works.
  - [x] `magetowerred2` (user design, 2026-11-25): level 1 plus
    - sourcestone large bricks starting to replace the planks (the ground-floor walls);
    - an outside staircase two blocks wide, hugging the wall: `sourcestone_slab`s rising half a block per step (32 steps), from just right of the door path (seen from outside) counter-clockwise almost all the way round, to a one-block gap in the deck railing above the door. The step at each block comes from its angle round the tower, so neighbouring blocks never differ by more than half a block. Its outer edge has a railing of sourcestone blocks with Ars Additions `sourcestone_wall`s on top (connected to their neighbours at the same height), and the top end is capped the same way;
    - red carpet on every free floor cell of both floors, a red wall banner above the door outside, and magelights on top of the staircase railing every 6 steps (6 lights);
    - two red beds upstairs (west and east walls), one per battlemage (the second bed was removed and later put back on user request; the gametest expects one bed per level).
    - `BLUEPRINT_LEVELS` = 2.
  - [x] Ars Additions added as a runtime-only dev dependency (CurseMaven `ars-additions-974408:7646325`, the MagicMod jar) for its sourcestone wall: the tower blueprints now need Ars Additions installed (user choice: there is no Ars Nouveau sourcestone wall).
  - [x] **Test (in game):** upgrading the Red tower to level 2 builds the sourcestone ground floor, carpets, banner and the outside staircase with its railing and magelights; the staircase is walkable from the path to the roof deck; a second battlemage is hired and both use the two beds.
  - [x] `magetowerred3` (user design, 2026-11-25): level 2 plus smooth sourcestone large bricks (`smooth_sourcestone_large_bricks`, the closest block to "large tiles") replacing the rest of the archwood planks (upper-floor walls, upper floor, roof deck); the roof deck covered by a clear glass dome (the top half of a sphere centred on the tower, as wide as it, equator on the deck, top 5 blocks up; a 26-neighbour shell so there are no diagonal gaps) instead of the log railing, entered through an archwood door from the top of the outside staircase; four magelights on the deck inside the dome. Three red beds upstairs (west wall, east wall, front wall under the window), one per battlemage (user request). `BLUEPRINT_LEVELS` = 3.
  - [x] Plot height raised to 24 for every level (the dome); levels 1–2 regenerated, unchanged otherwise.
  - [x] **Test (in game):** upgrading the Red tower to level 3 replaces the remaining planks with smooth sourcestone and builds the glass dome; the dome is entered by its door from the staircase and by the ladder; a third battlemage is hired and all three use the three beds.
  - [x] Blue, Green and Purple blueprints (levels 1–3) from the same design: only the school color changes (archwood logs, carpets, banner, beds, hut). `gen_magetower_blueprint.py` defaults to all four schools; `towerBlueprintsLoad` checks all 12 again.
  - [x] **Test (in game):** each color's tower builds and upgrades like the Red one, in its own color.
- [x] **Test (in game):**
  - [x] The build tool lists four towers, and each one hires only its own school.
  - [x] Upgrading a tower to levels 2 and 3 accepts apprentice and then archmage gear, and the spells get stronger; each level adds a bed and a battlemage.
  - [x] Each tower's blocks stay in the school color even when the team color is different.
  - [x] For every school, the hut, the build, the robes, the book and the spells all match.
  - [x] The four towers placed next to Archwood's guard tower and barracks look like part of the same pack.

### Battlemage strength pass (user request, 2026-11-28)
Battlemages were dying to single zombies (log: "The Blue Battlemage … was slain by Zombie!"). Causes: out of mana they
stood still and didn't fight (MineColonies' combat AI just re-targets when `canAttack()` is false); about 1.7 damage per
second at tier 1; they stepped back only one time in three, and only within about 2.6 blocks; and they had the Druid's
health formula. Tunables are in the server config `[battlemage]` (`BattlemageTuning`); spells rebuild on config reload.
- [x] **Retreat when out of mana:** `canAttack()` now only checks gear. Each turn `chooseAction` picks heal, attack or
  retreat. A retreating battlemage paths to its tower (whose jars refill it within 10 blocks) and returns to the fight at
  `resume_mana` (default 50%) of max mana, or at least two attacks' worth.
- [x] **Kiting:** it steps back from any enemy closer than `kite_distance` (6) on every turn and every 5 ticks, unless the
  tower is set to hold a position.
- [x] **Self-heal:** below `heal_below` (50%) health it casts Self + Heal (+1 Amplify per tier above 1) instead of
  attacking. Heal is a tier-2 glyph; battlemages may use it at every tier. If Ars can't cast it, it falls back to a plain
  3 × tier heal for the same mana.
- [x] **More damage:** `bonus_amplify` (1) extra Amplify on every attack's Harm (+2 damage); `attack_delay` 40 ticks
  (was 60), with Focus shortening it down to half. Spell mana costs are multiplied by `mana_cost_multiplier` (0.5), so
  the stronger spells don't send them home every few casts.
- [x] **More health:** the Knight's formula: primary skill (Mana) + 15, instead of Mana/2 + 12. Existing battlemages
  get it the next time they load.
- [x] **Test (gametest):** `BattlemageTacticsTests`: the turn choice; tuning defaults (an Amplify on every school and
  tier, half mana cost, cast delays, health bonus); the heal spell's shape at each tier, and a real cast heals the caster
  and spends the halved cost.
- [ ] **Test (in game):**
  - [ ] A tier 1 battlemage beats a single zombie without dying.
  - [ ] Out of mana, it walks back to its tower, refills from the jars and goes back out.
  - [ ] Below half health it heals itself (Ars heal particles) and carries on.
  - [ ] It keeps its distance from melee mobs, except when the tower holds a position.

### Chunk 11: Arcanist Workshop
- [x] Hut, `JobArcanist`, `EntityAIWorkArcanist`, and the custom crafting module (crafter key `arcanist_custom`).
  - `BlockHutArcanistWorkshop` / `BuildingArcanistWorkshop` (id `ars_kingdom:arcanistworkshop`, max level 1 until more blueprints exist), modules `ars_kingdom_arcanist_work` (`CraftingWorkerBuildingModule`, Mana/Focus, one Arcanist), `ars_kingdom_arcanist_craft` (`ArcanistCraftingModule`, a `Custom` crafting module), `SETTINGS_CRAFTER_RECIPE` (as MineColonies' own crafters), `CRAFT_TASK_VIEW`, `MIN_STOCK`, `STATS_MODULE`. `JobArcanist` is an `AbstractJobCrafter` with MineColonies' `CrafterJobView`.
  - `EntityAIWorkArcanist` is MineColonies' crafting AI; before each craft it pays the output's source cost from the jars inside the workshop's bounds (all or nothing, fullest jars first, `ArcanistSource`). If they can't pay it waits, shows the "Needs source" status (`ArcanistStatus.NEEDS_SOURCE`, a source gem icon) and retries every 5 s.
- [x] Source-cost table (`data/ars_kingdom/arcanist_source_costs`), the "needs source" status, and recipes in `crafterrecipes/arcanist`: spellbooks and other Ars items that **no Archwood Colonies recipe covers**. Armor comes from Archwood's Fletcher.
  - `ArcanistSourceCosts`: a datapack reload listener, `{"costs": {"<item>": source}}` per file, merged; unpriced items are free. Shipped: novice book 500, apprentice 1500, archmage 4000 (Ars's own book recipes cost no source; these are ours to tune).
  - Recipes mirror Ars's own: novice = book + iron shovel/pickaxe/axe/sword; apprentice = novice book + obsidian + 3 diamonds + 2 quartz blocks + 2 blaze rods; archmage = apprentice book + 3 ender pearls + 2 emeralds + totem of undying + nether star + wilden tribute. No other Ars items yet.
- [x] `tools/check_archwood_overlap.py`: fails if any of our crafter recipes outputs an item that Archwood's `crafterrecipes` already make. Run as part of `./gradlew build` (`checkArchwoodOverlap` and `checkArchwoodOverlapSelfTest`, both on `check`; the Archwood jar comes from CurseMaven through a detached configuration).
- [x] **Blueprint:** `arcanistworkshop1` (`mystic/`), generated by `tools/gen_arcanist_blueprint.py`: a 9×9 workshop on a 13×13×13 plot. Sourcestone large brick foundation and base course, purple archwood log posts and top plate, plank walls and floor, glass windows, an archwood-stair gable roof with a log ridge and magelight. Inside from the south door: the hut on the back wall facing the door, a source jar in each back corner, a scribe's table on the right, bookshelves on the left, a crafting table and chest by the door, lit sconces. Solid placeholders round it, a path to the door. (A first design for the user to iterate on.)
- [x] **Test (gametest):** `ArcanistTests`: registration; the three spellbook recipes load under `arcanist_custom` and build recipe storages; source-cost lookup (shipped prices, unpriced items free, stack counts, the parser skips unknown items); paying is all or nothing from jars inside the box only; the blueprint loads, anchored on the hut, no unknown or stripped blocks, lit lights, source jars inside.
- [x] **Test (gametest, added while chasing in-game reports):** `HiringTests` builds a throwaway colony: hiring, firing and auto-hiring work in the Arcanist Workshop, Source Sanctum and a Mage Tower; a tower's tier-1 spellbook `Tool` request goes to the Arcanist's `PublicWorkerCraftingRequestResolver`, and a request posted before the workshop existed (held by the retrying resolver) moves to it once the workshop has its recipes.
- [x] **Bug (found in game, 2026-11-25): the Arcanist never collected ingredients from its hut.** MineColonies registers the hut inventory capability (`Capabilities.ItemHandler.BLOCK`) only for its own block entity types; a worker's "take materials from the hut" goes through that capability, so our huts looked empty and the Arcanist looped in `GATHERING_REQUIRED_MATERIALS` forever. Fixed: `AKBlockEntities.registerCapabilities` registers it for our hut type (this also affects couriers and every other hut of ours). `HiringTests.arcanistCraftsSpellbook` spawns a real Arcanist: it gathers the book and iron tools from the hut, pays 500 source from a jar in the workshop's bounds and crafts the novice book into the workshop; `hireAndFire` asserts every hut exposes the capability.
- [x] **Test (build):** the overlap check passes (51 Archwood outputs, no duplicates), and its self-test fails a deliberate duplicate (Arcanist robes) as it should.
- [x] **Test (in game):** (all passed, user, 2026-11-28)
  - [x] The workshop builds; an Arcanist is hired.
  - [x] The recipes appear in the hut's recipe list. They do not show in EMI, because the EMI addon doesn't display crafter recipes.
  - [x] Crafting waits until the jars hold enough source (showing "Needs source") and then drains them.
  - [x] Crafted spellbooks, and Arcanist armor from Archwood's Fletcher (after its Ars Crafting Recipes research), are undyed until a battlemage equips them.
  - [x] A Mage Tower's book request is filled by the Arcanist.

### Chunk 11b: colony source store and the Heart of the Kingdom
**User design request (2026-11-27).** This chunk replaces each hut's own jars with one colony-wide store (design and decisions in M3a). It comes after the Chunk 11 in-game test and before Chunk 12, because both halls draw from this store.
- [ ] `ColonySourceStore` in `ArsKingdomSavedData`: the amount and `heartPos` per colony, dropped on `ColonyDeletedModEvent`. Capacity is computed as `(base(level) + citizens × perCitizen(level)) × (1 + research)`. The level, per-citizen, multiplier and research tables go in the config.
- [ ] The Heart block, tile and item (`heart/`):
  - colony-backed `SourceStorage` (bound vs. a plain 10,000 jar when unbound);
  - client sync, at most once per second, and a tooltip with the amount and capacity;
  - placement: inside a Sanctum only, one per colony, unbound outside colonies; refused placements get a message;
  - breaking keeps the source in the colony and drops an empty Heart;
  - lang and loot table.
- [ ] The Heart's look:
  - a `GeoBlockEntity` with `ENTITYBLOCK_ANIMATED`, drawn by Ars's `GenericTileRenderer` with `client/HeartModel` (model and animation only);
  - a heart-in-heart geo model with a spin and bob animation, UV-mapped to Ars's `source_relay` texture (made in Blockbench, modelled on Ars's relay);
  - a GeckoLib item renderer.
- [ ] `ArsDecoBridge.registerTarget`: adds the Heart to Ars Deco's target maps by reflection (texture key `source_relay`, machine category), so M1 and players dye it.
- [ ] Apparatus recipe `heart_of_the_kingdom.json`: a source jar plus one of each of the 7 essences, 5,000 source.
- [ ] Keeper rewrite:
  - fuel and food go into the Heart;
  - food uses the Mycelial value, and `#ars_kingdom:sanctum/sourceberry_foods` gives ×3;
  - the level multiplier table and the research efficiency apply;
  - a "needs a Heart" BLOCKING interaction;
  - the Sanctum's max level is 5, with `BLUEPRINT_LEVELS` limiting upgrades.
- [ ] `SourceQueue` / `SourceDraw`:
  - strict FIFO;
  - stale entries expire after 30 s without a poll, or when the citizen loses its job;
  - `NO_HEART` / `TOO_BIG`;
  - the BLOCKING "Not enough source…" interaction after `source_wait_blocked_seconds` (default 60);
  - `SourceStatus.NEEDS_SOURCE` (generalized from `ArcanistStatus`).
- [ ] The Arcanist switches from `ArcanistSource` (workshop jars) to `SourceDraw`.
- [ ] The battlemage refill (`BattlemageUpkeep.refill`) comes from the store at the tower's hut block: not queued, and ahead of the queue.
- [ ] `SourceStoreModule` (`ars_kingdom_source_store`) tab on the Sanctum: amount, capacity, source per coal and per source berry pie, queue length, and whether there's a Heart.
- [ ] Read the research effects `sanctumefficiency` and `sanctumcapacity` (0 until researched; the JSON comes in Chunk 14).
- [ ] **Test (gametest):**
  - [ ] FIFO: the head blocks a smaller later request, stale entries expire, and `NO_HEART` / `TOO_BIG` work.
  - [ ] The capacity table, capacity rising with citizen count at each level, the generation multipliers, and research bonuses (stubbed effect strength).
  - [ ] Food values: a source berry pie beats bread, and the tag bonus applies.
  - [ ] Placement: a second Heart is refused, a Heart outside the Sanctum is refused, and outside a colony it is a 10,000 jar. Breaking keeps the colony's amount.
  - [ ] Ars `SourceUtil` and a relay drawing from or feeding a bound Heart change the store.
  - [ ] The Ars Deco canary: `ArsDecoBridge.apply` and `clear` work on a placed Heart and read back, and its target texture key is `source_relay`.
  - [ ] The Arcanist crafts a spellbook paid from the store (update `HiringTests.arcanistCraftsSpellbook`), and a battlemage refills from the store.
  - [ ] The recipe loads.
- [ ] **Test (in game):**
  - [ ] The Heart is crafted on an apparatus. It floats and spins like a relay, with the heart frame turning around the inner heart.
  - [ ] Inside a colony it takes the colony color; outside one it can be dyed with Ars Deco; the item shows its dye.
  - [ ] It can be placed in the Sanctum, is refused elsewhere in the colony, and works as a plain jar outside.
  - [ ] The keeper fills it from coal, and faster from source berry pies.
  - [ ] The Sanctum tab shows the amount and capacity, and the capacity goes up when a citizen joins.
  - [ ] Two Arcanist orders queue in order, and a long wait shows the blocked message.
  - [ ] Battlemages refill at their tower from the Heart.
  - [ ] Breaking and re-placing the Heart keeps the amount.

### Chunk 12: Imbuement Hall
Built 2026-11-28. Changes from the design above, decided while building:
- No `ArsMachineModule`: the hall finds its chambers by scanning its own bounds when it needs them, so there is no saved
  list to prune, and chambers a player adds count too. Chunk 13 can scan for apparatuses the same way.
- No pedestal-count level gating: every imported recipe needs at most 8 pedestals, and every blueprint chamber has 8.
- One craft at a time for now: the hall is level 1 only (one chamber). Running N chambers at once needs N sets of
  catalysts, because MineColonies gathers a recipe's tools once per order; that's decided when the level 2–3 blueprints
  are designed.

- [x] Chamber lookup: `BuildingImbuementHall.chambers()` scans the hall's bounds (`ImbuementMachine.chambers`), nearest the hut first.
- [x] `ImbuementRecipeImporter`: at server start and after every datapack reload (`OnDatapackSyncEvent` with no player,
  HIGHEST priority, so before MineColonies sends custom recipes to clients), every `ars_nouveau:imbuement` recipe in the
  live recipe manager becomes an `imbuer_custom` CustomRecipe (`ars_kingdom:imbuement/<ns>/<path>`).
  - Inputs: the reagent plus the catalysts. The catalysts are also secondary outputs, so MineColonies treats them as tools:
    gathered once per order, never consumed. Tag ingredients use the tag's first item (`c:gems/source` → source gem).
  - Minimum hall level from the source cost: above 2000 needs level 2, above 5000 level 3 (config
    `imbuement_level_2_above` / `imbuement_level_3_above`). Until the level 2–3 blueprints exist, only recipes of 2000
    source or less can be made. That covers all of Ars's own, but not the addon foci, turrets or Elemancy essences.
  - Skipped: recipes where a catalyst is the same item as the reagent (MineColonies would merge them into one tool).
  - (`CustomRecipesReloadedEvent` turned out to be client-only, so it isn't used.)
- [x] Hut (`blockhutimbuementhall`), `BuildingImbuementHall` (max level 1 until more blueprints exist), `JobImbuer`,
  `ImbuerCraftingModule` and `EntityAIWorkImbuer`. Modules: `ars_kingdom_imbuer_work` (`CraftingWorkerBuildingModule`,
  Mana/Knowledge, one Imbuer), `ars_kingdom_imbuer_craft`, `SETTINGS_CRAFTER_RECIPE`, `CRAFT_TASK_VIEW`, `MIN_STOCK`,
  `STATS_MODULE`.
  - The AI is MineColonies' crafter AI until the craft itself (`executeCraftingAction`). For an imbuement recipe it then:
    1. picks a free chamber with enough pedestals;
    2. walks there, takes any foreign item off the pedestals (Ars only matches exact pedestal contents) and places the
       catalysts, then puts the reagent in the chamber (`ImbuementMachine.load`, which checks everything first and moves
       nothing if items are missing);
    3. waits while the chamber pulls source from its jars, showing "Needs source" while it isn't drawing from a jar;
    4. takes the output and the catalysts back (`ImbuementMachine.collect`) and records the delivery itself, as the
       Alchemist does.
  - An output already waiting in a chamber (after night, eating or a reload) is collected as the next craft's result.
  - BLOCKING interactions "This hall has no Imbuement Chamber" and "not enough Arcane Pedestals". They clear through
    validators on `JobImbuer.getBlocked()`.
- [x] Sanctum keeper also tops up the jars in this hall: `BuildingSourceSanctum.servedAreas()` = the Sanctum plus every
  built Imbuement Hall; the keeper fills the emptiest jar across them.
- [x] Archwood duplicates skipped (`skip_archwood_duplicates`, already in the config). This drops Ars's three arrow
  recipes: Archwood's Fletcher makes amplify, pierce and split arrows.
- [x] **Blueprint:** `imbuementhall1` (`mystic/`), generated by `tools/gen_imbuement_blueprint.py`: a 19×11 hall on a
  23×14×15 plot, sized for three chamber bays (west and east empty until levels 2–3). Sourcestone large-brick foundation
  and base course, mosaic pads under the bays, purple log posts every 4 blocks, plank walls, glass windows, an
  archwood-stair gable roof with a log ridge and a magelight over each bay. Inside from the south door: the hut on the
  back wall, the centre bay's chamber ringed by 8 pedestals with a jar on each diagonal 2 blocks out, bookshelves along
  the back wall, two chests by the door, lit sconces.
  - [ ] **Blueprints for levels 2–3** (later, designed with the user): fill the west and east bays, then raise
    `getMaxBuildingLevel()` and decide how parallel chambers get their catalysts.
- [x] **Test (gametest):** `ImbuementTests.importerConvertsFireEssence`: the Fire Essence recipe converts (crafter, id,
  output, chamber intermediate, level 1, the three catalysts as tools, inputs). `recipesImported`: Ars's 10 non-arrow
  recipes are present after server start and the 3 arrows are skipped; level thresholds. `archwoodOutputsKnown`.
- [x] **Test (gametest):** `chamberCraftsFireEssence`: a real chamber with 8 pedestals (one holding dirt) and a jar.
  `ImbuementMachine.load` clears the dirt, places the catalysts and the gem; the chamber drains the jar and makes Fire
  Essence; `collect` returns the essence and all three catalysts. `chamberRefusals`: too few pedestals, and missing
  catalysts move nothing.
- [x] **Test (gametest):** `blueprintLoads` (anchored on the hut, no unknown or stripped blocks, lit lights, one chamber,
  8 pedestals within 1 block, jars within 2). `keeperServesHalls` (jars across areas, a built hall is served, the hall
  learns the Fire Essence recipe). `HiringTests.hireAndFire` covers the hall.
- [x] **Bug (found in game, 2026-11-28): an interrupted craft stranded its ingredients.** The Imbuer left the catalysts on
  the pedestals, forgot them, and requested the same items again. MineColonies only counts ingredients in the hut and
  the worker's inventory: after an interruption (night, eating, an AI reset), the items on the pedestals and in the
  chamber looked missing, so `getRecipe` failed the order and it came back as a new request. Fixed: before an order is
  started or resumed, the Imbuer first collects everything left in the hall's chambers and on their pedestals
  (`IMBUE_RECOVER`, `ImbuementMachine.hasLeftovers` / `clear`; a reagent pulled mid-craft keeps the chamber's drawn
  source for next time). Waiting at a chamber no longer counts as a safe moment to stop for food. Gametest:
  `ImbuementTests.leftoversRecovered`.
- [x] **Bug (found in game, 2026-11-28): the Sanctum keeper never got round to the hall's jars.** Two causes:
  - Priority: the keeper filled the emptiest jar to full, and with everything empty the Sanctum's 22 jars (10,000 each,
    about 1,650 coal) came first.
  - Walking: MineColonies' in-building walk (`walkToWorkPos`) keeps the path near the keeper's own building, so a hall
    across the colony might never be reached.
  - Fixed: `servedAreas()` lists built halls first and the Sanctum last; `SourceKeeping.jarsWithRoom(level, boxes)` keeps
    that order (emptiest first within each area); a hall jar needing source takes over from a Sanctum jar in progress;
    jars outside the Sanctum use a plain `walkToPos`. Gametest: `ImbuementTests.keeperServesHalls` checks the order.
- [x] **Test (in game):** (all passed, user, 2026-11-28)
  - [x] The hall builds; an Imbuer is hired.
  - [x] The hut's recipe list shows Ars's 10 non-arrow imbuement recipes, plus addon recipes of 2000 source or less
    (e.g. Ars Trinkets' essences). Recipes above 2000 wait for hall level 2.
  - [x] A courier request for Fire Essence is crafted on the real chamber: the pedestals fill, the jar drains, and the
    catalysts come back to the Imbuer.
  - [x] With the jars empty, the Imbuer shows "Needs source" and the craft still finishes, slowly. The Sanctum keeper
    refills the hall's jars.
  - [x] Breaking the chamber shows the "no Imbuement Chamber" message; placing one back clears it.
- [ ] **Changing in Chunk 11b (planned 2026-11-27, M3a; built here on the old jars model first):** draw each recipe's
  source from the colony store through `SourceDraw` into the hall's staging jars before inserting the reagent; the
  waiting worker shows the queue's status and blocked message. This replaces "Sanctum keeper also tops up the jars in
  this hall".

### Chunk 13: Artificer's Hall
Built 2026-11-28, on the Imbuement Hall's pattern (Chunk 12): no machine module (apparatuses are found by scanning the
hall), level 1 only, one craft at a time.

- [x] `ApparatusRecipeImporter`: at server start and after every `/reload` (same timing as the Imbuer's), every plain
  `ars_nouveau:enchanting_apparatus` recipe **that Ars Nouveau itself ships** (user request, 2026-11-28: no addon or
  other-mod recipes; config `artificer_ars_nouveau_only`, default on), keep-data ones included, becomes an `artificer_custom` CustomRecipe
  (`ars_kingdom:apparatus/<ns>/<path>`). The dynamic types (enchanting, armor upgrade, spell write, reactive) are other
  recipe types and aren't imported.
  - Inputs: the reagent plus the pedestal items, all consumed. Secondary outputs: crafting remainders (a lava bucket's
    bucket) and items tagged `ars_nouveau:apparatus_not_consumed`. A secondary that's also an input becomes a
    MineColonies tool; that matches Ars, e.g. the Void Jar uses up a bucket and the lava bucket gives one back.
  - Minimum hall level from the source cost: above 5000 needs level 2, above 10000 level 3 (config
    `artificer_level_2_above` / `artificer_level_3_above`). Almost every recipe costs 0 or 5000, so level 1 covers nearly
    all of them.
  - "Ars Nouveau's own" is judged by the jar the recipe file comes from (`sourcePack` = `mod/ars_nouveau`), not by the
    recipe id: some addons put their recipes in the `ars_nouveau` namespace (Ars Musique's music discs, for example).
  - Archwood duplicates skipped (`skip_archwood_duplicates`), e.g. the Arcanist, Sorcerer and Battlemage armor and the
    Void Jar. Dev setup: 40 imported, 42 skipped for Archwood, 20 from Ars Additions left out.
  - The AI takes the reagent and pedestal items from the Ars recipe itself (`ApparatusRecipeImporter.parts`, by our
    recipe id), not from MineColonies' merged input list.
- [x] Hut (`blockhutartificerhall`), `BuildingArtificerHall` (max level 1), `JobArtificer`, `ArtificerCraftingModule`,
  `EntityAIWorkArtificer`. Modules: `ars_kingdom_artificer_work` (Mana/Dexterity, one Artificer),
  `ars_kingdom_artificer_craft`, `SETTINGS_CRAFTER_RECIPE`, `CRAFT_TASK_VIEW`, `MIN_STOCK`, `STATS_MODULE`.
  - `ApparatusMachine` drives the real apparatus. It is used only on an Arcane Core (Ars's rule for players). `load`
    clears foreign pedestal items, places the pedestal items and inserts the reagent, which starts the craft and takes
    the whole source cost from jars within 10 blocks. If the jars hold too little it returns `NEEDS_SOURCE`, with the
    items left on the pedestals.
  - The AI waits by the apparatus with "Needs source" (status) and a "not enough source" message, retrying every 5 s.
    It waits about 10.5 s for the craft, then `collect` takes the result and what's left on the pedestals (remainders).
  - Leftover recovery, as for the Imbuer (the Chunk 12 bug): an idle apparatus's or its pedestals' items are collected
    before an order is started or resumed. Never while crafting: pulling a pedestal item then would end the craft and
    waste the source already taken.
  - BLOCKING interactions "no apparatus on an Arcane Core", "not enough pedestals" and "not enough source". They clear
    through validators on `JobArtificer.getBlocked()`.
- [x] Sanctum keeper also tops up the jars in this hall (built Artificer's Halls are served before the Sanctum, as the
  Imbuement Halls are).
- [x] **Blueprint:** `artificerhall1` (`mystic/`), generated by `tools/gen_artificer_blueprint.py`: the Imbuement Hall's
  shell (19×11 on a 23×14×15 plot, three bays), with the centre bay holding an Enchanting Apparatus on an Arcane Core,
  8 pedestals 2 blocks out round it, and a jar on each diagonal 3 blocks out.
  - [ ] **Blueprints for levels 2–3** (later, designed with the user).
- [x] **Test (gametest):** `ArtificerTests`.
  - `importerConvertsRecipe` (Void Jar: inputs, the bucket as a tool, intermediate, level, `parts`, thresholds).
  - `onlyArsNouveauRecipes`: every apparatus recipe not from Ars Nouveau's jar (Ars Additions' in the dev setup) is
    left out.
  - `recipesImported` (Ars's recipes imported, including a keep-data recipe, Warp Scroll copy; Arcanist robes and the Void Jar are
    skipped for Archwood, and would import with the option off).
  - `apparatusCraftsVoidJar`: a real 210-tick craft, a foreign pedestal item cleared, the lava bucket's bucket returned,
    the pedestals emptied.
  - `apparatusWaitsForSource`: Warp Scroll copy at 1000 source; `NEEDS_SOURCE` with too little; the retry uses the item
    already on the pedestal and takes 1000 at once.
  - `apparatusRefusals` (too few pedestals moves nothing; no core means no apparatus), `blueprintLoads`,
    `hallServedAndLearns`. `HiringTests` covers the hall.
- [x] **Test (in game):** (passed, user, 2026-11-28)
  - [x] The hall builds; an Artificer is hired.
  - [x] The hut lists only Ars Nouveau's own apparatus recipes (no addon ones), except items Archwood already makes, such as the Arcanist,
    Sorcerer and Battlemage armor and the Void Jar.
  - [x] A request for an apparatus item (e.g. an Amulet of Mana Boost) is crafted on the real apparatus: the pedestals
    fill, the jars drain by the cost at once, and the result is delivered.
  - [x] With empty jars, the Artificer shows "Needs source" and the message, and starts once the keeper refills them.
  - [x] Relogging mid-craft: the craft finishes, and the Artificer collects the result (and nothing is re-requested).
- [ ] **Changing in Chunk 11b (planned 2026-11-27, M3a; built here on the old jars model first):** draw each recipe's
  source from the colony store through `SourceDraw` into the hall's staging jars before inserting the reagent; the
  waiting worker shows the queue's status and blocked message. This replaces "Sanctum keeper also tops up the jars in
  this hall" and the Artificer's own "not enough source" wait.
- [ ] **Stretch (later chunk):** battlemage armor-upgrade orders (the `armor_upgrade` recipe for tier 2 and tier 3 Arcanist pieces) and enchantment orders. Each needs its own design pass before it's added here.

### Chunk 14: Arcana research
Built 2026-11-29. Data generated by `tools/gen_research.py` into `data/ars_kingdom/researches/` (`arcana/*.json`,
`effects/*.json`); re-run it after edits.
- [x] Spike: MineColonies loads our namespaced research into Archwood's `archwoodcollective:arsnouveau` branch, with a
  parent from Archwood's namespace (gametest `researchInArchwoodBranch`). No fallback branch needed.
- [x] Research and effect JSON in Archwood's branch, no branch file of our own (26 research, 14 effects):
  - Hut unlocks (`ars_kingdom:effects/blockhut<hut>`; MineColonies locks a hut while some research grants the effect
    named after its block): the four Mage Towers, the Arcanist Workshop and the Artificer's Hall (research level 2,
    parent `archwoodcollective:arsnouveau/arscraftingrecipes`), and the Imbuement Hall (level 1, a root). The Sanctum
    stays unlocked.
  - Battlemage Damage I–III (`battlemagedamage` +15/30/50%) and Battlemage Mana I–III (`battlemagemana` +25/50/100% max
    mana and regen), levels 2–4 after Ars Crafting Recipes.
  - Colony Mana Flow I–III (`colonymanaregen` +10/25/50% regen) and Colony Mana Well I–III (`colonymaxmana` +10/25/50%
    max mana), levels 1–3, need a Sanctum.
  - Sanctum Efficiency I–III (`sanctumefficiency` +25/50/100%) and Sanctum Capacity I–III (`sanctumcapacity`
    +0.5/1/2), levels 1–3, need a Sanctum. **Only the JSON so far: the code reading them comes with Chunk 11b (M3a).**
  - Colony Heraldry (`colonyheraldry`), level 1, needs a Sanctum. Costs use source gems, essences and vanilla items.
- [x] The tower, workshop and Artificer's Hall unlocks have Ars Crafting Recipes as their parent. Nothing already in
  the branch is recreated.
- [x] `research/ArcanaResearch` (effect ids, `strength`) and `research/ResearchEffects`:
  - Colony mana: `ManaRegenCalcEvent` / `MaxManaCalcEvent` scale a player's regen and max mana while they stand inside
    a colony they are a member of (server side).
  - Battlemage damage: `LivingIncomingDamageEvent` scales damage whose source entity is a battlemage.
  - Battlemage mana: `BattlemageUpkeep` scales max mana and regen (`maxMana(citizen)`, also used by the retreat logic).
- [x] **Colony Heraldry (user: include it):** inside a colony, decor is dyed only once the colony has researched it
  (`ColonyRules.dyes(DECOR)`, and the Sanctum's `dye_decor` toggle still applies); machines don't need it. MineColonies
  has no "research finished" event, so `ResearchEffects` polls each colony's Heraldry state every 5 s and re-sweeps on
  a change. `SWEEP_LOGIC_VERSION` is 4, so existing colonies re-sweep once (decor undyes until Heraldry).
- [x] **Test (gametest):** `ResearchTests.researchInArchwoodBranch` (every hut unlock and effect wired, parents,
  chains, the Sanctum unlocked) and `effectsAndHeraldry` (0 until researched; decor waits for Heraldry; machines don't;
  applying Battlemage Damage II gives +30%).
- [ ] **Test (in game):**
  - [ ] Our research appears in the University's "Ars Nouveau" branch next to Archwood's; the towers, workshop and
    halls are locked (hut tooltip) until researched.
  - [ ] The tower, workshop and Artificer's Hall research can't be started before Ars Crafting Recipes is done.
  - [ ] Inside the colony, max mana and regen go up after Colony Mana Well / Flow.
  - [ ] Battlemage damage goes up after Battlemage Damage.
  - [ ] Decor in the colony loses the colony color until Colony Heraldry is researched, then gets it back.
  - [ ] Already-built huts that are now locked keep working; upgrading them needs the research.

### Chunk 15: Wilden raids
- [ ] `WildenRaidEvent`, the event type registration, `WildenRaidEntityTracker`, `WildenRaidScheduler`, and the `/arskingdom raid` command. They respect the `wilden_raids` rule.
- [ ] **Test (gametest):** the scheduler's gating rules.
- [ ] **Test (in game):**
  - `/arskingdom raid` spawns Wilden, and guards and battlemages engage them.
  - The raid ends when all the Wilden are dead, and it survives a relog mid-raid.
  - It doesn't start while a MineColonies raid is active.
  - Blocks broken during the raid drop undyed.

### Chunk 16: release
- [ ] Full regression run in MagicMod with the built jar: walk through every **Test** item above.
- [ ] **Style pass:** build a whole colony with Archwood Collective for the standard huts and our pack for ours. Check that every hut of ours matches the style guide, and that we ship no blueprint for a hut that Archwood covers.
- [ ] **License check before a public release:** Archwood Colonies is All Rights Reserved, and the user set that aside for their own use (2026-11-23). Before publishing, decide whether any blueprint that closely follows an Archwood one needs the authors' permission.
- [ ] Update the docs: the root `CLAUDE.md` mods table and `mods/ArsKingdom/CLAUDE.md`.
- [ ] Set up the GitHub repo and a CurseForge release on `v*` tags (like ArsReSources), then add it to MagicMod through Prism.
