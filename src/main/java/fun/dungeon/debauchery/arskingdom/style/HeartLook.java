package fun.dungeon.debauchery.arskingdom.style;

import com.hollingsworth.arsnouveau.api.particle.ParticleEmitter;
import com.hollingsworth.arsnouveau.api.particle.configurations.NoneMotion;
import com.hollingsworth.arsnouveau.api.particle.configurations.properties.SoundProperty;
import com.hollingsworth.arsnouveau.api.particle.timelines.IParticleTimelineType;
import com.hollingsworth.arsnouveau.api.particle.timelines.TimelineEntryData;
import com.hollingsworth.arsnouveau.api.sound.ConfiguredSpellSound;
import com.hollingsworth.arsnouveau.api.spell.SpellResolver;
import com.hollingsworth.arsnouveau.setup.registry.SoundRegistry;
import com.minecolonies.api.colony.IColony;
import fun.dungeon.debauchery.arskingdom.orb.beam.BeamGlyph;
import fun.dungeon.debauchery.arskingdom.orb.beam.HeartBeamEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * How one Heart spell looks and sounds while it runs, and playing it (server side: Ars sends emitters to nearby players). A kingdom cast
 * (paid by a colony, or by a player wearing an orb bound to one) uses the kingdom's style in the colony's color; any other uses its own
 * spell's style, as a spellbook set it.
 */
public record HeartLook<T extends HeartFormTimeline<T>>(T timeline, int tier) {
    public static <T extends HeartFormTimeline<T>> HeartLook<T> of(IParticleTimelineType<T> type, @Nullable IColony kingdom,
                                                                   @Nullable SpellResolver resolver, int tier) {
        T timeline;
        if (kingdom != null) {
            timeline = KingdomStyles.recolor(KingdomStyles.get(kingdom).timelines().get(type),
                    com.hollingsworth.arsnouveau.client.particle.ParticleColor.fromInt(BeamGlyph.color(kingdom)));
        } else if (resolver != null) {
            timeline = resolver.spellContext.getParticleTimeline(type);
        } else {
            timeline = type.create();
        }
        return new HeartLook<>(timeline, tier);
    }

    /** Where it goes off, with its fire sound ({@code pitch}: its tier's, times the sound's own). */
    public void fire(ServerLevel level, Vec3 pos, float pitch) {
        emit(level, timeline.spawn, pos);
        play(level, timeline.fireSound, pos, pitch);
    }

    public void trail(ServerLevel level, Vec3 pos) {
        emit(level, timeline.trail, pos);
    }

    public boolean hasTrail() {
        return !(timeline.trail.motion() instanceof NoneMotion);
    }

    public void impact(ServerLevel level, Vec3 pos) {
        emit(level, timeline.impact, pos);
        play(level, timeline.impactSound, pos, 1F);
    }

    private static void emit(ServerLevel level, TimelineEntryData entry, Vec3 pos) {
        if (!(entry.motion() instanceof NoneMotion)) {
            new ParticleEmitter(() -> pos, () -> Vec2.ZERO, entry.motion(), entry.particleOptions()).tick(level);
        }
    }

    /** As loud as the tier makes it, never past the sound's own volume. */
    private void play(ServerLevel level, SoundProperty property, Vec3 pos, float pitch) {
        ConfiguredSpellSound sound = property.sound;
        if (sound == null || sound.getSound() == null || sound.getSound() == SoundRegistry.EMPTY_SPELL_SOUND) {
            return;
        }
        level.playSound(null, pos.x, pos.y, pos.z, sound.getSound().getSoundEvent().value(), SoundSource.PLAYERS,
                sound.getVolume() * HeartBeamEntity.loudness(tier), sound.getPitch() * pitch);
    }
}
