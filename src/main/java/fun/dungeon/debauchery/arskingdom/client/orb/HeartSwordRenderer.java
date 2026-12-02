package fun.dungeon.debauchery.arskingdom.client.orb;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import fun.dungeon.debauchery.arskingdom.orb.sword.HeartSwordEntity;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/**
 * The sword: a glowing blade in the kingdom's color with a darker hilt, drawn from boxes (no texture). Over its caster's head while it
 * charges; during the swing it is held at the caster's middle and leaves a fading trail. Client only.
 */
public class HeartSwordRenderer extends EntityRenderer<HeartSwordEntity> {
    private static final ResourceLocation WHITE = ResourceLocation.withDefaultNamespace("textures/misc/white.png");
    /** Degrees of trail behind the blade. */
    private static final float TRAIL = 50;
    /** The sword fades out over this much of a swing after it ends. */
    private static final float FADE = 0.3F;
    /** During the swing the entity sits at the caster's middle: about this far above their feet. */
    private static final float FEET_BELOW_CENTER = 1.08F;

    public HeartSwordRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public boolean shouldRender(HeartSwordEntity sword, Frustum frustum, double x, double y, double z) {
        return true;
    }

    @Override
    public ResourceLocation getTextureLocation(HeartSwordEntity sword) {
        return WHITE;
    }

    @Override
    public void render(HeartSwordEntity sword, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        float length = sword.shownLength(partialTick);
        if (length <= 0) {
            return;
        }
        Shape shape = new Shape(length);
        int color = sword.color() & 0xFFFFFF;
        float progress = sword.swingProgress(partialTick);
        feetCircle(sword, pose, buffers, partialTick, progress, length, color);
        // Only now: drawing the circle switches buffers, which would end one taken before it.
        VertexConsumer out = buffers.getBuffer(RenderType.entityTranslucentEmissive(WHITE));
        pose.pushPose();
        if (progress < 0) {
            overhead(sword, pose, partialTick, shape);
            sword(pose, out, shape, color, 1F);
        } else {
            float fade = progress <= 1 ? 1 : Mth.clamp(1 - (progress - 1) / FADE, 0, 1);
            if (fade > 0) {
                float swingYaw = sword.swingYaw();
                if (progress > HeartSwordEntity.WIND && progress < 1 + FADE) {
                    trail(pose, out, swingYaw, Math.min(progress, 1), shape, color, fade);
                }
                Vec3 d = blade(swingYaw, progress);
                pose.mulPose(new Quaternionf().rotationTo(0, 1, 0, (float) d.x, (float) d.y, (float) d.z));
                pose.translate(0, -shape.gripMiddle(), 0);              // held at the grip
                sword(pose, out, shape, color, fade);
            }
        }
        pose.popPose();
    }

    /** The kingdom's casting circle flat under the caster's feet, growing with the sword, until the swing is over. */
    private static void feetCircle(HeartSwordEntity sword, PoseStack pose, MultiBufferSource buffers, float partialTick, float progress, float length,
                                   int color) {
        if (progress > 1 + FADE || !KingdomCircle.available()) {
            return;
        }
        Entity caster = sword.caster();
        Vec3 at = sword.getPosition(partialTick);
        pose.pushPose();
        if (progress < 0 && caster != null) {
            Vec3 feet = caster.getPosition(partialTick);
            pose.translate(feet.x - at.x, feet.y - at.y + 0.02, feet.z - at.z);
        } else if (progress < 0) {
            pose.translate(0, -2.1, 0);                              // no caster known: the sword's hold height above the feet
        } else {
            pose.translate(0, -FEET_BELOW_CENTER, 0);
        }
        KingdomCircle.render(pose, buffers, sword.circle(), sword.school(), Math.max(1F, length * 0.35F), sword.tickCount + partialTick, color);
        pose.popPose();
    }

    /** Over the caster's head, pointing up, its flat facing where they look, bobbing a little. */
    private static void overhead(HeartSwordEntity sword, PoseStack pose, float partialTick, Shape shape) {
        Entity caster = sword.caster();
        Vec3 at = sword.getPosition(partialTick);
        float facing = sword.getViewYRot(partialTick);
        if (caster != null) {
            Vec3 head = caster.getPosition(partialTick).add(0, caster.getBbHeight() + HeartSwordEntity.OVERHEAD, 0);
            pose.translate(head.x - at.x, head.y - at.y, head.z - at.z);
            facing = caster.getViewYRot(partialTick);
        }
        pose.translate(0, shape.hiltBelowGuard() + Mth.sin((sword.tickCount + partialTick) * 0.15F) * 0.06F, 0);
        pose.mulPose(Axis.YP.rotationDegrees(-facing));
    }

    /** Where the blade points: down from overhead to the right during the wind-up, then sweeping right to left through the front. */
    private static Vec3 blade(float yaw, float progress) {
        if (progress < HeartSwordEntity.WIND) {
            float a = progress / HeartSwordEntity.WIND * Mth.HALF_PI;
            return new Vec3(0, Mth.cos(a), 0).add(HeartSwordEntity.direction(yaw, 90).scale(Mth.sin(a)));
        }
        return HeartSwordEntity.direction(yaw, HeartSwordEntity.sweepAngle(Math.min(progress, 1)));
    }

    // ---- shapes ----------------------------------------------------------------------------------------------------------

    /** Sizes for a blade {@code length} long; the guard sits at y = 0, the blade goes up from it, the hilt down. */
    private record Shape(float length) {
        float halfWidth() {
            return Math.max(0.12F, length * 0.07F);
        }

        float halfThick() {
            return halfWidth() * 0.2F;
        }

