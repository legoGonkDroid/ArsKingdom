package fun.dungeon.debauchery.arskingdom.style;

import com.hollingsworth.arsnouveau.api.registry.SpellSoundRegistry;
import com.hollingsworth.arsnouveau.api.sound.SpellSound;
import fun.dungeon.debauchery.arskingdom.ArsKingdom;
import fun.dungeon.debauchery.arskingdom.registry.AKSounds;
import net.minecraft.network.chat.Component;

/** Our Heart spell sounds as Ars spell sounds, so they can be picked in style pages (and are the Heart forms' defaults). */
public final class HeartSpellSounds {
    public static final SpellSound BEAM_BURST = SpellSoundRegistry.registerSpellSound(new SpellSound(AKSounds.BEAM_FIRE,
            Component.translatable("ars_kingdom.sound.heart_beam_burst"), ArsKingdom.id("heart_beam_burst")));
    public static final SpellSound SWORD_SWING = SpellSoundRegistry.registerSpellSound(new SpellSound(AKSounds.SWORD_SWING,
            Component.translatable("ars_kingdom.sound.heart_sword_swing"), ArsKingdom.id("heart_sword_swing")));

    public static final SpellSound RAIN_RELEASE = SpellSoundRegistry.registerSpellSound(new SpellSound(AKSounds.RAIN_RELEASE,
            Component.translatable("ars_kingdom.sound.heart_rain_release"), ArsKingdom.id("heart_rain_release")));

    private HeartSpellSounds() {
    }

    /** Registers them (class loading does). Call once from the mod constructor. */
    public static void init() {
    }
}
