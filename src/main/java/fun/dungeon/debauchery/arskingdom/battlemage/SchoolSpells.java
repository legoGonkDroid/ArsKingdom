package fun.dungeon.debauchery.arskingdom.battlemage;

import com.hollingsworth.arsnouveau.api.particle.timelines.ProjectileTimeline;
import com.hollingsworth.arsnouveau.api.particle.timelines.TimelineEntryData;
import com.hollingsworth.arsnouveau.api.particle.timelines.TimelineMap;
import com.hollingsworth.arsnouveau.api.registry.ParticleTimelineRegistry;
import com.hollingsworth.arsnouveau.api.spell.AbstractAugment;
import com.hollingsworth.arsnouveau.api.spell.AbstractCastMethod;
import com.hollingsworth.arsnouveau.api.spell.AbstractSpellPart;
import com.hollingsworth.arsnouveau.api.spell.Spell;
import com.hollingsworth.arsnouveau.client.particle.ParticleColor;
import com.hollingsworth.arsnouveau.common.spell.augment.AugmentAmplify;
import com.hollingsworth.arsnouveau.common.spell.augment.AugmentExtendTime;
import com.hollingsworth.arsnouveau.common.spell.effect.EffectCrush;
import com.hollingsworth.arsnouveau.common.spell.effect.EffectHarm;
import com.hollingsworth.arsnouveau.common.spell.effect.EffectIgnite;
import com.hollingsworth.arsnouveau.common.spell.effect.EffectFreeze;
import com.hollingsworth.arsnouveau.common.spell.effect.EffectKnockback;
import com.hollingsworth.arsnouveau.common.spell.effect.EffectHeal;
import com.hollingsworth.arsnouveau.common.spell.method.MethodSelf;
import com.hollingsworth.arsnouveau.common.spell.method.MethodProjectile;
import com.minecolonies.api.colony.IColony;
import fun.dungeon.debauchery.arskingdom.compat.ArsDecoBridge;
import fun.dungeon.debauchery.arskingdom.style.KingdomStyles;
import java.util.HashMap;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

/**
 * The battlemage spell of each school and tier (tier = the book tier the tower allows, 1..3). Each is a projectile
 * spell built only from glyphs that are enabled and at or below that tier, coloured in the school's dye: the spell's
 * default color and every stage of its projectile particle timeline use the dye's Ars Deco particle color, so spells
 * match the school's dyed blocks. No AOE: a battlemage never splashes citizens.
 *
 * <ul>
 *   <li>Red: Ignite + Harm (fire damage over time). Tier 2+: Extend Time on Ignite, Amplify on Harm.</li>
 *   <li>Blue: Freeze + Harm (slows enemies). Tier 2+: Extend Time on Freeze, Amplify on Harm. (Not Snare: it costs
 *   100 mana on its own.)</li>
 *   <li>Green: Knockback + Harm (crowd control). Tier 2+: Crush (a tier-2 glyph) first, Amplify on Harm; tier 3 also
 *   Amplify on Crush.</li>
 *   <li>Purple: Harm + Amplify (highest raw arcane damage), one more Amplify per tier.</li>
 * </ul>
 * Every attack also gets {@link BattlemageTuning#bonusAmplify()} extra Amplify on its Harm (config), and costs the
 * battlemage {@link BattlemageTuning#manaCostMultiplier()} of Ars's mana cost.
 *
 * <p>The heal spell (Self + Heal + one Amplify per tier above 1) is cast below
 * {@link BattlemageTuning#healBelow()} health. Heal is a tier-2 glyph; battlemages may use it at every tier.
 *
 * <p>Glyph and Ars Kingdom configs are read when a spell is first built, so the cache is cleared on server start and
 * on config reload.
 */
public final class SchoolSpells {
    public static final int MAX_TIER = 3;

    private static final Map<MageSchool, Spell[]> CACHE = new EnumMap<>(MageSchool.class);
    private static final Spell[] HEAL_CACHE = new Spell[MAX_TIER];

