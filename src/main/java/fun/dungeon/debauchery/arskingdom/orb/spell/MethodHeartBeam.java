package fun.dungeon.debauchery.arskingdom.orb.spell;

import com.hollingsworth.arsnouveau.api.spell.AbstractAugment;
import com.hollingsworth.arsnouveau.api.spell.SpellResolver;
import com.hollingsworth.arsnouveau.api.spell.SpellStats;
import com.hollingsworth.arsnouveau.common.spell.augment.AugmentAOE;
import com.hollingsworth.arsnouveau.common.spell.augment.AugmentAmplify;
import com.hollingsworth.arsnouveau.common.spell.augment.AugmentExtendTime;
import com.hollingsworth.arsnouveau.common.spell.augment.AugmentPierce;
import com.hollingsworth.arsnouveau.common.spell.augment.AugmentSensitive;
import fun.dungeon.debauchery.arskingdom.ArsKingdom;
import fun.dungeon.debauchery.arskingdom.orb.beam.BeamCasts;
import fun.dungeon.debauchery.arskingdom.orb.beam.BeamStats;
import fun.dungeon.debauchery.arskingdom.orb.glyph.HeartGlyph;
import fun.dungeon.debauchery.arskingdom.registry.AKHeartGlyphs;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.NotNull;

/** The Beam form: the orb's beam as a spell, from the caster's eyes. The rest of the spell resolves on every hit. Players only. */
public final class MethodHeartBeam extends HeartForm {
    public static final MethodHeartBeam INSTANCE = new MethodHeartBeam();

    private MethodHeartBeam() {
        super(ArsKingdom.id("glyph_heart_beam"), "Heart Beam");
    }

    @Override
    protected HeartGlyph heartGlyph() {
        return AKHeartGlyphs.BEAM.get();
    }

    @Override
    protected boolean startUncharged(ServerPlayer player, SpellStats stats, SpellResolver resolver) {
        return BeamCasts.start(player, BeamStats.of(stats), resolver);
    }

    @Override
    protected @NotNull Set<AbstractAugment> getCompatibleAugments() {
        return augmentSetOf(AugmentAOE.INSTANCE, AugmentExtendTime.INSTANCE, AugmentAmplify.INSTANCE, AugmentPierce.INSTANCE,
                AugmentSensitive.INSTANCE, AugmentCharge.INSTANCE);
    }

    @Override
    protected void addDefaultAugmentLimits(Map<ResourceLocation, Integer> defaults) {
        for (AbstractAugment augment : List.of(AugmentAOE.INSTANCE, AugmentExtendTime.INSTANCE, AugmentAmplify.INSTANCE, AugmentPierce.INSTANCE)) {
            defaults.put(augment.getRegistryName(), 3);
        }
        defaults.put(AugmentSensitive.INSTANCE.getRegistryName(), 1);
        defaults.put(AugmentCharge.INSTANCE.getRegistryName(), 1);
        ADDON_AUGMENTS.forEach(id -> defaults.put(ResourceLocation.parse(id), 1));
    }

    @Override
    public void addAugmentDescriptions(Map<AbstractAugment, String> map) {
        map.put(AugmentAOE.INSTANCE, "The beam is one tier higher.");
        map.put(AugmentExtendTime.INSTANCE, "The beam lasts longer.");
        map.put(AugmentAmplify.INSTANCE, "The beam does more damage.");
        map.put(AugmentPierce.INSTANCE, "The beam reaches farther.");
        map.put(AugmentSensitive.INSTANCE, "The beam breaks no blocks.");
        map.put(AugmentCharge.INSTANCE, "Hold to charge the beam with your orb's source, let go to fire.");
    }

    @Override
    public String getBookDescription() {
        return "A beam from where you stand to wherever you look. The rest of the spell resolves on everything it hits, twice a second.";
    }
}
