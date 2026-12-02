package fun.dungeon.debauchery.arskingdom.orb.spell;

import com.hollingsworth.arsnouveau.api.spell.AbstractAugment;
import com.hollingsworth.arsnouveau.api.spell.AbstractSpellPart;
import com.hollingsworth.arsnouveau.api.spell.ISpellValidator;
import com.hollingsworth.arsnouveau.api.spell.SpellValidationError;
import com.hollingsworth.arsnouveau.common.spell.validation.BaseSpellValidationError;
import java.util.ArrayList;
import java.util.List;

/**
 * One Charge on a heart form (Beam, Sword) at most, and a charged form takes no other augment than those it allows ({@link HeartForm#goesWithCharge}, Sensitive by default); augments on the effects after it are fine. (Ars's own invalid combinations cover
 * the whole spell.) The error is on whichever of the two comes later, so the spellbook greys out the glyph that can't be added.
 */
public final class ChargeValidator implements ISpellValidator {
    public static final ChargeValidator INSTANCE = new ChargeValidator();

    private ChargeValidator() {
    }

    @Override
    public List<SpellValidationError> validate(List<AbstractSpellPart> recipe) {
        List<SpellValidationError> errors = new ArrayList<>();
        int beam = -1;
        for (int i = 0; i < recipe.size() && beam < 0; i++) {
            if (recipe.get(i) instanceof HeartForm) {
                beam = i;
            }
        }
        if (beam < 0) {
            return errors;
        }
        HeartForm form = (HeartForm) recipe.get(beam);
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
                    errors.add(new Problem(i, "action_augmentation_policy", form, part));
                } else {
                    charge = i;
                }
            } else if (!form.goesWithCharge((AbstractAugment) part)) {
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