    private SchoolSpells() {
    }

    /** The school's spell for {@code tier} (clamped to 1..3); empty if Projectile itself isn't allowed. */
    public static synchronized Spell get(MageSchool school, int tier) {
        int t = Math.max(1, Math.min(MAX_TIER, tier));
        Spell[] spells = CACHE.computeIfAbsent(school, s -> new Spell[MAX_TIER]);
        if (spells[t - 1] == null) {
            spells[t - 1] = build(school, t);
        }
        return spells[t - 1];
    }

    /** Mana an emulated bolt costs (the fallback when no Ars spell can be cast). */
    public static final int BOLT_MANA = 10;

    /** Mana one battlemage attack needs at this tier: the spell's cost (scaled by the config), or the emulated bolt's. */
    public static int attackCost(MageSchool school, int tier) {
        Spell spell = get(school, tier);
        return spell.isEmpty() ? BOLT_MANA : BattlemageTuning.manaCost(spell.getCost());
    }

    /** Health the fallback heal restores when the Ars heal spell can't be cast. */
    public static float fallbackHeal(int tier) {
        return 3.0f * Math.max(1, Math.min(MAX_TIER, tier));
    }

    /** The self-heal spell for {@code tier}: Self + Heal + one Amplify per tier above 1. Empty if Self or Heal is disabled. */
    public static synchronized Spell heal(int tier) {
        int t = Math.max(1, Math.min(MAX_TIER, tier));
        if (HEAL_CACHE[t - 1] == null) {
            List<AbstractSpellPart> parts = new ArrayList<>();
            parts.add(MethodSelf.INSTANCE);
            parts.add(EffectHeal.INSTANCE);
            amplify(parts, t - 1);
            boolean usable = MethodSelf.INSTANCE.isEnabled() && EffectHeal.INSTANCE.isEnabled();
            if (usable && !AugmentAmplify.INSTANCE.isEnabled()) {
                parts.removeIf(p -> p == AugmentAmplify.INSTANCE);
            }
            HEAL_CACHE[t - 1] = usable ? new Spell(parts).withName("Battlemage heal (tier " + t + ")") : new Spell();
        }
        return HEAL_CACHE[t - 1];
    }

    /** Mana the self-heal costs at this tier. */
    public static int healCost(int tier) {
        Spell spell = heal(tier);
        return spell.isEmpty() ? BOLT_MANA * 2 : BattlemageTuning.manaCost(spell.getCost());
    }

    /** The full recipe before filtering by tier and enabled glyphs. */
    public static List<AbstractSpellPart> recipe(MageSchool school, int tier) {
        List<AbstractSpellPart> parts = new ArrayList<>();
        parts.add(MethodProjectile.INSTANCE);
        switch (school) {
            case RED -> {
                parts.add(EffectIgnite.INSTANCE);
                if (tier >= 2) {
                    parts.add(AugmentExtendTime.INSTANCE);
                }
                parts.add(EffectHarm.INSTANCE);
                amplify(parts, tier - 1 + BattlemageTuning.bonusAmplify());
            }
            case BLUE -> {
                parts.add(EffectFreeze.INSTANCE);
                if (tier >= 2) {
                    parts.add(AugmentExtendTime.INSTANCE);
                }
                parts.add(EffectHarm.INSTANCE);
                amplify(parts, tier - 1 + BattlemageTuning.bonusAmplify());
            }
            case GREEN -> {
                if (tier >= 2) {
                    parts.add(EffectCrush.INSTANCE);
                    amplify(parts, tier >= 3 ? 1 : 0);
                }
                parts.add(EffectKnockback.INSTANCE);
                parts.add(EffectHarm.INSTANCE);
                amplify(parts, tier - 1 + BattlemageTuning.bonusAmplify());
            }
            case PURPLE -> {
                parts.add(EffectHarm.INSTANCE);
                amplify(parts, tier + BattlemageTuning.bonusAmplify());
            }
        }
        return parts;
    }

