package fun.dungeon.debauchery.arskingdom.gametest;

import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.IColonyManager;
import com.minecolonies.api.colony.buildings.IBuilding;
import com.minecolonies.api.tileentities.AbstractTileEntityColonyBuilding;
import com.minecolonies.core.colony.buildings.modules.BuildingModules;
import fun.dungeon.debauchery.arskingdom.ArsKingdom;
import fun.dungeon.debauchery.arskingdom.data.ArsKingdomSavedData;
import fun.dungeon.debauchery.arskingdom.network.SourceArc;
import fun.dungeon.debauchery.arskingdom.registry.AKBlocks;
import fun.dungeon.debauchery.arskingdom.source.ColonySourceStore;
import fun.dungeon.debauchery.arskingdom.source.WorkTithe;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The workers' tithe: hut statistics earn the Heart source, which flies there and goes in when it lands. */
@GameTestHolder(ArsKingdom.MODID)
@PrefixGameTestTemplate(false)
public final class TitheTests {
    private static final String EMPTY = "gametest/empty";

    private TitheTests() {
    }

    /** Rates come from the stat id (the part before ';'); unlisted stats give nothing; the arc rises and lands where it should. */
    @GameTest(template = EMPTY)
    public static void titheRates(GameTestHelper helper) {
        helper.assertTrue(WorkTithe.rate("items_crafted_detail;Oak Planks") == 1.0, "a craft: 1 per item");
        helper.assertTrue(WorkTithe.rate("blocks_placed") == 0.2, "a placed block: 0.2");
        helper.assertTrue(WorkTithe.rate("death") == 0 && WorkTithe.rate("item_used;Paper") == 0, "unlisted stats: nothing");
        helper.assertTrue(WorkTithe.validRate("mob_killed=3") && !WorkTithe.validRate("mob_killed") && !WorkTithe.validRate("x=-1"),
                "rate lines are checked");

        SourceArc arc = SourceArc.between(new Vec3(0, 64, 0), new Vec3(60, 70, 0), 0xFF00FF);
        helper.assertTrue(arc.at(0).distanceTo(arc.from()) < 1e-6 && arc.at(1).distanceTo(arc.to()) < 1e-6, "starts and ends on its points");
        helper.assertTrue(arc.at(0.5).y >= 70 + 12 - 0.01, "peaks well above both ends: " + arc.at(0.5).y);
        helper.assertTrue(arc.ticks() >= 30 && arc.ticks() <= 200, "flight time clamped: " + arc.ticks());
        helper.succeed();
    }

    /**
     * A worker's crafts are tallied on its hut, nothing without a Heart; launched, the source is in flight (not yet in the store),
     * and goes in when the arc lands.
     */
    @GameTest(template = EMPTY, timeoutTicks = 400)
    public static void titheFliesToHeart(GameTestHelper helper) {
        var level = helper.getLevel();
        IColony colony = IColonyManager.getInstance().createColony(level, helper.absolutePos(new BlockPos(1, 1, 1)),
                FakePlayerFactory.getMinecraft(level), "ak_tithe_test", "Ars Kingdom (Archwood Collective)");
        helper.assertTrue(colony != null, "colony not created");
        ArsKingdomSavedData.get(level).forgetColony(colony.getID());
        WorkTithe.forget(colony);
        Runnable cleanup = () -> {
            WorkTithe.forget(colony);
            IColonyManager.getInstance().deleteColonyByWorld(colony.getID(), false, level);
        };
        try {
            BlockPos rel = new BlockPos(3, 1, 3);
            helper.setBlock(rel, AKBlocks.ARTIFICER_HALL.get());
            AbstractTileEntityColonyBuilding be = (AbstractTileEntityColonyBuilding) level.getBlockEntity(helper.absolutePos(rel));
            be.setColony(colony);
            IBuilding hut = colony.getServerBuildingManager().addNewBuilding(be, level);
            hut.setBuildingLevel(1);
            var stats = hut.getModule(BuildingModules.STATS_MODULE);

            stats.incrementBy("items_crafted_detail;Thing", 10);
            helper.assertTrue(WorkTithe.tallied(colony) == 0, "no Heart: nothing tallied");

            ColonySourceStore.setHeart(colony, helper.absolutePos(new BlockPos(8, 1, 8)));
            stats.incrementBy("items_crafted_detail;Thing", 10);
            stats.increment("blocks_placed");
            stats.incrementBy("item_used;Paper", 50);
            helper.assertTrue(Math.abs(WorkTithe.tallied(colony) - 10.2) < 1e-9, "10 crafts + a block: 10.2, got " + WorkTithe.tallied(colony));

            WorkTithe.launchNow(colony);
            helper.assertTrue(WorkTithe.inFlight(colony) == 10 && ColonySourceStore.amount(colony) == 0,
                    "10 in flight, none in yet; the 0.2 waits");
            helper.assertTrue(Math.abs(WorkTithe.tallied(colony) - 0.2) < 1e-9, "the fraction stays tallied");
        } catch (RuntimeException e) {
            cleanup.run();
            throw e;
        }
        helper.runAfterDelay(390, cleanup);                          // timed out: don't leave the colony behind
        helper.succeedWhen(() -> {
            if (ColonySourceStore.amount(colony) != 10 || WorkTithe.inFlight(colony) != 0) {
                helper.fail("still flying: " + WorkTithe.inFlight(colony) + " in flight, " + ColonySourceStore.amount(colony) + " in");
            }
            cleanup.run();
        });
    }
}
