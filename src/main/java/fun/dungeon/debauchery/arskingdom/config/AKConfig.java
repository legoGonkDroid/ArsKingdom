package fun.dungeon.debauchery.arskingdom.config;

import fun.dungeon.debauchery.arskingdom.colony.BuildingColors;
import fun.dungeon.debauchery.arskingdom.colony.ColonyDye;
import java.util.List;
import fun.dungeon.debauchery.arskingdom.source.OverflowAlgorithm;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Server config. The rule values are the defaults used until a colony has a Source Sanctum,
 * whose rules tab then overrides them per colony; the other sections tune the keeper, battlemages and crafting.
 */
public final class AKConfig {
    public static final ModConfigSpec SPEC;

    public static final ModConfigSpec.BooleanValue DYE_MACHINES;
    public static final ModConfigSpec.BooleanValue DYE_DECOR;
    public static final ModConfigSpec.BooleanValue OVERRIDE_CUSTOM_COLORS;
    public static final ModConfigSpec.BooleanValue UNDYE_ON_LEAVE;
    public static final ModConfigSpec.BooleanValue RECOLOR_TRANSFER_PARTICLES;
    public static final ModConfigSpec.BooleanValue RECOLOR_RITUALS;
    public static final ModConfigSpec.BooleanValue DYE_LIGHTS;
    public static final ModConfigSpec.BooleanValue SKIP_ARCHWOOD_DUPLICATES;
    public static final ModConfigSpec.IntValue IMBUEMENT_LEVEL_2_ABOVE;
    public static final ModConfigSpec.IntValue IMBUEMENT_LEVEL_3_ABOVE;
    public static final ModConfigSpec.IntValue ARTIFICER_LEVEL_2_ABOVE;
    public static final ModConfigSpec.BooleanValue ARTIFICER_ARS_NOUVEAU_ONLY;
    public static final ModConfigSpec.IntValue ARTIFICER_LEVEL_3_ABOVE;
    public static final ModConfigSpec.EnumValue<OverflowAlgorithm> OVERFLOW_ALGORITHM;
    public static final ModConfigSpec.IntValue OVERFLOW_PER_JAR;
    public static final ModConfigSpec.DoubleValue KEEPER_EFFICIENCY;
    public static final ModConfigSpec.ConfigValue<List<? extends Integer>> SANCTUM_BASE_CAPACITY;
    public static final ModConfigSpec.ConfigValue<List<? extends Integer>> SANCTUM_CAPACITY_PER_CITIZEN;
    public static final ModConfigSpec.ConfigValue<List<? extends Double>> SANCTUM_GENERATION_MULTIPLIER;
    public static final ModConfigSpec.DoubleValue SOURCEBERRY_FOOD_MULTIPLIER;
    public static final ModConfigSpec.IntValue SOURCE_WAIT_BLOCKED_SECONDS;
    public static final ModConfigSpec.IntValue BATTLEMAGE_ATTACK_DELAY;
    public static final ModConfigSpec.IntValue BATTLEMAGE_BONUS_AMPLIFY;
    public static final ModConfigSpec.DoubleValue BATTLEMAGE_MANA_COST_MULTIPLIER;
    public static final ModConfigSpec.DoubleValue BATTLEMAGE_HEAL_BELOW;
    public static final ModConfigSpec.IntValue BATTLEMAGE_KITE_DISTANCE;
    public static final ModConfigSpec.DoubleValue BATTLEMAGE_RESUME_MANA;
    public static final ModConfigSpec.DoubleValue ORB_TIER_SECONDS;
    public static final ModConfigSpec.DoubleValue ORB_HOLD_SECONDS;
    public static final ModConfigSpec.DoubleValue ORB_CHARGE_SLOW;
    public static final ModConfigSpec.IntValue ORB_MAX_TIER;
    public static final ModConfigSpec.BooleanValue ORB_ANY_DIMENSION;
    public static final ModConfigSpec.BooleanValue ORB_FRIENDLY_FIRE;
    public static final ModConfigSpec.DoubleValue BEAM_DAMAGE;
    public static final ModConfigSpec.DoubleValue BEAM_DAMAGE_PER_TIER;
    public static final ModConfigSpec.DoubleValue BEAM_SECONDS;
    public static final ModConfigSpec.DoubleValue BEAM_SECONDS_PER_TIER;
    public static final ModConfigSpec.DoubleValue BEAM_RANGE;
    public static final ModConfigSpec.DoubleValue BEAM_RANGE_PER_TIER;
    public static final ModConfigSpec.DoubleValue BEAM_RADIUS;
    public static final ModConfigSpec.DoubleValue BEAM_RADIUS_PER_TIER;
    public static final ModConfigSpec.DoubleValue BEAM_HARDNESS;
    public static final ModConfigSpec.DoubleValue BEAM_HARDNESS_PER_TIER;
    public static final ModConfigSpec.DoubleValue BEAM_EXTEND_SECONDS;
    public static final ModConfigSpec.DoubleValue BEAM_AMPLIFY_DAMAGE;
    public static final ModConfigSpec.DoubleValue BEAM_PIERCE_RANGE;
    public static final ModConfigSpec.BooleanValue BEAM_DESTROYS_BLOCKS;
    public static final ModConfigSpec.BooleanValue BEAM_DESTROYS_BLOCK_ENTITIES;
    public static final ModConfigSpec.BooleanValue BEAM_DROPS;
    public static final ModConfigSpec.BooleanValue BEAM_SPARES_OWN_COLONY;
    public static final ModConfigSpec.DoubleValue BEAM_BASE_COST;
    public static final ModConfigSpec.DoubleValue BEAM_COST_GROWTH;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> TEAM_COLOR_DYES;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> BUILDING_COLORS;
    public static final ModConfigSpec.IntValue SWEEP_CHUNKS_PER_TICK;
    public static final ModConfigSpec.IntValue BACKSTOP_SWEEP_MINUTES;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();

