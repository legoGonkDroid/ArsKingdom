package fun.dungeon.debauchery.arskingdom.client.orb;

import fun.dungeon.debauchery.arskingdom.orb.HeartFocus;
import fun.dungeon.debauchery.arskingdom.orb.beam.HeartBeamEntity;
import net.minecraft.world.entity.Entity;
import fun.dungeon.debauchery.arskingdom.registry.AKSounds;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

/**
 * The heart spells' sounds (beam, sword), played by each client from their entity's synced state ({@link HeartFocus}): a hum while
 * charging and a chime at every tier, then the form's own fire sound (the beam's burst, the sword's swing, deeper for a bigger sword) and,
 * for the beam, a crackling loop while it fires. All grow louder with the tier up to {@link HeartBeamEntity#LOUDEST_TIER}, never past a sound
 * file's own level. The cancel fizzle is played by the server ({@code OrbCasting.end}). Client only.
 */
public final class BeamSounds {
    private static final Map<Entity, Tracked> BEAMS = new IdentityHashMap<>();

    private static final class Tracked {
        int tier;
        boolean fired;
        Loop charge;
        Loop beam;

        Tracked(int tier) {
            this.tier = tier;
        }
    }

    private BeamSounds() {
    }

    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() && event.getEntity() instanceof HeartFocus focus) {
            BEAMS.put(event.getEntity(), new Tracked(focus.tier()));
        }
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            BEAMS.clear();
            return;
        }
        for (Iterator<Map.Entry<Entity, Tracked>> it = BEAMS.entrySet().iterator(); it.hasNext(); ) {
            var entry = it.next();
            Entity beam = entry.getKey();
            HeartFocus focus = (HeartFocus) beam;
            Tracked t = entry.getValue();
            if (beam.isRemoved() || beam.level() != mc.level) {
                it.remove();                                    // the loops see it too and stop
                continue;
            }
            int tier = focus.tier();
            if (!t.fired && focus.fired()) {
                t.fired = true;
                if (t.charge != null) {
                    t.charge.finish();
                }
                if (focus.firingLoop() != null) {
                    t.beam = new Loop(beam, focus.firingLoop(), true);
                    mc.getSoundManager().play(t.beam);
                }
            } else if (!t.fired) {
                if (t.charge == null) {
                    t.charge = new Loop(beam, AKSounds.ORB_CHARGE.get(), false);
                    mc.getSoundManager().play(t.charge);
                }
                if (tier > t.tier && tier > 0) {
                    oneShot(beam, AKSounds.ORB_TIER.get(), Math.min(2F, 0.8F + 0.1F * tier));   // each tier a little higher
                }
            }
            t.tier = tier;
        }
    }

    private static void oneShot(Entity beam, SoundEvent sound, float pitch) {
        beam.level().playLocalSound(beam.getX(), beam.getY(), beam.getZ(), sound, SoundSource.PLAYERS,
                HeartBeamEntity.loudness(((HeartFocus) beam).tier()), pitch, false);
    }

    /** A loop following the beam; its volume follows the tier. The charge hum rises in pitch, the firing beam deepens. */
    private static final class Loop extends AbstractTickableSoundInstance {
        private final Entity beam;
        private final boolean firing;

        Loop(Entity beam, SoundEvent sound, boolean firing) {
            super(sound, SoundSource.PLAYERS, SoundInstance.createUnseededRandom());
            this.beam = beam;
            this.firing = firing;
            this.looping = true;
            this.delay = 0;
            this.volume = HeartBeamEntity.loudness(((HeartFocus) beam).tier()) * 0.5F;   // eases up to full in the first ticks
            this.pitch = pitch(((HeartFocus) beam).tier());
            move();
        }

        private float pitch(int tier) {
            float level = Math.min(tier, HeartBeamEntity.LOUDEST_TIER);
            return firing ? 1.1F - 0.03F * level : 0.8F + 0.05F * level;
        }

        private void move() {
            x = beam.getX();
            y = beam.getY();
            z = beam.getZ();
        }

        void finish() {
            stop();
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        @Override
        public void tick() {
            if (beam.isRemoved()) {
                stop();
                return;
            }
            move();
            volume += (HeartBeamEntity.loudness(((HeartFocus) beam).tier()) - volume) * 0.25F;
            pitch += (pitch(((HeartFocus) beam).tier()) - pitch) * 0.25F;
        }
    }
}
