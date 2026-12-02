package fun.dungeon.debauchery.arskingdom.gametest;

import com.hollingsworth.arsnouveau.common.block.tile.SourceJarTile;
import com.hollingsworth.arsnouveau.common.capability.SourceStorage;
import com.hollingsworth.arsnouveau.setup.registry.CapabilityRegistry;
import com.minecolonies.api.IMinecoloniesAPI;
import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.IColonyManager;
import com.minecolonies.api.colony.buildings.IBuilding;
import com.minecolonies.api.colony.buildings.modules.IAssignsJob;
import com.minecolonies.api.eventbus.events.colony.ColonyCreatedModEvent;
import com.minecolonies.api.tileentities.AbstractTileEntityColonyBuilding;
import fun.dungeon.debauchery.arskingdom.ArsKingdom;
import fun.dungeon.debauchery.arskingdom.compat.ArsDecoBridge;
import fun.dungeon.debauchery.arskingdom.data.ArsKingdomSavedData;
import fun.dungeon.debauchery.arskingdom.heart.HeartEvents;
import fun.dungeon.debauchery.arskingdom.heart.HeartTile;
import fun.dungeon.debauchery.arskingdom.registry.AKBlocks;
import fun.dungeon.debauchery.arskingdom.source.ColonySourceStore;
import fun.dungeon.debauchery.arskingdom.source.SourceDraw;
import fun.dungeon.debauchery.arskingdom.source.StagingJars;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import fun.dungeon.debauchery.arskingdom.source.OverflowAlgorithm;
import fun.dungeon.debauchery.arskingdom.source.SourceOverflow;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Chunk 11b: the colony source store, the Heart of the Kingdom and the draw queue (M3a). */
@GameTestHolder(ArsKingdom.MODID)
@PrefixGameTestTemplate(false)
public final class SourceTests {
    private static final String EMPTY = "gametest/empty";

    private SourceTests() {
    }

    private static IColony colony(GameTestHelper helper, String name) {
        var level = helper.getLevel();
        IColony colony = IColonyManager.getInstance().createColony(level, helper.absolutePos(new BlockPos(1, 1, 1)),
                FakePlayerFactory.getMinecraft(level), name, "Ars Kingdom (Archwood Collective)");
        helper.assertTrue(colony != null, "colony not created");
        // The test world outlives a run, and MineColonies reuses the id of a colony that failed to load: start clean.
        ArsKingdomSavedData.get(level).forgetColony(colony.getID());
        return colony;
    }

    private static IBuilding hut(GameTestHelper helper, IColony colony, BlockPos rel, Block block) {
        helper.setBlock(rel, block);
        AbstractTileEntityColonyBuilding be = (AbstractTileEntityColonyBuilding) helper.getLevel().getBlockEntity(helper.absolutePos(rel));
        be.setColony(colony);
        IBuilding building = colony.getServerBuildingManager().addNewBuilding(be, helper.getLevel());
        building.setBuildingLevel(1);
        return building;
    }

    /** Capacity = (base + citizens x per citizen) x (1 + research), by Sanctum level; the generation multipliers. */
    @GameTest(template = EMPTY)
    public static void capacityTable(GameTestHelper helper) {
        helper.assertTrue(ColonySourceStore.capacity(0, 50, 0) == 10_000, "no Sanctum: 10,000, citizens don't count");
        helper.assertTrue(ColonySourceStore.capacity(1, 0, 0) == 25_000, "level 1 base");
        helper.assertTrue(ColonySourceStore.capacity(1, 50, 0) == 50_000, "level 1, 50 citizens: 50,000");
        helper.assertTrue(ColonySourceStore.capacity(2, 50, 0) == 175_000, "level 2, 50 citizens: 175,000");
        helper.assertTrue(ColonySourceStore.capacity(5, 50, 0) == 30_000_000, "level 5, 50 citizens: 30,000,000");
        helper.assertTrue(ColonySourceStore.capacity(1, 51, 0) > ColonySourceStore.capacity(1, 50, 0), "a citizen adds capacity");
        helper.assertTrue(ColonySourceStore.capacity(1, 50, 1.0) == 100_000, "Sanctum Capacity II doubles it");
        helper.assertTrue(ColonySourceStore.capacity(5, 100_000, 2.0) == Integer.MAX_VALUE, "capped at Integer.MAX_VALUE");
        helper.assertTrue(ColonySourceStore.generationMultiplier(1) == 1.0 && ColonySourceStore.generationMultiplier(5) == 5.0,
                "generation x1 at level 1, x5 at level 5");
        helper.succeed();
    }

