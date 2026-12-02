package fun.dungeon.debauchery.arskingdom.orb.beam;

import com.minecolonies.api.colony.IColony;
import fun.dungeon.debauchery.arskingdom.orb.HeartBlockBreaker;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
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

    private final ServerLevel level;
    private final HeartBlockBreaker breaker;
    private int checks;
    /** Where the last tick ran out of checks. */
    private int resume;
    private @Nullable BlockHitResult end;

    public BeamBlocks(ServerLevel level, ServerPlayer caster, @Nullable IColony colony, HeartBlockBreaker.Rules rules) {
        this.level = level;
        this.breaker = new HeartBlockBreaker(level, caster, colony, rules);
    }

    /** The block that stopped the beam this tick, or null. */
    public @Nullable BlockHitResult end() {
        return end;
    }

    /** Breaks this tick's blocks and returns how far the beam reaches. */
    public double tick(Vec3 origin, Vec3 direction, double range, double radius) {
        double limit = loaded(origin, direction, range);
        double front = front(origin, direction, limit);
        if (!breaker.rules().destroys()) {
            return front;
        }
        checks = MAX_CHECKS;
        breaker.budget(MAX_BREAKS);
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
                    if (--checks < 0 || !breaker.tryBreak(pos.set(x, y, z))) {
                        return false;
                    }
                }
            }
        }
        return true;
    }
}
