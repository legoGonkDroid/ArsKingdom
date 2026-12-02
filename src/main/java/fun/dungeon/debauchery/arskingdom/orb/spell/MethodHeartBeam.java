package fun.dungeon.debauchery.arskingdom.orb.spell;

import com.hollingsworth.arsnouveau.api.registry.GlyphRegistry;
import com.hollingsworth.arsnouveau.api.spell.AbstractAugment;
import com.hollingsworth.arsnouveau.api.spell.AbstractCastMethod;
import com.hollingsworth.arsnouveau.api.spell.CastResolveType;
import com.hollingsworth.arsnouveau.api.spell.SpellContext;
import com.hollingsworth.arsnouveau.api.spell.SpellResolver;
import com.hollingsworth.arsnouveau.api.spell.SpellStats;
import com.hollingsworth.arsnouveau.api.spell.SpellTier;
import com.hollingsworth.arsnouveau.common.spell.augment.AugmentAOE;
import com.hollingsworth.arsnouveau.common.spell.augment.AugmentAmplify;
import com.hollingsworth.arsnouveau.common.spell.augment.AugmentExtendTime;
import com.hollingsworth.arsnouveau.common.spell.augment.AugmentPierce;
import com.hollingsworth.arsnouveau.common.spell.augment.AugmentSensitive;
import fun.dungeon.debauchery.arskingdom.ArsKingdom;
import fun.dungeon.debauchery.arskingdom.orb.OrbCasting;
import fun.dungeon.debauchery.arskingdom.orb.beam.BeamCasts;
import fun.dungeon.debauchery.arskingdom.orb.beam.BeamStats;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** The Beam form: the orb's beam as a spell, from the caster's eyes. The rest of the spell resolves on every hit. Players only. */
public final class MethodHeartBeam extends AbstractCastMethod {
    public static final MethodHeartBeam INSTANCE = new MethodHeartBeam();

    /** Stronger AOE, Amplify and Extend Time from addons (Adam's Ars Plus registers under Ars's namespace). */
    private static final List<String> ADDON_AUGMENTS = List.of(
            "ars_nouveau:glyph_aoe_two", "ars_nouveau:glyph_aoe_three", "ars_nouveau:glyph_amplify_two", "ars_nouveau:glyph_amplify_three",
            "ars_nouveau:glyph_extendtime_two", "ars_nouveau:glyph_extendtime_three",
            "ars_zero:augment_aoe_two", "ars_zero:augment_aoe_three", "ars_zero:augment_amplify_two", "ars_zero:augment_amplify_three");

    private MethodHeartBeam() {
        super(ArsKingdom.id("glyph_heart_beam"), "Heart Beam");
    }

    /** Once every mod's glyphs are registered. */
    public static void addAddonAugments() {
        for (String id : ADDON_AUGMENTS) {
            if (GlyphRegistry.getSpellPart(ResourceLocation.parse(id)) instanceof AbstractAugment augment) {
                INSTANCE.compatibleAugments.add(augment);
            }
        }
    }

    private static CastResolveType cast(SpellStats stats, SpellContext context, SpellResolver resolver) {
        if (context.getCaster().getCasterType() != SpellContext.CasterType.PLAYER
                || !(context.getUnwrappedCaster() instanceof ServerPlayer player)) {
            return CastResolveType.FAILURE;
        }
        if (stats.hasBuff(AugmentCharge.INSTANCE)) {
            Component refusal = OrbCasting.startCharged(player, resolver, stats.isSensitive());
            if (refusal != null) {
                player.displayClientMessage(refusal, true);
                return CastResolveType.FAILURE;
            }
            return CastResolveType.SUCCESS_NO_EXPEND;            // the mana goes when it fires
        }
        return BeamCasts.start(player, BeamStats.of(stats), resolver) ? CastResolveType.SUCCESS : CastResolveType.FAILURE;
    }

    @Override
    public CastResolveType onCast(@Nullable ItemStack stack, LivingEntity caster, Level world, SpellStats stats, SpellContext context, SpellResolver resolver) {
        return cast(stats, context, resolver);
    }

    @Override
    public CastResolveType onCastOnBlock(UseOnContext use, SpellStats stats, SpellContext context, SpellResolver resolver) {
        return cast(stats, context, resolver);
    }

    @Override
    public CastResolveType onCastOnBlock(BlockHitResult hit, LivingEntity caster, SpellStats stats, SpellContext context, SpellResolver resolver) {
        return cast(stats, context, resolver);
    }

    @Override
    public CastResolveType onCastOnEntity(@Nullable ItemStack stack, LivingEntity caster, Entity target, InteractionHand hand, SpellStats stats,
                                          SpellContext context, SpellResolver resolver) {
        return cast(stats, context, resolver);
    }

    @Override
    protected int getDefaultManaCost() {
        return 150;
    }

    @Override
    public SpellTier defaultTier() {
        return SpellTier.THREE;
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
