package fun.dungeon.debauchery.arskingdom.mixin;

import com.hollingsworth.arsnouveau.api.ArsNouveauAPI;
import com.hollingsworth.arsnouveau.api.spell.ISpellValidator;
import com.hollingsworth.arsnouveau.common.spell.validation.CombinedSpellValidator;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import fun.dungeon.debauchery.arskingdom.orb.spell.ChargeValidator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** Adds {@link ChargeValidator} to Ars's spell rules, when crafting and when casting. Ars has no hook for it. */
@Mixin(value = ArsNouveauAPI.class, remap = false)
public abstract class ArsNouveauAPIMixin {
    @Unique
    private ISpellValidator ars_kingdom$crafting;
    @Unique
    private ISpellValidator ars_kingdom$craftingOf;
    @Unique
    private ISpellValidator ars_kingdom$casting;
    @Unique
    private ISpellValidator ars_kingdom$castingOf;

    @ModifyReturnValue(method = "getSpellCraftingSpellValidator", at = @At("RETURN"))
    private ISpellValidator ars_kingdom$craftingRules(ISpellValidator original) {
        if (ars_kingdom$craftingOf != original) {
            ars_kingdom$craftingOf = original;
            ars_kingdom$crafting = new CombinedSpellValidator(original, ChargeValidator.INSTANCE);
        }
        return ars_kingdom$crafting;
    }

    @ModifyReturnValue(method = "getSpellCastingSpellValidator", at = @At("RETURN"))
    private ISpellValidator ars_kingdom$castingRules(ISpellValidator original) {
        if (ars_kingdom$castingOf != original) {
            ars_kingdom$castingOf = original;
            ars_kingdom$casting = new CombinedSpellValidator(original, ChargeValidator.INSTANCE);
        }
        return ars_kingdom$casting;
    }
}
