package fun.dungeon.debauchery.arskingdom.gametest;

import fun.dungeon.debauchery.arskingdom.battlemage.BattlemageSpellGuard;
import fun.dungeon.debauchery.arskingdom.ai.BattlemageCombatAI;
import com.hollingsworth.arsnouveau.api.spell.SpellContext;
import com.hollingsworth.arsnouveau.api.spell.SpellResolver;
import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.IColonyManager;
import com.minecolonies.api.colony.buildings.IBuilding;
import com.minecolonies.api.colony.buildings.IGuardBuilding;
import com.minecolonies.api.colony.buildings.modules.IAssignsJob;
import com.minecolonies.api.entity.ModEntities;
import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import com.minecolonies.api.entity.mobs.AbstractEntityMinecoloniesRaider;
import com.minecolonies.api.tileentities.AbstractTileEntityColonyBuilding;
import com.minecolonies.core.colony.buildings.AbstractBuildingGuards;
import com.minecolonies.core.colony.jobs.AbstractJobGuard;
import com.minecolonies.core.entity.ai.workers.guard.AbstractEntityAIGuard;
import com.minecolonies.core.entity.citizen.citizenhandlers.CitizenHappinessHandler;
import fun.dungeon.debauchery.arskingdom.ArsKingdom;
import fun.dungeon.debauchery.arskingdom.battlemage.BattlemageCaster;
import fun.dungeon.debauchery.arskingdom.battlemage.MageSchool;
import fun.dungeon.debauchery.arskingdom.battlemage.SchoolSpells;
import fun.dungeon.debauchery.arskingdom.job.JobBattlemage;
import fun.dungeon.debauchery.arskingdom.registry.AKBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.phys.EntityHitResult;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Battlemages are MineColonies soldiers: guards by every class check, and their spells count as a guard's attacks. */
@GameTestHolder(ArsKingdom.MODID)
@PrefixGameTestTemplate(false)
public final class BattlemageSoldierTests {
    private static final String EMPTY = "gametest/empty";

    private BattlemageSoldierTests() {
    }

    /** Guard job, guard AI and guard building for every school; counted as guards by the colony's security happiness. */
    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void battlemagesAreGuards(GameTestHelper helper) {
        withBattlemages(helper, "ak_guards_test", (colony, mage) -> {
            var job = (JobBattlemage<?>) mage.getJob();
            helper.assertTrue(job instanceof AbstractJobGuard<?> && job.isGuard(), job + ": a guard job");
            helper.assertTrue(job.getWorkerAI() instanceof AbstractEntityAIGuard<?, ?>, job + ": the guard AI");
            IBuilding tower = mage.getWorkBuilding();
            helper.assertTrue(tower instanceof AbstractBuildingGuards && tower instanceof IGuardBuilding, tower + ": a guard building");
            var settings = (AbstractBuildingGuards) tower;
            helper.assertTrue(settings.getTask() != null && settings.getGuardPos(mage.getEntity().orElseThrow()) != null, tower + ": guard task and position");
        });
        helper.succeed();
    }

    /**
     * Every school's spell can kill a raider, and the kill is the battlemage's. Ars makes a non-player's Harm a fake
     * player's, which raiders shrug off as environmental damage (throttled, never below 20-60% health).
     */
    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void spellsKillRaiders(GameTestHelper helper) {
        var level = helper.getLevel();
        withBattlemages(helper, "ak_raider_test", (colony, mage) -> {
            AbstractEntityCitizen citizen = mage.getEntity().orElseThrow();
            JobBattlemage<?> job = (JobBattlemage<?>) mage.getJob();
            AbstractEntityMinecoloniesRaider raider = ModEntities.BARBARIAN.create(level);
            raider.setPos(citizen.position().add(1, 0, 0));
            raider.setColony(colony);
            raider.setNoAi(true);
            raider.setInvulnerable(false);                  // raiders spawn invulnerable until their raid starts
            level.addFreshEntity(raider);
            var spell = SchoolSpells.get(job.getSchool(), 1);
            for (int i = 0; i < 60 && raider.isAlive(); i++) {
                raider.invulnerableTime = 0;
                SpellContext context = new SpellContext(level, spell, citizen, new BattlemageCaster(citizen, job), citizen.getMainHandItem());
                new SpellResolver(context).withSilent(true).onResolveEffect(level, new EntityHitResult(raider));
            }
            var last = raider.getLastDamageSource();
            String what = job.getSchool().id() + ": " + raider.getHealth() + "/" + raider.getMaxHealth() + " health, last hit by "
                    + (last == null ? null : last.getEntity());
            boolean dead = !raider.isAlive();
            raider.discard();
            helper.assertTrue(dead, "the raider survived 60 hits, " + what);
            helper.assertTrue(last != null && last.getEntity() == citizen, "the hit should be the battlemage's, " + what);
        });
        helper.succeed();
    }

