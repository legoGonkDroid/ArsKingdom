package fun.dungeon.debauchery.arskingdom.source;

import com.hollingsworth.arsnouveau.common.block.tile.CreativeSourceJarTile;
import com.hollingsworth.arsnouveau.common.block.tile.SourceJarTile;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.IColonyManager;
import fun.dungeon.debauchery.arskingdom.config.AKConfig;
import fun.dungeon.debauchery.arskingdom.heart.HeartTile;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;

/**
 * Source the keeper makes that doesn't fit in the Heart goes into the source jars of the colony: every jar in its claimed,
 * loaded chunks, in a building or not (not Hearts or creative jars). Which jar gets it is up to the configured
 * {@link OverflowAlgorithm}. Only source made in the colony overflows: source Ars pipes into a full Heart is refused as by any
 * full jar, so a relay from a jar to the Heart can't send the same source round in circles.
 */
public final class SourceOverflow {
    /** Turns, by colony id. In memory: after a restart the first jar is up again. */
    private static final Int2ObjectOpenHashMap<OverflowAlgorithm.Turn> TURNS = new Int2ObjectOpenHashMap<>();

    private record TileJar(SourceJarTile tile) implements OverflowAlgorithm.Jar {
        @Override
        public BlockPos pos() {
            return tile.getBlockPos();
        }

        @Override
        public int room() {
            return Math.max(0, tile.getMaxSource() - tile.getSource());
        }

        @Override
        public int add(int amount) {
            if (amount <= 0) {
                return 0;
            }
            int before = tile.getSource();
            tile.addSource(amount);
            return Math.max(0, tile.getSource() - before);
        }
    }

    private SourceOverflow() {
    }

    static void reset() {
        TURNS.clear();
    }

    /** Adds to the Heart, and what doesn't fit to the jars; returns how much went in altogether. */
    public static int add(IColony colony, int amount) {
        int stored = ColonySourceStore.add(colony, amount);
        return stored >= amount ? stored : stored + overflow(colony, amount - stored, jars(colony));
    }

    /** Whether the Heart or (if overflow is on) any jar has room. */
    public static boolean hasRoom(IColony colony) {
        return ColonySourceStore.amount(colony) < ColonySourceStore.capacity(colony)
                || AKConfig.OVERFLOW_ALGORITHM.get() != OverflowAlgorithm.NONE && jars(colony).stream().anyMatch(j -> j.room() > 0);
    }

    /** Shares {@code amount} out among {@code jars} with the configured algorithm; returns how much was placed. */
    public static int overflow(IColony colony, int amount, List<? extends OverflowAlgorithm.Jar> jars) {
        OverflowAlgorithm algorithm = AKConfig.OVERFLOW_ALGORITHM.get();
        if (amount <= 0 || algorithm == OverflowAlgorithm.NONE) {
            return 0;
        }
        return algorithm.distribute(TURNS.computeIfAbsent(colony.getID(), id -> new OverflowAlgorithm.Turn()), jars,
                amount, AKConfig.OVERFLOW_PER_JAR.get());
    }

    /** The colony's jars, in a fixed order. */
    public static List<? extends OverflowAlgorithm.Jar> jars(IColony colony) {
        List<TileJar> jars = new ArrayList<>();
        if (!(colony.getWorld() instanceof ServerLevel level)) {
            return jars;
        }
        IColonyManager.getInstance().getClaimData(level.dimension()).forEach((pos, claim) -> {
            if (claim == null || claim.getOwningColony() != colony.getID()) {
                return;
            }
            LevelChunk chunk = level.getChunkSource().getChunkNow(pos.x, pos.z);
            if (chunk == null) {
                return;
            }
            for (BlockEntity be : chunk.getBlockEntities().values()) {
                if (be instanceof SourceJarTile jar && !(jar instanceof HeartTile) && !(jar instanceof CreativeSourceJarTile)) {
                    jars.add(new TileJar(jar));
                }
            }
        });
        jars.sort(Comparator.comparing(TileJar::pos));
        return jars;
    }
}