    private static void amplify(List<AbstractSpellPart> parts, int count) {
        for (int i = 0; i < count; i++) {
            parts.add(AugmentAmplify.INSTANCE);
        }
    }

    /** Whether a glyph may be used at this tier: enabled in its config and at or below the tier. */
    public static boolean allowed(AbstractSpellPart part, int tier) {
        return part.isEnabled() && part.getConfigTier().value <= tier;
    }

    /**
     * Drops glyphs that aren't allowed. An effect that is dropped takes its augments with it; without an allowed cast
     * method (Projectile) the spell is empty and the battlemage falls back to an emulated bolt.
     */
    public static List<AbstractSpellPart> filter(List<AbstractSpellPart> recipe, int tier) {
        List<AbstractSpellPart> out = new ArrayList<>();
        boolean skipping = false;
        for (AbstractSpellPart part : recipe) {
            if (part instanceof AbstractAugment) {
                if (!skipping && !out.isEmpty() && allowed(part, tier)) {
                    out.add(part);
                }
                continue;
            }
            skipping = !allowed(part, tier);
            if (part instanceof AbstractCastMethod && skipping) {
                return List.of();
            }
            if (!skipping) {
                out.add(part);
            }
        }
        return out.size() > 1 ? out : List.of();
    }

    public static ParticleColor color(MageSchool school) {
        return ArsDecoBridge.particleColor(school.dye());
    }

    private static Spell build(MageSchool school, int tier) {
        List<AbstractSpellPart> parts = filter(recipe(school, tier), tier);
        if (parts.isEmpty()) {
            return new Spell();
        }
        ParticleColor color = color(school);
        ProjectileTimeline timeline = new ProjectileTimeline();
        for (TimelineEntryData entry : List.of(timeline.onSpawnEffect, timeline.trailEffect, timeline.onResolvingEffect, timeline.flairEffect)) {
            if (entry != null && entry.particleOptions() != null) {
                entry.particleOptions().colorProp().particleColor = color;
            }
        }
        TimelineMap timelines = new TimelineMap().put(ParticleTimelineRegistry.PROJECTILE_TIMELINE.get(), timeline);
        return new Spell(parts).withName("Battlemage (" + school.id() + ", tier " + tier + ")").withColor(color).withTimeline(timelines);
    }

    private record StyledKey(int colony, ResourceKey<Level> dimension, int version, boolean heal, MageSchool school, int tier) {
    }

    private static final Map<StyledKey, Spell> STYLED = new HashMap<>();

    /** The school's attack for {@code tier} as its colony styles it (in the school's color). */
    public static Spell get(MageSchool school, int tier, @Nullable IColony colony) {
        return styled(get(school, tier), false, school, tier, colony);
    }

    /** The self-heal for {@code tier} as the colony styles it (in the school's color). */
    public static Spell heal(int tier, MageSchool school, @Nullable IColony colony) {
        return styled(heal(tier), true, school, tier, colony);
    }

    private static synchronized Spell styled(Spell spell, boolean heal, MageSchool school, int tier, @Nullable IColony colony) {
        int version = KingdomStyles.get(colony).version();
        if (colony == null || version == 0 || spell.isEmpty()) {
            return spell;
        }
        StyledKey key = new StyledKey(colony.getID(), colony.getDimension(), version, heal, school, tier);
        Spell styled = STYLED.get(key);
        if (styled == null) {
            STYLED.keySet().removeIf(k -> k.colony == key.colony && k.dimension.equals(key.dimension) && k.version != version);
            styled = KingdomStyles.styled(colony, spell, color(school));
            STYLED.put(key, styled);
        }
        return styled;
    }

    /** Glyph configs may have changed: rebuild spells on next use. */
    public static synchronized void invalidate() {
        CACHE.clear();
        STYLED.clear();
        java.util.Arrays.fill(HEAL_CACHE, null);
    }

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        invalidate();
    }
}