    /**
     * A friendly player hurt by a mob is no target (MineColonies' Druid rule, copied once, made battlemages lock onto colony members:
     * each cast renewed the player's "hurt by a mob" time); a raider is, and a battlemage never attacks a friend.
     */
    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void friendsAreNoTargets(GameTestHelper helper) {
        var level = helper.getLevel();
        withBattlemages(helper, "ak_friends_test", (colony, mage) -> {
            AbstractEntityCitizen citizen = mage.getEntity().orElseThrow();
            var owner = FakePlayerFactory.getMinecraft(level);
            var zombie = net.minecraft.world.entity.EntityType.ZOMBIE.create(level);
            owner.setLastHurtByMob(zombie);
            owner.tickCount = owner.getLastHurtByMobTimestamp() + 20;
            helper.assertTrue(!BattlemageCombatAI.isEnemy(citizen, owner), "a colony member hurt by a mob must not be a target");
            helper.assertTrue(BattlemageSpellGuard.isFriendly(citizen, owner), "the colony's owner is a friend");
            AbstractEntityMinecoloniesRaider raider = ModEntities.BARBARIAN.create(level);
            raider.setColony(colony);
            helper.assertTrue(BattlemageCombatAI.isEnemy(citizen, raider), "a raider must be a target");
        });
        helper.succeed();
    }

    private interface Check {
        void run(IColony colony, ICitizenData mage);
    }

    /** A throwaway colony with one tower and one spawned battlemage per school. */
    private static void withBattlemages(GameTestHelper helper, String name, Check check) {
        var level = helper.getLevel();
        IColony colony = IColonyManager.getInstance().createColony(level, helper.absolutePos(new BlockPos(1, 1, 1)),
                FakePlayerFactory.getMinecraft(level), name, "Ars Kingdom (Archwood Collective)");
        helper.assertTrue(colony != null, "colony not created");
        try {
            double before = CitizenHappinessHandler.getGuardFactor(colony);
            int x = 1;
            for (MageSchool school : MageSchool.values()) {
                BlockPos rel = new BlockPos(x, 1, 1);
                x += 2;
                helper.setBlock(rel, AKBlocks.MAGE_TOWERS.get(school).get());
                AbstractTileEntityColonyBuilding be = (AbstractTileEntityColonyBuilding) level.getBlockEntity(helper.absolutePos(rel));
                be.setColony(colony);
                IBuilding tower = colony.getServerBuildingManager().addNewBuilding(be, level);
                tower.setBuildingLevel(1);
                ICitizenData mage = (ICitizenData) colony.getCitizenManager().createAndRegisterCivilianData();
                mage.setIsChild(false);
                helper.assertTrue(tower.getFirstModuleOccurance(IAssignsJob.class).assignCitizen(mage), school + ": hire refused");
                colony.getCitizenManager().spawnOrCreateCitizen(mage, level, helper.absolutePos(new BlockPos(x - 2, 1, 3)));
                helper.assertTrue(mage.getEntity().isPresent(), school + ": battlemage not spawned");
                check.run(colony, mage);
            }
            helper.assertTrue(CitizenHappinessHandler.getGuardFactor(colony) > before, "battlemages count towards security");
        } finally {
            IColonyManager.getInstance().deleteColonyByWorld(colony.getID(), false, level);
        }
    }
}
