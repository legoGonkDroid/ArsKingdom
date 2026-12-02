package fun.dungeon.debauchery.arskingdom.orb;

import com.hollingsworth.arsnouveau.api.item.ArsNouveauCurio;
import com.minecolonies.api.colony.IColony;
import fun.dungeon.debauchery.arskingdom.heart.HeartTile;
import fun.dungeon.debauchery.arskingdom.orb.glyph.HeartGlyph;
import fun.dungeon.debauchery.arskingdom.registry.AKComponents;
import fun.dungeon.debauchery.arskingdom.registry.AKHeartGlyphs;
import fun.dungeon.debauchery.arskingdom.orb.beam.BeamGlyph;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoItem;
import software.bernie.geckolib.animatable.client.GeoRenderProvider;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotContext;

/** The Orb: worn in the "orb" curio slot and bound to a colony's Heart, it casts its heart glyph with the Heart's source ({@link OrbCasting}). */
public class HeartOrbItem extends ArsNouveauCurio implements GeoItem {
    public static final String SLOT = "orb";

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    public HeartOrbItem() {
        super();
    }

    /** The orb worn in the orb slot, or an empty stack. */
    public static ItemStack worn(LivingEntity entity) {
        // Not findFirstCurio: it answers from a cache.
        var handler = CuriosApi.getCuriosInventory(entity).flatMap(inv -> inv.getStacksHandler(SLOT)).orElse(null);
        for (int i = 0; handler != null && i < handler.getSlots(); i++) {
            ItemStack stack = handler.getStacks().getStackInSlot(i);
            if (stack.getItem() instanceof HeartOrbItem) {
                return stack;
            }
        }
        return ItemStack.EMPTY;
    }

    public static @Nullable BoundHeart bound(ItemStack stack) {
        return stack.get(AKComponents.BOUND_HEART.get());
    }

    /** What it casts. */
    public static HeartGlyph glyph() {
        return AKHeartGlyphs.BEAM.get();
    }

    /** Sneak-use on a colony's Heart binds the orb to it (before the jar's own use). */
    @Override
    public @NotNull InteractionResult onItemUseFirst(@NotNull ItemStack stack, UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null || !player.isSecondaryUseActive()
                || !(context.getLevel().getBlockEntity(context.getClickedPos()) instanceof HeartTile heart)) {
            return InteractionResult.PASS;
        }
        if (!context.getLevel().isClientSide()) {
            player.displayClientMessage(bind(stack, heart.boundColony(), player), true);
        }
        return InteractionResult.sidedSuccess(context.getLevel().isClientSide());
    }

    /**
     * Binds the orb to {@code colony} if it is one and the player may; returns what to tell the player. A worn orb that isn't bound yet
     * is bound too: in creative, equipping by use wears a copy and leaves the orb in hand, so the held one isn't the one that casts.
     */
    public static Component bind(ItemStack stack, @Nullable IColony colony, Player player) {
        if (colony == null) {
            return Component.translatable("com.ars_kingdom.orb.heart_unbound");
        }
        if (!BoundHeart.mayUse(colony, player.getUUID())) {
            return Component.translatable("com.ars_kingdom.orb.no_permission", colony.getName());
        }
        stack.set(AKComponents.BOUND_HEART.get(), BoundHeart.of(colony));
        stack.set(AKComponents.ORB_COLOR.get(), BeamGlyph.color(colony));
        ItemStack worn = worn(player);
        if (!worn.isEmpty() && bound(worn) == null) {
            worn.set(AKComponents.BOUND_HEART.get(), BoundHeart.of(colony));
            worn.set(AKComponents.ORB_COLOR.get(), BeamGlyph.color(colony));
        }
        return Component.translatable("com.ars_kingdom.orb.bound", colony.getName());
    }

    /** The kingdom color its heart is drawn in, or null for the default (unbound, or not yet seen by the server). */
    public static @Nullable Integer color(ItemStack stack) {
        return stack.get(AKComponents.ORB_COLOR.get());
    }

    /** Keeps {@link AKComponents#ORB_COLOR} in step with the bound colony's color, once a second, server side. */
    static void refreshColor(ItemStack stack, Level level) {
        if (!level.isClientSide() && level.getServer() != null && level.getGameTime() % 20 == 0) {
            refreshColor(stack, level.getServer());
        }
    }

    /** Sets {@link AKComponents#ORB_COLOR} from the bound colony now (removes it if unbound or the colony is gone). */
    public static void refreshColor(ItemStack stack, net.minecraft.server.MinecraftServer server) {
        BoundHeart bound = bound(stack);
        IColony colony = bound == null ? null : bound.colony(server);
        Integer color = colony == null ? null : BeamGlyph.color(colony);
        if (!Objects.equals(color, color(stack))) {
            if (color == null) {
                stack.remove(AKComponents.ORB_COLOR.get());
            } else {
                stack.set(AKComponents.ORB_COLOR.get(), color);
            }
        }
    }

    @Override
    public void inventoryTick(@NotNull ItemStack stack, @NotNull Level level, @NotNull Entity entity, int slot, boolean selected) {
        refreshColor(stack, level);
    }

    @Override
    public void curioTick(SlotContext context, ItemStack stack) {
        refreshColor(stack, context.entity().level());
    }

    @Override
    public void appendHoverText(@NotNull ItemStack stack, @NotNull TooltipContext context, @NotNull List<Component> tooltip, @NotNull TooltipFlag flag) {
        BoundHeart bound = bound(stack);
        tooltip.add(bound == null ? Component.translatable("com.ars_kingdom.orb.tooltip.unbound").withStyle(ChatFormatting.GRAY)
                : Component.translatable("com.ars_kingdom.orb.tooltip.bound", bound.colonyName()).withStyle(ChatFormatting.LIGHT_PURPLE));
        tooltip.add(Component.translatable("com.ars_kingdom.orb.tooltip.glyph", glyph().name()).withStyle(ChatFormatting.GOLD));
        tooltip.add(Component.translatable("com.ars_kingdom.orb.tooltip.use", Component.keybind("key.ars_kingdom.orb_channel"),
                Component.keybind("key.ars_kingdom.orb_detonate"), Component.keybind("key.ars_kingdom.orb_cancel")).withStyle(ChatFormatting.GRAY));
    }

    // ---- GeckoLib ------------------------------------------------------------------------------------------------------

    @Override
    public void createGeoRenderer(Consumer<GeoRenderProvider> consumer) {
        consumer.accept(new GeoRenderProvider() {
            private net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer renderer;

            @Override
            public net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer getGeoItemRenderer() {
                if (renderer == null) {
                    renderer = new fun.dungeon.debauchery.arskingdom.client.orb.OrbItemRenderer();
                }
                return renderer;
            }
        });
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "spin", 0, state -> state.setAndContinue(RawAnimation.begin().thenLoop("spin"))));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
