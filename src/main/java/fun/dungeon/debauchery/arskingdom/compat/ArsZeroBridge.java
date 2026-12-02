package fun.dungeon.debauchery.arskingdom.compat;

import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.ModList;

/** Ars Zero, if installed (optional, MIT): we read its circle model's resources at runtime and never ship them. Names nothing of its code. */
public final class ArsZeroBridge {
    public static final String MODID = "ars_zero";
    public static final ResourceLocation CIRCLE_MODEL = ResourceLocation.fromNamespaceAndPath(MODID, "geo/arcane_circle.geo.json");
    public static final ResourceLocation CIRCLE_TEXTURE = ResourceLocation.fromNamespaceAndPath(MODID, "textures/entity/arcane_circle.png");
    public static final ResourceLocation CIRCLE_ANIMATION = ResourceLocation.fromNamespaceAndPath(MODID, "animations/arcane_circle.animation.json");

    private ArsZeroBridge() {
    }

    public static boolean installed() {
        return ModList.get().isLoaded(MODID);
    }
}
