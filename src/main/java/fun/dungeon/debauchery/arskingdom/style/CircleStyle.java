package fun.dungeon.debauchery.arskingdom.style;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import org.jetbrains.annotations.Nullable;

/**
 * The kingdom's casting circle (Heart glyphs), as Ars Zero's casting-circle page sets it up: which rings of Ars Zero's circle model show,
 * the symbol in the middle (the spell's school, none, or a chosen one), how fast it turns and how many ticks it takes to fade in. No color
 * (it is the colony's) and no placement (heart circles have fixed spots). The names are Ars Zero's bone names; our own type, so nothing
 * here needs Ars Zero.
 */
public record CircleStyle(boolean enabled, Set<String> rings, boolean symbolAuto, Optional<String> symbol, float speed, int fadeInTicks) {
    /** Ars Zero's outline bones, in its page's order. */
    public static final List<String> RINGS = List.of("alphabet", "circle_big", "circle_small", "circle_big_thick", "triangle_big",
            "pentagram_big", "square_small", "triangle_small");
    /** Ars Zero's symbol bones: one per school of magic. */
    public static final List<String> SYMBOLS = List.of("school_fire", "school_water", "school_earth", "school_air", "school_abjuration",
            "school_anima", "school_conjuration", "school_manipulation");
    public static final float MIN_SPEED = 0F;
    public static final float MAX_SPEED = 4F;
    public static final int MAX_FADE_IN = 100;

    /** Ars Zero's default: lettering, the big and the small circle, the spell's school, normal speed. */
    public static final CircleStyle DEFAULT = new CircleStyle(true, Set.of("alphabet", "circle_big", "circle_small"), true, Optional.empty(), 1F, 10);

    public static final Codec<CircleStyle> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.BOOL.fieldOf("enabled").forGetter(CircleStyle::enabled),
            Codec.STRING.listOf().xmap(l -> (Set<String>) new TreeSet<>(l), s -> List.copyOf(s)).fieldOf("rings").forGetter(CircleStyle::rings),
            Codec.BOOL.fieldOf("symbol_auto").forGetter(CircleStyle::symbolAuto),
            Codec.STRING.optionalFieldOf("symbol").forGetter(CircleStyle::symbol),
            Codec.FLOAT.fieldOf("speed").forGetter(CircleStyle::speed),
            Codec.INT.fieldOf("fade_in").forGetter(CircleStyle::fadeInTicks)).apply(i, CircleStyle::of));

    public static final StreamCodec<ByteBuf, CircleStyle> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, CircleStyle::enabled,
            ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list(RINGS.size())).map(l -> (Set<String>) new TreeSet<>(l), s -> List.copyOf(s)), CircleStyle::rings,
            ByteBufCodecs.BOOL, CircleStyle::symbolAuto,
            ByteBufCodecs.optional(ByteBufCodecs.STRING_UTF8), CircleStyle::symbol,
            ByteBufCodecs.FLOAT, CircleStyle::speed,
            ByteBufCodecs.VAR_INT, CircleStyle::fadeInTicks,
            CircleStyle::of);

    /** Only known names, and numbers in range: what a client sends can't put anything else into a kingdom's style. */
    public static CircleStyle of(boolean enabled, Set<String> rings, boolean symbolAuto, Optional<String> symbol, float speed, int fadeInTicks) {
        Set<String> known = new TreeSet<>(rings);
        known.retainAll(RINGS);
        return new CircleStyle(enabled, Set.copyOf(known), symbolAuto, symbol.filter(SYMBOLS::contains),
                Float.isFinite(speed) ? Math.max(MIN_SPEED, Math.min(MAX_SPEED, speed)) : 1F, Math.max(0, Math.min(MAX_FADE_IN, fadeInTicks)));
    }

    /** The symbol bone to show for a spell of {@code school} (an Ars school id such as {@code fire}), or null for none. */
    public @Nullable String symbolFor(@Nullable String school) {
        if (!symbolAuto) {
            return symbol.orElse(null);
        }
        String bone = school == null ? null : "school_" + school;
        return SYMBOLS.contains(bone) ? bone : null;
    }
}
