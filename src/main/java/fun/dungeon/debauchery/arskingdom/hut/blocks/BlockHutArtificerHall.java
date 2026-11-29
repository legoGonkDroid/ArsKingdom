package fun.dungeon.debauchery.arskingdom.hut.blocks;

import com.minecolonies.api.colony.buildings.registry.BuildingEntry;
import fun.dungeon.debauchery.arskingdom.hut.AKBlockHut;
import fun.dungeon.debauchery.arskingdom.registry.AKBuildings;

/** Artificer's Hall hut. */
public class BlockHutArtificerHall extends AKBlockHut<BlockHutArtificerHall> {
    public static final String HUT_NAME = "blockhutartificerhall";

    @Override
    public String getHutName() {
        return HUT_NAME;
    }

    @Override
    public BuildingEntry getBuildingEntry() {
        return AKBuildings.ARTIFICER_HALL.get();
    }
}
