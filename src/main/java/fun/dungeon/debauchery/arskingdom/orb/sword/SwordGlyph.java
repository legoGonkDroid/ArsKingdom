package fun.dungeon.debauchery.arskingdom.orb.sword;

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

/** A sword in the kingdom's color, held over the caster's head and growing while it charges, then swung in a half circle in front. */
public class SwordGlyph extends HeartGlyph {
    @Override
    protected double baseCost() {
        return AKConfig.SWORD_BASE_COST.get();
    }

    @Override
    protected double costGrowth() {
        return AKConfig.SWORD_COST_GROWTH.get();
    }

    public static double damage(int tier) {
        return AKConfig.SWORD_DAMAGE.get() + AKConfig.SWORD_DAMAGE_PER_TIER.get() * tier;
    }

    public static double length(int tier) {
        return AKConfig.SWORD_LENGTH.get() + AKConfig.SWORD_LENGTH_PER_TIER.get() * tier;
    }

    public static double height(int tier) {
        return AKConfig.SWORD_HEIGHT.get() + AKConfig.SWORD_HEIGHT_PER_TIER.get() * tier;
    }

    public static int swingTicks(int tier) {
        return (int) Math.max(4, Math.round((AKConfig.SWORD_SWING_SECONDS.get() + AKConfig.SWORD_SWING_SECONDS_PER_TIER.get() * tier) * 20));
    }

    public static double hardness(int tier) {
        return AKConfig.SWORD_HARDNESS.get() + AKConfig.SWORD_HARDNESS_PER_TIER.get() * tier;
    }

    public static double knockback(int tier) {
        return AKConfig.SWORD_KNOCKBACK.get() * Math.min(3, 1 + 0.1 * tier);
    }

    /** The sword over the head: half the first tier's length until that tier is reached. */
    private static float shownLength(int tier) {
        return (float) (tier == 0 ? length(1) / 2 : length(tier));
    }

    @Override
    public Entity createFocus(ServerPlayer caster, IColony colony, Vec3 origin, int tier) {
        return HeartSwordEntity.create(caster, BeamGlyph.color(colony), shownLength(tier), tier);
    }

    @Override
    public void tickFocus(Entity focus, ServerPlayer caster, int tier) {
        if (focus instanceof HeartSwordEntity sword && !sword.fired()) {
            sword.setLength(shownLength(tier));
            sword.setTier(tier);
            sword.holdOver(caster);
        }
    }

    @Override
    public ActiveHeartSpell fire(HeartCast cast) {
        return new SwordSpell(cast.caster(), cast.colony(), SwordStats.of(cast.tier()), cast.focus(), null);
    }

    @Override
    public ActiveHeartSpell fireCharged(HeartCast cast, SpellResolver resolver, boolean sparesBlocks) {
        SwordStats stats = SwordStats.of(cast.tier());
        return new SwordSpell(cast.caster(), cast.colony(), sparesBlocks ? stats.sparingBlocks() : stats, cast.focus(), resolver);
    }
}
