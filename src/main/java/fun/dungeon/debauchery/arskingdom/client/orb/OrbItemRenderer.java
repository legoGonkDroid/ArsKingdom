package fun.dungeon.debauchery.arskingdom.client.orb;

import com.hollingsworth.arsnouveau.client.particle.ParticleColor;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fun.dungeon.debauchery.arskingdom.ArsKingdom;
import fun.dungeon.debauchery.arskingdom.orb.HeartOrbItem;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoItemRenderer;

/**
 * Draws the Orb (model, texture and animation by {@code tools/gen_orb_model.py}). The heart's texture is white, so it is tinted with
 * the bound kingdom's color (Ars purple when unbound) and drawn full bright. Client only.
 */
public class OrbItemRenderer extends GeoItemRenderer<HeartOrbItem> {
    private static final String HEART = "heart";

    public OrbItemRenderer() {
        super(new GeoModel<>() {
            @Override
            public ResourceLocation getModelResource(HeartOrbItem item) {
                return ArsKingdom.id("geo/heart_orb.geo.json");
            }

            @Override
            public ResourceLocation getTextureResource(HeartOrbItem item) {
                return ArsKingdom.id("textures/item/heart_orb.png");
            }

            @Override
            public ResourceLocation getAnimationResource(HeartOrbItem item) {
                return ArsKingdom.id("animations/heart_orb_animations.json");
            }
        });
    }

    @Override
    public void renderRecursively(PoseStack poseStack, HeartOrbItem animatable, GeoBone bone, RenderType renderType, MultiBufferSource bufferSource,
                                  VertexConsumer buffer, boolean isReRender, float partialTick, int packedLight, int packedOverlay, int colour) {
        if (HEART.equals(bone.getName())) {
            Integer rgb = currentItemStack == null ? null : HeartOrbItem.color(currentItemStack);
            int tint = rgb == null ? ParticleColor.defaultParticleColor().getColor() : rgb;
            colour = FastColor.ARGB32.multiply(colour, 0xFF000000 | tint);
            packedLight = LightTexture.FULL_BRIGHT;
        }
        super.renderRecursively(poseStack, animatable, bone, renderType, bufferSource, buffer, isReRender, partialTick, packedLight, packedOverlay, colour);
    }
}
