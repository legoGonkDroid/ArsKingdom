package fun.dungeon.debauchery.arskingdom.building;

import com.minecolonies.api.colony.IColony;
import com.minecolonies.core.colony.buildings.AbstractBuilding;
import fun.dungeon.debauchery.arskingdom.apparatus.ApparatusMachine;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Tuple;

/**
 * Artificer's Hall: its Artificer runs the real Ars Enchanting Apparatuses (on Arcane Cores) inside the hall, found by
 * scanning the hall's bounds.
 */
public class BuildingArtificerHall extends AbstractBuilding {
    /** Blueprint base name: {@code artificerhall1.blueprint}. */
    public static final String SCHEMATIC = "artificerhall";
    /** Level N has N machines, and N workers (one per machine). */
    public static final int BLUEPRINT_LEVELS = 3;

    private final MachineClaims claims = MachineClaims.of(this);

    public BuildingArtificerHall(IColony colony, BlockPos pos) {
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

    /** Enchanting Apparatuses inside the hall, nearest the hut first. */
    public List<BlockPos> apparatuses() {
        if (!(getColony().getWorld() instanceof ServerLevel level)) {
            return List.of();
        }
        Tuple<BlockPos, BlockPos> corners = getCorners();
        return ApparatusMachine.apparatuses(level, corners.getA(), corners.getB(), getPosition());
    }

    /** Which worker is using which machine. */
    public MachineClaims claims() {
        return claims;
    }
}
