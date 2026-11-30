package fun.dungeon.debauchery.arskingdom.gametest;

import com.hollingsworth.arsnouveau.common.block.tile.ArcanePedestalTile;
import com.hollingsworth.arsnouveau.common.block.tile.SourceJarTile;
import com.hollingsworth.arsnouveau.common.crafting.recipes.EnchantingApparatusRecipe;
import com.hollingsworth.arsnouveau.setup.registry.BlockRegistry;
import com.ldtteam.structurize.blueprints.v1.Blueprint;
import com.ldtteam.structurize.storage.StructurePacks;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.IColonyManager;
import com.minecolonies.api.colony.buildings.IBuilding;
import com.minecolonies.api.colony.buildings.modules.IAssignsJob;
import com.minecolonies.api.colony.buildings.registry.BuildingEntry;
import com.minecolonies.api.crafting.IRecipeStorage;
import com.minecolonies.api.tileentities.AbstractTileEntityColonyBuilding;
import com.minecolonies.apiimp.CommonMinecoloniesAPIImpl;
import com.minecolonies.core.colony.crafting.CustomRecipe;
import com.minecolonies.core.colony.crafting.CustomRecipeManager;
import fun.dungeon.debauchery.arskingdom.ArsKingdom;
import fun.dungeon.debauchery.arskingdom.source.CraftingSourceCosts;
import fun.dungeon.debauchery.arskingdom.apparatus.ApparatusMachine;
import fun.dungeon.debauchery.arskingdom.apparatus.ApparatusMachine.LoadResult;
import fun.dungeon.debauchery.arskingdom.apparatus.ApparatusRecipeImporter;
import fun.dungeon.debauchery.arskingdom.building.BuildingArtificerHall;
import fun.dungeon.debauchery.arskingdom.building.BuildingSourceSanctum;
import fun.dungeon.debauchery.arskingdom.building.modules.ArtificerCraftingModule;
import fun.dungeon.debauchery.arskingdom.registry.AKBlocks;
import fun.dungeon.debauchery.arskingdom.registry.AKBuildings;
import fun.dungeon.debauchery.arskingdom.registry.AKItems;
import fun.dungeon.debauchery.arskingdom.registry.AKJobs;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.ItemStackHandler;

/** Chunk 13: the Artificer's Hall's registration, recipe import, real-apparatus crafting, blueprint and jar top-up. */
@GameTestHolder(ArsKingdom.MODID)
@PrefixGameTestTemplate(false)
public final class ArtificerTests {
    private static final String EMPTY = "gametest/empty";
    /** An Ars apparatus recipe no Archwood crafter covers. */
    private static final String AMULET = "amulet_of_mana_boost";

    private ArtificerTests() {
    }

