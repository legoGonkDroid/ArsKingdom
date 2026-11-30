package fun.dungeon.debauchery.arskingdom.apparatus;

import com.hollingsworth.arsnouveau.common.crafting.recipes.EnchantingApparatusRecipe;
import com.hollingsworth.arsnouveau.common.datagen.ItemTagProvider;
import com.hollingsworth.arsnouveau.setup.registry.BlockRegistry;
import com.hollingsworth.arsnouveau.setup.registry.RecipeRegistry;
import com.minecolonies.api.crafting.ItemStorage;
import com.minecolonies.api.equipment.ModEquipmentTypes;
import com.minecolonies.core.colony.crafting.CustomRecipe;
import com.minecolonies.core.colony.crafting.CustomRecipeManager;
import fun.dungeon.debauchery.arskingdom.ArsKingdom;
import fun.dungeon.debauchery.arskingdom.config.AKConfig;
import fun.dungeon.debauchery.arskingdom.imbuement.ImbuementRecipeImporter;
import java.util.ArrayList;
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
 * Turns every plain {@code ars_nouveau:enchanting_apparatus} recipe in the live recipe manager (Ars's own and any
 * addon's; config {@code artificer_ars_nouveau_only} limits it to the ones Ars Nouveau itself ships, judged by the jar the
 * recipe file comes from), including the ones that keep the reagent's data, into a MineColonies custom recipe for the Artificer
 * ({@code artificer_custom}, intermediate: the Enchanting Apparatus). The dynamic apparatus types (enchanting, armor
 * upgrades, spell writing, reactive) are separate recipe types and aren't imported. Neither are recipes the hall could never
 * run: more than {@link #MAX_PEDESTAL_ITEMS} pedestal items, or more than {@link #MAX_SOURCE} source.
 *
 * <p>Inputs are the reagent plus the pedestal items, all consumed. Secondary outputs: the pedestal items' crafting
 * remainders (buckets and the like), and items Ars doesn't consume ({@code ars_nouveau:apparatus_not_consumed}), which
 * MineColonies then treats as tools. The minimum hall level comes from the source cost
 * ({@code artificer_level_2_above} / {@code artificer_level_3_above}). Same timing as {@link ImbuementRecipeImporter}.
 */
public final class ApparatusRecipeImporter {
    public static final String CRAFTER = "artificer_custom";

    /** An apparatus in the hall has 8 pedestals. */
    public static final int MAX_PEDESTAL_ITEMS = 8;
    /** Every apparatus of a level 3 hall has at least 6 staging jars of 10,000 within reach. */
    public static final int MAX_SOURCE = 60_000;

    private ApparatusRecipeImporter() {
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

    /** The resource pack Ars Nouveau's own data comes from. */
    public static final String ARS_NOUVEAU_PACK = "mod/ars_nouveau";

    /**
     * The pack the recipe's file comes from (e.g. {@code mod/ars_nouveau}, {@code mod/ars_musique}), or null if unknown.
     * Judged by the file, not the recipe id: some addons put their recipes in the {@code ars_nouveau} namespace.
     */
    @Nullable
    public static String sourcePack(MinecraftServer server, ResourceLocation recipeId) {
        ResourceLocation file = ResourceLocation.fromNamespaceAndPath(recipeId.getNamespace(), "recipe/" + recipeId.getPath() + ".json");
        return server.getResourceManager().getResource(file).map(r -> r.sourcePackId()).orElse(null);
    }

    /** Whether a recipe ships with Ars Nouveau itself. */
    public static boolean fromArsNouveau(MinecraftServer server, ResourceLocation recipeId) {
        return ARS_NOUVEAU_PACK.equals(sourcePack(server, recipeId));
    }

    private static boolean arsNouveauOnly() {
        return AKConfig.SPEC.isLoaded() && AKConfig.ARTIFICER_ARS_NOUVEAU_ONLY.get();
    }

    /** Imports every plain apparatus recipe the hall can run (with the option on, only Ars Nouveau's); returns how many. */
    public static int importAll(MinecraftServer server) {
        CustomRecipeManager manager = CustomRecipeManager.getInstance();
        boolean skip = !AKConfig.SPEC.isLoaded() || AKConfig.SKIP_ARCHWOOD_DUPLICATES.get();
        Set<Item> archwood = skip ? ImbuementRecipeImporter.archwoodOutputs(manager) : Set.of();
        boolean arsOnly = arsNouveauOnly();
        int added = 0, skipped = 0, addons = 0;
        for (RecipeHolder<EnchantingApparatusRecipe> holder : server.getRecipeManager().getAllRecipesFor(RecipeRegistry.APPARATUS_TYPE.get())) {
            if (arsOnly && !fromArsNouveau(server, holder.id())) {
                addons++;
                continue;
            }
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
        ArsKingdom.LOGGER.info("Artificer: imported {} apparatus recipes ({} skipped for Archwood or unusable, {} from addons left out by config)",
                added, skipped, addons);
        return added;
    }

    /** The reagent, the pedestal items (one stack per kind, counted) and the source cost of an Ars apparatus recipe. */
    public record Parts(ItemStack reagent, List<ItemStack> pedestalItems, int sourceCost) {
    }

    /** The parts of the Ars recipe behind one of our recipe ids ({@link #idFor}), or null if it's gone. */
    @Nullable
    public static Parts parts(MinecraftServer server, @Nullable ResourceLocation ourId) {
        if (ourId == null || !ourId.getNamespace().equals(ArsKingdom.MODID) || !ourId.getPath().startsWith("apparatus/")) {
            return null;
        }
        String rest = ourId.getPath().substring("apparatus/".length());
        int slash = rest.indexOf('/');
        if (slash < 0) {
            return null;
        }
        ResourceLocation arsId = ResourceLocation.fromNamespaceAndPath(rest.substring(0, slash), rest.substring(slash + 1));
        var holder = server.getRecipeManager().byKey(arsId).orElse(null);
        if (holder == null || !(holder.value() instanceof EnchantingApparatusRecipe recipe)) {
            return null;
        }
        List<ItemStack> pedestal = new ArrayList<>();
        for (Ingredient ingredient : recipe.pedestalItems()) {
            add(pedestal, first(ingredient).copyWithCount(1));
        }
        return new Parts(first(recipe.reagent()).copyWithCount(1), pedestal, recipe.sourceCost());
    }

    /** Our recipe id for an Ars recipe: {@code ars_kingdom:apparatus/<namespace>/<path>}. */
    public static ResourceLocation idFor(ResourceLocation arsId) {
        return ArsKingdom.id("apparatus/" + arsId.getNamespace() + "/" + arsId.getPath());
    }

    /** The custom recipe for one apparatus recipe, or null when an ingredient is empty, it has no result or the hall could never run it. */
    @Nullable
    public static CustomRecipe convert(ResourceLocation arsId, EnchantingApparatusRecipe recipe) {
        ItemStack reagent = first(recipe.reagent());
        ItemStack output = recipe.result().copy();
        if (reagent.isEmpty() || output.isEmpty() || recipe.sourceCost() > MAX_SOURCE
                || recipe.pedestalItems().size() > MAX_PEDESTAL_ITEMS) {
            return null;
        }
        List<ItemStack> all = new ArrayList<>();
        all.add(reagent.copyWithCount(1));
        List<ItemStack> secondary = new ArrayList<>();
        for (Ingredient ingredient : recipe.pedestalItems()) {
            ItemStack item = first(ingredient);
            if (item.isEmpty()) {
                return null;
            }
            all.add(item.copyWithCount(1));
            if (item.is(ItemTagProvider.APPARATUS_PRESERVES)) {
                add(secondary, item.copyWithCount(1));
            } else if (item.hasCraftingRemainingItem()) {
                add(secondary, item.getCraftingRemainingItem().copy());
            }
        }
        List<ItemStack> merged = new ArrayList<>();
        for (ItemStack s : all) {
            add(merged, s);
        }
        List<ItemStorage> inputs = new ArrayList<>();
        for (ItemStack s : merged) {
            inputs.add(new ItemStorage(s.copyWithCount(1), s.getCount()));
        }
        return new CustomRecipe(CRAFTER, minLevel(recipe.sourceCost()), 5, false, true, idFor(arsId),
                Set.of(), Set.of(), null, ModEquipmentTypes.none.get(),
                inputs, output, secondary, List.of(), BlockRegistry.ENCHANTING_APP_BLOCK.get());
    }

    /** Minimum Artificer's Hall level for a recipe costing {@code source}. */
    public static int minLevel(int source) {
        int level2 = AKConfig.SPEC.isLoaded() ? AKConfig.ARTIFICER_LEVEL_2_ABOVE.get() : 5000;
        int level3 = AKConfig.SPEC.isLoaded() ? AKConfig.ARTIFICER_LEVEL_3_ABOVE.get() : 10000;
        return source > level3 ? 3 : source > level2 ? 2 : 1;
    }

    private static void add(List<ItemStack> list, ItemStack stack) {
        for (ItemStack s : list) {
            if (ItemStack.isSameItemSameComponents(s, stack)) {
                s.grow(stack.getCount());
                return;
            }
        }
        list.add(stack.copy());
    }

    private static ItemStack first(Ingredient ingredient) {
        ItemStack[] items = ingredient.getItems();
        return items.length == 0 ? ItemStack.EMPTY : items[0].copy();
    }
}
