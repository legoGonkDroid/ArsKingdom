package fun.dungeon.debauchery.arskingdom.orb.spell;

import com.hollingsworth.arsnouveau.api.registry.GlyphRegistry;
import com.hollingsworth.arsnouveau.api.spell.AbstractAugment;
import com.hollingsworth.arsnouveau.api.spell.AbstractCastMethod;
import com.hollingsworth.arsnouveau.api.spell.CastResolveType;
import com.hollingsworth.arsnouveau.api.spell.SpellContext;
import com.hollingsworth.arsnouveau.api.spell.SpellResolver;
import com.hollingsworth.arsnouveau.api.spell.SpellStats;
import com.hollingsworth.arsnouveau.api.spell.SpellTier;
import com.hollingsworth.arsnouveau.common.spell.augment.AugmentSensitive;
import com.minecolonies.api.colony.IColony;
import fun.dungeon.debauchery.arskingdom.orb.OrbCasting;
import fun.dungeon.debauchery.arskingdom.style.KingdomStyles;
import fun.dungeon.debauchery.arskingdom.orb.glyph.HeartGlyph;
import java.util.List;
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
import org.jetbrains.annotations.Nullable;

/**
 * A heart form glyph (Beam, Sword): players only; with {@link AugmentCharge} it charges from the worn orb and goes off when the cast is let
 * go, otherwise it goes off at once at tier 1 plus its augments. However it is cast (air, block, entity), it does the same.
 *
 * <p>House rules for every heart form (user, 2026-12-02): it takes Charge, and charging slows the caster ({@code OrbCasting}); it breaks
 * blocks unless Sensitive is on it; Sensitive is the only other augment that goes with Charge unless the form says otherwise
 * ({@link #goesWithCharge}); what it shows is drawn in the colony's color ({@code BeamGlyph.color}).
 */
public abstract class HeartForm extends AbstractCastMethod {
    /** Stronger AOE and Amplify (and Extend Time) from addons; Adam's Ars Plus registers under Ars's namespace. Added if present and listed. */
    protected static final List<String> ADDON_AUGMENTS = List.of(
            "ars_nouveau:glyph_aoe_two", "ars_nouveau:glyph_aoe_three", "ars_nouveau:glyph_amplify_two", "ars_nouveau:glyph_amplify_three",
            "ars_nouveau:glyph_extendtime_two", "ars_nouveau:glyph_extendtime_three",
            "ars_zero:augment_aoe_two", "ars_zero:augment_aoe_three", "ars_zero:augment_amplify_two", "ars_zero:augment_amplify_three");

    protected HeartForm(ResourceLocation id, String name) {
        super(id, name);
    }

    /** The heart glyph a charged cast of this form charges. */
    protected abstract HeartGlyph heartGlyph();

    /** Goes off at once; false if the caster has a heart spell going already. */
    protected abstract boolean startUncharged(ServerPlayer player, SpellStats stats, SpellResolver resolver);

    /** Augments that may join Charge on this form, besides Charge itself. Sensitive only, unless a form is decided otherwise. */
    public boolean goesWithCharge(AbstractAugment augment) {
        return augment instanceof AugmentSensitive;
    }

    /** Which of {@link #ADDON_AUGMENTS} this form takes. */
    protected boolean takesAddon(String id) {
        return true;
    }

    /** Once every mod's glyphs are registered. */
    public void addAddonAugments() {
        for (String id : ADDON_AUGMENTS) {
            if (takesAddon(id) && GlyphRegistry.getSpellPart(ResourceLocation.parse(id)) instanceof AbstractAugment augment) {
                compatibleAugments.add(augment);
            }
        }
    }

    private CastResolveType cast(SpellStats stats, SpellContext context, SpellResolver resolver) {
        if (context.getCaster().getCasterType() != SpellContext.CasterType.PLAYER
                || !(context.getUnwrappedCaster() instanceof ServerPlayer player)) {
            return CastResolveType.FAILURE;
        }
        IColony kingdom = KingdomStyles.kingdomOf(player);
        if (kingdom != null) {
            KingdomStyles.styleCast(kingdom, resolver);       // a kingdom cast: the rest of the spell in the kingdom's style
        }
        if (stats.hasBuff(AugmentCharge.INSTANCE)) {
            Component refusal = OrbCasting.startCharged(player, heartGlyph(), resolver, stats.isSensitive());
            if (refusal != null) {
                player.displayClientMessage(refusal, true);
                return CastResolveType.FAILURE;
            }
            return CastResolveType.SUCCESS_NO_EXPEND;            // the mana goes when it fires
        }
        return startUncharged(player, stats, resolver) ? CastResolveType.SUCCESS : CastResolveType.FAILURE;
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
}
