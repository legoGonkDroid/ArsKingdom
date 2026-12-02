package fun.dungeon.debauchery.arskingdom.colony;

import com.minecolonies.api.colony.IColony;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/**
 * Identifies a colony for in-memory maps. MineColonies numbers colonies per dimension (each starts at 1), so a bare
 * {@link IColony#getID()} is shared by an Overworld colony and a Nether or End one.
 */
public record ColonyKey(ResourceKey<Level> dimension, int id) {
    public static ColonyKey of(IColony colony) {
        return new ColonyKey(colony.getDimension(), colony.getID());
    }
}
