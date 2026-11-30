# Future additions

Ideas that are parked, not planned work. Nothing here is built. Start one only when the user asks.

## FTB Quests integration (paused by the user, 2026-11-30)
Tie the colony and its University research to MagicMod's quest book. Researched 2026-11-29 against FTB Quests 2101.1.39
(`reference/FTBQuests`, branch `1.21.1/main`), MineColonies 1.1.1420 and MagicMod's generated book (`questgen/`).

**State then:** MagicMod's `questgen/content/c15_colonies.py` tracks colonies with MineColonies' own advancements (basic huts,
population, Town Hall 5). It has no research, no Ars Kingdom, no citizen jobs or happiness, and quests give nothing back to
the colony.

### A. Colony progress completes quests
| # | Idea | How | Effort |
|---|---|---|---|
| 1 | Any hut at any level, including ours ("Sanctum 3") | New advancement files: MineColonies' `minecolonies:complete_build_request` trigger takes any `hut_name` plus a minimum `level` | Data only |
| 2 | Army size (8, 30, 80) | MineColonies' `military/army_*` advancements, not used yet. Battlemages count | Data only |
| 3 | University research | No research advancement or event exists, but `ILocalResearchTree.isComplete(id)` is readable; `ResearchEffects` already polls research for Heraldry | Small code |
| 4 | Live colony counters: citizens, happiness, raiders killed, Heart source, battlemages per school | A custom FTB task type that reads the colony, with a progress bar (`TaskTypes.register`) | Medium code |

### B. Quest progress changes the colony
| # | Idea | How | Effort |
|---|---|---|---|
| 5 | Prefab huts as rewards | Item reward with the `minecolonies_prefabs:prefab` level component; questgen's `give()` already takes components | Pack data |
| 6 | Quests gate research ("Kill the Wilden Chimera to research Battlemage Damage III") | A custom research requirement: MineColonies' requirement registry (`CommonMinecoloniesAPIImpl.RESEARCH_REQUIREMENT_TYPES`) is open to other mods. The server enforces it in `attemptBeginResearch`; the client screens call it too, so it must work on both sides | Medium code |
| 7 | Colony rewards: finish a research, add source to the Heart, boost happiness | Custom FTB reward type. MineColonies has no research command, and `finishResearch` doesn't apply effects by itself | Medium code |
| 8 | Quest-triggered raid as a boss-style quest | Command reward using MineColonies' raid command. (The user scrapped Wilden raids on 2026-11-29; this would use MineColonies' own raids, so ask first) | Data, needs testing |

### C. Story links
- **Journey milestones:** e.g. the Archmage chapter asks for a level 3 Mage Tower of any school.
- **Boss to colony:** each Cataclysm boss opens one research tier (idea 6).
- **Colony to boss:** colony milestones give Cataclysm eyes or summoning items.

### Pitfalls
- **Prefabs skip the build trigger.** A prefab places the hut without a work order, so it wouldn't complete a quest from idea 1.
  Reading the colony directly (idea 4) avoids this.
- **The build trigger only reaches colony managers who are online** when the hut finishes, and doesn't backfill huts that are
  already built.
- **A colony and an FTB team are separate groups.** Proposal: credit the teams of the colony's owner and officers.
- **KubeJS can't hook quests** without FTB XMod Compat, which MagicMod doesn't have. Game stages work without it: FTB Library
  falls back to entity tags.
- **Two other non-code quick wins:** army quests (2) and prefab rewards (5). Don't reward a prefab of a hut that has its own quest
  until idea 4 exists.

### Recommended shape
1. An optional FTB Quests module in Ars Kingdom, loaded only when FTB Quests is present, with one **"colony" task type** covering
   hut and level, research, citizens, happiness and source (ideas 1, 3, 4). It works with prefabs and existing colonies, and
   credits offline members when they log in.
2. An `ars_kingdom:ftb_quest` **research requirement** (idea 6), so the link runs both ways.
3. **Colony rewards** (idea 7) later.
4. Pack side: an Ars Kingdom chapter and prefab rewards through `questgen`, with a `colony()` task helper and checks for
   research ids.

### Open questions for the user
- Should colony milestones ever block the main path? MagicMod's design keeps colonies optional. Proposal: keep them optional, but
  let quests gate the top research tiers.
