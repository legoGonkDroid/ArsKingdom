package fun.dungeon.debauchery.arskingdom.orb.beam;

import com.hollingsworth.arsnouveau.api.spell.SpellResolver;
import com.minecolonies.api.colony.IColony;
import fun.dungeon.debauchery.arskingdom.colony.ColonyDye;
import fun.dungeon.debauchery.arskingdom.compat.ArsLightBridge;
import fun.dungeon.debauchery.arskingdom.config.AKConfig;
import fun.dungeon.debauchery.arskingdom.orb.glyph.ActiveHeartSpell;
import fun.dungeon.debauchery.arskingdom.orb.glyph.HeartCast;
import fun.dungeon.debauchery.arskingdom.orb.glyph.HeartGlyph;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** A beam from where charging started, pointing wherever its caster looks, through a rune circle in the kingdom's color. */
public class BeamGlyph extends HeartGlyph {
    @Override
    protected double baseCost() {
        return AKConfig.BEAM_BASE_COST.get();
    }

    @Override
    protected double costGrowth() {
        return AKConfig.BEAM_COST_GROWTH.get();
    }

    public static double damage(int tier) {
        return AKConfig.BEAM_DAMAGE.get() + AKConfig.BEAM_DAMAGE_PER_TIER.get() * tier;
    }

    public static int ticks(int tier) {
        return (int) Math.max(1, Math.round((AKConfig.BEAM_SECONDS.get() + AKConfig.BEAM_SECONDS_PER_TIER.get() * tier) * 20));
    }

    public static double range(int tier) {
        return AKConfig.BEAM_RANGE.get() + AKConfig.BEAM_RANGE_PER_TIER.get() * tier;
    }

    public static double radius(int tier) {
        return AKConfig.BEAM_RADIUS.get() + AKConfig.BEAM_RADIUS_PER_TIER.get() * tier;
    }

    public static double hardness(int tier) {
        return AKConfig.BEAM_HARDNESS.get() + AKConfig.BEAM_HARDNESS_PER_TIER.get() * tier;
    }

    /** The kingdom's color, as its magelights have it. */
    public static int color(IColony colony) {
        return ColonyDye.colonyDye(colony).map(ArsLightBridge::rgbFor).orElseGet(ArsLightBridge::defaultRgb);
    }

    /** The circle: half the first tier's size until that tier is reached. */
    private static float shownRadius(int tier) {
        return (float) (tier == 0 ? radius(1) / 2 : radius(tier));
    }

    @Override
    public Entity createFocus(ServerPlayer caster, IColony colony, Vec3 origin, int tier) {
        return HeartBeamEntity.create(caster, origin, color(colony), shownRadius(tier), tier);
    }

    @Override
    public void tickFocus(Entity focus, ServerPlayer caster, int tier) {
        if (focus instanceof HeartBeamEntity beam) {
            beam.setRadius(shownRadius(tier));
            beam.setTier(tier);
            beam.face(caster);
        }
    }

    @Override
    public ActiveHeartSpell fireCharged(HeartCast cast, SpellResolver resolver, boolean sparesBlocks) {
        BeamStats stats = BeamStats.of(cast.tier());
        return new BeamSpell(cast.caster(), cast.colony(), cast.origin(), sparesBlocks ? stats.sparingBlocks() : stats, cast.focus(), resolver);
    }

    @Override
    public ActiveHeartSpell fire(HeartCast cast) {
        return new BeamSpell(cast.caster(), cast.colony(), cast.origin(), BeamStats.of(cast.tier()), cast.focus(), null);
    }
}
