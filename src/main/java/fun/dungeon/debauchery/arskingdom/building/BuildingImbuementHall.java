package fun.dungeon.debauchery.arskingdom.building;

import com.minecolonies.api.colony.IColony;
import com.minecolonies.core.colony.buildings.AbstractBuilding;
import fun.dungeon.debauchery.arskingdom.imbuement.ImbuementMachine;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Tuple;

/**
 * Imbuement Hall: its Imbuer runs the real Ars Imbuement Chambers inside the hall. The chambers are found by scanning
 * the hall's bounds (so chambers a player adds count too), not from a saved list.
 */
public class BuildingImbuementHall extends AbstractBuilding {
    /** Blueprint base name: {@code imbuementhall1.blueprint}. */
    public static final String SCHEMATIC = "imbuementhall";
    /** Level N has N machines, and N workers (one per machine). */
    public static final int BLUEPRINT_LEVELS = 3;

    private final MachineClaims claims = MachineClaims.of(this);

    public BuildingImbuementHall(IColony colony, BlockPos pos) {
        super(colony, pos);
    }

    @Override
    public String getSchematicName() {
        return SCHEMATIC;
    }

    @Override
    public int getMaxBuildingLevel() {
        return BLUEPRINT_LEVELS;
    }

    /** Imbuement Chambers inside the hall, nearest the hut first. */
    public List<BlockPos> chambers() {
        if (!(getColony().getWorld() instanceof ServerLevel level)) {
            return List.of();
        }
        Tuple<BlockPos, BlockPos> corners = getCorners();
        return ImbuementMachine.chambers(level, corners.getA(), corners.getB(), getPosition());
    }

    /** Which worker is using which machine. */
    public MachineClaims claims() {
        return claims;
    }
}
