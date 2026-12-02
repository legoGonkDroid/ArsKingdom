package fun.dungeon.debauchery.arskingdom.orb.spell;

import com.hollingsworth.arsnouveau.api.spell.AbstractAugment;
import com.hollingsworth.arsnouveau.api.spell.AbstractSpellPart;
import com.hollingsworth.arsnouveau.api.spell.ISpellValidator;
import com.hollingsworth.arsnouveau.api.spell.SpellValidationError;
import com.hollingsworth.arsnouveau.common.spell.augment.AugmentSensitive;
import com.hollingsworth.arsnouveau.common.spell.validation.BaseSpellValidationError;
import java.util.ArrayList;
import java.util.List;

/**
 * One Charge on a Beam at most, and a charged Beam takes no other augment than Sensitive; augments on the effects after it are fine. (Ars's own invalid combinations cover
 * the whole spell.) The error is on whichever of the two comes later, so the spellbook greys out the glyph that can't be added.
 */
public final class ChargeValidator implements ISpellValidator {
    public static final ChargeValidator INSTANCE = new ChargeValidator();

    private ChargeValidator() {
    }

    @Override
    public List<SpellValidationError> validate(List<AbstractSpellPart> recipe) {
        List<SpellValidationError> errors = new ArrayList<>();
        int beam = recipe.indexOf(MethodHeartBeam.INSTANCE);
        if (beam < 0) {
            return errors;
        }
        int charge = -1;
        List<Integer> others = new ArrayList<>();
        for (int i = beam + 1; i < recipe.size(); i++) {
            AbstractSpellPart part = recipe.get(i);
            if (part == null) {
                continue;                                        // an empty slot in the spellbook
            }
            if (!(part instanceof AbstractAugment)) {
                break;
            }
            if (part instanceof AugmentCharge) {
                if (charge >= 0) {
                    // Also a limit in the glyph's config, but not in one made before Charge existed.
                    errors.add(new Problem(i, "action_augmentation_policy", MethodHeartBeam.INSTANCE, part));
                } else {
                    charge = i;
                }
            } else if (!(part instanceof AugmentSensitive)) {
                others.add(i);
            }
        }
        if (charge >= 0) {
            for (int other : others) {
                int at = Math.max(charge, other);
                errors.add(new Problem(at, "invalid_combination_policy", recipe.get(at), recipe.get(Math.min(charge, other))));
            }
        }
        return errors;
    }

    private static final class Problem extends BaseSpellValidationError {
        Problem(int position, String message, AbstractSpellPart part, AbstractSpellPart with) {
            super(position, part, message, part, with);
        }
    }
}
