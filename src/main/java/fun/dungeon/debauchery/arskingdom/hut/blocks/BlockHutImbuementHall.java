package fun.dungeon.debauchery.arskingdom.hut.blocks;

import com.minecolonies.api.colony.buildings.registry.BuildingEntry;
import fun.dungeon.debauchery.arskingdom.hut.AKBlockHut;
import fun.dungeon.debauchery.arskingdom.registry.AKBuildings;

/** Imbuement Hall hut. */
public class BlockHutImbuementHall extends AKBlockHut<BlockHutImbuementHall> {
    public static final String HUT_NAME = "blockhutimbuementhall";

    @Override
    public String getHutName() {
        return HUT_NAME;
    }

    @Override
    public BuildingEntry getBuildingEntry() {
        return AKBuildings.IMBUEMENT_HALL.get();
    }
}
