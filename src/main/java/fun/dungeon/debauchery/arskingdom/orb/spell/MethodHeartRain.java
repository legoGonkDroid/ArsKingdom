package fun.dungeon.debauchery.arskingdom.orb.spell;

import com.hollingsworth.arsnouveau.api.spell.AbstractAugment;
import com.hollingsworth.arsnouveau.api.spell.SpellResolver;
import com.hollingsworth.arsnouveau.api.spell.SpellStats;
import com.hollingsworth.arsnouveau.common.spell.augment.AugmentAOE;
import com.hollingsworth.arsnouveau.common.spell.augment.AugmentAccelerate;
import com.hollingsworth.arsnouveau.common.spell.augment.AugmentAmplify;
import com.hollingsworth.arsnouveau.common.spell.augment.AugmentExtendTime;
import com.hollingsworth.arsnouveau.common.spell.augment.AugmentSensitive;
import fun.dungeon.debauchery.arskingdom.ArsKingdom;
import fun.dungeon.debauchery.arskingdom.orb.beam.BeamCasts;
import fun.dungeon.debauchery.arskingdom.orb.glyph.HeartGlyph;
import fun.dungeon.debauchery.arskingdom.orb.rain.RainStats;
import fun.dungeon.debauchery.arskingdom.registry.AKHeartGlyphs;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.NotNull;

/**
 * The Rain form: the kingdom's casting circle high above the caster, raining projectiles over the ground beneath it. The rest of the
 * spell resolves where each projectile hits. With Charge the circle grows until the cast is let go. Players only.
 */
public final class MethodHeartRain extends HeartForm {
    public static final MethodHeartRain INSTANCE = new MethodHeartRain();

    private MethodHeartRain() {
        super(ArsKingdom.id("glyph_heart_rain"), "Heart Rain");
    }

    @Override
    protected HeartGlyph heartGlyph() {
        return AKHeartGlyphs.RAIN.get();
    }

    @Override
    protected boolean startUncharged(ServerPlayer player, SpellStats stats, SpellResolver resolver) {
        return BeamCasts.startRain(player, RainStats.of(stats), resolver);
    }

    @Override
    protected @NotNull Set<AbstractAugment> getCompatibleAugments() {
        return augmentSetOf(AugmentAOE.INSTANCE, AugmentAmplify.INSTANCE, AugmentExtendTime.INSTANCE, AugmentAccelerate.INSTANCE,
                AugmentSensitive.INSTANCE, AugmentCharge.INSTANCE);
    }

    @Override
    protected void addDefaultAugmentLimits(Map<ResourceLocation, Integer> defaults) {
        for (AbstractAugment augment : List.of(AugmentAOE.INSTANCE, AugmentAmplify.INSTANCE, AugmentExtendTime.INSTANCE, AugmentAccelerate.INSTANCE)) {
            defaults.put(augment.getRegistryName(), 3);
        }
        defaults.put(AugmentSensitive.INSTANCE.getRegistryName(), 1);
        defaults.put(AugmentCharge.INSTANCE.getRegistryName(), 1);
        ADDON_AUGMENTS.forEach(id -> defaults.put(ResourceLocation.parse(id), 1));
    }

    @Override
    public void addAugmentDescriptions(Map<AbstractAugment, String> map) {
        map.put(AugmentAOE.INSTANCE, "The rain is one tier higher.");
        map.put(AugmentAmplify.INSTANCE, "Each projectile does more damage.");
        map.put(AugmentExtendTime.INSTANCE, "It rains longer, with as many projectiles a second.");
        map.put(AugmentAccelerate.INSTANCE, "The projectiles fall faster.");
        map.put(AugmentSensitive.INSTANCE, "The projectiles break no blocks.");
        map.put(AugmentCharge.INSTANCE, "Hold to grow the circle with your orb's source, let go to rain.");
    }

    @Override
    public String getBookDescription() {
        return "A casting circle high above you that rains projectiles over the ground beneath it. The rest of the spell resolves wherever each one hits.";
    }
}
