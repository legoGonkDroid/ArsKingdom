package fun.dungeon.debauchery.arskingdom.gametest;

import com.hollingsworth.arsnouveau.common.block.tile.ArcanePedestalTile;
import com.hollingsworth.arsnouveau.common.block.tile.SourceJarTile;
import com.hollingsworth.arsnouveau.common.crafting.recipes.ImbuementRecipe;
import com.hollingsworth.arsnouveau.setup.registry.BlockRegistry;
import com.ldtteam.structurize.blueprints.v1.Blueprint;
import com.ldtteam.structurize.storage.StructurePacks;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.IColonyManager;
import com.minecolonies.api.colony.buildings.IBuilding;
import com.minecolonies.api.colony.buildings.registry.BuildingEntry;
import com.minecolonies.api.colony.buildings.modules.IAssignsJob;
import com.minecolonies.api.crafting.IRecipeStorage;
import com.minecolonies.api.tileentities.AbstractTileEntityColonyBuilding;
import com.minecolonies.apiimp.CommonMinecoloniesAPIImpl;
import com.minecolonies.core.colony.crafting.CustomRecipe;
import com.minecolonies.core.colony.crafting.CustomRecipeManager;
import fun.dungeon.debauchery.arskingdom.ArsKingdom;
import fun.dungeon.debauchery.arskingdom.building.BuildingImbuementHall;
import fun.dungeon.debauchery.arskingdom.building.BuildingSourceSanctum;
import fun.dungeon.debauchery.arskingdom.building.SourceKeeping;
import fun.dungeon.debauchery.arskingdom.building.modules.ImbuerCraftingModule;
import fun.dungeon.debauchery.arskingdom.imbuement.ImbuementMachine;
import fun.dungeon.debauchery.arskingdom.imbuement.ImbuementMachine.LoadResult;
import fun.dungeon.debauchery.arskingdom.imbuement.ImbuementRecipeImporter;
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
import net.minecraft.util.Tuple;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.ItemStackHandler;

/** Chunk 12: the Imbuement Hall's registration, recipe import, real-chamber crafting, blueprint and jar top-up. */
@GameTestHolder(ArsKingdom.MODID)
@PrefixGameTestTemplate(false)
public final class ImbuementTests {
    private static final String EMPTY = "gametest/empty";
    /** Ars Nouveau's own imbuement recipes that the Imbuer gets (10 of 13). */
    private static final List<String> ARS_RECIPES = List.of("amethyst", "amethyst_block", "lapis", "abjuration_essence",
            "air_essence", "conjuration_essence", "earth_essence", "fire_essence", "manipulation_essence", "water_essence");
    /** The other 3: Archwood Colonies' Fletcher already makes these arrows, so they stay there. */
    private static final List<String> ARCHWOOD_ARROWS = List.of("amplify_arrow", "pierce_arrow", "split_arrow");

    private ImbuementTests() {
    }

