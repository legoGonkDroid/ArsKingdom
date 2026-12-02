package fun.dungeon.debauchery.arskingdom.orb.beam;

import com.hollingsworth.arsnouveau.api.spell.SpellStats;
import com.hollingsworth.arsnouveau.common.spell.augment.AugmentPierce;
import fun.dungeon.debauchery.arskingdom.config.AKConfig;

/** What a beam does. {@link #of} is a charged or orb beam of that tier; {@link #of(SpellStats)} an uncharged spell. */
public record BeamStats(int tier, double damage, int ticks, double range, double radius, double hardness, boolean breaksBlocks) {
    public static BeamStats of(int tier) {
        return new BeamStats(tier, BeamGlyph.damage(tier), BeamGlyph.ticks(tier), BeamGlyph.range(tier), BeamGlyph.radius(tier),
                BeamGlyph.hardness(tier), true);
    }

    /** Sensitive on a charged beam. */
    public BeamStats sparingBlocks() {
        return new BeamStats(tier, damage, ticks, range, radius, hardness, false);
    }

    /**
     * Tier 1, a tier more per AOE, then Extend Time, Amplify and Pierce on top; Sensitive breaks no blocks. Read from the multipliers, so
     * other mods' stronger versions of those augments count for what they are worth.
     */
    public static BeamStats of(SpellStats stats) {
        BeamStats base = of(1 + (int) Math.max(0, Math.floor(stats.getAoeMultiplier())));
        return new BeamStats(base.tier,
                Math.max(0, base.damage + stats.getAmpMultiplier() * AKConfig.BEAM_AMPLIFY_DAMAGE.get()),
                (int) Math.max(1, Math.round(base.ticks + stats.getDurationMultiplier() * AKConfig.BEAM_EXTEND_SECONDS.get() * 20)),
                base.range + stats.getBuffCount(AugmentPierce.INSTANCE) * AKConfig.BEAM_PIERCE_RANGE.get(),
                base.radius, base.hardness, !stats.isSensitive());
    }
}