        b.comment("Default colony rules, used until a colony builds a Source Sanctum.").push("rules");
        DYE_MACHINES = b.comment("Dye functional Ars blocks (jars, relays, sourcelinks, braziers, turrets, apparatus) in the colony color.")
                .define("dye_machines", true);
        DYE_DECOR = b.comment("Dye Ars decor blocks (sourcestone, archwood, sconces, grates) in the colony color.")
                .define("dye_decor", true);
        OVERRIDE_CUSTOM_COLORS = b.comment("Also repaint blocks that a player dyed by hand.")
                .define("override_custom_colors", false);
        UNDYE_ON_LEAVE = b.comment("Remove the colony dye when a block leaves the colony or the colony is deleted.")
                .define("undye_on_leave", true);
        RECOLOR_TRANSFER_PARTICLES = b.comment("Source transfer particles from a dyed jar use the jar's dye color.")
                .define("recolor_transfer_particles", true);
        RECOLOR_RITUALS = b.comment("Ritual particles on a dyed brazier use the brazier's dye color.")
                .define("recolor_rituals", true);
        DYE_LIGHTS = b.comment("Give magelight torches, sconce flames and mage lights the colony color (Ars's own light color, not a tint).")
                .define("dye_lights", true);
        BUILDING_COLORS = b.comment("Building types that keep their own color inside their bounds instead of the colony color",
                        "(e.g. Mage Towers in their school's color). Each type has its own toggle in the Source Sanctum.",
                        "Types: ars_kingdom:mage_towers")
                .defineListAllowEmpty("building_colors", List.of("ars_kingdom:mage_towers"), () -> "ars_kingdom:mage_towers",
                        o -> o instanceof String str && str.contains(":"));
        b.pop();