    private static Item item(String id) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
    }

    private static Block block(String id) {
        return BuiltInRegistries.BLOCK.get(ResourceLocation.parse(id));
    }

    @GameTest(template = EMPTY)
    public static void registered(GameTestHelper helper) {
        BuildingEntry entry = helper.getLevel().registryAccess().registryOrThrow(CommonMinecoloniesAPIImpl.BUILDINGS)
                .get(ArsKingdom.id(BuildingImbuementHall.SCHEMATIC));
        helper.assertTrue(entry != null && entry == AKBuildings.IMBUEMENT_HALL.get(), "hall building registered");
        helper.assertTrue(entry.getModuleProducers().contains(AKBuildings.IMBUER_CRAFT), "hall has the Imbuer crafting module");
        helper.assertTrue(AKJobs.IMBUER.get().getKey().equals(ArsKingdom.id("imbuer")), "job id ars_kingdom:imbuer");
        helper.assertTrue(AKBlocks.IMBUEMENT_HALL.get().getBlueprintName().equals(BuildingImbuementHall.SCHEMATIC), "hut blueprint name");
        helper.assertTrue(AKItems.IMBUEMENT_HALL.get() != null, "hut item");
        helper.succeed();
    }

    /** Fire Essence: reagent a source gem, three catalysts that come back (tools), the chamber as intermediate. */
    @GameTest(template = EMPTY)
    public static void importerConvertsFireEssence(GameTestHelper helper) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath("ars_nouveau", "imbuement_fire_essence");
        RecipeHolder<?> holder = helper.getLevel().getServer().getRecipeManager().byKey(id).orElse(null);
        helper.assertTrue(holder != null && holder.value() instanceof ImbuementRecipe, "Ars fire essence recipe present");
        CustomRecipe recipe = ImbuementRecipeImporter.convert(id, (ImbuementRecipe) holder.value());
        helper.assertTrue(recipe != null, "converted");
        helper.assertTrue(recipe.getCrafter().equals(ImbuementRecipeImporter.CRAFTER), "crafter imbuer_custom");
        helper.assertTrue(recipe.getRecipeId().equals(ArsKingdom.id("imbuement/ars_nouveau/imbuement_fire_essence")), "id " + recipe.getRecipeId());
        helper.assertTrue(recipe.getPrimaryOutput().is(item("ars_nouveau:fire_essence")), "output fire essence");
        helper.assertTrue(recipe.getIntermediate() == BlockRegistry.IMBUEMENT_BLOCK.get(), "intermediate is the chamber");
        helper.assertTrue(recipe.getMinBuildingLevel() == 1, "2000 source: level 1, got " + recipe.getMinBuildingLevel());

        IRecipeStorage storage = recipe.getRecipeStorage();
        Set<Item> tools = storage.getCraftingTools().stream().map(ItemStack::getItem).collect(Collectors.toSet());
        helper.assertTrue(tools.equals(Set.of(Items.FLINT_AND_STEEL, Items.TORCH, Items.GUNPOWDER)), "catalysts are tools: " + tools);
        Set<Item> inputs = storage.getCleanedInput().stream().map(s -> s.getItemStack().getItem()).collect(Collectors.toSet());
        helper.assertTrue(inputs.equals(Set.of(item("ars_nouveau:source_gem"), Items.FLINT_AND_STEEL, Items.TORCH, Items.GUNPOWDER)),
                "inputs: reagent plus catalysts, got " + inputs);
        helper.succeed();
    }

    /** Ars's recipes are imported at server start, except the arrows Archwood's Fletcher makes; levels from source cost. */
    @GameTest(template = EMPTY)
    public static void recipesImported(GameTestHelper helper) {
        Set<ResourceLocation> ids = CustomRecipeManager.getInstance().getRecipes(ImbuementRecipeImporter.CRAFTER).stream()
                .map(CustomRecipe::getRecipeId).collect(Collectors.toSet());
        for (String name : ARS_RECIPES) {
            ResourceLocation want = ArsKingdom.id("imbuement/ars_nouveau/imbuement_" + name);
            helper.assertTrue(ids.contains(want), "missing " + want + " (have " + ids.size() + ")");
        }
        for (String name : ARCHWOOD_ARROWS) {
            ResourceLocation skip = ArsKingdom.id("imbuement/ars_nouveau/imbuement_" + name);
            helper.assertTrue(!ids.contains(skip), skip + " should be skipped: Archwood's Fletcher makes it");
        }
        helper.assertTrue(ImbuementRecipeImporter.minLevel(2000) == 1, "2000 -> level 1");
        helper.assertTrue(ImbuementRecipeImporter.minLevel(2001) == 2, "2001 -> level 2");
        helper.assertTrue(ImbuementRecipeImporter.minLevel(5000) == 2, "5000 -> level 2");
        helper.assertTrue(ImbuementRecipeImporter.minLevel(10000) == 3, "10000 -> level 3");
        helper.succeed();
    }

    /** Archwood's crafter outputs are known (Arcanist robes at its Fletcher), so duplicates can be skipped. */
    @GameTest(template = EMPTY)
    public static void archwoodOutputsKnown(GameTestHelper helper) {
        Set<Item> archwood = ImbuementRecipeImporter.archwoodOutputs(CustomRecipeManager.getInstance());
        helper.assertTrue(archwood.contains(item("ars_nouveau:arcanist_robes")), "Archwood makes Arcanist robes: " + archwood.size());
        helper.succeed();
    }

    private record Rig(BlockPos chamber, SourceJarTile jar, List<BlockPos> pedestals) {
    }

    /** A chamber, {@code pedestals} pedestals beside it and a jar with 5000 source two blocks away. */
    private static Rig rig(GameTestHelper helper, int pedestals) {
        BlockPos chamber = new BlockPos(3, 2, 3);
        helper.setBlock(chamber, BlockRegistry.IMBUEMENT_BLOCK.get());
        List<BlockPos> placed = new ArrayList<>();
        BlockPos[] around = {chamber.north(), chamber.south(), chamber.east(), chamber.west(),
                chamber.north().east(), chamber.north().west(), chamber.south().east(), chamber.south().west()};
        for (int i = 0; i < pedestals; i++) {
            helper.setBlock(around[i], BlockRegistry.ARCANE_PEDESTAL.get());
            placed.add(helper.absolutePos(around[i]));
        }
        BlockPos jarPos = chamber.east(2);
        helper.setBlock(jarPos, block("ars_nouveau:source_jar"));
        SourceJarTile jar = helper.getBlockEntity(jarPos);
        jar.setSource(5000);
        return new Rig(helper.absolutePos(chamber), jar, placed);
    }

    private static ItemStackHandler fireEssenceKit() {
        ItemStackHandler inv = new ItemStackHandler(9);
        inv.setStackInSlot(0, new ItemStack(item("ars_nouveau:source_gem"), 2));
        inv.setStackInSlot(1, new ItemStack(Items.FLINT_AND_STEEL));
        inv.setStackInSlot(2, new ItemStack(Items.TORCH));
        inv.setStackInSlot(3, new ItemStack(Items.GUNPOWDER));
        return inv;
    }

    private static final List<ItemStack> FIRE_CATALYSTS = List.of(
            new ItemStack(Items.FLINT_AND_STEEL), new ItemStack(Items.TORCH), new ItemStack(Items.GUNPOWDER));

    private static int count(ItemStackHandler inv, Item item) {
        int n = 0;
        for (int i = 0; i < inv.getSlots(); i++) {
            if (inv.getStackInSlot(i).is(item)) {
                n += inv.getStackInSlot(i).getCount();
            }
        }
        return n;
    }

    /**
     * The helper the Imbuer uses drives a real chamber: catalysts go on the pedestals, the reagent in the chamber, the
     * chamber drains the jar and makes Fire Essence, and collecting brings the essence and all three catalysts back.
     */
    @GameTest(template = EMPTY, timeoutTicks = 600)
    public static void chamberCraftsFireEssence(GameTestHelper helper) {
        Rig rig = rig(helper, 8);
        var level = helper.getLevel();
        ItemStackHandler inv = fireEssenceKit();
        ItemStack gem = new ItemStack(item("ars_nouveau:source_gem"));
        ItemStack essence = new ItemStack(item("ars_nouveau:fire_essence"));
        // A foreign item on a pedestal would stop Ars matching the recipe: it is taken off first.
        ArcanePedestalTile cluttered = (ArcanePedestalTile) level.getBlockEntity(rig.pedestals().get(7));
        cluttered.setItem(0, new ItemStack(Items.DIRT));

        LoadResult result = ImbuementMachine.load(level, rig.chamber(), gem, FIRE_CATALYSTS, inv);
        helper.assertTrue(result == LoadResult.LOADED, "load: " + result);
        helper.assertTrue(count(inv, Items.DIRT) == 1, "the foreign pedestal item was taken off");
        helper.assertTrue(count(inv, item("ars_nouveau:source_gem")) == 1 && count(inv, Items.TORCH) == 0, "one gem and the catalysts moved");
        helper.assertTrue(ImbuementMachine.load(level, rig.chamber(), gem, FIRE_CATALYSTS, inv) == LoadResult.BUSY, "a loaded chamber is busy");

        helper.succeedWhen(() -> {
            helper.assertTrue(ImbuementMachine.isDone(level, rig.chamber(), essence), "still imbuing");
            ItemStack out = ImbuementMachine.collect(level, rig.chamber(), essence, FIRE_CATALYSTS, inv);
            helper.assertTrue(out.is(essence.getItem()) && out.getCount() == 1, "collected " + out);
            for (ItemStack c : FIRE_CATALYSTS) {
                helper.assertTrue(count(inv, c.getItem()) == 1, "catalyst back: " + c);
            }
            helper.assertTrue(rig.jar().getSource() <= 3000, "the chamber drained the jar: " + rig.jar().getSource() + " left");
            helper.assertTrue(ImbuementMachine.chamber(level, rig.chamber()).getStack().isEmpty(), "chamber emptied");
        });
    }

    /**
     * An interrupted craft (reagent in the chamber, catalysts on the pedestals) is seen as leftovers, and clearing the
     * chamber brings every item back, so MineColonies finds the ingredients again instead of re-requesting them.
     */
    @GameTest(template = EMPTY)
    public static void leftoversRecovered(GameTestHelper helper) {
        Rig rig = rig(helper, 8);
        var level = helper.getLevel();
        ItemStackHandler inv = fireEssenceKit();
        ItemStack gem = new ItemStack(item("ars_nouveau:source_gem"));
        helper.assertTrue(!ImbuementMachine.hasLeftovers(level, rig.chamber()), "an empty chamber has no leftovers");
        helper.assertTrue(ImbuementMachine.load(level, rig.chamber(), gem, FIRE_CATALYSTS, inv) == LoadResult.LOADED, "loaded");
        helper.assertTrue(ImbuementMachine.hasLeftovers(level, rig.chamber()), "a loaded chamber has leftovers");

        ItemStackHandler worker = new ItemStackHandler(9);
        helper.assertTrue(ImbuementMachine.clear(level, rig.chamber(), worker), "everything fitted");
        helper.assertTrue(count(worker, item("ars_nouveau:source_gem")) == 1, "the reagent came back");
        for (ItemStack c : FIRE_CATALYSTS) {
            helper.assertTrue(count(worker, c.getItem()) == 1, "catalyst came back: " + c);
        }
        helper.assertTrue(!ImbuementMachine.hasLeftovers(level, rig.chamber()), "nothing left behind");
        helper.succeed();
    }

    /** Too few pedestals, or missing items: nothing is moved. */
    @GameTest(template = EMPTY)
    public static void chamberRefusals(GameTestHelper helper) {
        Rig rig = rig(helper, 2);
        var level = helper.getLevel();
        ItemStack gem = new ItemStack(item("ars_nouveau:source_gem"));
        ItemStackHandler inv = fireEssenceKit();
        helper.assertTrue(ImbuementMachine.load(level, rig.chamber(), gem, FIRE_CATALYSTS, inv) == LoadResult.TOO_FEW_PEDESTALS,
                "two pedestals can't hold three catalysts");
        helper.assertTrue(ImbuementMachine.pedestalCount(level, rig.chamber()) == 2, "pedestal count");

        helper.setBlock(new BlockPos(3, 2, 3).north().east(), BlockRegistry.ARCANE_PEDESTAL.get());
        ItemStackHandler empty = new ItemStackHandler(9);
        empty.setStackInSlot(0, gem.copy());
        helper.assertTrue(ImbuementMachine.load(level, rig.chamber(), gem, FIRE_CATALYSTS, empty) == LoadResult.MISSING_ITEMS,
                "no catalysts in the inventory");
        helper.assertTrue(count(empty, item("ars_nouveau:source_gem")) == 1, "the reagent wasn't moved");
        for (BlockPos p : rig.pedestals()) {
            helper.assertTrue(((ArcanePedestalTile) level.getBlockEntity(p)).getItem(0).isEmpty(), "nothing placed on " + p);
        }
        helper.succeed();
    }

    /** The level 1 blueprint: anchored on the hut, one chamber with 8 pedestals and jars within reach. */
    @GameTest(template = EMPTY)
    public static void blueprintLoads(GameTestHelper helper) {
        StructurePacks.waitUntilFinishedLoading();
        String file = "mystic/imbuementhall1.blueprint";
        Blueprint bp = StructurePacks.getBlueprint("Ars Kingdom (Archwood Collective)", file, helper.getLevel().registryAccess());
        helper.assertTrue(bp != null, file + " not found");
        BlockState anchor = bp.getBlockState(bp.getPrimaryBlockOffset());
        helper.assertTrue(anchor.is(AKBlocks.IMBUEMENT_HALL.get()), file + ": anchor should be the hall hut, got " + anchor);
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
        List<BlockPos> chambers = new ArrayList<>();
        for (int x = 0; x < bp.getSizeX(); x++) {
            for (int y = 0; y < bp.getSizeY(); y++) {
                for (int z = 0; z < bp.getSizeZ(); z++) {
                    if (bp.getBlockState(new BlockPos(x, y, z)).is(BlockRegistry.IMBUEMENT_BLOCK.get())) {
                        chambers.add(new BlockPos(x, y, z));
                    }
                }
            }
        }
        helper.assertTrue(chambers.size() == 1, file + ": level 1 has one chamber, got " + chambers.size());
        BlockPos c = chambers.get(0);
        int pedestals = 0, jars = 0;
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-2, -2, -2), c.offset(2, 2, 2))) {
            if (p.getX() < 0 || p.getY() < 0 || p.getZ() < 0 || p.getX() >= bp.getSizeX() || p.getY() >= bp.getSizeY() || p.getZ() >= bp.getSizeZ()) {
                continue;
            }
            BlockState st = bp.getBlockState(p);
            boolean near = Math.abs(p.getX() - c.getX()) <= 1 && Math.abs(p.getY() - c.getY()) <= 1 && Math.abs(p.getZ() - c.getZ()) <= 1;
            if (near && st.is(BlockRegistry.ARCANE_PEDESTAL.get())) {
                pedestals++;
            }
            if (st.is(block("ars_nouveau:source_jar"))) {
                jars++;
            }
        }
        helper.assertTrue(pedestals == 8, file + ": 8 pedestals within 1 block of the chamber, got " + pedestals);
        helper.assertTrue(jars >= 1, file + ": source jars within 2 blocks of the chamber, got " + jars);
        helper.succeed();
    }

    /** The keeper fills jars in built Imbuement Halls first, then in the Sanctum. */
    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void keeperServesHalls(GameTestHelper helper) {
        var level = helper.getLevel();
        var jarBlock = block("ars_nouveau:source_jar");
        BlockPos inA = new BlockPos(1, 1, 1), inB = new BlockPos(5, 1, 1), outside = new BlockPos(9, 1, 1);
        for (BlockPos p : List.of(inA, inB, outside)) {
            helper.setBlock(p, jarBlock);
        }
        ((SourceJarTile) helper.getBlockEntity(inA)).setSource(1000);
        List<Tuple<BlockPos, BlockPos>> boxes = List.of(
                new Tuple<>(helper.absolutePos(new BlockPos(0, 0, 0)), helper.absolutePos(new BlockPos(2, 2, 2))),
                new Tuple<>(helper.absolutePos(new BlockPos(4, 0, 0)), helper.absolutePos(new BlockPos(6, 2, 2))));
        List<SourceJarTile> jars = SourceKeeping.jarsWithRoom(level, boxes);
        helper.assertTrue(jars.size() == 2, "jars in both areas, got " + jars.size());
        // Boxes are in priority order: the first box's jar comes first even though the second box's is emptier.
        helper.assertTrue(jars.get(0).getBlockPos().equals(helper.absolutePos(inA)), "first area's jars first");
        helper.assertTrue(jars.get(1).getBlockPos().equals(helper.absolutePos(inB)), "then the next area's");
        helper.assertTrue(SourceKeeping.inAny(helper.absolutePos(inB), boxes) && !SourceKeeping.inAny(helper.absolutePos(outside), boxes),
                "inAny");

        IColony colony = IColonyManager.getInstance().createColony(level, helper.absolutePos(new BlockPos(1, 1, 1)),
                FakePlayerFactory.getMinecraft(level), "ak_imbuement_keeper_test", "Ars Kingdom (Archwood Collective)");
        helper.assertTrue(colony != null, "colony not created");
        try {
            BuildingSourceSanctum sanctum = (BuildingSourceSanctum) hut(helper, colony, new BlockPos(1, 3, 5), AKBlocks.SOURCE_SANCTUM.get());
            helper.assertTrue(sanctum.servedAreas().size() == 1, "no hall yet: the Sanctum only");
            BuildingImbuementHall hall = (BuildingImbuementHall) hut(helper, colony, new BlockPos(5, 3, 5), AKBlocks.IMBUEMENT_HALL.get());
            helper.assertTrue(sanctum.servedAreas().size() == 2, "a built hall is served too");
            helper.assertTrue(sanctum.servedAreas().get(0).getA().equals(hall.getCorners().getA()), "the hall comes before the Sanctum");

            hall.getFirstModuleOccurance(IAssignsJob.class).assignCitizen(colony.getCitizenManager().createAndRegisterCivilianData());
            ImbuerCraftingModule crafting = hall.getFirstModuleOccurance(ImbuerCraftingModule.class);
            crafting.checkForWorkerSpecificRecipes();
            helper.assertTrue(crafting.getFirstRecipe(s -> s.is(item("ars_nouveau:fire_essence"))) != null,
                    "the hall learned the Fire Essence recipe; recipes: " + crafting.getRecipes().size());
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
