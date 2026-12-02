package fun.dungeon.debauchery.arskingdom.heart;

import com.minecolonies.api.IMinecoloniesAPI;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.buildings.IBuilding;
import com.minecolonies.api.eventbus.events.colony.ColonyCreatedModEvent;
import com.minecolonies.api.eventbus.events.colony.ColonyDeletedModEvent;
import fun.dungeon.debauchery.arskingdom.building.BuildingSourceSanctum;
import fun.dungeon.debauchery.arskingdom.colony.ColonyLookup;
import fun.dungeon.debauchery.arskingdom.data.ArsKingdomSavedData;
import fun.dungeon.debauchery.arskingdom.source.ColonySourceStore;
import fun.dungeon.debauchery.arskingdom.source.SourceOverflow;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Tuple;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * The Heart's placement and removal rules (M3a):
 * <ul>
 *   <li>outside a colony: placed unbound (a plain jar);</li>
 *   <li>inside a colony: only within a Source Sanctum's bounds, and only if the colony has no Heart yet. It then
 *   becomes the colony's Heart, and the source the item carries joins the store (up to capacity);</li>
 *   <li>the Sanctum's blueprint includes a Heart: built there, it becomes the colony's Heart, replacing one elsewhere;</li>
 *   <li>anywhere else in a colony: refused, with a message;</li>
 *   <li>breaking the colony's Heart forgets its position; the source stays with the colony, and the Heart drops empty.</li>
 * </ul>
 */
public final class HeartEvents {
    private HeartEvents() {
    }

    /** Why a Heart can't be placed at {@code pos} (a lang key), or null if it can (null colony: placed unbound). */
    public static String refusal(IColony colony, BlockPos pos) {
        if (colony == null) {
            return null;
        }
        BlockPos existing = ColonySourceStore.heart(colony);
        if (existing != null && !existing.equals(pos) && colony.getWorld().isLoaded(existing)
                && !(colony.getWorld().getBlockState(existing).getBlock() instanceof HeartBlock)) {
            ColonySourceStore.setHeart(colony, null);          // stale: the block isn't there any more
            existing = null;
        }
        if (existing != null && !existing.equals(pos)) {
            return "com.ars_kingdom.heart.refused.second";
        }
        return inSanctum(colony, pos) ? null : "com.ars_kingdom.heart.refused.outside";
    }

    /** Whether {@code pos} lies within one of the colony's Source Sanctums. */
    public static boolean inSanctum(IColony colony, BlockPos pos) {
        for (IBuilding b : colony.getServerBuildingManager().getBuildings().values()) {
            if (b instanceof BuildingSourceSanctum) {
                Tuple<BlockPos, BlockPos> c = b.getCorners();
                if (pos.getX() >= Math.min(c.getA().getX(), c.getB().getX()) && pos.getX() <= Math.max(c.getA().getX(), c.getB().getX())
                        && pos.getY() >= Math.min(c.getA().getY(), c.getB().getY()) && pos.getY() <= Math.max(c.getA().getY(), c.getB().getY())
                        && pos.getZ() >= Math.min(c.getA().getZ(), c.getB().getZ()) && pos.getZ() <= Math.max(c.getA().getZ(), c.getB().getZ())) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Binds a freshly placed Heart to its colony, moving the source it carries into the store. */
    public static void bind(IColony colony, HeartTile tile) {
        int carried = tile.localSource();
        ColonySourceStore.setHeart(colony, tile.getBlockPos());
        if (carried > 0) {
            SourceOverflow.add(colony, carried);
        }
        tile.updateBlock();
    }

    /**
     * A Heart appeared without a player placing it (the Sanctum's blueprint). In a Sanctum it becomes the colony's Heart; one
     * standing elsewhere is replaced: it breaks and drops, and the colony keeps its source.
     */
    static void onHeartBuilt(ServerLevel level, BlockPos pos) {
        IColony colony = ColonyLookup.colony(level, pos);
        if (colony == null || !inSanctum(colony, pos)) {
            return;
        }
        BlockPos existing = ColonySourceStore.heart(colony);
        if (pos.equals(existing)) {
            return;
        }
        if (existing != null && level.isLoaded(existing) && level.getBlockState(existing).getBlock() instanceof HeartBlock) {
            level.destroyBlock(existing, true);                // still bound: drops empty
        }
        if (level.getBlockEntity(pos) instanceof HeartTile tile) {
            bind(colony, tile);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getPlacedBlock().getBlock() instanceof HeartBlock) || !(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        BlockPos pos = event.getPos();
        IColony colony = ColonyLookup.colony(level, pos);
        String refusal = refusal(colony, pos);
        if (refusal != null) {
            event.setCanceled(true);
            if (event.getEntity() instanceof Player player) {
                player.displayClientMessage(Component.translatable(refusal, colony.getName()), true);
            }
            return;
        }
        if (colony != null && level.getBlockEntity(pos) instanceof HeartTile tile) {
            bind(colony, tile);
            if (event.getEntity() instanceof Player player) {
                player.displayClientMessage(Component.translatable("com.ars_kingdom.heart.bound", colony.getName()), true);
            }
        }
    }

    /** The colony's Heart was removed: forget where it was (its source stays with the colony). */
    static void onHeartRemoved(ServerLevel level, BlockPos pos) {
        ArsKingdomSavedData data = ArsKingdomSavedData.get(level);
        int colonyId = data.colonyWithHeartAt(pos);
        if (colonyId != 0) {
            data.setHeartPos(colonyId, null);
        }
    }

    /**
     * Subscribes to MineColonies' bus: a deleted colony's store goes with it, and a new colony starts empty. Ids are reused, so one lost
     * without being deleted (a save that no longer loads) would otherwise leave its Heart and source to the next colony founded.
     * Restoring a backup doesn't post the created event. Call once from common setup.
     */
    public static void subscribeMineColonies() {
        IMinecoloniesAPI.getInstance().getEventBus().subscribe(ColonyDeletedModEvent.class, e -> {
            if (e.getColony().getWorld() instanceof ServerLevel level) {
                ArsKingdomSavedData.get(level).forgetColony(e.getColony().getID());
            }
        });
        IMinecoloniesAPI.getInstance().getEventBus().subscribe(ColonyCreatedModEvent.class, e -> {
            if (e.getColony().getWorld() instanceof ServerLevel level) {
                ArsKingdomSavedData.get(level).forgetColony(e.getColony().getID());
            }
        });
    }
}
