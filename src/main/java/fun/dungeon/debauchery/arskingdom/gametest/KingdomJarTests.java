package fun.dungeon.debauchery.arskingdom.gametest;

import com.hollingsworth.arsnouveau.setup.registry.CapabilityRegistry;
import com.hollingsworth.arsnouveau.setup.registry.DataComponentRegistry;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.IColonyManager;
import fun.dungeon.debauchery.arskingdom.ArsKingdom;
import fun.dungeon.debauchery.arskingdom.data.ArsKingdomSavedData;
import fun.dungeon.debauchery.arskingdom.heart.KingdomJarTile;
import fun.dungeon.debauchery.arskingdom.orb.BoundHeart;
import fun.dungeon.debauchery.arskingdom.registry.AKBlocks;
import fun.dungeon.debauchery.arskingdom.registry.AKComponents;
import fun.dungeon.debauchery.arskingdom.registry.AKItems;
import fun.dungeon.debauchery.arskingdom.source.ColonySourceStore;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The Kingdom Source Jar: a jar anywhere that holds its colony's Heart store. */
@GameTestHolder(ArsKingdom.MODID)
@PrefixGameTestTemplate(false)
public final class KingdomJarTests {
    private static final String EMPTY = "gametest/empty";

    private KingdomJarTests() {
    }

    @GameTest(template = EMPTY, timeoutTicks = 100)
    public static void kingdomJar(GameTestHelper helper) {
        var level = helper.getLevel();
        IColony colony = IColonyManager.getInstance().createColony(level, helper.absolutePos(new BlockPos(1, 1, 1)),
                FakePlayerFactory.getMinecraft(level), "ak_kingdom_jar_test", "Ars Kingdom (Archwood Collective)");
        helper.assertTrue(colony != null, "colony not created");
        ArsKingdomSavedData.get(level).forgetColony(colony.getID());
        try {
            ColonySourceStore.setHeart(colony, helper.absolutePos(new BlockPos(1, 1, 7)));
            ColonySourceStore.add(colony, 3000);

            BlockPos rel = new BlockPos(5, 1, 5);
            helper.setBlock(rel, AKBlocks.KINGDOM_JAR.get());
            BlockPos pos = helper.absolutePos(rel);
            KingdomJarTile jar = (KingdomJarTile) level.getBlockEntity(pos);
            var cap = level.getCapability(CapabilityRegistry.SOURCE_CAPABILITY, pos, null);
            helper.assertTrue(cap != null, "Ars sees the jar through its source capability");
            helper.assertTrue(jar.getSource() == 0 && cap.receiveSource(500, false) == 0, "unbound: holds and takes nothing");

            // placed from a bound item: the item's (empty) fill must not empty the colony's store
            ItemStack item = new ItemStack(AKItems.KINGDOM_JAR.get());
            item.set(AKComponents.BOUND_HEART.get(), BoundHeart.of(colony));
            jar.applyComponentsFromItemStack(item);
            helper.assertTrue(jar.binding() != null && ColonySourceStore.amount(colony) == 3000,
                    "bound by its item, the store untouched: " + ColonySourceStore.amount(colony));
            helper.assertTrue(jar.getSource() == 3000 && jar.getMaxSource() == ColonySourceStore.capacity(colony), "shows the colony's store");

            helper.assertTrue(cap.receiveSource(500, false) == 500 && ColonySourceStore.amount(colony) == 3500, "filling it fills the store");
            helper.assertTrue(cap.extractSource(1000, false) == 1000 && ColonySourceStore.amount(colony) == 2500, "draining it drains the store");
            int room = ColonySourceStore.room(colony);
            helper.assertTrue(cap.receiveSource(room + 100, true) == room, "no more than the store's room");

            var drop = jar.collectComponents();
            helper.assertTrue(colony.getID() == drop.get(AKComponents.BOUND_HEART.get()).colonyId()
                    && !drop.has(DataComponentRegistry.BLOCK_FILL_CONTENTS.get()), "drops bound and empty");

            jar.loadWithComponents(jar.saveWithoutMetadata(level.registryAccess()), level.registryAccess());
            helper.assertTrue(jar.binding() != null && ColonySourceStore.amount(colony) == 2500 && jar.getSource() == 2500,
                    "a save and load keeps the binding and the store");

            ColonySourceStore.setHeart(colony, null);
            helper.assertTrue(jar.getSource() == 0 && cap.receiveSource(100, false) == 0 && ColonySourceStore.amount(colony) == 2500,
                    "a colony without a Heart: nothing through the jar, its source kept");
        } finally {
            IColonyManager.getInstance().deleteColonyByWorld(colony.getID(), false, level);
        }
        helper.succeed();
    }
}
