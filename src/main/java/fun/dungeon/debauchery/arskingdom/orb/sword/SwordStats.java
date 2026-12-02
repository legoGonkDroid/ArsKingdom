package fun.dungeon.debauchery.arskingdom.orb.sword;

import com.hollingsworth.arsnouveau.api.spell.SpellStats;
import com.hollingsworth.arsnouveau.common.spell.augment.AugmentPierce;
import fun.dungeon.debauchery.arskingdom.config.AKConfig;

/**
 * What a swing does. {@link #of} is a charged or orb sword of that tier; {@link #of(SpellStats)} an uncharged spell.
 * {@code height}: how far the cut reaches above and below the caster's middle.
 */
public record SwordStats(int tier, double damage, double length, double height, int swingTicks, double hardness, double knockback,
                         boolean breaksBlocks) {
    public static SwordStats of(int tier) {
        return new SwordStats(tier, SwordGlyph.damage(tier), SwordGlyph.length(tier), SwordGlyph.height(tier), SwordGlyph.swingTicks(tier),
                SwordGlyph.hardness(tier), SwordGlyph.knockback(tier), true);
    }

    /** Sensitive on a charged sword. */
    public SwordStats sparingBlocks() {
        return new SwordStats(tier, damage, length, height, swingTicks, hardness, knockback, false);
    }

    /** Tier 1, a tier more per AOE, then Amplify and Pierce on top; Sensitive breaks no blocks. Stronger addon augments count for their worth. */
    public static SwordStats of(SpellStats stats) {
        SwordStats base = of(1 + (int) Math.max(0, Math.floor(stats.getAoeMultiplier())));
        return new SwordStats(base.tier, Math.max(0, base.damage + stats.getAmpMultiplier() * AKConfig.SWORD_AMPLIFY_DAMAGE.get()),
                base.length + stats.getBuffCount(AugmentPierce.INSTANCE) * AKConfig.SWORD_PIERCE_LENGTH.get(), base.height, base.swingTicks,
                base.hardness, base.knockback, !stats.isSensitive());
    }
}
