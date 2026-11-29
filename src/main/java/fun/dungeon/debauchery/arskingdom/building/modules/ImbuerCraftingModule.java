package fun.dungeon.debauchery.arskingdom.building.modules;

import com.minecolonies.api.colony.jobs.registry.JobEntry;
import com.minecolonies.core.colony.buildings.modules.AbstractCraftingBuildingModule;

/** The Imbuer's recipes: custom recipes only, keyed {@code imbuer_custom}, imported from Ars's imbuement recipes. */
public class ImbuerCraftingModule extends AbstractCraftingBuildingModule.Custom {
    public ImbuerCraftingModule(JobEntry job) {
        super(job);
    }
}
