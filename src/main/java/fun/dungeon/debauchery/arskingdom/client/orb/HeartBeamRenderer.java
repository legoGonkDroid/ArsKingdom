package fun.dungeon.debauchery.arskingdom.client.orb;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fun.dungeon.debauchery.arskingdom.ArsKingdom;
import fun.dungeon.debauchery.arskingdom.orb.beam.HeartBeamEntity;
import fun.dungeon.debauchery.arskingdom.style.CircleStyle;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/**
 * The casting circle and the beam. The circle is the kingdom's style on Ars Zero's circle model ({@link KingdomCircle}); without Ars Zero,
 * ours ({@code tools/gen_heart_circle.py}). Client only.
 */
public class HeartBeamRenderer extends EntityRenderer<HeartBeamEntity> {
    private static final ResourceLocation OWN_CIRCLE = ArsKingdom.id("textures/entity/heart_circle.png");
    private static final ResourceLocation WHITE = ResourceLocation.withDefaultNamespace("textures/misc/white.png");
    private static final int SIDES = 16;

    public HeartBeamRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public boolean shouldRender(HeartBeamEntity beam, Frustum frustum, double x, double y, double z) {
        return true;
    }

    @Override
    public ResourceLocation getTextureLocation(HeartBeamEntity beam) {
        return OWN_CIRCLE;
    }

    @Override
    public void render(HeartBeamEntity beam, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        float radius = beam.shownRadius(partialTick);
        Vec3 direction = beam.direction(partialTick);
        float age = beam.tickCount + partialTick;
        int color = beam.color() & 0xFFFFFF;
        pose.pushPose();
        pose.mulPose(new Quaternionf().rotationTo(0, 1, 0, (float) direction.x, (float) direction.y, (float) direction.z));
        pose.pushPose();
        pose.translate(0, HeartBeamEntity.BASE_OFFSET, 0);
        circle(beam.circle(), beam.school(), pose, buffers, radius * HeartBeamEntity.CIRCLE_SCALE, age, color);
        pose.popPose();
        float length = beam.shownLength(partialTick);
        if (length > HeartBeamEntity.BASE_OFFSET) {
            beam(beam, pose, buffers, radius, length, direction, partialTick, color);
        }
        pose.popPose();
    }

    // ---- circle ----------------------------------------------------------------------------------------------------------

    /** Lies flat, facing up: the kingdom's circle on Ars Zero's model, or without Ars Zero our own drawn one. */
    public static void circle(CircleStyle style, String school, PoseStack pose, MultiBufferSource buffers, float radius, float age, int color) {
        if (!style.enabled()) {
            return;
        }
        if (KingdomCircle.available()) {
            KingdomCircle.render(pose, buffers, style, school, radius, age, color);
            return;
        }
        VertexConsumer out = buffers.getBuffer(RenderType.entityTranslucentEmissive(OWN_CIRCLE));
        pose.pushPose();
        pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(age * 1.5F * style.speed()));
        quad(pose, out, -radius, -radius, radius, radius, 0, 0, 1, 1, color, 0F);
        pose.popPose();
    }

    private static void quad(PoseStack pose, VertexConsumer out, float x0, float z0, float x1, float z1, float u0, float v0, float u1, float v1,
                             int color, float y) {
        vertex(pose, out, x0, y, z0, u0, v0, color, 230);
        vertex(pose, out, x0, y, z1, u0, v1, color, 230);
        vertex(pose, out, x1, y, z1, u1, v1, color, 230);
        vertex(pose, out, x1, y, z0, u1, v0, color, 230);
    }

    // ---- beam ------------------------------------------------------------------------------------------------------------

    /** A bright core in two layers of glow; faint for a camera inside it, so its caster can still see. */
    private static void beam(HeartBeamEntity beam, PoseStack pose, MultiBufferSource buffers, float radius, float length, Vec3 direction,
                             float partialTick, int color) {
        Vec3 camera = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().subtract(beam.getPosition(partialTick));
        double along = camera.dot(direction);
        boolean inside = along > -1 && along < length + 1 && camera.subtract(direction.scale(along)).length() < radius * HeartBeamEntity.CIRCLE_SCALE;
        float fade = inside ? 0.2F : 1F;
        VertexConsumer out = buffers.getBuffer(RenderType.entityTranslucentEmissive(WHITE));
        tube(pose, out, radius * 0.45F, length, whiten(color), (int) (235 * fade));
        tube(pose, out, radius * 0.75F, length, color, (int) (120 * fade));
        tube(pose, out, radius, length, color, (int) (70 * fade));
    }

    private static int whiten(int color) {
        int r = Mth.lerpInt(0.7F, color >> 16 & 255, 255);
        int g = Mth.lerpInt(0.7F, color >> 8 & 255, 255);
        int b = Mth.lerpInt(0.7F, color & 255, 255);
        return r << 16 | g << 8 | b;
    }

    private static void tube(PoseStack pose, VertexConsumer out, float r, float length, int color, int alpha) {
        for (int i = 0; i < SIDES; i++) {
            float a = Mth.TWO_PI * i / SIDES;
            float b = Mth.TWO_PI * (i + 1) / SIDES;
            float ax = Mth.cos(a) * r;
            float az = Mth.sin(a) * r;
            float bx = Mth.cos(b) * r;
            float bz = Mth.sin(b) * r;
            vertex(pose, out, ax, HeartBeamEntity.BASE_OFFSET, az, 0, 0, color, alpha);
            vertex(pose, out, ax, length, az, 0, 1, color, alpha);
            vertex(pose, out, bx, length, bz, 1, 1, color, alpha);
            vertex(pose, out, bx, HeartBeamEntity.BASE_OFFSET, bz, 1, 0, color, alpha);
        }
    }

    private static void vertex(PoseStack pose, VertexConsumer out, float x, float y, float z, float u, float v, int color, int alpha) {
        out.addVertex(pose.last().pose(), x, y, z).setColor(color >> 16 & 255, color >> 8 & 255, color & 255, alpha).setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
    }
}
