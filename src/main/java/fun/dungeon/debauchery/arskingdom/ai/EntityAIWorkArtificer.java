package fun.dungeon.debauchery.arskingdom.ai;

import com.hollingsworth.arsnouveau.setup.registry.BlockRegistry;
import com.minecolonies.api.colony.interactionhandling.ChatPriority;
import com.minecolonies.api.colony.requestsystem.request.RequestState;
import com.minecolonies.api.crafting.IRecipeStorage;
import com.minecolonies.api.crafting.ItemStorage;
import com.minecolonies.api.entity.ai.statemachine.AITarget;
import com.minecolonies.api.entity.ai.statemachine.states.IAIState;
import com.minecolonies.api.entity.citizen.VisibleCitizenStatus;
import com.minecolonies.core.colony.interactionhandling.StandardInteraction;
import com.minecolonies.core.entity.ai.workers.crafting.AbstractEntityAICrafting;
import fun.dungeon.debauchery.arskingdom.apparatus.ApparatusMachine;
import fun.dungeon.debauchery.arskingdom.apparatus.ApparatusRecipeImporter;
import fun.dungeon.debauchery.arskingdom.apparatus.ApparatusMachine.LoadResult;
import fun.dungeon.debauchery.arskingdom.source.SourceStatus;
import fun.dungeon.debauchery.arskingdom.building.BuildingArtificerHall;
import fun.dungeon.debauchery.arskingdom.job.JobArtificer;
import fun.dungeon.debauchery.arskingdom.source.CraftingSourceCosts;
import fun.dungeon.debauchery.arskingdom.source.SourceDraw;
import fun.dungeon.debauchery.arskingdom.source.StagingJars;
import fun.dungeon.debauchery.arskingdom.job.JobArtificer.Blocked;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

import static com.minecolonies.api.entity.ai.statemachine.states.AIWorkerState.GET_RECIPE;
import static com.minecolonies.api.entity.ai.statemachine.states.AIWorkerState.INVENTORY_FULL;
import static com.minecolonies.api.entity.ai.statemachine.states.AIWorkerState.QUERY_ITEMS;
import static com.minecolonies.api.entity.ai.statemachine.states.AIWorkerState.START_WORKING;

/**
 * MineColonies' crafter AI, except that apparatus recipes (intermediate: the Enchanting Apparatus) are made on a real
 * apparatus in the hall:
 * <ol>
 *   <li>The normal crafter flow gathers the reagent and the pedestal items into the inventory.</li>
 *   <li>LOAD: walk to a free apparatus, fill its pedestals, then insert the reagent, which starts the craft and takes the
 *       whole source cost from the jars within 10 blocks. If the jars hold too little, it waits by the apparatus with
 *       the items on the pedestals ("not enough source"), checking again every 5 seconds.</li>
 *   <li>WAIT: about 10 seconds while the apparatus crafts.</li>
 *   <li>COLLECT: take the result and what's left on the pedestals (remainders such as buckets), record the delivery.</li>
 * </ol>
 * Interrupted crafts: before an order is started or resumed, anything left on an idle apparatus or its pedestals is
 * collected first (RECOVER), as for the Imbuer. A craft that was already running finishes on its own and is collected
 * the same way afterwards.
 */
public class EntityAIWorkArtificer extends AbstractEntityAICrafting<JobArtificer, BuildingArtificerHall> {
    public static final String NO_APPARATUS_KEY = "com.ars_kingdom.interaction.artificer.noapparatus";
    public static final String PEDESTALS_KEY = "com.ars_kingdom.interaction.artificer.pedestals";
    public static final String SOURCE_KEY = "com.ars_kingdom.interaction.artificer.source";

    private enum ArtificerState implements IAIState {
        ARTIFICE_STAGE, ARTIFICE_LOAD, ARTIFICE_WAIT, ARTIFICE_COLLECT, ARTIFICE_RECOVER;

        @Override
        public boolean isOkayToEat() {
            return false;
        }
    }

    private static final int RETRY_DELAY = 100;

    /** The apparatus the current craft runs on. */
    private BlockPos apparatus;
    /** Whether the hand craft in progress is paid for. */
    private boolean paid;
    /** Tries spent waiting for a coworker to put shared ingredients back. */
    private int coworkerWaits;

