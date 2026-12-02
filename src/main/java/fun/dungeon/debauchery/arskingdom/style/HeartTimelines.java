package fun.dungeon.debauchery.arskingdom.style;

import com.hollingsworth.arsnouveau.api.particle.timelines.IParticleTimelineType;
import com.hollingsworth.arsnouveau.api.particle.timelines.SimpleParticleTimelineType;
import com.hollingsworth.arsnouveau.api.registry.ParticleTimelineRegistry;
import fun.dungeon.debauchery.arskingdom.ArsKingdom;
import fun.dungeon.debauchery.arskingdom.orb.spell.MethodHeartBeam;
import fun.dungeon.debauchery.arskingdom.orb.spell.MethodHeartRain;
import fun.dungeon.debauchery.arskingdom.orb.spell.MethodHeartSword;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The Heart forms' entries in Ars's style registry: they show in the Sanctum's style editor and in players' own spellbooks. */
public final class HeartTimelines {
    public static final DeferredRegister<IParticleTimelineType<?>> TIMELINES =
            DeferredRegister.create(ParticleTimelineRegistry.PARTICLE_TIMELINE_REGISTRY_KEY, ArsKingdom.MODID);

    public static final DeferredHolder<IParticleTimelineType<?>, IParticleTimelineType<HeartBeamTimeline>> BEAM = TIMELINES.register("heart_beam",
            () -> new SimpleParticleTimelineType<>(MethodHeartBeam.INSTANCE, HeartBeamTimeline.CODEC, HeartBeamTimeline.STREAM_CODEC, HeartBeamTimeline::new));
    public static final DeferredHolder<IParticleTimelineType<?>, IParticleTimelineType<HeartSwordTimeline>> SWORD = TIMELINES.register("heart_sword",
            () -> new SimpleParticleTimelineType<>(MethodHeartSword.INSTANCE, HeartSwordTimeline.CODEC, HeartSwordTimeline.STREAM_CODEC, HeartSwordTimeline::new));

    public static final DeferredHolder<IParticleTimelineType<?>, IParticleTimelineType<HeartRainTimeline>> RAIN = TIMELINES.register("heart_rain",
            () -> new SimpleParticleTimelineType<>(MethodHeartRain.INSTANCE, HeartRainTimeline.CODEC, HeartRainTimeline.STREAM_CODEC, HeartRainTimeline::new));

    private HeartTimelines() {
    }
}