        float guardHeight() {
            return halfWidth() * 0.5F;
        }

        float gripLength() {
            return Math.max(0.35F, length * 0.18F);
        }

        float pommel() {
            return halfWidth() * 0.55F;
        }

        /** From the guard's top down to the bottom of the pommel. */
        float hiltBelowGuard() {
            return guardHeight() + gripLength() + pommel() * 2;
        }

        float gripMiddle() {
            return -guardHeight() - gripLength() / 2;
        }
    }

    private static void sword(PoseStack pose, VertexConsumer out, Shape s, int color, float fade) {
        float hw = s.halfWidth();
        float ht = s.halfThick();
        int hilt = darken(color);
        // Blade: a bright core in a glow.
        blade(pose, out, hw, ht, s.length(), whiten(color), (int) (225 * fade));
        blade(pose, out, hw * 1.45F, ht * 2.2F, s.length() * 1.03F, color, (int) (90 * fade));
        // Guard, grip and pommel.
        box(pose, out, -hw * 2.3F, -s.guardHeight(), -ht * 2.6F, hw * 2.3F, 0, ht * 2.6F, hilt, (int) (235 * fade));
        float gw = hw * 0.32F;
        float gripBottom = -s.guardHeight() - s.gripLength();
        box(pose, out, -gw, gripBottom, -gw, gw, -s.guardHeight(), gw, darken(hilt), (int) (235 * fade));
        float p = s.pommel();
        box(pose, out, -p, gripBottom - 2 * p, -p, p, gripBottom, p, hilt, (int) (235 * fade));
    }

    /** A diamond-section blade from y = 0, straight for most of its length, then tapering to its point. */
    private static void blade(PoseStack pose, VertexConsumer out, float hw, float ht, float length, int color, int alpha) {
        float straight = length * 0.8F;
        float[][] ring = {{hw, 0}, {0, ht}, {-hw, 0}, {0, -ht}};
        for (int i = 0; i < 4; i++) {
            float[] a = ring[i];
            float[] b = ring[(i + 1) % 4];
            vertex(pose, out, a[0], 0, a[1], color, alpha);
            vertex(pose, out, a[0], straight, a[1], color, alpha);
            vertex(pose, out, b[0], straight, b[1], color, alpha);
            vertex(pose, out, b[0], 0, b[1], color, alpha);
            vertex(pose, out, a[0], straight, a[1], color, alpha);
            vertex(pose, out, 0, length, 0, color, alpha);
            vertex(pose, out, 0, length, 0, color, alpha);
            vertex(pose, out, b[0], straight, b[1], color, alpha);
        }
    }

    private static void box(PoseStack pose, VertexConsumer out, float x0, float y0, float z0, float x1, float y1, float z1, int color, int alpha) {
        float[][] c = {{x0, y0, z0}, {x1, y0, z0}, {x1, y1, z0}, {x0, y1, z0}, {x0, y0, z1}, {x1, y0, z1}, {x1, y1, z1}, {x0, y1, z1}};
        int[][] faces = {{0, 1, 2, 3}, {5, 4, 7, 6}, {4, 0, 3, 7}, {1, 5, 6, 2}, {3, 2, 6, 7}, {4, 5, 1, 0}};
        for (int[] f : faces) {
            for (int i : f) {
                vertex(pose, out, c[i][0], c[i][1], c[i][2], color, alpha);
            }
        }
    }

    /** A flat fan behind the blade at the height it swings, fading away from it. */
    private static void trail(PoseStack pose, VertexConsumer out, float yaw, float progress, Shape s, int color, float fade) {
        float now = HeartSwordEntity.sweepAngle(progress);
        float inner = s.length() * 0.25F;
        float outer = s.length();
        int steps = 10;
        for (int i = 0; i < steps; i++) {
            float a0 = Math.min(90, now + TRAIL * i / steps);
            float a1 = Math.min(90, now + TRAIL * (i + 1) / steps);
            if (a1 <= a0) {
                break;
            }
            int alpha0 = (int) (110 * fade * (1 - i / (float) steps));
            int alpha1 = (int) (110 * fade * (1 - (i + 1) / (float) steps));
            Vec3 d0 = HeartSwordEntity.direction(yaw, a0);
            Vec3 d1 = HeartSwordEntity.direction(yaw, a1);
            vertex(pose, out, (float) d0.x * inner, 0, (float) d0.z * inner, color, alpha0 / 3);
            vertex(pose, out, (float) d0.x * outer, 0, (float) d0.z * outer, color, alpha0);
            vertex(pose, out, (float) d1.x * outer, 0, (float) d1.z * outer, color, alpha1);
            vertex(pose, out, (float) d1.x * inner, 0, (float) d1.z * inner, color, alpha1 / 3);
        }
    }

    private static int whiten(int color) {
        return mix(color, 0xFFFFFF, 0.6F);
    }

    private static int darken(int color) {
        return mix(color, 0x000000, 0.45F);
    }

    private static int mix(int color, int with, float t) {
        int r = Mth.lerpInt(t, color >> 16 & 255, with >> 16 & 255);
        int g = Mth.lerpInt(t, color >> 8 & 255, with >> 8 & 255);
        int b = Mth.lerpInt(t, color & 255, with & 255);
        return r << 16 | g << 8 | b;
    }

    private static void vertex(PoseStack pose, VertexConsumer out, float x, float y, float z, int color, int alpha) {
        out.addVertex(pose.last().pose(), x, y, z).setColor(color >> 16 & 255, color >> 8 & 255, color & 255, Math.max(0, alpha)).setUv(0, 0)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
    }
}
