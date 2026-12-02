package fun.dungeon.debauchery.arskingdom.orb.rain;

import com.hollingsworth.arsnouveau.api.spell.SpellResolver;
import com.minecolonies.api.colony.IColony;
import fun.dungeon.debauchery.arskingdom.config.AKConfig;
import fun.dungeon.debauchery.arskingdom.orb.beam.BeamGlyph;
import fun.dungeon.debauchery.arskingdom.orb.glyph.ActiveHeartSpell;
import fun.dungeon.debauchery.arskingdom.orb.glyph.HeartCast;
import fun.dungeon.debauchery.arskingdom.orb.glyph.HeartGlyph;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** A circle high above where it was cast, growing while it charges; let go, it rains projectiles over the ground beneath. */
public class RainGlyph extends HeartGlyph {
    @Override
    protected double baseCost() {
        return AKConfig.RAIN_BASE_COST.get();
    }

    @Override
    protected double costGrowth() {
        return AKConfig.RAIN_COST_GROWTH.get();
    }

    public static double height() {
        return AKConfig.RAIN_HEIGHT.get();
    }

    public static double radius(int tier) {
        return AKConfig.RAIN_RADIUS.get() + AKConfig.RAIN_RADIUS_PER_TIER.get() * tier;
    }

    /** An uncharged cast's projectiles in all. */
    public static int drops(int tier) {
        return (int) Math.max(1, Math.round(AKConfig.RAIN_DROPS.get() + AKConfig.RAIN_DROPS_PER_TIER.get() * tier));
    }

    /** A charged cast's projectiles per 100 blocks of area per second: thicker with every tier. */
    public static double density(int tier) {
        return AKConfig.RAIN_DENSITY.get() + AKConfig.RAIN_DENSITY_PER_TIER.get() * tier;
    }

    /** A charged cast's projectiles in all: its density over the circle's area for its duration, within the per-second cap. */
    public static int chargedDrops(int tier) {
        double seconds = ticks(tier) / 20.0;
        double perSecond = density(tier) / 100 * Math.PI * radius(tier) * radius(tier);
        return (int) Math.max(1, Math.round(Math.min(perSecond, AKConfig.RAIN_MAX_DROPS_PER_SECOND.get()) * seconds));
    }

    public static int ticks(int tier) {
        return (int) Math.max(1, Math.round((AKConfig.RAIN_SECONDS.get() + AKConfig.RAIN_SECONDS_PER_TIER.get() * tier) * 20));
    }

    public static double speed(int tier) {
        return AKConfig.RAIN_SPEED.get() + AKConfig.RAIN_SPEED_PER_TIER.get() * tier;
    }

    public static double damage(int tier) {
        return AKConfig.RAIN_DAMAGE.get() + AKConfig.RAIN_DAMAGE_PER_TIER.get() * tier;
    }

    public static double hardness(int tier) {
        return AKConfig.RAIN_HARDNESS.get() + AKConfig.RAIN_HARDNESS_PER_TIER.get() * tier;
    }

    public static int blast(int tier) {
        return (int) Math.floor(AKConfig.RAIN_BLAST_PER_TIER.get() * tier);
    }

    /** The circle while charging: half the first tier's size until that tier is reached. */
    private static float shownRadius(int tier) {
        return (float) (tier == 0 ? radius(1) / 2 : radius(tier));
    }

    @Override
    public Entity createFocus(ServerPlayer caster, IColony colony, Vec3 origin, int tier) {
        return HeartRainEntity.create(caster, origin, BeamGlyph.color(colony), shownRadius(tier), (float) height(), tier);
    }

    @Override
    public void tickFocus(Entity focus, ServerPlayer caster, int tier) {
        if (focus instanceof HeartRainEntity rain && !rain.fired()) {
            rain.setRadius(shownRadius(tier));
            rain.setTier(tier);
        }
    }

    @Override
    public ActiveHeartSpell fire(HeartCast cast) {
        return new RainSpell(cast.caster(), cast.colony(), cast.origin(), RainStats.of(cast.tier()), cast.focus(), null);
    }

    @Override
    public ActiveHeartSpell fireCharged(HeartCast cast, SpellResolver resolver, boolean sparesBlocks) {
        RainStats stats = RainStats.of(cast.tier());
        return new RainSpell(cast.caster(), cast.colony(), cast.origin(), sparesBlocks ? stats.sparingBlocks() : stats, cast.focus(), resolver);
    }
}