    /**
     * The store: add stops at capacity, tryTake is all or nothing, takeUpTo takes what's there. The queue is strict FIFO:
     * the head blocks a smaller request behind it until it's granted. No Heart and too-big requests are refused.
     */
    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void storeAndQueue(GameTestHelper helper) {
        var level = helper.getLevel();
        IColony colony = colony(helper, "ak_store_test");
        try {
            ICitizenData a = colony.getCitizenManager().createAndRegisterCivilianData();
            ICitizenData b = colony.getCitizenManager().createAndRegisterCivilianData();
            hut(helper, colony, new BlockPos(3, 1, 3), AKBlocks.ARTIFICER_HALL.get()).getFirstModuleOccurance(IAssignsJob.class).assignCitizen(a);
            hut(helper, colony, new BlockPos(6, 1, 6), AKBlocks.IMBUEMENT_HALL.get()).getFirstModuleOccurance(IAssignsJob.class).assignCitizen(b);
            helper.assertTrue(a.getJob() != null && b.getJob() != null, "both citizens have jobs");

            helper.assertTrue(SourceDraw.tryDraw(colony, a.getId(), 100).status() == SourceDraw.Status.NO_HEART, "no Heart yet");
            ColonySourceStore.setHeart(colony, helper.absolutePos(new BlockPos(1, 1, 7)));
            int cap = ColonySourceStore.capacity(colony);
            helper.assertTrue(ColonySourceStore.add(colony, cap + 500) == cap, "add stops at capacity " + cap);
            helper.assertTrue(ColonySourceStore.tryTake(colony, cap) && ColonySourceStore.amount(colony) == 0, "take it all");
            helper.assertTrue(!ColonySourceStore.tryTake(colony, 1), "nothing left: all or nothing");
            ColonySourceStore.add(colony, 300);
            helper.assertTrue(ColonySourceStore.takeUpTo(colony, 1000) == 300, "takeUpTo takes what's there");
            helper.assertTrue(SourceDraw.tryDraw(colony, a.getId(), cap + 1).status() == SourceDraw.Status.TOO_BIG, "more than it can ever hold");

            ColonySourceStore.add(colony, 300);
            SourceDraw.Result first = SourceDraw.tryDraw(colony, a.getId(), 500);
            SourceDraw.Result second = SourceDraw.tryDraw(colony, b.getId(), 100);
            helper.assertTrue(first.status() == SourceDraw.Status.WAITING && first.position() == 1, "A waits at the head: " + first);
            helper.assertTrue(second.status() == SourceDraw.Status.WAITING && second.position() == 2,
                    "B waits behind A even though 100 would fit (strict FIFO): " + second);
            helper.assertTrue(SourceDraw.queueLength(colony) == 2, "two in the queue");
            ColonySourceStore.add(colony, 300);
            helper.assertTrue(SourceDraw.tryDraw(colony, b.getId(), 100).status() == SourceDraw.Status.WAITING, "B still behind A");
            helper.assertTrue(SourceDraw.tryDraw(colony, a.getId(), 500).granted(), "A granted once there's 500");
            helper.assertTrue(ColonySourceStore.amount(colony) == 100, "500 taken, 100 left");
            helper.assertTrue(SourceDraw.tryDraw(colony, b.getId(), 100).granted(), "then B");
            helper.assertTrue(SourceDraw.queueLength(colony) == 0, "queue empty");
        } finally {
            IColonyManager.getInstance().deleteColonyByWorld(colony.getID(), false, level);
        }
        helper.succeed();
    }

