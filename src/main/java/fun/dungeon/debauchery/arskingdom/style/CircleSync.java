package fun.dungeon.debauchery.arskingdom.style;

import com.hollingsworth.arsnouveau.api.spell.AbstractEffect;
import com.hollingsworth.arsnouveau.api.spell.AbstractSpellPart;
import com.hollingsworth.arsnouveau.api.spell.SpellResolver;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import org.jetbrains.annotations.Nullable;

/** A casting circle style as entity data (a compound), and the school a spell's auto symbol shows. */
public final class CircleSync {
    private CircleSync() {
    }

    public static CompoundTag encode(CircleStyle style) {
        return CircleStyle.CODEC.encodeStart(NbtOps.INSTANCE, style).result().map(t -> (CompoundTag) t).orElseGet(CompoundTag::new);
    }

    public static CircleStyle decode(CompoundTag tag) {
        return tag.isEmpty() ? CircleStyle.DEFAULT : CircleStyle.CODEC.parse(NbtOps.INSTANCE, tag).result().orElse(CircleStyle.DEFAULT);
    }

    /** The first school of the first effect after the form, as Ars names it ({@code fire}, {@code abjuration}, ...), or "" for none. */
    public static String school(@Nullable SpellResolver resolver) {
        if (resolver != null) {
            for (AbstractSpellPart part : resolver.spellContext.getSpell().recipe()) {
                if (part instanceof AbstractEffect effect && !effect.spellSchools.isEmpty()) {
                    return effect.spellSchools.getFirst().getId();
                }
            }
        }
        return "";
    }
}
