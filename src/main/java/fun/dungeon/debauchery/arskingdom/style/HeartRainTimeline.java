package fun.dungeon.debauchery.arskingdom.style;

import com.hollingsworth.arsnouveau.api.particle.configurations.properties.SoundProperty;
import com.hollingsworth.arsnouveau.api.particle.timelines.IParticleTimelineType;
import com.hollingsworth.arsnouveau.api.particle.timelines.TimelineEntryData;
import com.hollingsworth.arsnouveau.api.sound.ConfiguredSpellSound;
import com.mojang.serialization.MapCodec;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

/** The Heart Rain's style: at the circle when it is let go and its sound, around the circle's rim while it rains, and where a drop hits (on top of the drops' projectile style). */
public class HeartRainTimeline extends HeartFormTimeline<HeartRainTimeline> {
    public static final MapCodec<HeartRainTimeline> CODEC = codec(HeartRainTimeline::new);
    public static final StreamCodec<RegistryFriendlyByteBuf, HeartRainTimeline> STREAM_CODEC = streamCodec(HeartRainTimeline::new);

    public HeartRainTimeline() {
        this(none(), new SoundProperty(new ConfiguredSpellSound(HeartSpellSounds.RAIN_RELEASE)), none(), none(), silent());
    }

    public HeartRainTimeline(TimelineEntryData spawn, SoundProperty fireSound, TimelineEntryData trail, TimelineEntryData impact, SoundProperty impactSound) {
        super(spawn, fireSound, trail, impact, impactSound);
    }

    @Override
    public IParticleTimelineType<HeartRainTimeline> getType() {
        return HeartTimelines.RAIN.get();
    }
}
