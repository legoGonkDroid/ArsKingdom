package fun.dungeon.debauchery.arskingdom.orb;

import com.hollingsworth.arsnouveau.api.util.BlockUtil;
import com.minecolonies.api.blocks.AbstractBlockHut;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.permissions.Action;
import fun.dungeon.debauchery.arskingdom.colony.ColonyLookup;
import fun.dungeon.debauchery.arskingdom.config.AKConfig;
import fun.dungeon.debauchery.arskingdom.heart.HeartBlock;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * What a heart spell (beam or sword) may break, and the breaking: never huts or a Heart, nothing harder than its hardness, nothing a colony
 * or claim forbids the caster, and (by default) nothing on the paying colony's own land. Spends a break budget set per tick.
 */
public final class HeartBlockBreaker {
    /** What a spell may break; {@code destroys} false breaks nothing. The other rules are the config's ({@code [orb.beam]}). */
    public record Rules(boolean destroys, boolean blockEntities, boolean drops, boolean sparesOwnColony, double hardness) {
        public static Rules of(boolean breaksBlocks, double hardness) {
            return new Rules(breaksBlocks && AKConfig.BEAM_DESTROYS_BLOCKS.get(), AKConfig.BEAM_DESTROYS_BLOCK_ENTITIES.get(), AKConfig.BEAM_DROPS.get(),
                    AKConfig.BEAM_SPARES_OWN_COLONY.get(), hardness);
        }
    }

    private final ServerLevel level;
    private final ServerPlayer caster;
    private final @Nullable IColony colony;
    private final Rules rules;
    /** Blocks another mod or colony refused: asked once per spell. */
    private final LongOpenHashSet refused = new LongOpenHashSet();
    private int breaks;

    public HeartBlockBreaker(ServerLevel level, ServerPlayer caster, @Nullable IColony colony, Rules rules) {
        this.level = level;
        this.caster = caster;
        this.colony = colony;
        this.rules = rules;
    }

    public Rules rules() {
        return rules;
    }

    /** Sets how many blocks may be broken (or found protected) until the next call. */
    public void budget(int breaks) {
        this.breaks = breaks;
    }

    /** Whether the block is one this spell could break, before asking anyone (cheap). */
    public boolean breakable(BlockPos pos, BlockState state) {
        if (state.isAir() || state.getBlock() instanceof LiquidBlock || refused.contains(pos.asLong())) {
            return false;
        }
        float hardness = state.getDestroySpeed(level, pos);
        return hardness >= 0 && hardness <= rules.hardness && !(state.getBlock() instanceof AbstractBlockHut)
                && !(state.getBlock() instanceof HeartBlock) && (!state.hasBlockEntity() || rules.blockEntities);
    }

    /** Breaks one block if the rules allow it; false only when out of budget. */
    public boolean tryBreak(BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!rules.destroys || !breakable(pos, state)) {
            return true;
        }
        if (--breaks < 0) {
            return false;
        }
        BlockPos at = pos.immutable();
        if (!allowed(at)) {
            refused.add(at.asLong());
            return true;
        }
        if (rules.drops) {
            Block.dropResources(state, level, at, state.hasBlockEntity() ? level.getBlockEntity(at) : null, caster, caster.getMainHandItem());
        }
        level.removeBlock(at, false);
        return true;
    }

    /**
     * Colonies first: MineColonies answers a refused break event with a chat message. Without a paying colony, the caster's own count.
     */
    private boolean allowed(BlockPos pos) {
        IColony owner = ColonyLookup.colony(level, pos);
        if (owner != null) {
            boolean own = colony == null ? owner.getPermissions().isColonyMember(caster)
                    : owner.getID() == colony.getID() && owner.getDimension() == colony.getDimension();
            if (own ? rules.sparesOwnColony : !owner.getPermissions().hasPermission(caster, Action.BREAK_BLOCKS)) {
                return false;
            }
        }
        return BlockUtil.destroyRespectsClaim(caster, level, pos);
    }
}
