package fun.dungeon.debauchery.arskingdom.research;

import com.hollingsworth.arsnouveau.api.event.ManaRegenCalcEvent;
import com.hollingsworth.arsnouveau.api.event.MaxManaCalcEvent;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.IColonyManager;
import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import fun.dungeon.debauchery.arskingdom.colony.ColonyLookup;
import fun.dungeon.debauchery.arskingdom.colony.dye.ColonyDyeSweeps;
import fun.dungeon.debauchery.arskingdom.job.JobBattlemage;
import it.unimi.dsi.fastutil.ints.Int2BooleanOpenHashMap;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * The research effects that act through events:
 * <ul>
 *   <li><b>Colony mana</b> (Mana Flow / Mana Well): a colony member standing inside their own colony gets more Ars mana
 *   regen and max mana. Server side only, where colonies are available; Ars syncs the result to the client.</li>
 *   <li><b>Battlemage Damage</b>: damage dealt by a battlemage (its spells, or the fallback bolt) is scaled up.</li>
 *   <li><b>Colony Heraldry</b>: MineColonies has no "research finished" event, so every 5 s each colony's Heraldry state
 *   is compared with the last one seen, and a change re-sweeps the colony so its decor gets (or loses) the color.</li>
 * </ul>
 * Battlemage Mana is applied where battlemage mana is computed ({@code BattlemageUpkeep}).
 */
public final class ResearchEffects {
    private static final int HERALDRY_POLL_TICKS = 100;
    private static final Int2BooleanOpenHashMap HERALDRY_SEEN = new Int2BooleanOpenHashMap();

    private ResearchEffects() {
    }

    /** The colony whose member {@code player} is and inside which they stand, or null. */
    public static IColony ownColonyAt(Player player) {
        if (player.level().isClientSide()) {
            return null;
        }
        IColony colony = ColonyLookup.colony(player.level(), player.blockPosition());
        return colony != null && colony.getPermissions().isColonyMember(player) ? colony : null;
    }

    /** {@code value × (1 + bonus)}: how every percentage research effect applies. */
    public static double scaled(double value, double bonus) {
        return value * (1.0 + Math.max(0, bonus));
    }

    @SubscribeEvent
    public static void onManaRegen(ManaRegenCalcEvent event) {
        if (event.getEntity() instanceof Player player) {
            IColony colony = ownColonyAt(player);
            if (colony != null) {
                event.setRegen(scaled(event.getRegen(), ArcanaResearch.strength(colony, ArcanaResearch.COLONY_MANA_REGEN)));
            }
        }
    }

    @SubscribeEvent
    public static void onMaxMana(MaxManaCalcEvent event) {
        if (event.getEntity() instanceof Player player) {
            IColony colony = ownColonyAt(player);
            if (colony != null) {
                event.setMax((int) Math.round(scaled(event.getMax(), ArcanaResearch.strength(colony, ArcanaResearch.COLONY_MAX_MANA))));
            }
        }
    }

    @SubscribeEvent
    public static void onDamage(LivingIncomingDamageEvent event) {
        if (event.getSource().getEntity() instanceof AbstractEntityCitizen citizen && !citizen.level().isClientSide()
                && citizen.getCitizenData() != null && citizen.getCitizenData().getJob() instanceof JobBattlemage<?>) {
            double bonus = ArcanaResearch.strength(citizen.getCitizenData().getColony(), ArcanaResearch.BATTLEMAGE_DAMAGE);
            if (bonus > 0) {
                event.setAmount((float) scaled(event.getAmount(), bonus));
            }
        }
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % HERALDRY_POLL_TICKS != 0) {
            return;
        }
        for (IColony colony : IColonyManager.getInstance().getAllColonies()) {
            boolean now = ArcanaResearch.heraldry(colony);
            boolean known = HERALDRY_SEEN.containsKey(colony.getID());
            boolean before = HERALDRY_SEEN.put(colony.getID(), now);
            if (known && before != now) {
                ColonyDyeSweeps.rulesChanged(colony);
            }
        }
    }
}