    /**
     * The Heart: unbound it's a 10,000 jar; bound, Ars's source capability reads and writes the colony store, with the
     * colony's capacity; a second Heart and one outside the Sanctum are refused; removing it keeps the colony's source.
     */
    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void heartBindsToColony(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos rel = new BlockPos(4, 1, 4);
        helper.setBlock(rel, AKBlocks.HEART.get());
        BlockPos pos = helper.absolutePos(rel);
        HeartTile heart = helper.getBlockEntity(rel);
        helper.assertTrue(!heart.isBound() && heart.getMaxSource() == 10_000, "unbound: a plain 10,000 jar");
        heart.addSource(400);
        helper.assertTrue(heart.getSource() == 400, "holds its own source unbound");

        IColony colony = colony(helper, "ak_heart_test");
        try {
            helper.assertTrue(HeartEvents.refusal(null, pos) == null, "outside any colony: placed unbound");
            helper.assertTrue("com.ars_kingdom.heart.refused.outside".equals(HeartEvents.refusal(colony, pos)), "not in a Sanctum: refused");

            HeartEvents.bind(colony, heart);
            helper.assertTrue(heart.isBound() && ColonySourceStore.amount(colony) == 400, "bound: the 400 it carried joined the store");
            helper.assertTrue(heart.getMaxSource() == ColonySourceStore.capacity(colony), "capacity is the colony's");
            helper.assertTrue("com.ars_kingdom.heart.refused.second".equals(HeartEvents.refusal(colony, pos.east(3))), "a second Heart: refused");

            SourceStorage cap = (SourceStorage) level.getCapability(CapabilityRegistry.SOURCE_CAPABILITY, pos, null);
            helper.assertTrue(cap != null, "Ars sees the Heart through its source capability");
            helper.assertTrue(cap.receiveSource(1000, false) == 1000 && ColonySourceStore.amount(colony) == 1400, "Ars filling the Heart fills the store");
            helper.assertTrue(cap.extractSource(200, false) == 200 && ColonySourceStore.amount(colony) == 1200, "Ars draining it drains the store");

            level.removeBlock(pos, false);
            helper.assertTrue(!ColonySourceStore.hasHeart(colony), "removing the Heart forgets its position");
            helper.assertTrue(ColonySourceStore.amount(colony) == 1200, "the source stays with the colony");
        } finally {
            IColonyManager.getInstance().deleteColonyByWorld(colony.getID(), false, level);
        }
        helper.succeed();
    }

    /** A Heart the builder places in the Sanctum becomes the colony's, replacing one elsewhere; the source stays. */
    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void builtHeartBinds(GameTestHelper helper) {
        var level = helper.getLevel();
        IColony colony = colony(helper, "ak_built_heart_test");
        try {
            BlockPos outside = new BlockPos(8, 1, 8), first = new BlockPos(3, 1, 3), second = new BlockPos(5, 1, 3);
            IBuilding sanctum = hut(helper, colony, new BlockPos(1, 1, 1), AKBlocks.SOURCE_SANCTUM.get());
            sanctum.setCorners(helper.absolutePos(new BlockPos(0, 0, 0)), helper.absolutePos(new BlockPos(6, 6, 6)));
            helper.setBlock(outside, AKBlocks.HEART.get());
            helper.assertTrue(!ColonySourceStore.hasHeart(colony), "outside the Sanctum: not bound");
            helper.setBlock(first, AKBlocks.HEART.get());
            helper.assertTrue(helper.absolutePos(first).equals(ColonySourceStore.heart(colony)), "built in the Sanctum: the colony's Heart");
            ColonySourceStore.add(colony, 700);
            helper.setBlock(second, AKBlocks.HEART.get());
            helper.assertTrue(helper.absolutePos(second).equals(ColonySourceStore.heart(colony)), "the newly built Heart takes over");
            helper.assertTrue(helper.getBlockState(first).isAir(), "the old one is gone");
            helper.assertTrue(ColonySourceStore.amount(colony) == 700, "the source stays");
            HeartTile tile = helper.getBlockEntity(second);
            helper.assertTrue(tile.isBound() && tile.getSource() == 700, "the new Heart shows it");
        } finally {
            IColonyManager.getInstance().deleteColonyByWorld(colony.getID(), false, level);
        }
        helper.succeed();
    }

    /** A founded colony doesn't inherit what a lost colony with its id left behind. */
    @GameTest(template = EMPTY)
    public static void newColonyStartsEmpty(GameTestHelper helper) {
        IColony colony = colony(helper, "ak_founded_test");
        try {
            ArsKingdomSavedData data = ArsKingdomSavedData.get(helper.getLevel());
            data.setHeartPos(colony.getID(), new BlockPos(1, 2, 3));
            data.setColonySource(colony.getID(), 5000);
            data.setColonyReserved(colony.getID(), 700);
            IMinecoloniesAPI.getInstance().getEventBus().post(new ColonyCreatedModEvent(colony));
            helper.assertTrue(!ColonySourceStore.hasHeart(colony) && ColonySourceStore.amount(colony) == 0
                    && ColonySourceStore.reserved(colony) == 0, "no Heart, source or reserve");
        } finally {
            IColonyManager.getInstance().deleteColonyByWorld(colony.getID(), false, helper.getLevel());
        }
        helper.succeed();
    }

