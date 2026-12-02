package fun.dungeon.debauchery.arskingdom.source;

import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.buildings.IBuilding;
import fun.dungeon.debauchery.arskingdom.building.BuildingSourceSanctum;
import fun.dungeon.debauchery.arskingdom.config.AKConfig;
import fun.dungeon.debauchery.arskingdom.data.ArsKingdomSavedData;
import fun.dungeon.debauchery.arskingdom.research.ArcanaResearch;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.jetbrains.annotations.Nullable;

/**
 * The colony source store (M3a): one source value per colony, held by its Heart of the Kingdom. The value lives in
 * {@link ArsKingdomSavedData} (in the colony's dimension), not in the Heart's block entity, so huts can draw from it
 * while the Heart's chunk is unloaded. Server side only.
 *
 * <p>Capacity is computed, never stored: {@code (base(level) + citizens x perCitizen(level)) x (1 + Sanctum Capacity)}.
 * A lower capacity never deletes source; the store just takes no more until it drops below.
 */
public final class ColonySourceStore {
    private ColonySourceStore() {
    }

    private static @Nullable ArsKingdomSavedData data(IColony colony) {
        return colony != null && colony.getWorld() instanceof ServerLevel level ? ArsKingdomSavedData.get(level) : null;
    }

    public static int amount(IColony colony) {
        ArsKingdomSavedData data = data(colony);
        return data == null ? 0 : data.colonySource(colony.getID());
    }

    /** The colony's built Source Sanctum level (0 without one). */
    public static int sanctumLevel(IColony colony) {
        int level = 0;
        for (IBuilding b : colony.getServerBuildingManager().getBuildings().values()) {
            if (b instanceof BuildingSourceSanctum) {
                level = Math.max(level, b.getBuildingLevel());
            }
        }
        return level;
    }

    private static <T> T byLevel(List<? extends T> table, int level) {
        return table.get(Math.max(0, Math.min(table.size() - 1, level)));
    }

    /** {@code (base + citizens x perCitizen) x (1 + capacity research)}, capped at {@code Integer.MAX_VALUE}. */
    public static int capacity(int sanctumLevel, int citizens, double researchBonus) {
        long base = byLevel(AKConfig.SANCTUM_BASE_CAPACITY.get(), sanctumLevel).longValue();
        long perCitizen = byLevel(AKConfig.SANCTUM_CAPACITY_PER_CITIZEN.get(), sanctumLevel).longValue();
        double total = (base + Math.max(0, citizens) * perCitizen) * (1.0 + Math.max(0, researchBonus));
        return (int) Math.min(Integer.MAX_VALUE, Math.round(total));
    }

    public static int capacity(IColony colony) {
        return capacity(sanctumLevel(colony), colony.getCitizenManager().getCurrentCitizenCount(),
                ArcanaResearch.strength(colony, ArcanaResearch.SANCTUM_CAPACITY));
    }

    /** The keeper's generation multiplier for a Sanctum level. */
    public static double generationMultiplier(int sanctumLevel) {
        return byLevel(AKConfig.SANCTUM_GENERATION_MULTIPLIER.get(), sanctumLevel);
    }

    // ---- source held by orb charges that haven't fired ---------------------------------------------------------------------

    /** Source taken out by orb charges that haven't fired: it still counts towards capacity, so a refund always fits. */
    public static int reserved(IColony colony) {
        ArsKingdomSavedData data = data(colony);
        return data == null ? 0 : data.colonyReserved(colony.getID());
    }

    /** How much more the store takes. */
    public static int room(IColony colony) {
        return (int) Math.max(0, (long) capacity(colony) - amount(colony) - reserved(colony));
    }

    /** Moves exactly {@code amount} from the store into the reserve, or nothing if the store holds less. */
    public static boolean reserve(IColony colony, int amount) {
        ArsKingdomSavedData data = data(colony);
        if (data == null || amount <= 0 || (long) data.colonyReserved(colony.getID()) + amount > Integer.MAX_VALUE || !tryTake(colony, amount)) {
            return false;
        }
        data.setColonyReserved(colony.getID(), data.colonyReserved(colony.getID()) + amount);
        return true;
    }

    /** Moves reserved source back into the store, over capacity if need be (capacity may have dropped meanwhile). */
    public static void refund(IColony colony, int amount) {
        ArsKingdomSavedData data = data(colony);
        int back = data == null ? 0 : Math.min(data.colonyReserved(colony.getID()), amount);
        if (back > 0) {
            data.setColonyReserved(colony.getID(), data.colonyReserved(colony.getID()) - back);
            data.setColonySource(colony.getID(), (int) Math.min(Integer.MAX_VALUE, (long) data.colonySource(colony.getID()) + back));
            HeartSync.changed(colony);
        }
    }

    /** Reserved source is spent for good. */
    public static void consume(IColony colony, int amount) {
        ArsKingdomSavedData data = data(colony);
        if (data != null && amount > 0) {
            data.setColonyReserved(colony.getID(), data.colonyReserved(colony.getID()) - amount);
        }
    }

    /** Adds up to {@code amount} (never past capacity); returns how much went in. */
    public static int add(IColony colony, int amount) {
        ArsKingdomSavedData data = data(colony);
        if (data == null || amount <= 0) {
            return 0;
        }
        int now = data.colonySource(colony.getID());
        int added = Math.min(room(colony), amount);
        if (added > 0) {
            data.setColonySource(colony.getID(), now + added);
            HeartSync.changed(colony);
        }
        return added;
    }

    /** Takes exactly {@code amount}, or nothing if the store holds less. */
    public static boolean tryTake(IColony colony, int amount) {
        ArsKingdomSavedData data = data(colony);
        if (data == null || amount < 0) {
            return false;
        }
        int now = data.colonySource(colony.getID());
        if (now < amount) {
            return false;
        }
        if (amount > 0) {
            data.setColonySource(colony.getID(), now - amount);
            HeartSync.changed(colony);
        }
        return true;
    }

    /** Takes as much as it can, up to {@code amount}; returns how much it took (battlemage refills: no queue). */
    public static int takeUpTo(IColony colony, int amount) {
        int take = Math.min(amount(colony), Math.max(0, amount));
        return tryTake(colony, take) ? take : 0;
    }

    /** Sets the amount directly (a bound Heart's storage; clamped to 0..capacity unless lowering). */
    public static void set(IColony colony, int amount) {
        ArsKingdomSavedData data = data(colony);
        if (data != null) {
            data.setColonySource(colony.getID(), Math.max(0, amount));
            HeartSync.changed(colony);
        }
    }

    public static @Nullable BlockPos heart(IColony colony) {
        ArsKingdomSavedData data = data(colony);
        return data == null ? null : data.heartPos(colony.getID());
    }

    public static boolean hasHeart(IColony colony) {
        return heart(colony) != null;
    }

    public static void setHeart(IColony colony, @Nullable BlockPos pos) {
        ArsKingdomSavedData data = data(colony);
        if (data != null) {
            data.setHeartPos(colony.getID(), pos == null ? null : pos.immutable());
        }
    }
}
