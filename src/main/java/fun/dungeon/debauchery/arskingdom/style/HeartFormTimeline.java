package fun.dungeon.debauchery.arskingdom.style;

import com.google.common.collect.ImmutableList;
import com.hollingsworth.arsnouveau.api.particle.PropertyParticleOptions;
import com.hollingsworth.arsnouveau.api.particle.configurations.NoneMotion;
import com.hollingsworth.arsnouveau.api.particle.configurations.properties.BaseProperty;
import com.hollingsworth.arsnouveau.api.particle.configurations.properties.MotionProperty;
import com.hollingsworth.arsnouveau.api.particle.configurations.properties.SoundProperty;
import com.hollingsworth.arsnouveau.api.particle.timelines.BaseTimeline;
import com.hollingsworth.arsnouveau.api.particle.timelines.ProjectileTimeline;
import com.hollingsworth.arsnouveau.api.particle.timelines.TimelineEntryData;
import com.hollingsworth.arsnouveau.api.particle.timelines.TimelineOption;
import com.hollingsworth.arsnouveau.api.sound.ConfiguredSpellSound;
import com.mojang.datafixers.util.Function5;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

/**
 * The style of a Heart form (Beam, Sword), as a spellbook's style page edits it: particles where it goes off with its sound (by default
 * our own burst or whoosh), particles along it while it lasts, and particles where it hits with their sound. By default only the sound,
 * so a Heart spell looks as it did before styles. Its motion choices are a projectile's.
 */
public abstract class HeartFormTimeline<T extends HeartFormTimeline<T>> extends BaseTimeline<T> {
    public TimelineEntryData spawn;
    public SoundProperty fireSound;
    public TimelineEntryData trail;
    public TimelineEntryData impact;
    public SoundProperty impactSound;

    protected HeartFormTimeline(TimelineEntryData spawn, SoundProperty fireSound, TimelineEntryData trail, TimelineEntryData impact,
                                SoundProperty impactSound) {
        this.spawn = spawn;
        this.fireSound = fireSound;
        this.trail = trail;
        this.impact = impact;
        this.impactSound = impactSound;
    }

    protected static TimelineEntryData none() {
        return new TimelineEntryData(new NoneMotion(), new PropertyParticleOptions());
    }

    protected static SoundProperty silent() {
        return new SoundProperty(ConfiguredSpellSound.EMPTY);
    }

    protected static <T extends HeartFormTimeline<T>> MapCodec<T> codec(Function5<TimelineEntryData, SoundProperty, TimelineEntryData, TimelineEntryData,
            SoundProperty, T> make) {
        return RecordCodecBuilder.mapCodec(i -> i.group(
                TimelineEntryData.CODEC.fieldOf("spawn").forGetter((T t) -> t.spawn),
                SoundProperty.CODEC.fieldOf("fire_sound").forGetter((T t) -> t.fireSound),
                TimelineEntryData.CODEC.fieldOf("trail").forGetter((T t) -> t.trail),
                TimelineEntryData.CODEC.fieldOf("impact").forGetter((T t) -> t.impact),
                SoundProperty.CODEC.fieldOf("impact_sound").forGetter((T t) -> t.impactSound)).apply(i, make));
    }

    protected static <T extends HeartFormTimeline<T>> StreamCodec<RegistryFriendlyByteBuf, T> streamCodec(
            Function5<TimelineEntryData, SoundProperty, TimelineEntryData, TimelineEntryData, SoundProperty, T> make) {
        return StreamCodec.composite(
                TimelineEntryData.STREAM, (T t) -> t.spawn,
                SoundProperty.STREAM_CODEC, (T t) -> t.fireSound,
                TimelineEntryData.STREAM, (T t) -> t.trail,
                TimelineEntryData.STREAM, (T t) -> t.impact,
                SoundProperty.STREAM_CODEC, (T t) -> t.impactSound,
                make::apply);
    }

    @Override
    public List<BaseProperty<?>> getProperties() {
        return List.of(
                new MotionProperty(new TimelineOption(TimelineOption.SPAWN, spawn, ImmutableList.copyOf(ProjectileTimeline.SPAWN_OPTIONS)), List.of(fireSound)),
                new MotionProperty(new TimelineOption(TimelineOption.TRAIL, trail, ImmutableList.copyOf(ProjectileTimeline.TRAIL_OPTIONS))),
                new MotionProperty(new TimelineOption(TimelineOption.IMPACT, impact, ImmutableList.copyOf(ProjectileTimeline.RESOLVING_OPTIONS)),
                        List.of(impactSound)));
    }
}
