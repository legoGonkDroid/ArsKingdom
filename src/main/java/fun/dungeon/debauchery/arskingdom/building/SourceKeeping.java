package fun.dungeon.debauchery.arskingdom.building;

import com.hollingsworth.arsnouveau.common.block.tile.SourceJarTile;
import fun.dungeon.debauchery.arskingdom.ArsKingdom;
import fun.dungeon.debauchery.arskingdom.config.AKConfig;
import fun.dungeon.debauchery.arskingdom.source.ColonySourceStore;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;

/**
 * The source keeper's rules (Chunk 6, reworked for the Heart of the Kingdom in Chunk 11b / M3a), kept free of AI code so
 * they can be gametested.
 *
 * <p>The keeper burns <b>fuel</b> (worth {@code burnTime / 12}, like Ars's Volcanic Sourcelink; coal: 133) or <b>food</b>
 * (worth {@code 11 x nutrition + 60 x saturation}, like Ars's Mycelial Sourcelink). Foods in
 * {@code #ars_kingdom:sanctum/sourceberry_foods} are worth {@code sourceberry_food_multiplier} (x3) as much. Per item:
 * {@code base x generation multiplier(Sanctum level) x (1 + Mana/50) x (1 + Sanctum Efficiency) x keeper_efficiency}.
 */
public final class SourceKeeping {
    /** Burn time per point of source, as Ars's Volcanic Sourcelink. */
    public static final int BURN_TICKS_PER_SOURCE = 12;
    public static final TagKey<Item> SOURCEBERRY_FOODS = TagKey.create(Registries.ITEM, ArsKingdom.id("sanctum/sourceberry_foods"));

    private SourceKeeping() {
    }

    public static boolean isFuel(ItemStack stack) {
        return !stack.isEmpty() && stack.getBurnTime(RecipeType.SMELTING) > 0 && !stack.hasCraftingRemainingItem();
    }

    public static boolean isFood(ItemStack stack) {
        return !stack.isEmpty() && stack.getFoodProperties(null) != null && !stack.hasCraftingRemainingItem();
    }

    /** Anything the keeper can turn into source. */
    public static boolean isBurnable(ItemStack stack) {
        return isFuel(stack) || isFood(stack);
    }

    /** Source in one item before any multiplier (fuel first; a fuel that's also food counts as fuel). */
    public static double baseSource(ItemStack stack) {
        if (isFuel(stack)) {
            return (double) stack.getBurnTime(RecipeType.SMELTING) / BURN_TICKS_PER_SOURCE;
        }
        FoodProperties food = isFood(stack) ? stack.getFoodProperties(null) : null;
        if (food == null) {
            return 0;
        }
        double value = 11.0 * food.nutrition() + 60.0 * food.saturation();
        return stack.is(SOURCEBERRY_FOODS) ? value * AKConfig.SOURCEBERRY_FOOD_MULTIPLIER.get() : value;
    }

    /** Source made from one item at this Sanctum level, Mana skill and Sanctum Efficiency research. */
    public static int sourceFor(ItemStack stack, int sanctumLevel, int manaSkill, double efficiencyResearch) {
        double base = baseSource(stack);
        if (base <= 0) {
            return 0;
        }
        double efficiency = AKConfig.SPEC.isLoaded() ? AKConfig.KEEPER_EFFICIENCY.get() : 1.0;
        return (int) Math.round(base * ColonySourceStore.generationMultiplier(sanctumLevel) * (1.0 + Math.max(0, manaSkill) / 50.0)
                * (1.0 + Math.max(0, efficiencyResearch)) * efficiency);
    }

    /** Source jars inside the box (only those with room when {@code withRoomOnly}), emptiest first. */
    public static List<SourceJarTile> jars(ServerLevel level, BlockPos cornerA, BlockPos cornerB, boolean withRoomOnly) {
        AABB box = AABB.encapsulatingFullBlocks(cornerA, cornerB);
        List<SourceJarTile> jars = new ArrayList<>();
        int minCx = Math.min(cornerA.getX(), cornerB.getX()) >> 4, maxCx = Math.max(cornerA.getX(), cornerB.getX()) >> 4;
        int minCz = Math.min(cornerA.getZ(), cornerB.getZ()) >> 4, maxCz = Math.max(cornerA.getZ(), cornerB.getZ()) >> 4;
        for (int cx = minCx; cx <= maxCx; cx++) {
            for (int cz = minCz; cz <= maxCz; cz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) {
                    continue;
                }
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    if (be instanceof SourceJarTile jar && !(be instanceof fun.dungeon.debauchery.arskingdom.heart.HeartTile)
                            && box.contains(be.getBlockPos().getCenter()) && (!withRoomOnly || jar.getSource() < jar.getMaxSource())) {
                        jars.add(jar);
                    }
                }
            }
        }
        jars.sort(Comparator.comparingDouble(j -> (double) j.getSource() / Math.max(1, j.getMaxSource())));
        return jars;
    }
}
