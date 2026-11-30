package fun.dungeon.debauchery.arskingdom.building.modules;

import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.buildings.modules.AbstractBuildingModule;
import com.minecolonies.api.entity.citizen.Skill;
import com.minecolonies.core.colony.buildings.modules.WorkerBuildingModule;
import fun.dungeon.debauchery.arskingdom.building.SourceKeeping;
import fun.dungeon.debauchery.arskingdom.research.ArcanaResearch;
import fun.dungeon.debauchery.arskingdom.source.ColonySourceStore;
import fun.dungeon.debauchery.arskingdom.source.SourceDraw;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.NotNull;

/**
 * The Sanctum's source tab (M3a): the colony store's amount and capacity, what the keeper makes from a coal and from a
 * source berry pie at the current level, skill and research, the draw queue's length, and whether there's a Heart.
 * Computed fresh each time the building's view is sent (the store marks the Sanctum dirty when it changes).
 */
public class SourceStoreModule extends AbstractBuildingModule {
    @Override
    public void serializeToView(@NotNull RegistryFriendlyByteBuf buf) {
        IColony colony = getBuilding().getColony();
        int level = ColonySourceStore.sanctumLevel(colony);
        int mana = 0;
        WorkerBuildingModule work = getBuilding().getFirstModuleOccurance(WorkerBuildingModule.class);
        if (work != null && !work.getAssignedCitizen().isEmpty()) {
            ICitizenData keeper = work.getAssignedCitizen().get(0);
            mana = keeper.getCitizenSkillHandler().getLevel(Skill.Mana);
        }
        double research = ArcanaResearch.strength(colony, ArcanaResearch.SANCTUM_EFFICIENCY);
        ItemStack pie = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("ars_nouveau", "source_berry_pie")));
        buf.writeVarInt(ColonySourceStore.amount(colony));
        buf.writeVarInt(ColonySourceStore.capacity(colony));
        buf.writeVarInt(SourceKeeping.sourceFor(new ItemStack(Items.COAL), level, mana, research));
        buf.writeVarInt(SourceKeeping.sourceFor(pie, level, mana, research));
        buf.writeVarInt(SourceDraw.queueLength(colony));
        buf.writeBoolean(ColonySourceStore.hasHeart(colony));
    }
}
