package fun.dungeon.debauchery.arskingdom.client.orb;

import com.mojang.blaze3d.vertex.PoseStack;
import fun.dungeon.debauchery.arskingdom.orb.rain.HeartRainEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

/** The rain's casting circle, flat, its height above the entity (which sits at the cast point). Client only. */
public class HeartRainRenderer extends EntityRenderer<HeartRainEntity> {
    private static final ResourceLocation WHITE = ResourceLocation.withDefaultNamespace("textures/misc/white.png");

    public HeartRainRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public boolean shouldRender(HeartRainEntity rain, Frustum frustum, double x, double y, double z) {
        return true;
    }

    @Override
    public ResourceLocation getTextureLocation(HeartRainEntity rain) {
        return WHITE;
    }

    @Override
    public void render(HeartRainEntity rain, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        pose.pushPose();
        pose.translate(0, rain.height(), 0);
        HeartBeamRenderer.circle(rain.circle(), rain.school(), pose, buffers, rain.shownRadius(partialTick), rain.tickCount + partialTick,
                rain.color() & 0xFFFFFF);
        pose.popPose();
    }
}
