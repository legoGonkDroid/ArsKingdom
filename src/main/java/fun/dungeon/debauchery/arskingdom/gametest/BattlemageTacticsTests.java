package fun.dungeon.debauchery.arskingdom.gametest;

import com.hollingsworth.arsnouveau.api.spell.Spell;
import com.hollingsworth.arsnouveau.api.spell.SpellContext;
import com.hollingsworth.arsnouveau.api.spell.SpellResolver;
import com.hollingsworth.arsnouveau.common.spell.augment.AugmentAmplify;
import com.hollingsworth.arsnouveau.common.spell.effect.EffectHeal;
import com.hollingsworth.arsnouveau.common.spell.method.MethodSelf;
import fun.dungeon.debauchery.arskingdom.ArsKingdom;
import fun.dungeon.debauchery.arskingdom.ai.BattlemageCombatAI;
import fun.dungeon.debauchery.arskingdom.ai.BattlemageCombatAI.Action;
import fun.dungeon.debauchery.arskingdom.battlemage.BattlemageCaster;
import fun.dungeon.debauchery.arskingdom.battlemage.BattlemageTuning;
import fun.dungeon.debauchery.arskingdom.battlemage.MageSchool;
import fun.dungeon.debauchery.arskingdom.battlemage.SchoolSpells;
import fun.dungeon.debauchery.arskingdom.job.JobBattlemageRed;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Stronger battlemages: turn choice, self-heal, bonus damage, cheaper mana, faster casts and more health. */
@GameTestHolder(ArsKingdom.MODID)
@PrefixGameTestTemplate(false)
public final class BattlemageTacticsTests {
    private static final String EMPTY = "gametest/empty";

    private BattlemageTacticsTests() {
    }

    /** Heal when hurt and it can pay; otherwise attack if it can pay; otherwise fall back to the tower. */
    @GameTest(template = EMPTY)
    public static void turnChoice(GameTestHelper helper) {
        helper.assertTrue(BattlemageCombatAI.chooseAction(10, 40, 200, 30, 50, 0.5) == Action.HEAL, "hurt with mana: heal");
        helper.assertTrue(BattlemageCombatAI.chooseAction(10, 40, 40, 30, 50, 0.5) == Action.ATTACK, "hurt, can't afford the heal: attack");
        helper.assertTrue(BattlemageCombatAI.chooseAction(30, 40, 200, 30, 50, 0.5) == Action.ATTACK, "healthy: attack");
        helper.assertTrue(BattlemageCombatAI.chooseAction(30, 40, 20, 30, 50, 0.5) == Action.RETREAT, "out of mana: retreat");
        helper.assertTrue(BattlemageCombatAI.chooseAction(10, 40, 20, 30, 50, 0.5) == Action.RETREAT, "hurt and out of mana: retreat");
        helper.assertTrue(BattlemageCombatAI.chooseAction(1, 40, 200, 30, 50, 0.0) == Action.ATTACK, "heal_below 0: never heals");
        helper.succeed();
    }

    /** Defaults: one bonus Amplify on every attack, half mana cost, 40-tick casts down to 20, Knight-style health. */
    @GameTest(template = EMPTY)
    public static void tuningDefaults(GameTestHelper helper) {
        helper.assertTrue(BattlemageTuning.bonusAmplify() == 1, "bonus amplify 1");
        for (MageSchool school : MageSchool.values()) {
            for (int tier = 1; tier <= SchoolSpells.MAX_TIER; tier++) {
                Spell spell = SchoolSpells.get(school, tier);
                String what = school.id() + " tier " + tier;
                helper.assertTrue(spell.getInstanceCount(AugmentAmplify.INSTANCE) >= 1, what + ": at least one Amplify");
                helper.assertTrue(SchoolSpells.attackCost(school, tier) == (int) Math.ceil(spell.getCost() * 0.5),
                        what + ": costs half the Ars cost (" + SchoolSpells.attackCost(school, tier) + " of " + spell.getCost() + ")");
            }
        }
        helper.assertTrue(BattlemageTuning.attackDelay(0) == 40, "no Focus: 40 ticks");
        helper.assertTrue(BattlemageTuning.attackDelay(20) == 30, "Focus 20: 30 ticks");
        helper.assertTrue(BattlemageTuning.attackDelay(99) == 20, "never below half: 20 ticks");
        helper.assertTrue(BattlemageTuning.bonusHealth(10) == 25.0, "Mana 10: +25 health");
        helper.succeed();
    }

    /** The heal spell is Self + Heal (+ Amplify per tier above 1), and casting it heals the caster and spends its mana. */
    @GameTest(template = EMPTY, timeoutTicks = 100)
    public static void selfHealWorks(GameTestHelper helper) {
        for (int tier = 1; tier <= SchoolSpells.MAX_TIER; tier++) {
            Spell heal = SchoolSpells.heal(tier);
            helper.assertTrue(!heal.isEmpty() && heal.get(0) == MethodSelf.INSTANCE && heal.getInstanceCount(EffectHeal.INSTANCE) == 1,
                    "tier " + tier + ": Self + Heal");
            helper.assertTrue(heal.getInstanceCount(AugmentAmplify.INSTANCE) == tier - 1, "tier " + tier + ": amplify per tier above 1");
        }
        Pig caster = helper.spawn(EntityType.PIG, new BlockPos(2, 2, 2));
        caster.setNoAi(true);
        caster.setHealth(2.0f);
        JobBattlemageRed job = new JobBattlemageRed(null);
        job.setStoredMana(500);
        Spell heal = SchoolSpells.heal(2);
        SpellContext context = new SpellContext(caster.level(), heal, caster, new BattlemageCaster(caster, job), ItemStack.EMPTY);
        boolean cast = new SpellResolver(context).withSilent(true).onCast(ItemStack.EMPTY, caster.level());
        helper.assertTrue(cast, "the heal casts");
        helper.assertTrue(caster.getHealth() > 2.0f, "the caster was healed: " + caster.getHealth());
        helper.assertTrue(job.getStoredMana() == 500 - SchoolSpells.healCost(2),
                "spent the battlemage's (halved) cost: " + (500 - job.getStoredMana()) + " vs " + SchoolSpells.healCost(2));
        helper.succeed();
    }
}