        b.comment("Colony color: each MineColonies team color maps to one of the 16 dye colors.").push("colors");
        TEAM_COLOR_DYES = b.comment("Entries are TEAM_COLOR=dye. Use 'none' (or leave a color out) for no colony dye: Ars blocks keep their",
                        "native purple look. By default DARK_PURPLE is 'none', so WHITE dyes blocks white.",
                        "Team colors: BLACK, DARK_BLUE, DARK_GREEN, DARK_AQUA, DARK_RED, DARK_PURPLE, GOLD, GRAY,",
                        "DARK_GRAY, BLUE, GREEN, AQUA, RED, LIGHT_PURPLE, YELLOW, WHITE (MineColonies' default team color).")
                .defineListAllowEmpty("team_color_dyes", ColonyDye.DEFAULT_MAP, () -> "DARK_PURPLE=none",
                        o -> o instanceof String str && str.contains("="));
        b.pop();

        b.comment("Colony dye sweeps: re-checking every Ars block in a colony's chunks.",
                "Sweeps run after team color changes, finished builds, new claims, colony deletion and config changes,",
                "and when an out-of-date chunk loads.").push("sweeps");
        SWEEP_CHUNKS_PER_TICK = b.comment("How many chunks a sweep processes per server tick.")
                .defineInRange("sweep_chunks_per_tick", 2, 1, 64);
        BACKSTOP_SWEEP_MINUTES = b.comment("Every this many minutes, re-sweep all loaded colony chunks to catch anything missed",
                        "(e.g. decorations placed by builders, blocks changed by other mods). 0 disables it.")
                .defineInRange("backstop_sweep_minutes", 30, 0, 24 * 60);
        b.pop();

        b.comment("Colony source store: the Heart of the Kingdom (M3a). Lists are indexed by Source Sanctum level 0-5",
                "(0 = no Sanctum). Capacity = (base + citizens x per_citizen) x (1 + Sanctum Capacity research).").push("source_store");
        SANCTUM_BASE_CAPACITY = b.comment("Heart capacity by Sanctum level, before citizens.")
                .defineList("base_capacity", List.of(10_000, 25_000, 100_000, 500_000, 2_500_000, 25_000_000),
                        () -> 0, o -> o instanceof Integer i && i >= 0);
        SANCTUM_CAPACITY_PER_CITIZEN = b.comment("Capacity each citizen adds, by Sanctum level.")
                .defineList("capacity_per_citizen", List.of(0, 500, 1_500, 5_000, 20_000, 100_000),
                        () -> 0, o -> o instanceof Integer i && i >= 0);
        SANCTUM_GENERATION_MULTIPLIER = b.comment("Source the keeper makes per item, multiplied by this, by Sanctum level.")
                .defineList("generation_multiplier", List.of(1.0, 1.0, 1.5, 2.0, 3.0, 5.0),
                        () -> 1.0, o -> o instanceof Double d && d >= 0);
        SOURCEBERRY_FOOD_MULTIPLIER = b.comment("Foods in #ars_kingdom:sanctum/sourceberry_foods are worth this many times their Mycelial value.")
                .defineInRange("sourceberry_food_multiplier", 3.0, 0.0, 100.0);
        SOURCE_WAIT_BLOCKED_SECONDS = b.comment("A citizen waiting this long for source from the Heart shows a blocking message.")
                .defineInRange("source_wait_blocked_seconds", 60, 1, 3600);
        OVERFLOW_ALGORITHM = b.comment("Where source the keeper makes goes once the Heart is full: which of the colony's source jars (any jar in its",
                        "loaded claimed chunks, in a building or not) gets it. ROUND_ROBIN: each jar in turn gets overflow_per_jar.",
                        "NONE: nowhere; the keeper stops while the Heart is full.")
                .defineEnum("overflow_algorithm", OverflowAlgorithm.ROUND_ROBIN);
        OVERFLOW_PER_JAR = b.comment("Source a jar gets per turn.")
                .defineInRange("overflow_per_jar", 1000, 1, 1_000_000);
        b.pop();

