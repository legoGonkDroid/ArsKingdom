package fun.dungeon.debauchery.arskingdom.style;

import com.hollingsworth.arsnouveau.api.particle.configurations.properties.SoundProperty;
import com.hollingsworth.arsnouveau.api.particle.timelines.IParticleTimelineType;
import com.hollingsworth.arsnouveau.api.particle.timelines.TimelineEntryData;
import com.hollingsworth.arsnouveau.api.sound.ConfiguredSpellSound;
import com.mojang.serialization.MapCodec;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

/** The Heart Sword's style: where it swings from and its swing sound (our whoosh), along the blade, and where it hits. */
public class HeartSwordTimeline extends HeartFormTimeline<HeartSwordTimeline> {
    public static final MapCodec<HeartSwordTimeline> CODEC = codec(HeartSwordTimeline::new);
    public static final StreamCodec<RegistryFriendlyByteBuf, HeartSwordTimeline> STREAM_CODEC = streamCodec(HeartSwordTimeline::new);

    public HeartSwordTimeline() {
        this(none(), new SoundProperty(new ConfiguredSpellSound(HeartSpellSounds.SWORD_SWING)), none(), none(), silent());
    }

    public HeartSwordTimeline(TimelineEntryData spawn, SoundProperty fireSound, TimelineEntryData trail, TimelineEntryData impact, SoundProperty impactSound) {
        super(spawn, fireSound, trail, impact, impactSound);
    }

    @Override
    public IParticleTimelineType<HeartSwordTimeline> getType() {
        return HeartTimelines.SWORD.get();
    }
}
