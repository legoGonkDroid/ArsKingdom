package fun.dungeon.debauchery.arskingdom.orb.glyph;

import fun.dungeon.debauchery.arskingdom.registry.AKHeartGlyphs;
import com.hollingsworth.arsnouveau.api.spell.SpellResolver;
import com.minecolonies.api.colony.IColony;
import net.minecraft.Util;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * A spell an orb can hold. Heart glyphs have their own registry ({@link AKHeartGlyphs}), not Ars's, so they never show up in a
 * spellbook. Each tier costs {@code base x growth^(tier - 1)} source, while what a tier gives should grow linearly.
 */
public abstract class HeartGlyph {
    protected abstract double baseCost();

    protected abstract double costGrowth();

    /** Starts the spell. It is ticked until it ends or the caster can no longer keep it up. */
    public abstract ActiveHeartSpell fire(HeartCast cast);

    /**
     * Starts the spell of a cast with Charge on it: as {@link #fire}, with the rest of the spell ({@code resolver}) resolving on what it
     * hits. {@code sparesBlocks}: Sensitive was on it.
     */
    public abstract ActiveHeartSpell fireCharged(HeartCast cast, SpellResolver resolver, boolean sparesBlocks);

    /** What shows where the spell is charged, until it is over; null for nothing. The session spawns and discards it. */
    public @Nullable Entity createFocus(ServerPlayer caster, IColony colony, Vec3 origin, int tier) {
        return null;
    }

    /** Every tick, charging to firing. */
    public void tickFocus(Entity focus, ServerPlayer caster, int tier) {
    }

    /** Source the given tier (1 and up) costs on top of the tiers before it; saturates far above what a Heart can hold. */
    public final long costOfTier(int tier) {
        return costOfTier(tier, baseCost(), costGrowth());
    }

    /** The cost formula, with the double-to-long cast saturating at {@code Long.MAX_VALUE}. */
    public static long costOfTier(int tier, double base, double growth) {
        return Math.max(1L, Math.round(base * Math.pow(growth, Math.max(0, tier - 1))));
    }

    public final ResourceLocation id() {
        return AKHeartGlyphs.REGISTRY.getKey(this);
    }

    public final Component name() {
        return Component.translatable(Util.makeDescriptionId("heart_glyph", id()));
    }
}
