package fun.dungeon.debauchery.arskingdom.source;

import com.minecolonies.api.colony.IColony;
import fun.dungeon.debauchery.arskingdom.heart.HeartTile;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Re-sends a loaded Heart's amount to clients when its colony's store changed, at most once a second per colony. */
public final class HeartSync {
    private static final IntOpenHashSet CHANGED = new IntOpenHashSet();
    private static final List<IColony> PENDING = new ArrayList<>();

    private HeartSync() {
    }

    static void changed(IColony colony) {
        if (CHANGED.add(colony.getID())) {
            PENDING.add(colony);
        }
    }

    /** A new server (or world) starts with empty draw queues: citizens just queue again. */
    @SubscribeEvent
    public static void onServerStarted(net.neoforged.neoforge.event.server.ServerStartedEvent event) {
        SourceDraw.reset();
        SourceOverflow.reset();
        PENDING.clear();
        CHANGED.clear();
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % 20 != 0 || PENDING.isEmpty()) {
            return;
        }
        for (IColony colony : PENDING) {
            BlockPos pos = ColonySourceStore.heart(colony);
            if (pos != null && colony.getWorld().isLoaded(pos) && colony.getWorld().getBlockEntity(pos) instanceof HeartTile tile) {
                tile.updateBlock();
            }
            // and the Sanctum's source tab
            for (var b : colony.getServerBuildingManager().getBuildings().values()) {
                if (b instanceof fun.dungeon.debauchery.arskingdom.building.BuildingSourceSanctum) {
                    b.markDirty();
                }
            }
        }
        PENDING.clear();
        CHANGED.clear();
    }
}
