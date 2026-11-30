package fun.dungeon.debauchery.arskingdom.source;

import com.hollingsworth.arsnouveau.common.block.tile.SourceJarTile;
import com.minecolonies.api.colony.IColony;
import fun.dungeon.debauchery.arskingdom.heart.HeartTile;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/**
 * A hall's staging jars (M3a): the source jars an Ars machine draws from (within 2 blocks of an Imbuement Chamber,
 * 10 of an Enchanting Apparatus). A granted draw from the colony store goes into them first; the real machine then
 * pulls from them as usual.
 */
public final class StagingJars {
    public static final int IMBUEMENT_RANGE = 2;
    public static final int APPARATUS_RANGE = 10;

    private StagingJars() {
    }

    /** Source jars (not Hearts) in the cube of {@code range} around {@code machine}. */
    public static List<SourceJarTile> near(ServerLevel level, BlockPos machine, int range) {
        List<SourceJarTile> jars = new ArrayList<>();
        for (BlockPos p : BlockPos.betweenClosed(machine.offset(-range, -range, -range), machine.offset(range, range, range))) {
            if (level.getBlockEntity(p) instanceof SourceJarTile jar && !(jar instanceof HeartTile)) {
                jars.add(jar);
            }
        }
        return jars;
    }

    /** Source already staged around the machine. */
    public static int staged(ServerLevel level, BlockPos machine, int range) {
        return near(level, machine, range).stream().mapToInt(SourceJarTile::getSource).sum();
    }

    /** Room left in the staging jars. */
    public static int room(ServerLevel level, BlockPos machine, int range) {
        return near(level, machine, range).stream().mapToInt(j -> j.getMaxSource() - j.getSource()).sum();
    }

    /** How much more a craft costing {@code cost} needs staged (0 if the jars already hold it). */
    public static int needed(ServerLevel level, BlockPos machine, int range, int cost) {
        return Math.max(0, cost - staged(level, machine, range));
    }

    /** Puts {@code amount} into the staging jars; anything that doesn't fit goes back to the colony store. */
    public static void deposit(IColony colony, ServerLevel level, BlockPos machine, int range, int amount) {
        int left = amount;
        for (SourceJarTile jar : near(level, machine, range)) {
            if (left <= 0) {
                break;
            }
            int before = jar.getSource();
            jar.addSource(Math.min(left, jar.getMaxSource() - before));
            left -= jar.getSource() - before;
        }
        if (left > 0) {
            ColonySourceStore.add(colony, left);
        }
    }
}
