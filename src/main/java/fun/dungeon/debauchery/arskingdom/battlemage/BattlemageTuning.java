package fun.dungeon.debauchery.arskingdom.battlemage;

import fun.dungeon.debauchery.arskingdom.config.AKConfig;

/** The battlemage's tunable numbers (server config {@code [battlemage]}), with the defaults before the config loads. */
public final class BattlemageTuning {
    private BattlemageTuning() {
    }

    private static boolean loaded() {
        return AKConfig.SPEC.isLoaded();
    }

    public static int attackDelay() {
        return loaded() ? AKConfig.BATTLEMAGE_ATTACK_DELAY.get() : 40;
    }

    public static int bonusAmplify() {
        return loaded() ? AKConfig.BATTLEMAGE_BONUS_AMPLIFY.get() : 1;
    }

    public static double manaCostMultiplier() {
        return loaded() ? AKConfig.BATTLEMAGE_MANA_COST_MULTIPLIER.get() : 0.5;
    }

    public static double healBelow() {
        return loaded() ? AKConfig.BATTLEMAGE_HEAL_BELOW.get() : 0.5;
    }

    public static int kiteDistance() {
        return loaded() ? AKConfig.BATTLEMAGE_KITE_DISTANCE.get() : 6;
    }

    public static double resumeMana() {
        return loaded() ? AKConfig.BATTLEMAGE_RESUME_MANA.get() : 0.5;
    }

    /** What a spell of Ars cost {@code arsCost} costs a battlemage. */
    public static int manaCost(int arsCost) {
        return (int) Math.ceil(arsCost * manaCostMultiplier());
    }

    /** Ticks between casts: the base delay, shortened by Focus (1 tick per 2 levels), never below half. */
    public static int attackDelay(int focus) {
        int base = attackDelay();
        return Math.max(base / 2, base - Math.max(0, focus) / 2);
    }

    /** Extra max health: the full primary (Mana) skill plus the Knight's flat bonus. */
    public static double bonusHealth(int primarySkill) {
        return Math.max(0, primarySkill) + 15.0;
    }
}