    @SuppressWarnings("unchecked")
    public EntityAIWorkArtificer(JobArtificer job) {
        super(job);
        super.registerTargets(
                new AITarget<IAIState>(ArtificerState.ARTIFICE_STAGE, this::stageSource, 20),
                new AITarget<IAIState>(ArtificerState.ARTIFICE_LOAD, this::loadApparatus, 10),
                new AITarget<IAIState>(ArtificerState.ARTIFICE_WAIT, this::waitForApparatus, 20),
                new AITarget<IAIState>(ArtificerState.ARTIFICE_COLLECT, this::collectFromApparatus, 10),
                new AITarget<IAIState>(ArtificerState.ARTIFICE_RECOVER, this::recoverLeftovers, 10));
    }

    /** Takes a machine (claiming it, so coworkers leave it alone), or lets go of the current one with null. */
    private void use(BlockPos pos) {
        apparatus = pos;
        int id = worker.getCitizenData().getId();
        if (pos == null) {
            building.claims().release(id);
        } else {
            building.claims().claim(pos, id);
        }
    }

    private boolean claimedByCoworker(BlockPos pos) {
        return building.claims().heldByOther(pos, worker.getCitizenData().getId());
    }

    @Override
    public Class<BuildingArtificerHall> getExpectedBuildingClass() {
        return BuildingArtificerHall.class;
    }

    private boolean isApparatus(IRecipeStorage storage) {
        return storage != null && storage.getIntermediate() == BlockRegistry.ENCHANTING_APP_BLOCK.get();
    }

    // ---- leftovers from interrupted crafts ---------------------------------------------------------------------

    private BlockPos leftoverApparatus() {
        use(null);                                   // only called between crafts
        ServerLevel level = (ServerLevel) world;
        for (BlockPos pos : building.apparatuses()) {
            if (!claimedByCoworker(pos) && ApparatusMachine.hasLeftovers(level, pos)) {
                return pos;
            }
        }
        return null;
    }

    @Override
    protected IAIState getNextCraftingState() {
        IAIState next = super.getNextCraftingState();
        if (next == GET_RECIPE || next == QUERY_ITEMS) {
            BlockPos leftovers = leftoverApparatus();
            if (leftovers != null) {
                use(leftovers);
                return ArtificerState.ARTIFICE_RECOVER;
            }
        }
        return next;
    }

    @Override
    protected IAIState getRecipe() {
        BlockPos leftovers = leftoverApparatus();
        if (leftovers != null) {
            use(leftovers);
            return ArtificerState.ARTIFICE_RECOVER;
        }
        if (coworkerWaits < HallCoworkers.MAX_WAITS && HallCoworkers.coworkerHasIngredients(building, building.claims(),
                worker.getCitizenData(), job.getCurrentTask())) {
            coworkerWaits++;
            setDelay(RETRY_DELAY);
            return GET_RECIPE;
        }
        coworkerWaits = 0;
        return super.getRecipe();
    }

    private IAIState recoverLeftovers() {
        if (apparatus == null) {
            return START_WORKING;
        }
        if (!walkToWorkPos(apparatus)) {
            return getState();
        }
        boolean all = ApparatusMachine.clear((ServerLevel) world, apparatus, worker.getInventoryCitizen());
        use(null);
        job.setProgress(0);
        return all ? GET_RECIPE : INVENTORY_FULL;
    }

    // ---- the craft -----------------------------------------------------------------------------------------------

    /**
     * Recipes without the apparatus (spellbooks) are crafted by hand, but cost source ({@link CraftingSourceCosts}): it is
     * paid from the Heart through the queue before the first hit, waiting while the queue says so.
     */
    @Override
    protected IAIState craft() {
        if (currentRecipeStorage == null || isApparatus(currentRecipeStorage)) {
            return super.craft();
        }
        if (job.getProgress() == 0 && !paid) {
            int cost = CraftingSourceCosts.cost(currentRecipeStorage.getPrimaryOutput());
            if (cost > 0) {
                SourceDraw.Result draw = SourceDraw.tryDraw(building.getColony(), worker.getCitizenData().getId(), cost);
                SourceDraw.show(worker.getCitizenData(), draw);
                if (!draw.granted()) {
                    setDelay(RETRY_DELAY);
                    return getState();
                }
            }
            paid = true;
            worker.getCitizenData().setVisibleStatus(VisibleCitizenStatus.WORKING);
        }
        int before = job.getProgress();
        IAIState next = super.craft();
        if (before > 0 && job.getProgress() == 0) {
            paid = false;                            // that craft finished; the next one pays again
        }
        return next;
    }