        b.comment("Source Sanctum keeper.").push("keeper");
        KEEPER_EFFICIENCY = b.comment("Multiplier on the source a keeper makes per fuel item.",
                        "Base: burn time / 12 (as Ars's Volcanic Sourcelink; coal = 133), x Sanctum level x (1 + Mana / 50).")
                .defineInRange("keeper_efficiency", 1.0, 0.0, 100.0);
        b.pop();

        b.comment("Battlemages (Mage Towers).").push("battlemage");
        BATTLEMAGE_ATTACK_DELAY = b.comment("Ticks between casts with no Focus skill; Focus shortens it, down to half.")
                .defineInRange("attack_delay", 40, 5, 200);
        BATTLEMAGE_BONUS_AMPLIFY = b.comment("Extra Amplify augments on every battlemage attack spell, at every tier (each: +2 Harm damage).")
                .defineInRange("bonus_amplify", 1, 0, 5);
        BATTLEMAGE_MANA_COST_MULTIPLIER = b.comment("Battlemage spells cost this fraction of their Ars mana cost.")
                .defineInRange("mana_cost_multiplier", 0.5, 0.0, 10.0);
        BATTLEMAGE_HEAL_BELOW = b.comment("A battlemage heals itself (Ars Heal on Self) instead of attacking below this fraction of its health. 0 = never.")
                .defineInRange("heal_below", 0.5, 0.0, 1.0);
        BATTLEMAGE_KITE_DISTANCE = b.comment("A battlemage steps back from any enemy closer than this many blocks (except when holding a position).")
                .defineInRange("kite_distance", 6, 0, 16);
        BATTLEMAGE_RESUME_MANA = b.comment("A battlemage out of mana falls back to its tower and returns to the fight at this fraction of its max mana.")
                .defineInRange("resume_mana", 0.5, 0.0, 1.0);
        b.pop();

        b.push("crafting");
        SKIP_ARCHWOOD_DUPLICATES = b.comment("Don't import Ars machine recipes for items an Archwood Colonies crafter recipe already makes.")
                .define("skip_archwood_duplicates", true);
        IMBUEMENT_LEVEL_2_ABOVE = b.comment("Imbuement recipes costing more source than this need an Imbuement Hall of level 2.",
                        "Read when recipes are imported (server start, /reload).")
                .defineInRange("imbuement_level_2_above", 2000, 0, Integer.MAX_VALUE);
        IMBUEMENT_LEVEL_3_ABOVE = b.comment("Imbuement recipes costing more source than this need an Imbuement Hall of level 3.")
                .defineInRange("imbuement_level_3_above", 5000, 0, Integer.MAX_VALUE);
        ARTIFICER_LEVEL_2_ABOVE = b.comment("Enchanting Apparatus recipes costing more source than this need an Artificer's Hall of level 2.",
                        "Read when recipes are imported (server start, /reload).")
                .defineInRange("artificer_level_2_above", 5000, 0, Integer.MAX_VALUE);
        ARTIFICER_LEVEL_3_ABOVE = b.comment("Enchanting Apparatus recipes costing more source than this need an Artificer's Hall of level 3.")
                .defineInRange("artificer_level_3_above", 10000, 0, Integer.MAX_VALUE);
        ARTIFICER_ARS_NOUVEAU_ONLY = b.comment("Only give the Artificer the apparatus recipes Ars Nouveau itself ships (not addons' or other mods'),",
                        "judged by the mod jar the recipe file comes from. Read when recipes are imported (server start, /reload).")
                .define("artificer_ars_nouveau_only", false);
        b.pop();

