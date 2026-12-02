package fun.dungeon.debauchery.arskingdom.orb.spell;

import com.hollingsworth.arsnouveau.api.spell.AbstractAugment;
import com.hollingsworth.arsnouveau.api.spell.SpellTier;
import fun.dungeon.debauchery.arskingdom.ArsKingdom;

/** On a heart form (Beam, Sword): holding the cast charges it with the worn orb's source, tier by tier; letting go fires it. */
public final class AugmentCharge extends AbstractAugment {
    public static final AugmentCharge INSTANCE = new AugmentCharge();

    private AugmentCharge() {
        super(ArsKingdom.id("glyph_heart_charge"), "Heart Charge");
    }

    @Override
    protected int getDefaultManaCost() {
        return 0;
    }

    @Override
    public SpellTier defaultTier() {
        return SpellTier.THREE;
    }

    @Override
    public String getBookDescription() {
        return "Hold the cast to charge a Heart Beam or Heart Sword with source from the Heart your orb is bound to. Let go to fire it.";
    }
}
