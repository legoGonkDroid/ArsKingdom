package fun.dungeon.debauchery.arskingdom.orb.beam;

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
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.jetbrains.annotations.Nullable;

/** A beam eating through blocks, near to far. What it can't break along its middle stops it. Never loads chunks. */
public final class BeamBlocks {
    /** Per tick: blocks looked at, and blocks broken or found protected. */
    private static final int MAX_CHECKS = 16_384;
    private static final int MAX_BREAKS = 256;
    /** At least this wide, so the block the middle line runs through is always part of the beam. */
    private static final double MIN_RADIUS = 0.87;

    /** What a beam may break. */
    public record Rules(boolean destroys, boolean blockEntities, boolean drops, boolean sparesOwnColony, double hardness) {
        public static Rules of(BeamStats stats) {
            return new Rules(stats.breaksBlocks() && AKConfig.BEAM_DESTROYS_BLOCKS.get(), AKConfig.BEAM_DESTROYS_BLOCK_ENTITIES.get(), AKConfig.BEAM_DROPS.get(),
                    AKConfig.BEAM_SPARES_OWN_COLONY.get(), stats.hardness());
        }
    }

    private final ServerLevel level;
    private final ServerPlayer caster;
    private final @Nullable IColony colony;
    private final Rules rules;
    /** Blocks another mod or colony refused: asked once per beam. */
    private final LongOpenHashSet refused = new LongOpenHashSet();
    private int checks;
    private int breaks;
    /** Where the last tick ran out of checks. */
    private int resume;
    private @Nullable BlockHitResult end;

    public BeamBlocks(ServerLevel level, ServerPlayer caster, @Nullable IColony colony, Rules rules) {
        this.level = level;
        this.caster = caster;
        this.colony = colony;
        this.rules = rules;
    }

    /** The block that stopped the beam this tick, or null. */
    public @Nullable BlockHitResult end() {
        return end;
    }

    /** Breaks this tick's blocks and returns how far the beam reaches. */
    public double tick(Vec3 origin, Vec3 direction, double range, double radius) {
        double limit = loaded(origin, direction, range);
        double front = front(origin, direction, limit);
        if (!rules.destroys) {
            return front;
        }
        checks = MAX_CHECKS;
        breaks = MAX_BREAKS;
        int s = resume <= front + 1 ? resume : 0;
        resume = 0;
        for (; s <= limit; s++) {
            if (s > front + 1) {
                front = front(origin, direction, limit);
                if (s > front + 1) {
                    break;
                }
            }
            if (!slice(origin, direction, s, s == 0 ? MIN_RADIUS : Math.max(MIN_RADIUS, radius))) {
                resume = checks <= 0 ? s + 1 : 0;
                break;
            }
        }
        return front(origin, direction, limit);
    }

    /** The range, cut off at the first unloaded chunk. */
    private double loaded(Vec3 origin, Vec3 direction, double range) {
        for (double t = 0; t < range; t += 1) {
            BlockPos pos = BlockPos.containing(origin.add(direction.scale(t)));
            if (!level.getChunkSource().hasChunk(pos.getX() >> 4, pos.getZ() >> 4)) {
                return Math.max(0, t - 1);
            }
        }
        return range;
    }

    /** Where the beam's middle first meets something solid. */
    private double front(Vec3 origin, Vec3 direction, double limit) {
        end = null;
        if (limit <= 0) {
            return 0;
        }
        BlockHitResult hit = level.clip(new ClipContext(origin, origin.add(direction.scale(limit)), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, CollisionContext.empty()));
        if (hit.getType() == HitResult.Type.MISS) {
            return limit;
        }
        end = hit;
        return hit.getLocation().distanceTo(origin);
    }

    /** Breaks the blocks whose middle lies {@code s} to {@code s + 1} along the beam; false when out of budget. */
    private boolean slice(Vec3 origin, Vec3 d, int s, double radius) {
        Vec3 mid = origin.add(d.scale(s + 0.5));
        double ex = radius * Math.sqrt(Math.max(0, 1 - d.x * d.x)) + Math.abs(d.x) * 0.5;
        double ey = radius * Math.sqrt(Math.max(0, 1 - d.y * d.y)) + Math.abs(d.y) * 0.5;
        double ez = radius * Math.sqrt(Math.max(0, 1 - d.z * d.z)) + Math.abs(d.z) * 0.5;
        int minY = Math.max(level.getMinBuildHeight(), Mth.floor(mid.y - ey));
        int maxY = Math.min(level.getMaxBuildHeight() - 1, Mth.floor(mid.y + ey));
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = Mth.floor(mid.x - ex); x <= Mth.floor(mid.x + ex); x++) {
            for (int z = Mth.floor(mid.z - ez); z <= Mth.floor(mid.z + ez); z++) {
                if (!level.getChunkSource().hasChunk(x >> 4, z >> 4)) {
                    continue;
                }
                for (int y = minY; y <= maxY; y++) {
                    double rx = x + 0.5 - origin.x;
                    double ry = y + 0.5 - origin.y;
                    double rz = z + 0.5 - origin.z;
                    double along = rx * d.x + ry * d.y + rz * d.z;
                    // The first slice also takes the block the beam starts in, which could stop it. (It is narrow: the caster stands there.)
                    if (along >= s + 1 || along < (s == 0 ? -0.87 : s) || rx * rx + ry * ry + rz * rz - along * along > radius * radius) {
                        continue;
                    }
                    if (--checks < 0 || !breakBlock(pos.set(x, y, z))) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    /** Breaks one block if the rules allow it; false when out of budget. */
    private boolean breakBlock(BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.isAir() || state.getBlock() instanceof LiquidBlock || refused.contains(pos.asLong())) {
            return true;
        }
        float hardness = state.getDestroySpeed(level, pos);
        if (hardness < 0 || hardness > rules.hardness || state.getBlock() instanceof AbstractBlockHut || state.getBlock() instanceof HeartBlock
                || state.hasBlockEntity() && !rules.blockEntities) {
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
