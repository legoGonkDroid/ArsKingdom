package fun.dungeon.debauchery.arskingdom.client.orb;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import fun.dungeon.debauchery.arskingdom.compat.ArsZeroBridge;
import fun.dungeon.debauchery.arskingdom.style.CircleStyle;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoObjectRenderer;
import software.bernie.geckolib.util.Color;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * The kingdom's casting circle, drawn from Ars Zero's installed circle model (read at runtime, never shipped): only the rings and the
 * symbol the style picks show, it turns at the style's speed, fades in, and glows in the colony's color. Lies flat, facing up, at the
 * pose's origin. Client only.
 */
public final class KingdomCircle {
    /** The model's circles are 64 pixels across: 2 blocks of radius. */
    private static final float MODEL_RADIUS = 2F;

    private static final class Animatable implements GeoAnimatable {
        private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

        @Override
        public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        }

        @Override
        public AnimatableInstanceCache getAnimatableInstanceCache() {
            return cache;
        }

        @Override
        public double getTick(Object object) {
            return 0;
        }
    }

    private static final class Renderer extends GeoObjectRenderer<Animatable> {
        private Set<String> shown = Set.of();
        private int argb = 0xFFFFFFFF;

        Renderer() {
            super(new GeoModel<>() {
                @Override
                public ResourceLocation getModelResource(Animatable animatable) {
                    return ArsZeroBridge.CIRCLE_MODEL;
                }

                @Override
                public ResourceLocation getTextureResource(Animatable animatable) {
                    return ArsZeroBridge.CIRCLE_TEXTURE;
                }

                @Override
                public ResourceLocation getAnimationResource(Animatable animatable) {
                    return ArsZeroBridge.CIRCLE_ANIMATION;
                }
            });
        }

        @Override
        public void preRender(PoseStack poseStack, Animatable animatable, BakedGeoModel model, @Nullable MultiBufferSource bufferSource,
                              @Nullable VertexConsumer buffer, boolean isReRender, float partialTick, int packedLight, int packedOverlay, int colour) {
            for (GeoBone bone : model.topLevelBones()) {
                show(bone, false);
            }
        }

        /** Shows the picked bones with everything under them, and the bones above them; hides the rest. */
        private boolean show(GeoBone bone, boolean parentShown) {
            boolean shownHere = parentShown || shown.contains(bone.getName());
            boolean below = false;
            for (GeoBone child : bone.getChildBones()) {
                below |= show(child, shownHere);
            }
            boolean visible = shownHere || below;
            bone.setHidden(!visible);
            if (visible) {
                bone.setChildrenHidden(false);
            }
            return visible;
        }

        @Override
        public Color getRenderColor(Animatable animatable, float partialTick, int packedLight) {
            return new Color(argb);
        }

        @Override
        public RenderType getRenderType(Animatable animatable, ResourceLocation texture, @Nullable MultiBufferSource bufferSource, float partialTick) {
            return RenderType.entityTranslucentEmissive(texture);
        }
    }

    private static @Nullable Renderer renderer;
    private static final Animatable ANIMATABLE = new Animatable();

    private KingdomCircle() {
    }

    /** Whether Ars Zero's circle model is there to draw. */
    public static boolean available() {
        return Minecraft.getInstance().getResourceManager().getResource(ArsZeroBridge.CIRCLE_TEXTURE).isPresent()
                && software.bernie.geckolib.cache.GeckoLibCache.getBakedModels().containsKey(ArsZeroBridge.CIRCLE_MODEL);
    }

    /**
     * Draws it {@code radius} blocks across from the middle. {@code age}: ticks since it appeared (fade in, turning); {@code school}: the
     * spell's school id, for the auto symbol.
     */
    public static void render(PoseStack pose, MultiBufferSource buffers, CircleStyle style, @Nullable String school, float radius, float age, int rgb) {
        if (!style.enabled()) {
            return;
        }
        if (renderer == null) {
            renderer = new Renderer();
        }
        Set<String> shown = new HashSet<>(style.rings());
        String symbol = style.symbolFor(school);
        if (symbol != null) {
            shown.add(symbol);
        }
        float fade = style.fadeInTicks() <= 0 ? 1F : Math.min(1F, age / style.fadeInTicks());
        renderer.shown = shown;
        renderer.argb = (int) (fade * 255) << 24 | rgb & 0xFFFFFF;
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(age * 1.5F * style.speed()));
        float scale = radius / MODEL_RADIUS;
        pose.scale(scale, scale, scale);
        renderer.render(pose, ANIMATABLE, buffers, null, null, LightTexture.FULL_BRIGHT, 0);
        pose.popPose();
    }
}
