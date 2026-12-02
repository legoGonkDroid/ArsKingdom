package fun.dungeon.debauchery.arskingdom.heart;

import com.hollingsworth.arsnouveau.common.block.ITickableBlock;
import com.hollingsworth.arsnouveau.common.block.SourceJar;
import com.hollingsworth.arsnouveau.common.block.TickableModBlock;
import fun.dungeon.debauchery.arskingdom.orb.BoundHeart;
import fun.dungeon.debauchery.arskingdom.registry.AKComponents;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import org.jetbrains.annotations.Nullable;

/** The Kingdom Source Jar's block: Ars's source jar, opening on a colony's Heart store ({@link KingdomJarTile}). */
public class KingdomJarBlock extends SourceJar implements ITickableBlock {
    public static final String ID = "kingdom_source_jar";

    public KingdomJarBlock() {
        super(TickableModBlock.defaultProperties().noOcclusion(), ID);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new KingdomJarTile(pos, state);
    }

    /** As the jar's, without scheduling a tick for Ars's own jar block (ours ticks itself). */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(BlockStateProperties.WATERLOGGED,
                context.getLevel().getFluidState(context.getClickedPos()).getType() == Fluids.WATER);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        BoundHeart bound = stack.get(AKComponents.BOUND_HEART.get());
        if (bound == null) {
            tooltip.add(Component.translatable("com.ars_kingdom.kingdom_jar.item.unbound").withStyle(ChatFormatting.GRAY));
        } else {
            tooltip.add(Component.translatable("com.ars_kingdom.kingdom_jar.item.bound", bound.colonyName()).withStyle(ChatFormatting.GRAY));
        }
    }
}
