package fun.dungeon.debauchery.arskingdom.heart;

import com.minecolonies.api.colony.IColony;
import fun.dungeon.debauchery.arskingdom.orb.BoundHeart;
import fun.dungeon.debauchery.arskingdom.registry.AKComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** The Kingdom Source Jar's item: sneak-use on a colony's Heart binds it (owner and officers only, as the orb). */
public class KingdomJarItem extends BlockItem {
    public KingdomJarItem(Block block, Properties properties) {
        super(block, properties);
    }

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

    /** Binds {@code stack} (the whole stack) to {@code colony} if the player may; returns what to tell them. */
    public static Component bind(ItemStack stack, @Nullable IColony colony, Player player) {
        if (colony == null) {
            return Component.translatable("com.ars_kingdom.orb.heart_unbound");
        }
        if (!BoundHeart.mayUse(colony, player.getUUID())) {
            return Component.translatable("com.ars_kingdom.kingdom_jar.no_permission", colony.getName());
        }
        stack.set(AKComponents.BOUND_HEART.get(), BoundHeart.of(colony));
        return Component.translatable("com.ars_kingdom.kingdom_jar.bound", colony.getName());
    }
}
