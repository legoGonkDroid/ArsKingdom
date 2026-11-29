package fun.dungeon.debauchery.arskingdom.apparatus;

import com.hollingsworth.arsnouveau.common.block.ArcaneCore;
import com.hollingsworth.arsnouveau.common.block.tile.ArcanePedestalTile;
import com.hollingsworth.arsnouveau.common.block.tile.EnchantingApparatusTile;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * Driving a real Ars Enchanting Apparatus from an item handler (the Artificer's inventory), with no player. Kept free
 * of AI code so it can be gametested.
 *
 * <p>How the apparatus works (Ars {@code EnchantingApparatusTile}): it uses the pedestals within 3 blocks; inserting the
 * reagent starts the craft if the pedestals match a recipe and the jars within 10 blocks hold the source, which is taken
 * all at once; after 210 ticks the reagent becomes the result and the pedestal items are used up, leaving their crafting
 * remainders (and anything tagged {@code ars_nouveau:apparatus_not_consumed}). A player can only use an apparatus that
 * stands on an Arcane Core; so does the Artificer.
 */
public final class ApparatusMachine {
    /** Outcome of {@link #load}. */
    public enum LoadResult {
        /** Pedestals filled, reagent in, source taken: the craft is running. */
        LOADED,
        /** No apparatus on an Arcane Core at that position any more. */
        NO_APPARATUS,
        /** The apparatus is crafting, or holds an item already. */
        BUSY,
        /** Fewer pedestals in range than the recipe has pedestal items. */
        TOO_FEW_PEDESTALS,
        /** The inventory lacks a pedestal item or the reagent (nothing was moved). */
        MISSING_ITEMS,
        /** A pedestal's foreign item couldn't be taken off (inventory full). */
        INVENTORY_FULL,
        /** The pedestals are filled but the jars within 10 blocks hold too little source; the items stay on them. */
        NEEDS_SOURCE,
        /** The pedestals are filled but they and the reagent match no apparatus recipe; the items stay on them. */
        NO_RECIPE
    }

    private ApparatusMachine() {
    }

    /** Whether the apparatus at {@code pos} stands on an Arcane Core (Ars's rule for using one). */
    public static boolean onCore(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        Direction facing = state.hasProperty(BlockStateProperties.FACING) ? state.getValue(BlockStateProperties.FACING) : Direction.UP;
        return level.getBlockState(pos.relative(facing.getOpposite())).getBlock() instanceof ArcaneCore;
    }

    /** Enchanting Apparatuses on an Arcane Core inside the box, nearest {@code origin} first. */
    public static List<BlockPos> apparatuses(ServerLevel level, BlockPos cornerA, BlockPos cornerB, BlockPos origin) {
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
                    if (be instanceof EnchantingApparatusTile && box.contains(be.getBlockPos().getCenter())
                            && onCore(level, be.getBlockPos())) {
                        found.add(be.getBlockPos().immutable());
                    }
                }
            }
        }
        found.sort(Comparator.comparingDouble(p -> p.distSqr(origin)));
        return found;
    }

    public static EnchantingApparatusTile apparatus(ServerLevel level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof EnchantingApparatusTile tile && onCore(level, pos) ? tile : null;
    }

    /** Free for a new craft: not crafting and empty. */
    public static boolean isFree(ServerLevel level, BlockPos pos) {
        EnchantingApparatusTile tile = apparatus(level, pos);
        return tile != null && !tile.isCrafting && tile.getStack().isEmpty();
    }

    public static boolean isCrafting(ServerLevel level, BlockPos pos) {
        EnchantingApparatusTile tile = apparatus(level, pos);
        return tile != null && tile.isCrafting;
    }

    /** Number of Arcane Pedestals (or platforms) the apparatus can use. */
    public static int pedestalCount(ServerLevel level, BlockPos pos) {
        EnchantingApparatusTile tile = apparatus(level, pos);
        return tile == null ? 0 : pedestals(level, tile).size();
    }

    /** One stack of size 1 per pedestal the items need (an item with count 2 needs two pedestals). */
    public static List<ItemStack> expand(List<ItemStack> items) {
        List<ItemStack> out = new ArrayList<>();
        for (ItemStack c : items) {
            for (int i = 0; i < c.getCount(); i++) {
                out.add(c.copyWithCount(1));
            }
        }
        return out;
    }

    /**
     * Puts the pedestal items on the apparatus's pedestals and, if the recipe matches and the source is there, the
     * reagent in it (which starts the craft). Pedestals already holding a needed item (from an interrupted craft or a
     * source wait) are used as they are; any other item on them is taken off into {@code inv} first, because Ars only
     * matches when the pedestals hold exactly the recipe's items.
     */
    public static LoadResult load(ServerLevel level, BlockPos pos, ItemStack reagent, List<ItemStack> pedestalItems, IItemHandler inv) {
        EnchantingApparatusTile tile = apparatus(level, pos);
        if (tile == null) {
            return LoadResult.NO_APPARATUS;
        }
        if (tile.isCrafting || !tile.getStack().isEmpty()) {
            return LoadResult.BUSY;
        }
        List<ItemStack> needed = expand(pedestalItems);
        List<ArcanePedestalTile> pedestals = pedestals(level, tile);
        if (pedestals.size() < needed.size()) {
            return LoadResult.TOO_FEW_PEDESTALS;
        }
        if (!hasItems(inv, pedestals, needed, reagent)) {
            return LoadResult.MISSING_ITEMS;
        }
        for (ArcanePedestalTile pedestal : pedestals) {
            ItemStack held = pedestal.getStack();
            if (held.isEmpty()) {
                continue;
            }
            int match = indexOfSameItem(needed, held);
            if (match >= 0 && held.getCount() == 1) {
                needed.remove(match);
            } else {
                ItemStack rest = ItemHandlerHelper.insertItemStacked(inv, held.copy(), false);
                pedestal.setStack(rest);
                if (!rest.isEmpty()) {
                    return LoadResult.INVENTORY_FULL;
                }
            }
        }
        for (ItemStack item : needed) {
            ItemStack taken = extractOne(inv, item);
            for (ArcanePedestalTile pedestal : pedestals) {
                if (pedestal.getStack().isEmpty()) {
                    pedestal.setStack(taken);
                    pedestal.updateBlock();
                    break;
                }
            }
        }
        int slot = slotWithSameItem(inv, reagent);
        ItemStack one = inv.getStackInSlot(slot).copyWithCount(1);
        if (tile.getRecipe(one, null) == null) {
            return LoadResult.NO_RECIPE;
        }
        if (!tile.craftingPossible(one, null)) {
            return LoadResult.NEEDS_SOURCE;
        }
        tile.setItem(0, inv.extractItem(slot, 1, false));     // starts the craft: Ars takes the source now
        return tile.isCrafting ? LoadResult.LOADED : LoadResult.NO_RECIPE;
    }

    /** Whether the craft has finished and the apparatus holds the output. */
    public static boolean isDone(ServerLevel level, BlockPos pos, ItemStack output) {
        EnchantingApparatusTile tile = apparatus(level, pos);
        return tile != null && !tile.isCrafting && !tile.getStack().isEmpty() && ItemStack.isSameItem(tile.getStack(), output);
    }

    /**
     * After a finished craft: the result out of the apparatus and everything left on its pedestals (crafting remainders
     * and items Ars doesn't consume) into {@code inv}. Returns the result taken (empty if there was none).
     */
    public static ItemStack collect(ServerLevel level, BlockPos pos, ItemStack output, IItemHandler inv) {
        EnchantingApparatusTile tile = apparatus(level, pos);
        if (tile == null || tile.isCrafting) {
            return ItemStack.EMPTY;
        }
        ItemStack result = ItemStack.EMPTY;
        if (!tile.getStack().isEmpty() && ItemStack.isSameItem(tile.getStack(), output)) {
            result = tile.getStack().copy();
            ItemStack rest = ItemHandlerHelper.insertItemStacked(inv, result.copy(), false);
            tile.setStack(rest);
            tile.updateBlock();
            result.shrink(rest.getCount());
        }
        clearPedestals(level, tile, inv);
        return result;
    }

    /** Whether an idle apparatus or its pedestals hold items (left from an interrupted craft). Never while crafting. */
    public static boolean hasLeftovers(ServerLevel level, BlockPos pos) {
        EnchantingApparatusTile tile = apparatus(level, pos);
        if (tile == null || tile.isCrafting) {
            return false;
        }
        return !tile.getStack().isEmpty() || pedestals(level, tile).stream().anyMatch(p -> !p.getStack().isEmpty());
    }

    /**
     * Takes everything out of an idle apparatus and off its pedestals into {@code inv}. Does nothing while it is
     * crafting (pulling a pedestal item then would end the craft and waste the source already taken). Returns false if
     * the inventory filled up before everything was moved.
     */
    public static boolean clear(ServerLevel level, BlockPos pos, IItemHandler inv) {
        EnchantingApparatusTile tile = apparatus(level, pos);
        if (tile == null || tile.isCrafting) {
            return true;
        }
        boolean all = true;
        if (!tile.getStack().isEmpty()) {
            ItemStack rest = ItemHandlerHelper.insertItemStacked(inv, tile.getStack().copy(), false);
            tile.setStack(rest);
            tile.updateBlock();
            all = rest.isEmpty();
        }
        return clearPedestals(level, tile, inv) && all;
    }

    private static boolean clearPedestals(ServerLevel level, EnchantingApparatusTile tile, IItemHandler inv) {
        boolean all = true;
        for (ArcanePedestalTile pedestal : pedestals(level, tile)) {
            ItemStack held = pedestal.getStack();
            if (!held.isEmpty()) {
                ItemStack rest = ItemHandlerHelper.insertItemStacked(inv, held.copy(), false);
                pedestal.setStack(rest);
                pedestal.updateBlock();
                all &= rest.isEmpty();
            }
        }
        return all;
    }

    private static List<ArcanePedestalTile> pedestals(ServerLevel level, EnchantingApparatusTile tile) {
        List<ArcanePedestalTile> out = new ArrayList<>();
        for (BlockPos p : tile.pedestalList()) {
            if (level.getBlockEntity(p) instanceof ArcanePedestalTile pedestal) {
                out.add(pedestal);
            }
        }
        return out;
    }

    private static boolean hasItems(IItemHandler inv, List<ArcanePedestalTile> pedestals, List<ItemStack> needed, ItemStack reagent) {
        List<ItemStack> want = new ArrayList<>(needed);
        for (ArcanePedestalTile pedestal : pedestals) {
            ItemStack held = pedestal.getStack();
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