    /** The Ars Deco canary: the Heart is a dye target (a machine, on the relay textures) and takes a dye. */
    @GameTest(template = EMPTY)
    public static void heartIsArsDecoTarget(GameTestHelper helper) {
        Block heart = AKBlocks.HEART.get();
        helper.assertTrue(ArsDecoBridge.isTarget(heart), "the Heart is an Ars Deco target (reflection into its maps worked)");
        helper.assertTrue(ArsDecoBridge.target(heart).map(t -> t.textureKey().equals("source_relay")).orElse(false), "on the source_relay textures");
        helper.assertTrue(ArsDecoBridge.category(heart).orElse(null) == ArsDecoBridge.Category.MACHINE, "a machine (dye_machines)");
        helper.setBlock(new BlockPos(2, 1, 2), heart);
        BlockPos pos = helper.absolutePos(new BlockPos(2, 1, 2));
        helper.assertTrue(ArsDecoBridge.apply(helper.getLevel(), pos, DyeColor.LIME), "dye applied");
        helper.assertTrue(ArsDecoBridge.getColor(helper.getLevel(), pos).orElse(null) == DyeColor.LIME, "and read back");
        helper.succeed();
    }

    /** A full Heart overflows 1,000 at a time into each jar of the colony in turn, wherever it stands. */
    @GameTest(template = EMPTY, timeoutTicks = 200, batch = "overflow")     // alone: a neighbouring test's colony would own the land
    public static void overflowRoundRobin(GameTestHelper helper) {
        var level = helper.getLevel();
        var jarBlock = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("ars_nouveau", "source_jar"));
        var creative = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("ars_nouveau", "creative_source_jar"));
        IColony colony = colony(helper, "ak_overflow_test");
        try {
            BlockPos[] at = {new BlockPos(2, 1, 2), new BlockPos(5, 1, 5), new BlockPos(7, 2, 3)};
            SourceJarTile[] jars = new SourceJarTile[3];
            for (int i = 0; i < 3; i++) {
                helper.setBlock(at[i], jarBlock);
                jars[i] = helper.getBlockEntity(at[i]);
            }
            helper.setBlock(new BlockPos(1, 1, 6), creative);
            ColonySourceStore.setHeart(colony, helper.absolutePos(new BlockPos(4, 1, 4)));
            int cap = ColonySourceStore.capacity(colony);
            helper.assertTrue(SourceOverflow.add(colony, cap - 100) == cap - 100 && total(jars) == 0, "no overflow before the Heart is full");
            SourceOverflow.add(colony, 100);
            helper.assertTrue(ColonySourceStore.amount(colony) == cap, "the Heart fills first");
            // The claim also covers other gametests' jars: find ours among the colony's, and overflow only into those.
            var found = SourceOverflow.jars(colony);
            var mine = found.stream().filter(j -> java.util.Arrays.stream(at).anyMatch(p -> helper.absolutePos(p).equals(j.pos()))).toList();
            helper.assertTrue(mine.size() == 3, "all three jars found, in no building: " + mine.size());
            helper.assertTrue(found.stream().noneMatch(j -> j.pos().equals(helper.absolutePos(new BlockPos(1, 1, 6)))), "creative jars are left out");
            helper.assertTrue(SourceOverflow.overflow(colony, 400, mine) == 400 && total(jars) == 400, "400 into the first jar");
            SourceOverflow.overflow(colony, 2600, mine);
            for (SourceJarTile jar : jars) {
                helper.assertTrue(jar.getSource() == 1000, jar.getBlockPos() + ": 1000 each, got " + jar.getSource());
            }
            helper.assertTrue(SourceOverflow.hasRoom(colony), "the jars have room");
            helper.assertTrue(SourceOverflow.overflow(colony, 100_000, mine) == 27_000 && total(jars) == 30_000, "stops when they are full");
        } finally {
            IColonyManager.getInstance().deleteColonyByWorld(colony.getID(), false, level);
        }
        helper.succeed();
    }

    private static final class FakeJar implements OverflowAlgorithm.Jar {
        final BlockPos pos;
        int held;

        FakeJar(int x, int held) {
            this.pos = new BlockPos(x, 0, 0);
            this.held = held;
        }

        @Override
        public BlockPos pos() {
            return pos;
        }

        @Override
        public int room() {
            return 10_000 - held;
        }

        @Override
        public int add(int amount) {
            held += amount;
            return amount;
        }
    }

    /** The round robin itself: whole turns across small amounts, full and missing jars skipped, stops when all are full. */
    @GameTest(template = EMPTY)
    public static void roundRobinTurns(GameTestHelper helper) {
        var rr = OverflowAlgorithm.ROUND_ROBIN;
        var turn = new OverflowAlgorithm.Turn();
        FakeJar a = new FakeJar(1, 0), b = new FakeJar(2, 0), c = new FakeJar(3, 0);
        List<FakeJar> all = List.of(a, b, c);
        for (int i = 0; i < 10; i++) {
            helper.assertTrue(rr.distribute(turn, all, 250, 1000) == 250, "placed");
        }
        helper.assertTrue(a.held == 1000 && b.held == 1000 && c.held == 500, "1000 each in turn: " + a.held + " " + b.held + " " + c.held);
        rr.distribute(turn, all, 3500, 1000);
        helper.assertTrue(a.held == 2000 && b.held == 2000 && c.held == 2000, "back to the first jar: " + a.held + " " + b.held + " " + c.held);

        rr.distribute(turn, all, 400, 1000);                    // a is mid-turn, then removed
        rr.distribute(turn, List.of(b, c), 1000, 1000);
        helper.assertTrue(a.held == 2400 && b.held == 3000 && c.held == 2000, "a missing jar's turn passes on: " + b.held + " " + c.held);

        FakeJar full = new FakeJar(1, 10_000), nearly = new FakeJar(2, 9_700);
        var fresh = new OverflowAlgorithm.Turn();
        helper.assertTrue(rr.distribute(fresh, List.of(full, nearly), 5000, 1000) == 300, "only what fits");
        helper.assertTrue(rr.distribute(fresh, List.of(full, nearly), 5000, 1000) == 0 && rr.distribute(fresh, List.of(), 5000, 1000) == 0, "all full, or none");
        helper.assertTrue(OverflowAlgorithm.NONE.distribute(fresh, all, 5000, 1000) == 0, "NONE places nothing");
        helper.succeed();
    }

    private static int total(SourceJarTile[] jars) {
        return java.util.Arrays.stream(jars).mapToInt(SourceJarTile::getSource).sum();
    }

    /** Staging: a granted draw goes into the jars by the machine; what doesn't fit goes back to the store. */
    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void stagingJars(GameTestHelper helper) {
        var level = helper.getLevel();
        var jarBlock = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("ars_nouveau", "source_jar"));
        BlockPos machine = new BlockPos(4, 1, 4);
        helper.setBlock(machine.east(2), jarBlock);
        helper.setBlock(machine.west(5), jarBlock);                 // out of imbuement range
        SourceJarTile near = helper.getBlockEntity(machine.east(2));
        near.setSource(9000);
        BlockPos at = helper.absolutePos(machine);
        helper.assertTrue(StagingJars.staged(level, at, StagingJars.IMBUEMENT_RANGE) == 9000, "9000 staged within 2 blocks");
        helper.assertTrue(StagingJars.needed(level, at, StagingJars.IMBUEMENT_RANGE, 2000) == 0, "already enough for 2000");
        helper.assertTrue(StagingJars.room(level, at, StagingJars.IMBUEMENT_RANGE) == 1000, "room for 1000");
        IColony colony = colony(helper, "ak_staging_test");
        try {
            StagingJars.deposit(colony, level, at, StagingJars.IMBUEMENT_RANGE, 1500);
            helper.assertTrue(near.getSource() == 10_000, "the jar filled up");
            helper.assertTrue(ColonySourceStore.amount(colony) == 500, "the 500 that didn't fit went back to the store");
        } finally {
            IColonyManager.getInstance().deleteColonyByWorld(colony.getID(), false, level);
        }
        helper.succeed();
    }

    /** The Heart's recipe: a source jar and the seven essences on the Enchanting Apparatus, 5000 source. */
    @GameTest(template = EMPTY)
    public static void heartRecipeLoads(GameTestHelper helper) {
        var recipe = helper.getLevel().getServer().getRecipeManager().byKey(ArsKingdom.id("heart_of_the_kingdom")).orElse(null);
        helper.assertTrue(recipe != null && recipe.value() instanceof com.hollingsworth.arsnouveau.common.crafting.recipes.EnchantingApparatusRecipe r
                && r.sourceCost() == 5000 && r.pedestalItems().size() == 7, "the Heart's apparatus recipe loads");
        helper.succeed();
    }
}
