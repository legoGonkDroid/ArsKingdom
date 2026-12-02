package fun.dungeon.debauchery.arskingdom.registry;

import fun.dungeon.debauchery.arskingdom.ArsKingdom;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Sound events (files by {@code tools/gen_orb_sounds.py}, listed in {@code sounds.json}). */
public final class AKSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, ArsKingdom.MODID);

    public static final DeferredHolder<SoundEvent, SoundEvent> ORB_CHARGE = sound("orb.charge");
    public static final DeferredHolder<SoundEvent, SoundEvent> ORB_TIER = sound("orb.tier");
    public static final DeferredHolder<SoundEvent, SoundEvent> ORB_CANCEL = sound("orb.cancel");
    public static final DeferredHolder<SoundEvent, SoundEvent> BEAM_FIRE = sound("beam.fire");
    public static final DeferredHolder<SoundEvent, SoundEvent> BEAM_LOOP = sound("beam.loop");
    public static final DeferredHolder<SoundEvent, SoundEvent> SWORD_SWING = sound("sword.swing");
    public static final DeferredHolder<SoundEvent, SoundEvent> RAIN_RELEASE = sound("rain.release");

    private AKSounds() {
    }

    private static DeferredHolder<SoundEvent, SoundEvent> sound(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(ArsKingdom.id(name)));
    }
}