    private static Item item(String id) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
    }

    private static Block block(String id) {
        return BuiltInRegistries.BLOCK.get(ResourceLocation.parse(id));
    }

    private static EnchantingApparatusRecipe ars(GameTestHelper helper, String path) {
        var holder = helper.getLevel().getServer().getRecipeManager().byKey(ResourceLocation.fromNamespaceAndPath("ars_nouveau", path)).orElse(null);
        helper.assertTrue(holder != null && holder.value() instanceof EnchantingApparatusRecipe, "Ars recipe " + path + " present");
        return (EnchantingApparatusRecipe) holder.value();
    }

    @GameTest(template = EMPTY)
    public static void registered(GameTestHelper helper) {
        BuildingEntry entry = helper.getLevel().registryAccess().registryOrThrow(CommonMinecoloniesAPIImpl.BUILDINGS)
                .get(ArsKingdom.id(BuildingArtificerHall.SCHEMATIC));
        helper.assertTrue(entry != null && entry == AKBuildings.ARTIFICER_HALL.get(), "hall building registered");
        helper.assertTrue(entry.getModuleProducers().contains(AKBuildings.ARTIFICER_CRAFT), "hall has the Artificer crafting module");
        helper.assertTrue(AKJobs.ARTIFICER.get().getKey().equals(ArsKingdom.id("artificer")), "job id ars_kingdom:artificer");
        helper.assertTrue(AKBlocks.ARTIFICER_HALL.get().getBlueprintName().equals(BuildingArtificerHall.SCHEMATIC), "hut blueprint name");
        helper.assertTrue(AKItems.ARTIFICER_HALL.get() != null, "hut item");
        helper.succeed();
    }

    /**
     * Void Jar: inputs are the bottle and the pedestal items; the lava bucket's bucket comes back, which (being a bucket,
     * also an input) MineColonies treats as a tool: Ars uses up one bucket and gives one back.
     */
    @GameTest(template = EMPTY)
    public static void importerConvertsRecipe(GameTestHelper helper) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath("ars_nouveau", "void_jar");
        CustomRecipe recipe = ApparatusRecipeImporter.convert(id, ars(helper, "void_jar"));
        helper.assertTrue(recipe != null, "converted");
        helper.assertTrue(recipe.getCrafter().equals(ApparatusRecipeImporter.CRAFTER), "crafter artificer_custom");
        helper.assertTrue(recipe.getRecipeId().equals(ArsKingdom.id("apparatus/ars_nouveau/void_jar")), "id " + recipe.getRecipeId());
        helper.assertTrue(recipe.getPrimaryOutput().is(item("ars_nouveau:void_jar")), "output");
        helper.assertTrue(recipe.getIntermediate() == BlockRegistry.ENCHANTING_APP_BLOCK.get(), "intermediate is the apparatus");
        helper.assertTrue(recipe.getMinBuildingLevel() == 1, "free recipe: level 1");
        IRecipeStorage storage = recipe.getRecipeStorage();
        Set<Item> inputs = storage.getCleanedInput().stream().map(s -> s.getItemStack().getItem()).collect(Collectors.toSet());
        helper.assertTrue(inputs.equals(Set.of(Items.GLASS_BOTTLE, Items.LAVA_BUCKET, Items.BUCKET, item("ars_nouveau:allow_scroll"),
                Items.ENDER_PEARL)), "inputs: " + inputs);
        helper.assertTrue(storage.getCraftingTools().stream().anyMatch(s -> s.is(Items.BUCKET)), "the bucket is a tool: " + storage.getCraftingTools());

        var parts = ApparatusRecipeImporter.parts(helper.getLevel().getServer(), recipe.getRecipeId());
        helper.assertTrue(parts != null && parts.reagent().is(Items.GLASS_BOTTLE), "parts: the reagent from the Ars recipe");
        helper.assertTrue(ApparatusMachine.expand(parts.pedestalItems()).size() == 4, "parts: four pedestal items");
        helper.assertTrue(ApparatusRecipeImporter.minLevel(5000) == 1 && ApparatusRecipeImporter.minLevel(5001) == 2
                && ApparatusRecipeImporter.minLevel(10001) == 3, "level thresholds");
        helper.succeed();
    }

    /** Imported at server start; Arcanist robes stay with Archwood's Fletcher (they'd import with the option off). */
    @GameTest(template = EMPTY)
    public static void recipesImported(GameTestHelper helper) {
        Set<ResourceLocation> ids = CustomRecipeManager.getInstance().getRecipes(ApparatusRecipeImporter.CRAFTER).stream()
                .map(CustomRecipe::getRecipeId).collect(Collectors.toSet());
        helper.assertTrue(ids.size() >= 30, "Ars Nouveau's apparatus recipes are imported, got " + ids.size());
        helper.assertTrue(ids.contains(ArsKingdom.id("apparatus/ars_nouveau/" + AMULET)), "the mana boost amulet recipe");
        helper.assertTrue(ids.contains(ArsKingdom.id("apparatus/ars_nouveau/warp_scroll_copy")), "a keep-data recipe Archwood doesn't cover (Warp Scroll copy)");
        helper.assertTrue(!ids.contains(ArsKingdom.id("apparatus/ars_nouveau/arcanist_robes")), "Arcanist robes skipped: Archwood's Fletcher makes them");
        helper.assertTrue(!ids.contains(ArsKingdom.id("apparatus/ars_nouveau/void_jar")), "Void Jar skipped: Archwood makes it");
        helper.assertTrue(ApparatusRecipeImporter.convert(ResourceLocation.fromNamespaceAndPath("ars_nouveau", "arcanist_robes"),
                ars(helper, "arcanist_robes")) != null, "with skip_archwood_duplicates off it would import");
        helper.succeed();
    }

    /**
     * Addon recipes are imported too (Ars Additions is in the dev setup): every apparatus recipe the hall can run, except
     * items Archwood's crafters make. The config option's test (which jar a recipe comes from) still works.
     */
    @GameTest(template = EMPTY)
    public static void addonRecipesImported(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        var manager = CustomRecipeManager.getInstance();
        Set<ResourceLocation> ids = manager.getRecipes(ApparatusRecipeImporter.CRAFTER).stream()
                .map(CustomRecipe::getRecipeId).collect(Collectors.toSet());
        Set<Item> archwood = fun.dungeon.debauchery.arskingdom.imbuement.ImbuementRecipeImporter.archwoodOutputs(manager);
        int addons = 0;
        for (var holder : server.getRecipeManager().getAllRecipesFor(com.hollingsworth.arsnouveau.setup.registry.RecipeRegistry.APPARATUS_TYPE.get())) {
            CustomRecipe converted = ApparatusRecipeImporter.convert(holder.id(), holder.value());
            boolean expected = converted != null && !archwood.contains(converted.getPrimaryOutput().getItem());
            helper.assertTrue(ids.contains(ApparatusRecipeImporter.idFor(holder.id())) == expected, holder.id() + ": imported should be " + expected);
            if (expected && !ApparatusRecipeImporter.fromArsNouveau(server, holder.id())) {
                addons++;
            }
        }
        helper.assertTrue(addons > 0, "the dev setup's addon apparatus recipes (Ars Additions) are imported");
        helper.assertTrue(ApparatusRecipeImporter.fromArsNouveau(server, ResourceLocation.fromNamespaceAndPath("ars_nouveau", AMULET)),
                "an Ars recipe is recognised as Ars Nouveau's");
        helper.succeed();
    }

    /** Recipes the hall could never run aren't imported: they would jam the Artificer. */
    @GameTest(template = EMPTY)
    public static void impossibleRecipesSkipped(GameTestHelper helper) {
        EnchantingApparatusRecipe r = ars(helper, AMULET);
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath("test", "x");
        for (int cost : new int[] {ApparatusRecipeImporter.MAX_SOURCE, ApparatusRecipeImporter.MAX_SOURCE + 1}) {
            var recipe = new EnchantingApparatusRecipe(r.reagent(), r.result(), r.pedestalItems(), cost, r.keepNbtOfReagent());
            helper.assertTrue((ApparatusRecipeImporter.convert(id, recipe) != null) == (cost <= ApparatusRecipeImporter.MAX_SOURCE), "source " + cost);
        }
        List<net.minecraft.world.item.crafting.Ingredient> nine = java.util.Collections.nCopies(9, r.reagent());
        helper.assertTrue(ApparatusRecipeImporter.convert(id, new EnchantingApparatusRecipe(r.reagent(), r.result(), nine, 0, false)) == null, "9 pedestal items");
        helper.succeed();
    }

    /** The Artificer also crafts the three spellbooks by hand, for source. */
    @GameTest(template = EMPTY)
    public static void spellbookRecipes(GameTestHelper helper) {
        int[] costs = {500, 1500, 4000};
        String[] books = {"novice", "apprentice", "archmage"};
        for (int i = 0; i < books.length; i++) {
            Item book = item("ars_nouveau:" + books[i] + "_spell_book");
            CustomRecipe recipe = CustomRecipeManager.getInstance().getRecipes(ApparatusRecipeImporter.CRAFTER).stream()
                    .filter(c -> c.getPrimaryOutput().is(book)).findFirst().orElse(null);
            helper.assertTrue(recipe != null && !recipe.getInputs().isEmpty() && recipe.getRecipeStorage() != null, books[i] + ": recipe");
            helper.assertTrue(recipe.getRecipeStorage().getIntermediate() != BlockRegistry.ENCHANTING_APP_BLOCK.get(), books[i] + ": by hand");
            helper.assertTrue(CraftingSourceCosts.cost(new ItemStack(book, 2)) == 2 * costs[i], books[i] + ": source cost");
        }
        helper.assertTrue(CraftingSourceCosts.cost(item("minecraft:stick")) == 0, "unpriced items are free");
        java.util.Map<Item, Integer> parsed = new java.util.HashMap<>();
        CraftingSourceCosts.parse(ArsKingdom.id("test"), com.google.gson.JsonParser.parseString(
                "{\"costs\": {\"minecraft:book\": 7, \"nosuchmod:thing\": 9}}").getAsJsonObject(), parsed);
        helper.assertTrue(parsed.size() == 1 && parsed.get(item("minecraft:book")) == 7, "parsed " + parsed);
        helper.succeed();
    }

    private record Rig(BlockPos apparatus, SourceJarTile jar, List<BlockPos> pedestals) {
    }

    /** An apparatus on a core, {@code pedestals} pedestals 2 blocks out, and a jar holding {@code source}. */
    private static Rig rig(GameTestHelper helper, int pedestals, int source) {
        BlockPos core = new BlockPos(4, 1, 4);
        helper.setBlock(core, BlockRegistry.ARCANE_CORE_BLOCK.get());
        BlockPos app = core.above();
        helper.setBlock(app, BlockRegistry.ENCHANTING_APP_BLOCK.get());
        List<BlockPos> placed = new ArrayList<>();
        int[][] ring = {{-2, 0}, {2, 0}, {0, -2}, {0, 2}, {-2, -2}, {2, 2}, {-2, 2}, {2, -2}};
        for (int i = 0; i < pedestals; i++) {
            BlockPos p = core.offset(ring[i][0], 0, ring[i][1]);
            helper.setBlock(p, BlockRegistry.ARCANE_PEDESTAL.get());
            placed.add(helper.absolutePos(p));
        }
        BlockPos jarPos = core.offset(3, 0, 3);
        helper.setBlock(jarPos, block("ars_nouveau:source_jar"));
        SourceJarTile jar = helper.getBlockEntity(jarPos);
        jar.setSource(source);
        return new Rig(helper.absolutePos(app), jar, placed);
    }

    private static ItemStackHandler voidJarKit() {
        ItemStackHandler inv = new ItemStackHandler(12);
        inv.setStackInSlot(0, new ItemStack(Items.GLASS_BOTTLE));
        inv.setStackInSlot(1, new ItemStack(Items.LAVA_BUCKET));
        inv.setStackInSlot(2, new ItemStack(Items.BUCKET));
        inv.setStackInSlot(3, new ItemStack(item("ars_nouveau:allow_scroll")));
        inv.setStackInSlot(4, new ItemStack(Items.ENDER_PEARL));
        return inv;
    }

    private static final List<ItemStack> VOID_JAR_PEDESTALS = List.of(new ItemStack(Items.LAVA_BUCKET), new ItemStack(Items.BUCKET),
            new ItemStack(item("ars_nouveau:allow_scroll")), new ItemStack(Items.ENDER_PEARL));

    private static int count(ItemStackHandler inv, Item item) {
        int n = 0;
        for (int i = 0; i < inv.getSlots(); i++) {
            if (inv.getStackInSlot(i).is(item)) {
                n += inv.getStackInSlot(i).getCount();
            }
        }
        return n;
    }

    private static String state(GameTestHelper helper, BlockPos pos) {
        var tile = ApparatusMachine.apparatus(helper.getLevel(), pos);
        return tile == null ? "no apparatus" : "crafting=" + tile.isCrafting + " stack=" + tile.getStack();
    }

    /**
     * The helper the Artificer uses drives a real apparatus (Void Jar): the pedestal items placed (a foreign item taken
     * off), the bottle inserted; 210 ticks later the jar is collected along with the lava bucket's bucket.
     */
    @GameTest(template = EMPTY, timeoutTicks = 400)
    public static void apparatusCraftsVoidJar(GameTestHelper helper) {
        Rig rig = rig(helper, 8, 0);
        var level = helper.getLevel();
        ItemStackHandler inv = voidJarKit();
        ItemStack voidJar = new ItemStack(item("ars_nouveau:void_jar"));
        ((ArcanePedestalTile) level.getBlockEntity(rig.pedestals().get(7))).setStack(new ItemStack(Items.DIRT));

        LoadResult result = ApparatusMachine.load(level, rig.apparatus(), new ItemStack(Items.GLASS_BOTTLE), VOID_JAR_PEDESTALS, inv);
        helper.assertTrue(result == LoadResult.LOADED, "load: " + result);
        helper.assertTrue(count(inv, Items.DIRT) == 1, "the foreign pedestal item was taken off");
        helper.assertTrue(ApparatusMachine.isCrafting(level, rig.apparatus()), "crafting");
        helper.assertTrue(!ApparatusMachine.hasLeftovers(level, rig.apparatus()), "a crafting apparatus has no leftovers to pull");

        helper.succeedWhen(() -> {
            helper.assertTrue(ApparatusMachine.isDone(level, rig.apparatus(), voidJar), "still crafting: " + state(helper, rig.apparatus()));
            ItemStack out = ApparatusMachine.collect(level, rig.apparatus(), voidJar, inv);
            helper.assertTrue(out.is(voidJar.getItem()), "collected " + out);
            helper.assertTrue(count(inv, Items.BUCKET) == 1, "the lava bucket's bucket came back");
            for (BlockPos p : rig.pedestals()) {
                helper.assertTrue(((ArcanePedestalTile) level.getBlockEntity(p)).getStack().isEmpty(), "pedestal emptied: " + p);
            }
            helper.assertTrue(count(inv, Items.GLASS_BOTTLE) == 0 && count(inv, Items.ENDER_PEARL) == 0, "inputs used up");
        });
    }

    /**
     * Copying a Warp Scroll costs 1000 source, taken at once. With too little the scroll waits on its pedestal and it
     * reports NEEDS_SOURCE; once the jar fills, the second try uses the item already there.
     */
    @GameTest(template = EMPTY)
    public static void apparatusWaitsForSource(GameTestHelper helper) {
        Rig rig = rig(helper, 1, 100);
        var level = helper.getLevel();
        ItemStackHandler inv = new ItemStackHandler(4);
        inv.setStackInSlot(0, new ItemStack(item("ars_nouveau:warp_scroll"), 2));
        ItemStack scroll = new ItemStack(item("ars_nouveau:warp_scroll"));
        List<ItemStack> pedestal = List.of(scroll.copy());
        helper.assertTrue(ApparatusMachine.load(level, rig.apparatus(), scroll, pedestal, inv) == LoadResult.NEEDS_SOURCE, "needs source");
        helper.assertTrue(count(inv, scroll.getItem()) == 1, "one scroll on the pedestal, the reagent still in the inventory");
        rig.jar().setSource(1500);
        LoadResult second = ApparatusMachine.load(level, rig.apparatus(), scroll, pedestal, inv);
        helper.assertTrue(second == LoadResult.LOADED, "second try: " + second);
        helper.assertTrue(count(inv, scroll.getItem()) == 0, "the reagent went in");
        helper.assertTrue(rig.jar().getSource() == 500, "1000 taken at once, left " + rig.jar().getSource());
        helper.succeed();
    }

    /** No core under the apparatus: it isn't usable (Ars's rule), and too few pedestals is reported without moving items. */
    @GameTest(template = EMPTY)
    public static void apparatusRefusals(GameTestHelper helper) {
        Rig rig = rig(helper, 3, 6000);
        var level = helper.getLevel();
        ItemStackHandler inv = voidJarKit();
        helper.assertTrue(ApparatusMachine.load(level, rig.apparatus(), new ItemStack(Items.GLASS_BOTTLE), VOID_JAR_PEDESTALS, inv)
                == LoadResult.TOO_FEW_PEDESTALS, "3 pedestals can't hold 4 items");
        helper.assertTrue(count(inv, Items.LAVA_BUCKET) == 1, "nothing moved");
        helper.setBlock(new BlockPos(4, 1, 4), Blocks.STONE);
        helper.assertTrue(ApparatusMachine.apparatus(level, rig.apparatus()) == null, "no core: not an apparatus the Artificer uses");
        helper.succeed();
    }

    /** The level 1 blueprint: anchored on the hut; one apparatus on a core, 8 pedestals within 3 blocks, jars within 10. */
    @GameTest(template = EMPTY)
    public static void blueprintLoads(GameTestHelper helper) {
        StructurePacks.waitUntilFinishedLoading();
        for (int level = 1; level <= BuildingArtificerHall.BLUEPRINT_LEVELS; level++) {
            checkBlueprint(helper, level);
        }
        helper.succeed();
    }

    private static void checkBlueprint(GameTestHelper helper, int hallLevel) {
        String file = "mystic/artificerhall" + hallLevel + ".blueprint";
        Blueprint bp = StructurePacks.getBlueprint("Ars Kingdom (Archwood Collective)", file, helper.getLevel().registryAccess());
        helper.assertTrue(bp != null, file + " not found");
        BlockState anchor = bp.getBlockState(bp.getPrimaryBlockOffset());
        helper.assertTrue(anchor.is(AKBlocks.ARTIFICER_HALL.get()), file + ": anchor should be the hall hut, got " + anchor);
        long air = Arrays.stream(bp.getPalette()).filter(st -> st.is(Blocks.AIR)).count();
        helper.assertTrue(air == 1, file + ": an unknown block id loaded as air (" + air + ")");
        for (BlockState st : bp.getPalette()) {
            String path = BuiltInRegistries.BLOCK.getKey(st.getBlock()).getPath();
            helper.assertTrue(!path.contains("stripped"), file + ": no stripped logs (" + path + ")");
            if (path.endsWith("sconce") || path.equals("magelight_torch")) {
                var lvl = st.getBlock().getStateDefinition().getProperty("level");
                helper.assertTrue(lvl != null && st.getValue(lvl).toString().equals("15"), file + ": " + path + " must be placed lit");
            }
        }
        List<BlockPos> apparatuses = new ArrayList<>();
        for (int x = 0; x < bp.getSizeX(); x++) {
            for (int y = 0; y < bp.getSizeY(); y++) {
                for (int z = 0; z < bp.getSizeZ(); z++) {
                    if (bp.getBlockState(new BlockPos(x, y, z)).is(BlockRegistry.ENCHANTING_APP_BLOCK.get())) {
                        apparatuses.add(new BlockPos(x, y, z));
                    }
                }
            }
        }
        helper.assertTrue(apparatuses.size() == hallLevel, file + ": one apparatus per level, got " + apparatuses.size());
        for (BlockPos a : apparatuses) {
            helper.assertTrue(bp.getBlockState(a.below()).is(BlockRegistry.ARCANE_CORE_BLOCK.get()), file + ": the apparatus stands on a core");
            int pedestals = 0, jars = 0;
            for (int x = 0; x < bp.getSizeX(); x++) {
                for (int y = 0; y < bp.getSizeY(); y++) {
                    for (int z = 0; z < bp.getSizeZ(); z++) {
                        BlockState st = bp.getBlockState(new BlockPos(x, y, z));
                        int dx = Math.abs(x - a.getX()), dy = Math.abs(y - a.getY()), dz = Math.abs(z - a.getZ());
                        if (st.is(BlockRegistry.ARCANE_PEDESTAL.get()) && dx <= 3 && dy <= 3 && dz <= 3) {
                            pedestals++;
                        }
                        if (st.is(block("ars_nouveau:source_jar")) && dx <= 10 && dy <= 10 && dz <= 10) {
                            jars++;
                        }
                    }
                }
            }
            helper.assertTrue(pedestals == 8, file + ": 8 pedestals within 3 blocks, got " + pedestals);
            helper.assertTrue(jars >= 1, file + ": jars within 10 blocks, got " + jars);
        }
    }

    /** A built Artificer's Hall learns its recipes. */
    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void hallServedAndLearns(GameTestHelper helper) {
        var level = helper.getLevel();
        IColony colony = IColonyManager.getInstance().createColony(level, helper.absolutePos(new BlockPos(1, 1, 1)),
                FakePlayerFactory.getMinecraft(level), "ak_artificer_test", "Ars Kingdom (Archwood Collective)");
        helper.assertTrue(colony != null, "colony not created");
        try {
            BuildingArtificerHall hall = (BuildingArtificerHall) hut(helper, colony, new BlockPos(5, 3, 5), AKBlocks.ARTIFICER_HALL.get());
            hall.getFirstModuleOccurance(IAssignsJob.class).assignCitizen(colony.getCitizenManager().createAndRegisterCivilianData());
            ArtificerCraftingModule crafting = hall.getFirstModuleOccurance(ArtificerCraftingModule.class);
            crafting.checkForWorkerSpecificRecipes();
            helper.assertTrue(crafting.getFirstRecipe(s -> s.is(item("ars_nouveau:" + AMULET))) != null,
                    "the hall learned the mana boost amulet recipe; recipes: " + crafting.getRecipes().size());
        } finally {
            IColonyManager.getInstance().deleteColonyByWorld(colony.getID(), false, level);
        }
        helper.succeed();
    }

    private static IBuilding hut(GameTestHelper helper, IColony colony, BlockPos rel, Block block) {
        helper.setBlock(rel, block);
        AbstractTileEntityColonyBuilding be = (AbstractTileEntityColonyBuilding) helper.getLevel().getBlockEntity(helper.absolutePos(rel));
        be.setColony(colony);
        IBuilding building = colony.getServerBuildingManager().addNewBuilding(be, helper.getLevel());
        building.setBuildingLevel(1);
        return building;
    }
}
