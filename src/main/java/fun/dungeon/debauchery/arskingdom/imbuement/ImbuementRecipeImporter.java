package fun.dungeon.debauchery.arskingdom.imbuement;

import com.hollingsworth.arsnouveau.common.crafting.recipes.ImbuementRecipe;
import com.hollingsworth.arsnouveau.setup.registry.BlockRegistry;
import com.hollingsworth.arsnouveau.setup.registry.RecipeRegistry;
import com.minecolonies.api.crafting.ItemStorage;
import com.minecolonies.api.equipment.ModEquipmentTypes;
import com.minecolonies.core.colony.crafting.CustomRecipe;
import com.minecolonies.core.colony.crafting.CustomRecipeManager;
import fun.dungeon.debauchery.arskingdom.ArsKingdom;
import fun.dungeon.debauchery.arskingdom.config.AKConfig;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Turns every {@code ars_nouveau:imbuement} recipe in the live recipe manager (Ars's own and any addon's) into a
 * MineColonies custom recipe for the Imbuer ({@code imbuer_custom}, intermediate: the Imbuement Chamber).
 *
 * <p>Inputs are the reagent plus the pedestal catalysts; the catalysts are also secondary outputs, which makes
 * MineColonies treat them as tools: gathered once per order, never consumed. The minimum hall level comes from the
 * recipe's source cost ({@code imbuement_level_2_above} / {@code imbuement_level_3_above}).
 *
 * <p>When: at server start, and after every datapack reload ({@code OnDatapackSyncEvent} with no player, which runs
 * after MineColonies' crafter-recipe reload cleared the manager). HIGHEST priority, so this runs before MineColonies
 * (LOWEST) sends the custom recipes to clients.
 */
public final class ImbuementRecipeImporter {
    public static final String CRAFTER = "imbuer_custom";
    private static final String ARCHWOOD = "archwoodcollective";

    private ImbuementRecipeImporter() {
    }

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        importAll(event.getServer());
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onDatapackSync(OnDatapackSyncEvent event) {
        if (event.getPlayer() == null) {
            importAll(event.getPlayerList().getServer());
        }
    }

    /** Imports every imbuement recipe; returns how many were added. */
    public static int importAll(MinecraftServer server) {
        CustomRecipeManager manager = CustomRecipeManager.getInstance();
        Set<Item> archwood = skipArchwood() ? archwoodOutputs(manager) : Set.of();
        int added = 0, skipped = 0;
        for (RecipeHolder<ImbuementRecipe> holder : server.getRecipeManager().getAllRecipesFor(RecipeRegistry.IMBUEMENT_TYPE.get())) {
            CustomRecipe recipe = convert(holder.id(), holder.value());
            if (recipe == null || archwood.contains(recipe.getPrimaryOutput().getItem())) {
                skipped++;
                continue;
            }
            if (manager.getAllRecipes().getOrDefault(CRAFTER, Map.of()).containsKey(recipe.getRecipeId())) {
                manager.removeRecipe(recipe.getRecipeId());
            }
            manager.addRecipe(recipe);
            added++;
        }
        ArsKingdom.LOGGER.info("Imbuer: imported {} imbuement recipes ({} skipped)", added, skipped);
        return added;
    }

    /** The source cost of the Ars recipe behind one of our recipe ids ({@link #idFor}), or 0 if it's gone. */
    public static int sourceCost(MinecraftServer server, @Nullable ResourceLocation ourId) {
        if (ourId == null || !ourId.getNamespace().equals(ArsKingdom.MODID) || !ourId.getPath().startsWith("imbuement/")) {
            return 0;
        }
        String rest = ourId.getPath().substring("imbuement/".length());
        int slash = rest.indexOf('/');
        if (slash < 0) {
            return 0;
        }
        var holder = server.getRecipeManager().byKey(ResourceLocation.fromNamespaceAndPath(rest.substring(0, slash), rest.substring(slash + 1))).orElse(null);
        return holder != null && holder.value() instanceof ImbuementRecipe recipe ? recipe.getSource() : 0;
    }

    /** Our recipe id for an Ars recipe: {@code ars_kingdom:imbuement/<namespace>/<path>}. */
    public static ResourceLocation idFor(ResourceLocation arsId) {
        return ArsKingdom.id("imbuement/" + arsId.getNamespace() + "/" + arsId.getPath());
    }

    /**
     * The custom recipe for one imbuement recipe, or null when it can't be expressed: an empty ingredient, or a
     * catalyst that is the same item as the reagent (MineColonies would merge them into one tool and never consume
     * the reagent).
     */
    @Nullable
    public static CustomRecipe convert(ResourceLocation arsId, ImbuementRecipe recipe) {
        ItemStack reagent = first(recipe.getInput());
        ItemStack output = recipe.getOutput().copy();
        if (reagent.isEmpty() || output.isEmpty()) {
            return null;
        }
        List<ItemStack> catalysts = new ArrayList<>();
        for (Ingredient ingredient : recipe.getPedestalItems()) {
            ItemStack catalyst = first(ingredient);
            if (catalyst.isEmpty() || ItemStack.isSameItem(catalyst, reagent)) {
                return null;
            }
            ItemStack merged = catalysts.stream().filter(c -> ItemStack.isSameItemSameComponents(c, catalyst)).findFirst().orElse(null);
            if (merged != null) {
                merged.grow(1);
            } else {
                catalysts.add(catalyst.copyWithCount(1));
            }
        }
        List<ItemStorage> inputs = new ArrayList<>();
        inputs.add(new ItemStorage(reagent.copyWithCount(1), 1));
        for (ItemStack c : catalysts) {
            inputs.add(new ItemStorage(c.copyWithCount(1), c.getCount()));
        }
        List<ItemStack> secondary = catalysts.stream().map(ItemStack::copy).toList();
        return new CustomRecipe(CRAFTER, minLevel(recipe.getSource()), 5, false, true, idFor(arsId),
                Set.of(), Set.of(), null, ModEquipmentTypes.none.get(),
                inputs, output, new ArrayList<>(secondary), List.of(), BlockRegistry.IMBUEMENT_BLOCK.get());
    }

    /** Minimum Imbuement Hall level for a recipe costing {@code source}. */
    public static int minLevel(int source) {
        int level2 = AKConfig.SPEC.isLoaded() ? AKConfig.IMBUEMENT_LEVEL_2_ABOVE.get() : 2000;
        int level3 = AKConfig.SPEC.isLoaded() ? AKConfig.IMBUEMENT_LEVEL_3_ABOVE.get() : 5000;
        return source > level3 ? 3 : source > level2 ? 2 : 1;
    }

    private static boolean skipArchwood() {
        return !AKConfig.SPEC.isLoaded() || AKConfig.SKIP_ARCHWOOD_DUPLICATES.get();
    }

    /** Items any Archwood Colonies crafter recipe already makes: Archwood's crafters keep those. */
    public static Set<Item> archwoodOutputs(CustomRecipeManager manager) {
        Set<Item> items = new HashSet<>();
        for (Map<ResourceLocation, CustomRecipe> byId : manager.getAllRecipes().values()) {
            for (CustomRecipe recipe : byId.values()) {
                if (ARCHWOOD.equals(recipe.getRecipeId().getNamespace())) {
                    items.add(recipe.getPrimaryOutput().getItem());
                }
            }
        }
        return items;
    }

    private static ItemStack first(Ingredient ingredient) {
        ItemStack[] items = ingredient.getItems();
        return items.length == 0 ? ItemStack.EMPTY : items[0].copy();
    }
}
