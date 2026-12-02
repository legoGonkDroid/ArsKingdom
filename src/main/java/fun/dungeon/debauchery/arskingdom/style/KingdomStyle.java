package fun.dungeon.debauchery.arskingdom.style;

import com.hollingsworth.arsnouveau.api.particle.timelines.TimelineMap;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * How a kingdom's spells look and sound: Ars Nouveau particle timelines (one per form or effect, as a spellbook's style page sets them)
 * and the casting circle. Colors in the timelines mean nothing: {@link KingdomStyles#recolor} paints over them when the style is used.
 * {@code version} goes up with every change, so caches and swept chunks know to catch up.
 */
public record KingdomStyle(TimelineMap timelines, CircleStyle circle, int version) {
    public static final KingdomStyle DEFAULT = new KingdomStyle(new TimelineMap(), CircleStyle.DEFAULT, 0);

    public static final Codec<KingdomStyle> CODEC = RecordCodecBuilder.create(i -> i.group(
            TimelineMap.CODEC.optionalFieldOf("timelines", new TimelineMap()).forGetter(KingdomStyle::timelines),
            CircleStyle.CODEC.optionalFieldOf("circle", CircleStyle.DEFAULT).forGetter(KingdomStyle::circle),
            Codec.INT.optionalFieldOf("version", 0).forGetter(KingdomStyle::version)).apply(i, KingdomStyle::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, KingdomStyle> STREAM_CODEC = StreamCodec.composite(
            TimelineMap.STREAM, KingdomStyle::timelines,
            CircleStyle.STREAM_CODEC, KingdomStyle::circle,
            ByteBufCodecs.VAR_INT, KingdomStyle::version,
            KingdomStyle::new);

    public KingdomStyle withVersion(int version) {
        return new KingdomStyle(timelines, circle, version);
    }
}
