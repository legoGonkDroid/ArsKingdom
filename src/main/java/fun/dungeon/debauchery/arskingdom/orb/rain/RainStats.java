package fun.dungeon.debauchery.arskingdom.orb.rain;

import com.hollingsworth.arsnouveau.api.spell.SpellStats;
import fun.dungeon.debauchery.arskingdom.config.AKConfig;

/**
 * What a rain does. {@link #of} is a charged or orb rain of that tier, raining thicker the higher it is charged ({@link
 * RainGlyph#chargedDrops}); {@link #of(SpellStats)} an uncharged spell, whose count of projectiles is fixed per tier ({@link #uncharged}). {@code blast}: how far
 * around the block it hits a projectile breaks.
 */
public record RainStats(int tier, double radius, int drops, int ticks, double speed, double damage, double hardness, int blast,
                        boolean breaksBlocks) {
    public static RainStats of(int tier) {
        return new RainStats(tier, RainGlyph.radius(tier), RainGlyph.chargedDrops(tier), RainGlyph.ticks(tier), RainGlyph.speed(tier),
                RainGlyph.damage(tier), RainGlyph.hardness(tier), RainGlyph.blast(tier), true);
    }

    /** An uncharged cast at {@code tier} (its tier from AOE), before its other augments. */
    public static RainStats uncharged(int tier) {
        return new RainStats(tier, RainGlyph.radius(tier), RainGlyph.drops(tier), RainGlyph.ticks(tier), RainGlyph.speed(tier),
                RainGlyph.damage(tier), RainGlyph.hardness(tier), RainGlyph.blast(tier), true);
    }

    /** Sensitive on a charged rain. */
    public RainStats sparingBlocks() {
        return new RainStats(tier, radius, drops, ticks, speed, damage, hardness, blast, false);
    }

    /** Tier 1, a tier more per AOE, then Amplify, Extend Time and Accelerate on top; Sensitive breaks no blocks. */
    public static RainStats of(SpellStats stats) {
        RainStats base = uncharged(1 + (int) Math.max(0, Math.floor(stats.getAoeMultiplier())));
        int ticks = (int) Math.max(1, Math.round(base.ticks + stats.getDurationMultiplier() * AKConfig.RAIN_EXTEND_SECONDS.get() * 20));
        // More time, as many drops a second.
        int drops = (int) Math.max(1, Math.round(base.drops * (double) ticks / base.ticks));
        return new RainStats(base.tier, base.radius, drops, ticks,
                Math.max(0.1, base.speed + stats.getAccMultiplier() * AKConfig.RAIN_ACCELERATE_SPEED.get()),
                Math.max(0, base.damage + stats.getAmpMultiplier() * AKConfig.RAIN_AMPLIFY_DAMAGE.get()),
                base.hardness, base.blast, !stats.isSensitive());
    }
}
