package fun.dungeon.debauchery.arskingdom.registry;

import fun.dungeon.debauchery.arskingdom.ArsKingdom;
import fun.dungeon.debauchery.arskingdom.orb.beam.BeamGlyph;
import fun.dungeon.debauchery.arskingdom.orb.glyph.HeartGlyph;
import fun.dungeon.debauchery.arskingdom.orb.rain.RainGlyph;
import fun.dungeon.debauchery.arskingdom.orb.sword.SwordGlyph;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The heart glyph registry ({@code ars_kingdom:heart_glyph}) and our own glyphs. */
public final class AKHeartGlyphs {
    public static final ResourceKey<Registry<HeartGlyph>> KEY = ResourceKey.createRegistryKey(ArsKingdom.id("heart_glyph"));
    public static final DeferredRegister<HeartGlyph> GLYPHS = DeferredRegister.create(KEY, ArsKingdom.MODID);
    public static final Registry<HeartGlyph> REGISTRY = GLYPHS.makeRegistry(b -> b.sync(true));

    public static final DeferredHolder<HeartGlyph, BeamGlyph> BEAM = GLYPHS.register("beam", BeamGlyph::new);
    public static final DeferredHolder<HeartGlyph, SwordGlyph> SWORD = GLYPHS.register("sword", SwordGlyph::new);
    public static final DeferredHolder<HeartGlyph, RainGlyph> RAIN = GLYPHS.register("rain", RainGlyph::new);

    private AKHeartGlyphs() {
    }
}
