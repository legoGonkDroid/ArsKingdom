package fun.dungeon.debauchery.arskingdom.style;

import com.hollingsworth.arsnouveau.api.particle.PropertyParticleOptions;
import com.hollingsworth.arsnouveau.api.particle.configurations.properties.ColorProperty;
import com.hollingsworth.arsnouveau.api.particle.timelines.IParticleTimeline;
import com.hollingsworth.arsnouveau.api.particle.timelines.IParticleTimelineType;
import com.hollingsworth.arsnouveau.api.particle.timelines.LightTimeline;
import com.hollingsworth.arsnouveau.api.particle.timelines.TimelineMap;
import com.hollingsworth.arsnouveau.api.registry.ParticleTimelineRegistry;
import com.hollingsworth.arsnouveau.api.spell.AbstractSpellPart;
import com.hollingsworth.arsnouveau.api.spell.Spell;
import com.hollingsworth.arsnouveau.api.registry.ParticlePropertyRegistry;
import com.hollingsworth.arsnouveau.client.particle.ParticleColor;
import com.hollingsworth.arsnouveau.client.registry.ModParticles;
import com.minecolonies.api.colony.IColony;
import com.mojang.serialization.Codec;
import fun.dungeon.debauchery.arskingdom.ArsKingdom;
import fun.dungeon.debauchery.arskingdom.colony.dye.ColonyDyeSweeps;
import fun.dungeon.debauchery.arskingdom.data.ArsKingdomSavedData;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import com.hollingsworth.arsnouveau.api.spell.SpellResolver;
import fun.dungeon.debauchery.arskingdom.orb.BoundHeart;
import fun.dungeon.debauchery.arskingdom.orb.HeartOrbItem;
import fun.dungeon.debauchery.arskingdom.orb.beam.BeamGlyph;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Each colony's {@link KingdomStyle}: kept in {@link ArsKingdomSavedData} (so it works with the Sanctum unloaded), decoded once per
 * version. Ars encodes timelines with plain NBT, as its light tiles do, so we do too.
 *
 * <p>Colors never come from the style ({@link #recolor}): spells keep their colony's color, battlemages their school's.
 */
public final class KingdomStyles {
    private record Cached(int version, KingdomStyle style) {
    }

    private static final Map<Long, Cached> CACHE = new HashMap<>();

    private KingdomStyles() {
    }

    private static long key(IColony colony) {
        return (long) colony.getDimension().location().hashCode() << 32 | (colony.getID() & 0xFFFFFFFFL);
    }

    private static @Nullable ArsKingdomSavedData data(IColony colony) {
        return colony != null && colony.getWorld() instanceof ServerLevel level ? ArsKingdomSavedData.get(level) : null;
    }

    /** The colony's style; Ars's defaults when it has none (or no colony). */
    public static synchronized KingdomStyle get(@Nullable IColony colony) {
        ArsKingdomSavedData data = data(colony);
        CompoundTag tag = data == null ? null : data.colonyStyle(colony.getID());
        if (tag == null) {
            return KingdomStyle.DEFAULT;
        }
        int version = tag.getInt("version");
        Cached cached = CACHE.get(key(colony));
        if (cached != null && cached.version == version) {
            return cached.style;
        }
        KingdomStyle style = KingdomStyle.CODEC.parse(NbtOps.INSTANCE, tag).resultOrPartial(e -> ArsKingdom.LOGGER.warn("Bad kingdom style for {}: {}",
                colony.getName(), e)).orElse(KingdomStyle.DEFAULT.withVersion(version));
        CACHE.put(key(colony), new Cached(version, style));
        return style;
    }

    /** Sets the colony's style (its version is the stored one plus one) and restyles what it has placed. False if it can't be saved. */
    public static synchronized boolean set(IColony colony, TimelineMap timelines, CircleStyle circle) {
        ArsKingdomSavedData data = data(colony);
        if (data == null) {
            return false;
        }
        KingdomStyle style = new KingdomStyle(timelines, circle, get(colony).version() + 1);
        Tag tag = KingdomStyle.CODEC.encodeStart(NbtOps.INSTANCE, style).resultOrPartial(e -> ArsKingdom.LOGGER.warn("Can't save a kingdom style: {}", e))
                .orElse(null);
        if (!(tag instanceof CompoundTag compound)) {
            return false;
        }
        data.setColonyStyle(colony.getID(), compound);
        CACHE.put(key(colony), new Cached(style.version(), style));
        changed(colony, data);
        return true;
    }

    /** The lights on its land catch up: loaded chunks now, the others when they load (their sweep stamp is out of date). */
    private static void changed(IColony colony, ArsKingdomSavedData data) {
        data.bumpColony(colony.getID());
        ColonyDyeSweeps.queueColony(colony, true);
    }

    /**
     * The timelines {@code spell} resolves with under the kingdom's style: the style's entry for each form and effect in it (Ars's default
     * where the style has none), every particle in {@code color}.
     */
    public static TimelineMap forSpell(KingdomStyle style, Spell spell, ParticleColor color) {
        TimelineMap timelines = style.timelines();
        for (AbstractSpellPart part : spell.recipe()) {
            for (IParticleTimelineType<?> type : ParticleTimelineRegistry.PARTICLE_TIMELINE_REGISTRY) {
                if (type.getSpellPart() == part && !timelines.timelines().containsKey(type)) {
                    timelines = withDefault(timelines, type);
                }
            }
        }
        return recolor(timelines, color);
    }

    private static <T extends IParticleTimeline<T>> TimelineMap withDefault(TimelineMap timelines, IParticleTimelineType<T> type) {
        return timelines.put(type, type.create());
    }

    /** {@code spell} restyled for the colony, in {@code color}; unchanged while the colony keeps Ars's defaults. */
    public static Spell styled(@Nullable IColony colony, Spell spell, ParticleColor color) {
        KingdomStyle style = get(colony);
        return style.version() == 0 || spell.isEmpty() ? spell : spell.withTimeline(forSpell(style, spell, color)).withColor(color);
    }

    /** The colony's light style for its lights (magelights, sconces), or null while it keeps Ars's default look. */
    public static @Nullable LightTimeline lightStyle(@Nullable IColony colony) {
        KingdomStyle style = get(colony);
        return style.version() == 0 ? null : style.timelines().get(ParticleTimelineRegistry.LIGHT_TIMELINE.get());
    }

    /** The colony of the orb the player wears, bound: their Heart spells are the kingdom's. Null for none. */
    public static @Nullable IColony kingdomOf(ServerPlayer player) {
        BoundHeart bound = HeartOrbItem.bound(HeartOrbItem.worn(player));
        return bound == null ? null : bound.colony(player.server);
    }

    /**
     * A Heart spell cast by a member of {@code kingdom}: the rest of the spell resolves in the kingdom's style and color. (Always, not
     * only once the kingdom changed its style: a kingdom cast looks like the kingdom's.)
     */
    public static void styleCast(IColony kingdom, SpellResolver resolver) {
        ParticleColor color = ParticleColor.fromInt(BeamGlyph.color(kingdom));
        Spell spell = resolver.spellContext.getSpell();
        resolver.spellContext.withSpell(spell.withTimeline(forSpell(get(kingdom), spell, color)).withColor(color)).withColors(color);
    }

    // ---- color ---------------------------------------------------------------------------------------------------------------

    /**
     * The timelines with every particle color in them set to {@code color}, tinting on: whatever colors the style holds, and wherever a
     * timeline type keeps them. Works on the encoded form, so it covers every timeline type, addons' included. A particle choice without
     * a color of its own gets one.
     */
    public static TimelineMap recolor(TimelineMap timelines, ParticleColor color) {
        Tag encoded = TimelineMap.CODEC.encodeStart(NbtOps.INSTANCE, timelines).result().orElse(null);
        if (encoded == null) {
            return timelines;
        }
        paint(encoded, colorTag(color), typeTag(color));
        return TimelineMap.CODEC.parse(NbtOps.INSTANCE, encoded).result().orElse(timelines);
    }

    /** One timeline of a type, recolored. */
    public static <T extends IParticleTimeline<T>> T recolor(T timeline, ParticleColor color) {
        @SuppressWarnings("unchecked")
        Codec<T> codec = (Codec<T>) (Codec<?>) timeline.getType().codec().codec();
        Tag encoded = codec.encodeStart(NbtOps.INSTANCE, timeline).result().orElse(null);
        if (encoded == null) {
            return timeline;
        }
        paint(encoded, colorTag(color), typeTag(color));
        return codec.parse(NbtOps.INSTANCE, encoded).result().orElse(timeline);
    }

    private static final String COLOR_KEY = ParticlePropertyRegistry.COLOR_PROPERTY.getId().toString();
    private static final String TYPE_KEY = ParticlePropertyRegistry.TYPE_PROPERTY.getId().toString();

    private static CompoundTag colorTag(ParticleColor color) {
        return (CompoundTag) ColorProperty.CODEC.codec().encodeStart(NbtOps.INSTANCE, new ColorProperty(color, false)).getOrThrow();
    }

    /** A glow particle in {@code color}: for particle choices that have no particle type (Ars falls back to glow for those). */
    private static CompoundTag typeTag(ParticleColor color) {
        PropertyParticleOptions options = new PropertyParticleOptions(ModParticles.NEW_GLOW_TYPE.get());
        options.map.get(ParticlePropertyRegistry.TYPE_PROPERTY.get()).getColor().particleColor = color;
        CompoundTag encoded = (CompoundTag) PropertyParticleOptions.CODEC.codec().encodeStart(NbtOps.INSTANCE, options).getOrThrow();
        return encoded.getCompound("properties").getCompound(TYPE_KEY);
    }

    private static void paint(Tag tag, CompoundTag color, CompoundTag type) {
        if (tag instanceof CompoundTag compound) {
            if (compound.contains("particleColor")) {
                compound.put("particleColor", color.getCompound("particleColor").copy());
                compound.putBoolean("tintDisabled", false);
            }
            if (compound.contains("subProperties", Tag.TAG_COMPOUND)) {
                compound.getCompound("subProperties").put(COLOR_KEY, color.copy());
            }
            if (compound.contains("particleOptions", Tag.TAG_COMPOUND)) {
                CompoundTag properties = compound.getCompound("particleOptions").getCompound("properties");
                if (!properties.contains(TYPE_KEY)) {
                    properties.put(TYPE_KEY, type.copy());
                    compound.getCompound("particleOptions").put("properties", properties);
                }
            }
            for (String key : compound.getAllKeys()) {
                paint(compound.get(key), color, type);
            }
        } else if (tag instanceof ListTag list) {
            list.forEach(t -> paint(t, color, type));
        }
    }

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        synchronized (KingdomStyles.class) {
            CACHE.clear();
        }
    }
}