        b.comment("The Orb: big charged spells paid with a Heart's source.").push("orb");
        ORB_TIER_SECONDS = b.comment("Seconds of charging per tier.").defineInRange("tier_seconds", 0.5, 0.05, 600.0);
        ORB_HOLD_SECONDS = b.comment("A charged spell goes off by itself this many seconds after the key is released.")
                .defineInRange("hold_seconds", 10.0, 0.05, 3600.0);
        ORB_CHARGE_SLOW = b.comment("How much slower a charging player walks (0.7 = 70% slower).").defineInRange("charge_slow", 0.7, 0.0, 1.0);
        ORB_MAX_TIER = b.comment("Highest tier a spell can be charged to. 0 = no limit but the Heart's source.")
                .defineInRange("max_tier", 0, 0, 10_000);
        ORB_ANY_DIMENSION = b.comment("Orbs work in every dimension, not only their colony's.").define("any_dimension", true);
        ORB_FRIENDLY_FIRE = b.comment("Heart spells hurt everyone but their caster. Off: they spare the colony's citizens and members, teammates,",
                "their pets and summons, and other players while PvP is off.").define("friendly_fire", false);
        b.comment("Beam heart glyph. Each value grows by its per_tier with every tier, the first included.").push("beam");
        BEAM_BASE_COST = b.comment("Source the first tier costs.").defineInRange("base_cost", 5000.0, 1.0, 1.0e9);
        BEAM_COST_GROWTH = b.comment("Each tier costs this many times the one before.").defineInRange("cost_growth", 1.5, 1.0, 100.0);
        BEAM_DAMAGE = b.comment("Damage, twice a second.").defineInRange("damage", 4.0, 0.0, 1.0e6);
        BEAM_DAMAGE_PER_TIER = b.defineInRange("damage_per_tier", 2.0, 0.0, 1.0e6);
        BEAM_SECONDS = b.comment("How long it lasts.").defineInRange("seconds", 3.0, 0.05, 600.0);
        BEAM_SECONDS_PER_TIER = b.defineInRange("seconds_per_tier", 0.5, 0.0, 600.0);
        BEAM_RANGE = b.comment("Blocks; it never reaches into unloaded chunks.").defineInRange("range", 16.0, 1.0, 512.0);
        BEAM_RANGE_PER_TIER = b.defineInRange("range_per_tier", 6.0, 0.0, 512.0);
        BEAM_RADIUS = b.comment("Blocks.").defineInRange("radius", 0.5, 0.1, 32.0);
        BEAM_RADIUS_PER_TIER = b.defineInRange("radius_per_tier", 0.2, 0.0, 32.0);
        BEAM_HARDNESS = b.comment("Hardest block it breaks (stone 1.5, deepslate 3, obsidian 50).").defineInRange("hardness", 2.0, 0.0, 1.0e6);
        BEAM_HARDNESS_PER_TIER = b.defineInRange("hardness_per_tier", 2.5, 0.0, 1.0e6);
        BEAM_EXTEND_SECONDS = b.comment("Beam form: seconds each Extend Time adds.").defineInRange("extend_seconds", 2.0, 0.0, 600.0);
        BEAM_AMPLIFY_DAMAGE = b.comment("Beam form: damage each Amplify adds.").defineInRange("amplify_damage", 3.0, 0.0, 1.0e6);
        BEAM_PIERCE_RANGE = b.comment("Beam form: blocks of range each Pierce adds.").defineInRange("pierce_range", 8.0, 0.0, 512.0);
        BEAM_DESTROYS_BLOCKS = b.comment("Off: blocks stop it.").define("destroys_blocks", true);
        BEAM_DESTROYS_BLOCK_ENTITIES = b.comment("Also chests, machines and so on (never colony huts or a Heart).").define("destroys_block_entities", false);
        BEAM_DROPS = b.comment("Broken blocks drop their items.").define("drops", false);
        BEAM_SPARES_OWN_COLONY = b.comment("It breaks nothing on the land of the colony that pays for it.").define("spares_own_colony", true);
        b.pop();
        b.pop();

        SPEC = b.build();
    }

    /** Whether a colored building type is on by default (no Sanctum, or a new Sanctum's starting value). */
    public static boolean buildingColorDefault(BuildingColors.Entry entry) {
        List<? extends String> ids = SPEC.isLoaded() ? BUILDING_COLORS.get() : BUILDING_COLORS.getDefault();
        return ids.contains(entry.id().toString());
    }

    private AKConfig() {
    }
}
