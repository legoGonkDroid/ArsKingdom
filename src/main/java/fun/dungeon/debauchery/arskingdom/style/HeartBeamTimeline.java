package fun.dungeon.debauchery.arskingdom.style;

import com.hollingsworth.arsnouveau.api.particle.configurations.properties.SoundProperty;
import com.hollingsworth.arsnouveau.api.particle.timelines.IParticleTimelineType;
import com.hollingsworth.arsnouveau.api.particle.timelines.TimelineEntryData;
import com.hollingsworth.arsnouveau.api.sound.ConfiguredSpellSound;
import com.mojang.serialization.MapCodec;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

/** The Heart Beam's style: where it starts and its fire sound (our burst), along the beam, and where it hits. */
public class HeartBeamTimeline extends HeartFormTimeline<HeartBeamTimeline> {
    public static final MapCodec<HeartBeamTimeline> CODEC = codec(HeartBeamTimeline::new);
    public static final StreamCodec<RegistryFriendlyByteBuf, HeartBeamTimeline> STREAM_CODEC = streamCodec(HeartBeamTimeline::new);

    public HeartBeamTimeline() {
        this(none(), new SoundProperty(new ConfiguredSpellSound(HeartSpellSounds.BEAM_BURST)), none(), none(), silent());
    }

    public HeartBeamTimeline(TimelineEntryData spawn, SoundProperty fireSound, TimelineEntryData trail, TimelineEntryData impact, SoundProperty impactSound) {
        super(spawn, fireSound, trail, impact, impactSound);
    }

    @Override
    public IParticleTimelineType<HeartBeamTimeline> getType() {
        return HeartTimelines.BEAM.get();
    }
}
