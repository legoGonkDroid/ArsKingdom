package fun.dungeon.debauchery.arskingdom.gametest;

import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.IColonyManager;
import com.minecolonies.api.research.IGlobalResearch;
import com.minecolonies.api.research.IGlobalResearchTree;
import com.minecolonies.api.research.IResearchEffect;
import fun.dungeon.debauchery.arskingdom.ArsKingdom;
import fun.dungeon.debauchery.arskingdom.battlemage.MageSchool;
import fun.dungeon.debauchery.arskingdom.colony.ColonyRules;
import fun.dungeon.debauchery.arskingdom.compat.ArsDecoBridge;
import fun.dungeon.debauchery.arskingdom.research.ArcanaResearch;
import fun.dungeon.debauchery.arskingdom.research.ResearchEffects;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Chunk 14: Arcana research in Archwood's Ars Nouveau branch, hut unlocks, and the effects. */
@GameTestHolder(ArsKingdom.MODID)
@PrefixGameTestTemplate(false)
public final class ResearchTests {
    private static final String EMPTY = "gametest/empty";
    private static final ResourceLocation BRANCH = ResourceLocation.parse("archwoodcollective:arsnouveau");
    private static final ResourceLocation ARCHWOOD_CRAFTING = ResourceLocation.parse("archwoodcollective:arsnouveau/arscraftingrecipes");

    private ResearchTests() {
    }

    private static ResourceLocation research(String path) {
        return ArsKingdom.id("arcana/" + path);
    }

    /**
     * The spike: MineColonies loads our namespaced research into Archwood's branch, with a parent from Archwood's
     * namespace, and links every hut-unlock effect to a research.
     */
    @GameTest(template = EMPTY)
    public static void researchInArchwoodBranch(GameTestHelper helper) {
        IGlobalResearchTree tree = IGlobalResearchTree.getInstance();
        helper.assertTrue(tree.getBranches().contains(BRANCH), "Archwood's branch is loaded: " + tree.getBranches());
        List<String> huts = new ArrayList<>(List.of("arcanistworkshop", "artificerhall", "imbuementhall"));
        for (MageSchool school : MageSchool.values()) {
            huts.add("magetower" + school.id());
        }
        for (String hut : huts) {
            IGlobalResearch r = tree.getResearch(BRANCH, research(hut));
            helper.assertTrue(r != null, hut + ": research in Archwood's branch");
            ResourceLocation effect = ArsKingdom.id("effects/blockhut" + hut);
            helper.assertTrue(tree.getResearchForEffect(effect) != null && !tree.getResearchForEffect(effect).isEmpty(),
                    hut + ": a research grants " + effect + ", so the hut is locked until then");
        }
        for (String gearHut : List.of("arcanistworkshop", "artificerhall", "magetowerred")) {
            helper.assertTrue(ARCHWOOD_CRAFTING.equals(tree.getResearch(BRANCH, research(gearHut)).getParent()),
                    gearHut + ": needs Archwood's Ars Crafting Recipes first");
        }
        helper.assertTrue(tree.getResearch(BRANCH, research("imbuementhall")).getParent() == null
                || tree.getResearch(BRANCH, research("imbuementhall")).getParent().getPath().isEmpty(), "the Imbuement Hall is a root");
        helper.assertTrue(tree.getResearchForEffect(ArsKingdom.id("effects/blockhutsourcesanctum")) == null
                || tree.getResearchForEffect(ArsKingdom.id("effects/blockhutsourcesanctum")).isEmpty(), "the Sanctum stays unlocked");
        for (String chain : List.of("battlemagedamage", "battlemagemana", "colonymanaregen", "colonymaxmana", "sanctumefficiency", "sanctumcapacity")) {
            for (int i = 1; i <= 3; i++) {
                helper.assertTrue(tree.getResearch(BRANCH, research(chain + i)) != null, chain + i + " loaded");
            }
            helper.assertTrue(research(chain + 2).equals(tree.getResearch(BRANCH, research(chain + 3)).getParent()), chain + ": III after II");
        }
        for (ResourceLocation effect : List.of(ArcanaResearch.BATTLEMAGE_DAMAGE, ArcanaResearch.BATTLEMAGE_MANA, ArcanaResearch.COLONY_MANA_REGEN,
                ArcanaResearch.COLONY_MAX_MANA, ArcanaResearch.SANCTUM_EFFICIENCY, ArcanaResearch.SANCTUM_CAPACITY, ArcanaResearch.COLONY_HERALDRY)) {
            helper.assertTrue(tree.hasResearchEffect(effect), effect + " is granted by some research");
        }
        helper.succeed();
    }

    /** Effects are 0 until researched; Colony Heraldry gates decor dyeing (machines are dyed without it). */
    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void effectsAndHeraldry(GameTestHelper helper) {
        var level = helper.getLevel();
        IColony colony = IColonyManager.getInstance().createColony(level, helper.absolutePos(new BlockPos(1, 1, 1)),
                FakePlayerFactory.getMinecraft(level), "ak_research_test", "Ars Kingdom (Archwood Collective)");
        helper.assertTrue(colony != null, "colony not created");
        try {
            helper.assertTrue(ArcanaResearch.strength(colony, ArcanaResearch.BATTLEMAGE_DAMAGE) == 0, "not researched: 0");
            helper.assertTrue(!ArcanaResearch.heraldry(colony), "no Heraldry yet");
            helper.assertTrue(ColonyRules.dyes(colony, ArsDecoBridge.Category.MACHINE), "machines are dyed without research");
            helper.assertTrue(!ColonyRules.dyes(colony, ArsDecoBridge.Category.DECOR), "decor waits for Colony Heraldry");

            for (IResearchEffect effect : IGlobalResearchTree.getInstance().getEffectsForResearch(research("heraldry"))) {
                colony.getResearchManager().getResearchEffects().applyEffect(effect);
            }
            for (IResearchEffect effect : IGlobalResearchTree.getInstance().getEffectsForResearch(research("battlemagedamage2"))) {
                colony.getResearchManager().getResearchEffects().applyEffect(effect);
            }
            ColonyRules.invalidate();
            helper.assertTrue(ArcanaResearch.heraldry(colony), "Heraldry researched");
            helper.assertTrue(ColonyRules.dyes(colony, ArsDecoBridge.Category.DECOR), "decor is dyed after Colony Heraldry");
            helper.assertTrue(Math.abs(ArcanaResearch.strength(colony, ArcanaResearch.BATTLEMAGE_DAMAGE) - 0.3) < 1e-6,
                    "Battlemage Damage II: +30%, got " + ArcanaResearch.strength(colony, ArcanaResearch.BATTLEMAGE_DAMAGE));
        } finally {
            IColonyManager.getInstance().deleteColonyByWorld(colony.getID(), false, level);
        }
        helper.assertTrue(ResearchEffects.scaled(100, 0.25) == 125.0 && ResearchEffects.scaled(100, 0) == 100.0, "scaled()");
        helper.succeed();
    }
}
