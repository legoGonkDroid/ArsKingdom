package fun.dungeon.debauchery.arskingdom.gametest;

import com.hollingsworth.arsnouveau.common.block.tile.SourceJarTile;
import com.minecolonies.api.colony.jobs.registry.JobEntry;
import com.minecolonies.api.sounds.EventType;
import com.minecolonies.api.sounds.ModSoundEvents;
import com.minecolonies.apiimp.CommonMinecoloniesAPIImpl;
import fun.dungeon.debauchery.arskingdom.ArsKingdom;
import fun.dungeon.debauchery.arskingdom.building.SourceKeeping;
import fun.dungeon.debauchery.arskingdom.registry.AKBuildings;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Chunk 6: the Source Sanctum keeper's rules and registration. */
@GameTestHolder(ArsKingdom.MODID)
@PrefixGameTestTemplate(false)
public final class KeeperTests {
    private static final String EMPTY = "gametest/empty";

    private KeeperTests() {
    }

    /** Fuel and food values (M3a): fuel at burnTime/12, food at the Mycelial value, sourceberry foods x3, then the multipliers. */
    @GameTest(template = EMPTY)
    public static void fuelAndFoodRules(GameTestHelper helper) {
        helper.assertTrue(SourceKeeping.isFuel(new ItemStack(Items.COAL)), "coal is fuel");
        helper.assertTrue(!SourceKeeping.isFuel(new ItemStack(Items.LAVA_BUCKET)), "lava buckets leave a bucket behind: not fuel");
        helper.assertTrue(SourceKeeping.isBurnable(new ItemStack(Items.BREAD)), "bread can be burned");
        helper.assertTrue(!SourceKeeping.isBurnable(new ItemStack(Items.DIRT)), "dirt can't");

        ItemStack coal = new ItemStack(Items.COAL);
        helper.assertTrue(SourceKeeping.sourceFor(coal, 1, 0, 0) == 133, "coal, level 1: " + SourceKeeping.sourceFor(coal, 1, 0, 0));
        helper.assertTrue(SourceKeeping.sourceFor(coal, 1, 50, 0) == 267, "Mana 50 doubles it");
        helper.assertTrue(SourceKeeping.sourceFor(coal, 2, 0, 0) == 200, "level 2 is x1.5: " + SourceKeeping.sourceFor(coal, 2, 0, 0));
        helper.assertTrue(SourceKeeping.sourceFor(coal, 1, 0, 1.0) == 267, "Sanctum Efficiency III doubles it");
        int bread = SourceKeeping.sourceFor(new ItemStack(Items.BREAD), 1, 0, 0);
        helper.assertTrue(bread == 11 * 5 + 60 * 6, "bread at the Mycelial value (11 x 5 + 60 x 6.0): " + bread);
        ItemStack pie = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("ars_nouveau", "source_berry_pie")));
        helper.assertTrue(pie.is(SourceKeeping.SOURCEBERRY_FOODS), "source berry pie is a sourceberry food");
        helper.assertTrue(SourceKeeping.sourceFor(pie, 1, 0, 0) > 2 * bread, "a source berry pie beats bread (x3): " + SourceKeeping.sourceFor(pie, 1, 0, 0));
        helper.assertTrue(SourceKeeping.sourceFor(new ItemStack(Items.DIRT), 3, 99, 1) == 0, "dirt makes nothing");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void keeperRegistered(GameTestHelper helper) {
        var jobs = helper.getLevel().registryAccess().registryOrThrow(CommonMinecoloniesAPIImpl.JOBS);
        JobEntry job = jobs.get(ArsKingdom.id("sourcekeeper"));
        helper.assertTrue(job != null, "ars_kingdom:sourcekeeper missing from MineColonies' job registry");
        var sanctum = AKBuildings.SOURCE_SANCTUM.get();
        helper.assertTrue(sanctum.getModuleProducers().contains(AKBuildings.SOURCE_KEEPER_WORK), "Sanctum should have the keeper's work module");
        helper.succeed();
    }

    /** MineColonies NPEs on a level-up voice line for any job missing from its sound map. */
    @GameTest(template = EMPTY)
    public static void keeperHasVoice(GameTestHelper helper) {
        var voice = ModSoundEvents.CITIZEN_SOUND_EVENTS.get("sourcekeeper");
        helper.assertTrue(voice != null, "sourcekeeper missing from MineColonies' citizen sound map");
        helper.assertTrue(voice.get(EventType.SUCCESS) != null && !voice.get(EventType.SUCCESS).isEmpty(), "no level-up voice lines");
        helper.succeed();
    }
}