    /** The crafter flow has the items in hand: run the craft on an apparatus instead of making the output directly. */
    @Override
    public IAIState executeCraftingAction(int toolSlot) {
        if (!isApparatus(currentRecipeStorage)) {
            return super.executeCraftingAction(toolSlot);
        }
        worker.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        worker.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        List<BlockPos> all = building.apparatuses();
        if (all.isEmpty()) {
            return blocked(Blocked.NO_APPARATUS, NO_APPARATUS_KEY);
        }
        ServerLevel level = (ServerLevel) world;
        int needed = ApparatusMachine.expand(pedestalItems()).size();
        boolean anyBigEnough = false;
        for (BlockPos pos : all) {
            if (ApparatusMachine.pedestalCount(level, pos) < needed) {
                continue;
            }
            anyBigEnough = true;
            if (!claimedByCoworker(pos) && ApparatusMachine.isFree(level, pos)) {
                use(pos);
                job.setBlocked(Blocked.NONE);
                return ArtificerState.ARTIFICE_STAGE;
            }
        }
        if (!anyBigEnough) {
            return blocked(Blocked.PEDESTALS, PEDESTALS_KEY);
        }
        setDelay(RETRY_DELAY);                       // every suitable apparatus is busy: try again shortly
        job.setProgress(0);
        return GET_RECIPE;
    }

    private IAIState blocked(Blocked reason, String key) {
        job.setBlocked(reason);
        worker.getCitizenData().triggerInteraction(new StandardInteraction(Component.translatable(key), ChatPriority.BLOCKING));
        setDelay(RETRY_DELAY);
        job.setProgress(0);
        return START_WORKING;
    }

    /**
     * Stages the recipe's source (M3a): draws what the jars within 10 blocks of the apparatus don't already hold from the
     * colony's Heart, through the queue, into those jars. The apparatus then takes it all at once when the reagent goes in.
     */
    private IAIState stageSource() {
        if (!isApparatus(currentRecipeStorage) || apparatus == null) {
            return START_WORKING;
        }
        // Walk there first: the hall's apparatuses share their jars, so stage right before loading.
        if (!walkToWorkPos(apparatus)) {
            return getState();
        }
        ServerLevel level = (ServerLevel) world;
        ApparatusRecipeImporter.Parts parts = parts();
        int cost = parts == null ? 0 : parts.sourceCost();
        int needed = Math.min(StagingJars.needed(level, apparatus, StagingJars.APPARATUS_RANGE, cost),
                StagingJars.room(level, apparatus, StagingJars.APPARATUS_RANGE));
        if (needed > 0) {
            SourceDraw.Result draw = SourceDraw.tryDraw(building.getColony(), worker.getCitizenData().getId(), needed);
            SourceDraw.show(worker.getCitizenData(), draw);
            if (!draw.granted()) {
                setDelay(RETRY_DELAY);
                return getState();
            }
            StagingJars.deposit(building.getColony(), level, apparatus, StagingJars.APPARATUS_RANGE, needed);
        }
        return ArtificerState.ARTIFICE_LOAD;
    }

    private IAIState loadApparatus() {
        if (!isApparatus(currentRecipeStorage) || apparatus == null) {
            return START_WORKING;
        }
        if (!walkToWorkPos(apparatus)) {
            return getState();
        }
        LoadResult result = ApparatusMachine.load((ServerLevel) world, apparatus, reagent(), pedestalItems(), worker.getInventoryCitizen());
        switch (result) {
            case LOADED -> {
                job.setBlocked(Blocked.NONE);
                worker.getCitizenData().setVisibleStatus(VisibleCitizenStatus.WORKING);
                return ArtificerState.ARTIFICE_WAIT;
            }
            case NEEDS_SOURCE -> {
                // Items stay on the pedestals; wait here and try again.
                job.setBlocked(Blocked.SOURCE);
                worker.getCitizenData().setVisibleStatus(SourceStatus.NEEDS_SOURCE);
                worker.getCitizenData().triggerInteraction(new StandardInteraction(Component.translatable(SOURCE_KEY), ChatPriority.BLOCKING));
                setDelay(RETRY_DELAY);
                return ArtificerState.ARTIFICE_STAGE;   // a coworker may have used the source staged here
            }
            case BUSY -> {
                use(null);
                job.setProgress(0);
                return GET_RECIPE;
            }
            case NO_APPARATUS -> {
                use(null);
                return START_WORKING;
            }
            case TOO_FEW_PEDESTALS -> {
                use(null);
                return blocked(Blocked.PEDESTALS, PEDESTALS_KEY);
            }
            default -> {
                // Missing items, full inventory, or no matching recipe: drop this attempt, keep the order. Anything left on
                // the pedestals is collected as leftovers before the next attempt.
                use(null);
                job.setProgress(0);
                setDelay(RETRY_DELAY);
                return START_WORKING;
            }
        }
    }

