package fun.dungeon.debauchery.arskingdom.building.modules;

import com.minecolonies.api.colony.jobs.registry.JobEntry;
import com.minecolonies.core.colony.buildings.modules.AbstractCraftingBuildingModule;

/** The Artificer's recipes: custom recipes only, keyed {@code artificer_custom}, imported from Ars's apparatus recipes. */
public class ArtificerCraftingModule extends AbstractCraftingBuildingModule.Custom {
    public ArtificerCraftingModule(JobEntry job) {
        super(job);
    }
}
