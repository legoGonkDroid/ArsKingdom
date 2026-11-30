package fun.dungeon.debauchery.arskingdom.ai;

import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.core.colony.buildings.AbstractBuilding;
import com.minecolonies.api.colony.buildings.modules.IAssignsJob;
import com.minecolonies.api.colony.buildings.modules.ICraftingBuildingModule;
import com.minecolonies.api.colony.requestsystem.request.IRequest;
import com.minecolonies.api.colony.requestsystem.requestable.crafting.PublicCrafting;
import com.minecolonies.api.crafting.IRecipeStorage;
import com.minecolonies.api.crafting.ItemStorage;
import com.minecolonies.api.util.InventoryUtils;
import com.minecolonies.api.util.ItemStackUtils;
import fun.dungeon.debauchery.arskingdom.building.MachineClaims;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.item.ItemStack;

/** Several workers sharing one hall's ingredients. */
final class HallCoworkers {
    /** How long an order waits for a coworker's ingredients: 60 tries, 5 s apart. After that MineColonies decides. */
    static final int MAX_WAITS = 60;

    private HallCoworkers() {
    }

    /**
     * Whether an ingredient of the order is missing from the hut and this worker while a coworker may have it (in its
     * inventory, or on the machine it is using). MineColonies would fail the order; waiting lets the coworker finish and
     * put the catalysts back.
     */
    static boolean coworkerHasIngredients(AbstractBuilding building, MachineClaims claims, ICitizenData self,
                                          IRequest<? extends PublicCrafting> task) {
        if (task == null) {
            return false;
        }
        List<ICitizenData> coworkers = new ArrayList<>();
        for (IAssignsJob module : building.getModulesByType(IAssignsJob.class)) {
            module.getAssignedCitizen().stream().filter(c -> c.getId() != self.getId()).forEach(coworkers::add);
        }
        if (coworkers.isEmpty()) {
            return false;
        }
        ICraftingBuildingModule module = building.getCraftingModuleForRecipe(task.getRequest().getRecipeID());
        IRecipeStorage recipe = module == null ? null
                : module.getFirstRecipe(s -> ItemStackUtils.compareItemStacksIgnoreStackSize(s, task.getRequest().getStack()));
        if (recipe == null) {
            return false;
        }
        for (ItemStorage input : recipe.getCleanedInput()) {
            ItemStack wanted = input.getItemStack();
            int have = InventoryUtils.getCountFromBuilding(building, s -> same(s, wanted)) + count(self, wanted);
            if (have < input.getAmount()
                    && (claims.othersBusy(self.getId()) || coworkers.stream().anyMatch(c -> count(c, wanted) > 0))) {
                return true;
            }
        }
        return false;
    }

    private static boolean same(ItemStack a, ItemStack b) {
        return ItemStackUtils.compareItemStacksIgnoreStackSize(a, b, false, true);
    }

    private static int count(ICitizenData citizen, ItemStack wanted) {
        return InventoryUtils.getItemCountInItemHandler(citizen.getInventory(), s -> same(s, wanted));
    }
}