    private IAIState waitForApparatus() {
        if (!isApparatus(currentRecipeStorage) || apparatus == null) {
            return START_WORKING;
        }
        ServerLevel level = (ServerLevel) world;
        if (ApparatusMachine.apparatus(level, apparatus) == null) {
            use(null);                        // the apparatus was broken
            return START_WORKING;
        }
        if (ApparatusMachine.isDone(level, apparatus, currentRecipeStorage.getPrimaryOutput())) {
            return ArtificerState.ARTIFICE_COLLECT;
        }
        if (!ApparatusMachine.isCrafting(level, apparatus)) {
            use(null);                        // the craft stopped (a pedestal item was taken): start over
            job.setProgress(0);
            return START_WORKING;
        }
        return getState();
    }

    private IAIState collectFromApparatus() {
        if (!isApparatus(currentRecipeStorage) || apparatus == null) {
            return START_WORKING;
        }
        if (!walkToWorkPos(apparatus)) {
            return getState();
        }
        ItemStack output = ApparatusMachine.collect((ServerLevel) world, apparatus, currentRecipeStorage.getPrimaryOutput(),
                worker.getInventoryCitizen());
        use(null);
        if (output.isEmpty()) {
            job.setProgress(0);
            return START_WORKING;
        }
        currentRequest = job.getCurrentTask();
        if (currentRequest == null || currentRequest.getState() == RequestState.CANCELLED
                || currentRequest.getState() == RequestState.FAILED) {
            currentRequest = null;
            incrementActionsDone(getActionRewardForCraftingSuccess());
            currentRecipeStorage = null;
            resetValues();
            return START_WORKING;
        }
        recordCraftingBuildingStats(currentRequest, currentRecipeStorage);
        currentRequest.addDelivery(output.copy());
        job.setCraftCounter(job.getCraftCounter() + 1);
        if (job.getCraftCounter() >= job.getMaxCraftingCount()) {
            incrementActionsDone(getActionRewardForCraftingSuccess());
            return finalizeCraftingTask();
        }
        job.setProgress(0);
        return GET_RECIPE;
    }

    /** The Ars recipe's parts, looked up from the recipe's source id; null for a recipe that isn't one of ours. */
    private ApparatusRecipeImporter.Parts parts() {
        return ApparatusRecipeImporter.parts(((ServerLevel) world).getServer(), currentRecipeStorage.getRecipeSource());
    }

    /** The reagent, from the Ars recipe (fallback: the first input, which the importer puts first). */
    private ItemStack reagent() {
        ApparatusRecipeImporter.Parts parts = parts();
        if (parts != null) {
            return parts.reagent();
        }
        List<ItemStorage> inputs = currentRecipeStorage.getCleanedInput();
        return inputs.isEmpty() ? ItemStack.EMPTY : inputs.get(0).getItemStack();
    }

    /** What goes on the pedestals, from the Ars recipe (fallback: every input except one reagent). */
    private List<ItemStack> pedestalItems() {
        ApparatusRecipeImporter.Parts parts = parts();
        if (parts != null) {
            return parts.pedestalItems();
        }
        List<ItemStack> out = new ArrayList<>();
        ItemStack reagent = reagent();
        boolean reagentTaken = false;
        for (ItemStorage input : currentRecipeStorage.getCleanedInput()) {
            int count = input.getAmount();
            if (!reagentTaken && ItemStack.isSameItem(input.getItemStack(), reagent)) {
                count--;
                reagentTaken = true;
            }
            if (count > 0) {
                out.add(input.getItemStack().copyWithCount(count));
            }
        }
        return out;
    }

    @Override
    public void resetValues() {
        super.resetValues();
        paid = false;
        use(null);
    }
}
