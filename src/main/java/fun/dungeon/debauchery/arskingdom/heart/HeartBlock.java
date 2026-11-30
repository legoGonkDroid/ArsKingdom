package fun.dungeon.debauchery.arskingdom.heart;

import com.hollingsworth.arsnouveau.common.block.SourceJar;
import com.hollingsworth.arsnouveau.common.block.TickableModBlock;
import com.hollingsworth.arsnouveau.common.items.data.BlockFillContents;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.jetbrains.annotations.Nullable;

/**
 * The Heart of the Kingdom (M3a): a source jar that, placed in a colony's Source Sanctum, holds the colony's whole
 * source store ({@link HeartTile}). Outside a colony it is a plain 10,000-source jar. Drawn as a floating, spinning
 * heart (GeckoLib), so the jar's {@code fill} state is never shown.
 */
public class HeartBlock extends SourceJar {
    public static final String ID = "heart_of_the_kingdom";

    public HeartBlock() {
        super(TickableModBlock.defaultProperties().noOcclusion().lightLevel(s -> 10), ID);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new HeartTile(pos, state);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.ENTITYBLOCK_ANIMATED;
    }

    /** As the jar's, without scheduling a tick for Ars's own jar block. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(BlockStateProperties.WATERLOGGED,
                context.getLevel().getFluidState(context.getClickedPos()).getType() == Fluids.WATER);
    }

    /** However it got here: a builder (the Sanctum's blueprint), a prefab or a command binds it too, not only a player. */
    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean moved) {
        super.onPlace(state, level, pos, oldState, moved);
        if (!state.is(oldState.getBlock()) && level instanceof ServerLevel server) {
            HeartEvents.onHeartBuilt(server, pos);
        }
    }

    /** Breaking a bound Heart leaves its source with the colony (the Heart drops empty: {@link HeartTile}). */
    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && level instanceof ServerLevel server) {
            HeartEvents.onHeartRemoved(server, pos);
        }
        super.onRemove(state, level, pos, newState, moved);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("com.ars_kingdom.heart.tooltip.item", BlockFillContents.get(stack)));
        tooltip.add(Component.translatable("com.ars_kingdom.heart.tooltip.use"));
    }
}
