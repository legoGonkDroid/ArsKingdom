package fun.dungeon.debauchery.arskingdom.imbuement;

import com.hollingsworth.arsnouveau.common.block.tile.ArcanePedestalTile;
import com.hollingsworth.arsnouveau.common.block.tile.ImbuementTile;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * Driving a real Ars Imbuement Chamber from an item handler (the Imbuer's inventory), with no player. Kept free of AI
 * code so it can be gametested.
 *
 * <p>How the chamber works (Ars {@code ImbuementTile}): pedestals within 1 block are the catalysts and are not
 * consumed; the chamber only accepts a reagent once the pedestals match a recipe; then it pulls the recipe's source
 * from jars within 2 blocks (200 per second, or makes 10 per second itself with no jars) and, after at least 100 ticks,
 * replaces the reagent with the output.
 */
public final class ImbuementMachine {
    /** Outcome of {@link #load}. */
    public enum LoadResult {
        /** Catalysts on the pedestals and the reagent in the chamber: the craft is running. */
        LOADED,
        /** No chamber at that position any more. */
        NO_CHAMBER,
        /** The chamber holds an item already. */
        BUSY,
        /** Fewer pedestals around the chamber than the recipe has catalysts. */
        TOO_FEW_PEDESTALS,
        /** The inventory lacks a catalyst or the reagent (whatever was placed stays on the pedestals). */
        MISSING_ITEMS,
        /** A pedestal's foreign item couldn't be taken off (inventory full). */
        INVENTORY_FULL,
        /** The chamber refused the reagent: the pedestals don't match any imbuement recipe for it. */
        NO_RECIPE
    }

    private ImbuementMachine() {
    }

    /** Imbuement Chambers inside the box, nearest {@code origin} first. */
    public static List<BlockPos> chambers(ServerLevel level, BlockPos cornerA, BlockPos cornerB, BlockPos origin) {
        AABB box = AABB.encapsulatingFullBlocks(cornerA, cornerB);
        List<BlockPos> found = new ArrayList<>();
        int minCx = Math.min(cornerA.getX(), cornerB.getX()) >> 4, maxCx = Math.max(cornerA.getX(), cornerB.getX()) >> 4;
        int minCz = Math.min(cornerA.getZ(), cornerB.getZ()) >> 4, maxCz = Math.max(cornerA.getZ(), cornerB.getZ()) >> 4;
        for (int cx = minCx; cx <= maxCx; cx++) {
            for (int cz = minCz; cz <= maxCz; cz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) {
                    continue;
                }
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    if (be instanceof ImbuementTile && box.contains(be.getBlockPos().getCenter())) {
                        found.add(be.getBlockPos().immutable());
                    }
                }
            }
        }
        found.sort(Comparator.comparingDouble(p -> p.distSqr(origin)));
        return found;
    }

    public static ImbuementTile chamber(ServerLevel level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof ImbuementTile tile ? tile : null;
    }

    /** Number of Arcane Pedestals (or platforms) the chamber can use. */
    public static int pedestalCount(ServerLevel level, BlockPos chamberPos) {
        ImbuementTile tile = chamber(level, chamberPos);
        return tile == null ? 0 : tile.getNearbyPedestals().size();
    }

    /** One stack of size 1 per pedestal the catalysts need (a catalyst with count 2 needs two pedestals). */
    public static List<ItemStack> expand(List<ItemStack> catalysts) {
        List<ItemStack> out = new ArrayList<>();
        for (ItemStack c : catalysts) {
            for (int i = 0; i < c.getCount(); i++) {
                out.add(c.copyWithCount(1));
            }
        }
        return out;
    }

    /**
     * Puts the catalysts on the chamber's pedestals and the reagent in the chamber, from {@code inv}. Pedestals that
     * already hold a needed catalyst (left from an interrupted craft) are used as they are; any other item on them is
     * taken off into {@code inv} first, because Ars only matches when the pedestals hold exactly the recipe's items.
     */
    public static LoadResult load(ServerLevel level, BlockPos chamberPos, ItemStack reagent, List<ItemStack> catalysts,
                                  IItemHandler inv) {
        ImbuementTile tile = chamber(level, chamberPos);
        if (tile == null) {
            return LoadResult.NO_CHAMBER;
        }
        if (!tile.getStack().isEmpty()) {
            return LoadResult.BUSY;
        }
        List<ItemStack> needed = expand(catalysts);
        List<ArcanePedestalTile> pedestals = pedestals(level, tile);
        if (pedestals.size() < needed.size()) {
            return LoadResult.TOO_FEW_PEDESTALS;
        }
        if (!hasItems(inv, pedestals, needed, reagent)) {
            return LoadResult.MISSING_ITEMS;              // check first, so nothing is moved for a craft that can't start
        }
        for (ArcanePedestalTile pedestal : pedestals) {
            ItemStack held = pedestal.getItem(0);
            if (held.isEmpty()) {
                continue;
            }
            int match = indexOfSameItem(needed, held);
            if (match >= 0 && held.getCount() == 1) {
                needed.remove(match);
            } else {
                ItemStack rest = ItemHandlerHelper.insertItemStacked(inv, held.copy(), false);
                if (!rest.isEmpty()) {
                    pedestal.setItem(0, rest);
                    return LoadResult.INVENTORY_FULL;
                }
                pedestal.setItem(0, ItemStack.EMPTY);
            }
        }
        for (ItemStack catalyst : needed) {
            ItemStack taken = extractOne(inv, catalyst);
            if (taken.isEmpty()) {
                return LoadResult.MISSING_ITEMS;
            }
            for (ArcanePedestalTile pedestal : pedestals) {
                if (pedestal.getItem(0).isEmpty()) {
                    pedestal.setItem(0, taken);
                    break;
                }
            }
        }
        int slot = slotWithSameItem(inv, reagent);
        if (slot < 0) {
            return LoadResult.MISSING_ITEMS;
        }
        ItemStack one = inv.getStackInSlot(slot).copyWithCount(1);
        if (!tile.canPlaceItem(0, one)) {
            return LoadResult.NO_RECIPE;
        }
        tile.setItem(0, inv.extractItem(slot, 1, false));
        return LoadResult.LOADED;
    }

    /** Whether the chamber's item is now the output. */
    public static boolean isDone(ServerLevel level, BlockPos chamberPos, ItemStack output) {
        ImbuementTile tile = chamber(level, chamberPos);
        return tile != null && !tile.getStack().isEmpty() && ItemStack.isSameItem(tile.getStack(), output);
    }

    /** Whether the chamber is pulling source from jars (false: it is making its own, 10 per second). */
    public static boolean isDraining(ServerLevel level, BlockPos chamberPos) {
        ImbuementTile tile = chamber(level, chamberPos);
        return tile != null && tile.draining;
    }

    /**
     * Takes the output out of the chamber and the catalysts back off its pedestals, into {@code inv}. Returns the
     * output taken (empty if the chamber didn't hold it). Pedestal items that aren't catalysts are left alone.
     */
    public static ItemStack collect(ServerLevel level, BlockPos chamberPos, ItemStack output, List<ItemStack> catalysts,
                                    IItemHandler inv) {
        ImbuementTile tile = chamber(level, chamberPos);
        if (tile == null) {
            return ItemStack.EMPTY;
        }
        ItemStack result = ItemStack.EMPTY;
        if (!tile.getStack().isEmpty() && ItemStack.isSameItem(tile.getStack(), output)) {
            result = tile.getStack().copy();
            tile.clearContent();
            ItemStack rest = ItemHandlerHelper.insertItemStacked(inv, result.copy(), false);
            if (!rest.isEmpty()) {
                tile.setItem(0, rest);              // no room: leave it for the next trip
                result.shrink(rest.getCount());
            }
        }
        List<ItemStack> wanted = expand(catalysts);
        for (ArcanePedestalTile pedestal : pedestals(level, tile)) {
            ItemStack held = pedestal.getItem(0);
            int match = held.isEmpty() ? -1 : indexOfSameItem(wanted, held);
            if (match < 0) {
                continue;
            }
            ItemStack rest = ItemHandlerHelper.insertItemStacked(inv, held.copy(), false);
            pedestal.setItem(0, rest);
            if (rest.isEmpty()) {
                wanted.remove(match);
            }
        }
        return result;
    }

    /** Whether the chamber or any of its pedestals holds an item (left from an interrupted craft). */
    public static boolean hasLeftovers(ServerLevel level, BlockPos chamberPos) {
        ImbuementTile tile = chamber(level, chamberPos);
        if (tile == null) {
            return false;
        }
        if (!tile.getStack().isEmpty()) {
            return true;
        }
        return pedestals(level, tile).stream().anyMatch(p -> !p.getItem(0).isEmpty());
    }

    /**
     * Takes everything out of the chamber and off its pedestals into {@code inv}: a finished output, a reagent mid-craft
     * (the source the chamber already drew stays in it for the next craft) and any catalysts. Returns false if the
     * inventory filled up before everything was moved (the rest stays put).
     */
    public static boolean clear(ServerLevel level, BlockPos chamberPos, IItemHandler inv) {
        ImbuementTile tile = chamber(level, chamberPos);
        if (tile == null) {
            return true;
        }
        boolean all = true;
        if (!tile.getStack().isEmpty()) {
            ItemStack rest = ItemHandlerHelper.insertItemStacked(inv, tile.getStack().copy(), false);
            if (rest.isEmpty()) {
                tile.clearContent();
            } else {
                tile.setItem(0, rest);
                all = false;
            }
        }
        for (ArcanePedestalTile pedestal : pedestals(level, tile)) {
            ItemStack held = pedestal.getItem(0);
            if (!held.isEmpty()) {
                ItemStack rest = ItemHandlerHelper.insertItemStacked(inv, held.copy(), false);
                pedestal.setItem(0, rest);
                all &= rest.isEmpty();
            }
        }
        return all;
    }

    private static List<ArcanePedestalTile> pedestals(ServerLevel level, ImbuementTile tile) {
        List<ArcanePedestalTile> out = new ArrayList<>();
        for (BlockPos p : tile.getNearbyPedestals()) {
            if (level.getBlockEntity(p) instanceof ArcanePedestalTile pedestal) {
                out.add(pedestal);
            }
        }
        return out;
    }

    /** Whether the inventory plus the catalysts already on the pedestals cover the catalysts and the reagent. */
    private static boolean hasItems(IItemHandler inv, List<ArcanePedestalTile> pedestals, List<ItemStack> needed,
                                    ItemStack reagent) {
        List<ItemStack> want = new ArrayList<>(needed);
        for (ArcanePedestalTile pedestal : pedestals) {
            ItemStack held = pedestal.getItem(0);
            int match = held.isEmpty() || held.getCount() != 1 ? -1 : indexOfSameItem(want, held);
            if (match >= 0) {
                want.remove(match);
            }
        }
        want.add(reagent.copyWithCount(1));
        List<ItemStack> have = new ArrayList<>();
        for (int i = 0; i < inv.getSlots(); i++) {
            if (!inv.getStackInSlot(i).isEmpty()) {
                have.add(inv.getStackInSlot(i).copy());
            }
        }
        for (ItemStack w : want) {
            ItemStack found = have.stream().filter(h -> !h.isEmpty() && ItemStack.isSameItem(h, w)).findFirst().orElse(null);
            if (found == null) {
                return false;
            }
            found.shrink(1);
        }
        return true;
    }

    private static int indexOfSameItem(List<ItemStack> list, ItemStack stack) {
        for (int i = 0; i < list.size(); i++) {
            if (ItemStack.isSameItem(list.get(i), stack)) {
                return i;
            }
        }
        return -1;
    }

    private static int slotWithSameItem(IItemHandler inv, ItemStack stack) {
        for (int i = 0; i < inv.getSlots(); i++) {
            if (!inv.getStackInSlot(i).isEmpty() && ItemStack.isSameItem(inv.getStackInSlot(i), stack)) {
                return i;
            }
        }
        return -1;
    }

    private static ItemStack extractOne(IItemHandler inv, ItemStack like) {
        int slot = slotWithSameItem(inv, like);
        return slot < 0 ? ItemStack.EMPTY : inv.extractItem(slot, 1, false);
    }
}
