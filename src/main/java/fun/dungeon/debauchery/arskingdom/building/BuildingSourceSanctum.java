package fun.dungeon.debauchery.arskingdom.building;

import com.minecolonies.api.colony.IColony;
import com.minecolonies.core.colony.buildings.AbstractBuilding;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Tuple;

/**
 * Source Sanctum: home of the colony's Heart of the Kingdom and its source keeper (M3a), and the Ars Kingdom rules tab
 * ({@link fun.dungeon.debauchery.arskingdom.building.modules.RulesSettingsModule}). Its level (1-5) sets the Heart's
 * capacity and the keeper's generation multiplier.
 */
public class BuildingSourceSanctum extends AbstractBuilding {
    /** Blueprint base name: {@code sourcesanctum1.blueprint}, ... */
    public static final String SCHEMATIC = "sourcesanctum";
    /** The Sanctum's design goes to level 5 (M3a); the capacity and generation tables are indexed by it. */
    public static final int MAX_LEVEL = 5;
    /** Levels with a blueprint; upgrades stop here. */
    public static final int BLUEPRINT_LEVELS = 5;

    /** Fuel and food the keeper keeps in hand rather than dumping back into storage. */
    private static final int KEEP_FUEL = 64;

    public BuildingSourceSanctum(IColony colony, BlockPos pos) {
        super(colony, pos);
        keepX.put(SourceKeeping::isBurnable, new Tuple<>(KEEP_FUEL, false));
    }

    @Override
    public String getSchematicName() {
        return SCHEMATIC;
    }

    @Override
    public int getMaxBuildingLevel() {
        return Math.min(MAX_LEVEL, BLUEPRINT_LEVELS);
    }
}
