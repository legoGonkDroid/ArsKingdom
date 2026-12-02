package fun.dungeon.debauchery.arskingdom.orb.spell;

import com.hollingsworth.arsnouveau.api.spell.AbstractAugment;
import com.hollingsworth.arsnouveau.api.spell.SpellResolver;
import com.hollingsworth.arsnouveau.api.spell.SpellStats;
import com.hollingsworth.arsnouveau.common.spell.augment.AugmentAOE;
import com.hollingsworth.arsnouveau.common.spell.augment.AugmentAmplify;
import com.hollingsworth.arsnouveau.common.spell.augment.AugmentPierce;
import com.hollingsworth.arsnouveau.common.spell.augment.AugmentSensitive;
import fun.dungeon.debauchery.arskingdom.ArsKingdom;
import fun.dungeon.debauchery.arskingdom.orb.beam.BeamCasts;
import fun.dungeon.debauchery.arskingdom.orb.glyph.HeartGlyph;
import fun.dungeon.debauchery.arskingdom.orb.sword.SwordStats;
import fun.dungeon.debauchery.arskingdom.registry.AKHeartGlyphs;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.NotNull;

/**
 * The Sword form: a sword in the kingdom's color swung through the half circle in front of the caster, breaking blocks in its path. The
 * rest of the spell resolves on every creature it hits. With Charge it is held overhead and grows until the cast is let go. Players only.
 */
public final class MethodHeartSword extends HeartForm {
    public static final MethodHeartSword INSTANCE = new MethodHeartSword();

    private MethodHeartSword() {
        super(ArsKingdom.id("glyph_heart_sword"), "Heart Sword");
    }

    @Override
    protected HeartGlyph heartGlyph() {
        return AKHeartGlyphs.SWORD.get();
    }

    @Override
    protected boolean startUncharged(ServerPlayer player, SpellStats stats, SpellResolver resolver) {
        return BeamCasts.startSword(player, SwordStats.of(stats), resolver);
    }

    /** No Extend Time: a swing has no duration to extend. */
    @Override
    protected boolean takesAddon(String id) {
        return !id.contains("extendtime");
    }

    @Override
    protected @NotNull Set<AbstractAugment> getCompatibleAugments() {
        return augmentSetOf(AugmentAOE.INSTANCE, AugmentAmplify.INSTANCE, AugmentPierce.INSTANCE, AugmentSensitive.INSTANCE, AugmentCharge.INSTANCE);
    }

    @Override
    protected void addDefaultAugmentLimits(Map<ResourceLocation, Integer> defaults) {
        for (AbstractAugment augment : List.of(AugmentAOE.INSTANCE, AugmentAmplify.INSTANCE, AugmentPierce.INSTANCE)) {
            defaults.put(augment.getRegistryName(), 3);
        }
        defaults.put(AugmentSensitive.INSTANCE.getRegistryName(), 1);
        defaults.put(AugmentCharge.INSTANCE.getRegistryName(), 1);
        ADDON_AUGMENTS.stream().filter(this::takesAddon).forEach(id -> defaults.put(ResourceLocation.parse(id), 1));
    }

    @Override
    public void addAugmentDescriptions(Map<AbstractAugment, String> map) {
        map.put(AugmentAOE.INSTANCE, "The sword is one tier higher.");
        map.put(AugmentAmplify.INSTANCE, "The sword does more damage.");
        map.put(AugmentPierce.INSTANCE, "The sword is longer.");
        map.put(AugmentSensitive.INSTANCE, "The sword breaks no blocks.");
        map.put(AugmentCharge.INSTANCE, "Hold to raise and grow the sword with your orb's source, let go to swing.");
    }

    @Override
    public String getBookDescription() {
        return "A great sword in your kingdom's color, swung through the half circle in front of you. It cuts through blocks in its path, and the rest of the spell resolves on every creature it hits.";
    }
}
