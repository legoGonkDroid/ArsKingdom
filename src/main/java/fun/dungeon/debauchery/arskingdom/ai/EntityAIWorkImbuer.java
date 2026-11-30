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
import fun.dungeon.debauchery.arskingdom.source.SourceStatus;
import fun.dungeon.debauchery.arskingdom.building.BuildingImbuementHall;
import fun.dungeon.debauchery.arskingdom.imbuement.ImbuementMachine;
import fun.dungeon.debauchery.arskingdom.imbuement.ImbuementMachine.LoadResult;
import fun.dungeon.debauchery.arskingdom.job.JobImbuer;
import fun.dungeon.debauchery.arskingdom.source.SourceDraw;
import fun.dungeon.debauchery.arskingdom.source.StagingJars;
import fun.dungeon.debauchery.arskingdom.job.JobImbuer.Blocked;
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
 * MineColonies' crafter AI, except that imbuement recipes (intermediate: the Imbuement Chamber) are made on a real
 * chamber in the hall instead of in the hand:
 * <ol>
 *   <li>The normal crafter flow gathers the reagent and the catalysts (tools: never consumed) into the inventory.</li>
 *   <li>LOAD: walk to a free chamber, put the catalysts on its pedestals and the reagent in it.</li>
 *   <li>WAIT: the chamber pulls source from the jars beside it and turns the reagent into the output. The status shows
 *       "Needs source" while it isn't drawing from a jar (it then makes its own source, slowly).</li>
 *   <li>COLLECT: take the output and the catalysts back, record the delivery, and carry on with the order.</li>
 * </ol>
 * <p>Interrupted crafts (night, a reload, a reset): before an order is started or resumed, anything left in the hall's
 * chambers or on their pedestals is collected first (RECOVER). MineColonies only looks for ingredients in the hut and
 * the worker's inventory, so items left on a pedestal would otherwise look missing: the order would fail and come back
 * asking for the same items again. A finished output collected this way counts towards the order like any output
 * already in the inventory.
 */
public class EntityAIWorkImbuer extends AbstractEntityAICrafting<JobImbuer, BuildingImbuementHall> {
    public static final String NO_CHAMBER_KEY = "com.ars_kingdom.interaction.imbuer.nochamber";
    public static final String PEDESTALS_KEY = "com.ars_kingdom.interaction.imbuer.pedestals";

    private enum ImbuerState implements IAIState {
        IMBUE_STAGE(false), IMBUE_LOAD(false), IMBUE_WAIT(false), IMBUE_COLLECT(false), IMBUE_RECOVER(false);

        private final boolean okayToEat;

        ImbuerState(boolean okayToEat) {
            this.okayToEat = okayToEat;
        }

        @Override
        public boolean isOkayToEat() {
            return okayToEat;
        }
    }

    private static final int WAIT_TICKS = 20;
    private static final int RETRY_DELAY = 100;

    /** The chamber the current craft runs on. */
    private BlockPos chamber;
    /** Tries spent waiting for a coworker to put shared ingredients back. */
    private int coworkerWaits;

    @SuppressWarnings("unchecked")
    public EntityAIWorkImbuer(JobImbuer job) {
        super(job);
        super.registerTargets(
                new AITarget<IAIState>(ImbuerState.IMBUE_STAGE, this::stageSource, 20),
                new AITarget<IAIState>(ImbuerState.IMBUE_LOAD, this::loadChamber, 10),
                new AITarget<IAIState>(ImbuerState.IMBUE_WAIT, this::waitForChamber, WAIT_TICKS),
                new AITarget<IAIState>(ImbuerState.IMBUE_COLLECT, this::collectFromChamber, 10),
                new AITarget<IAIState>(ImbuerState.IMBUE_RECOVER, this::recoverLeftovers, 10));
    }

    /** Takes a machine (claiming it, so coworkers leave it alone), or lets go of the current one with null. */
    private void use(BlockPos pos) {
        chamber = pos;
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
    public Class<BuildingImbuementHall> getExpectedBuildingClass() {
        return BuildingImbuementHall.class;
    }

    private boolean isImbuement(IRecipeStorage storage) {
        return storage != null && storage.getIntermediate() == BlockRegistry.IMBUEMENT_BLOCK.get();
    }

    /** A chamber in the hall holding leftovers, or null. Skips coworkers' chambers. */
    private BlockPos leftoverChamber() {
        use(null);                                   // only called between crafts
        ServerLevel level = (ServerLevel) world;
        for (BlockPos pos : building.chambers()) {
            if (!claimedByCoworker(pos) && ImbuementMachine.hasLeftovers(level, pos)) {
                return pos;
            }
        }
        return null;
    }

    @Override
    protected IAIState getNextCraftingState() {
        IAIState next = super.getNextCraftingState();
        if (next == GET_RECIPE || next == QUERY_ITEMS) {
            BlockPos leftovers = leftoverChamber();
            if (leftovers != null) {
                use(leftovers);
                return ImbuerState.IMBUE_RECOVER;
            }
        }
        return next;
    }

    @Override
    protected IAIState getRecipe() {
        BlockPos leftovers = leftoverChamber();
        if (leftovers != null) {
            use(leftovers);
            return ImbuerState.IMBUE_RECOVER;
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

    /** Walks to a chamber with leftovers and takes everything back, then carries on with the order. */
    private IAIState recoverLeftovers() {
        if (chamber == null) {
            return START_WORKING;
        }
        if (!walkToWorkPos(chamber)) {
            return getState();
        }
        boolean all = ImbuementMachine.clear((ServerLevel) world, chamber, worker.getInventoryCitizen());
        use(null);
        job.setProgress(0);
        return all ? GET_RECIPE : INVENTORY_FULL;
    }

    /** The crafter flow has the items in hand: run the craft on a chamber instead of making the output directly. */
    @Override
    public IAIState executeCraftingAction(int toolSlot) {
        if (!isImbuement(currentRecipeStorage)) {
            return super.executeCraftingAction(toolSlot);
        }
        worker.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        worker.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        List<BlockPos> chambers = building.chambers();
        if (chambers.isEmpty()) {
            return blocked(Blocked.NO_CHAMBER, NO_CHAMBER_KEY);
        }
        ServerLevel level = (ServerLevel) world;
        ItemStack output = currentRecipeStorage.getPrimaryOutput();
        // An output from an interrupted craft first.
        for (BlockPos pos : chambers) {
            if (!claimedByCoworker(pos) && ImbuementMachine.isDone(level, pos, output)) {
                use(pos);
                return ImbuerState.IMBUE_COLLECT;
            }
        }
        int needed = ImbuementMachine.expand(catalysts()).size();
        boolean anyBigEnough = false;
        for (BlockPos pos : chambers) {
            if (ImbuementMachine.pedestalCount(level, pos) < needed) {
                continue;
            }
            anyBigEnough = true;
            if (!claimedByCoworker(pos) && ImbuementMachine.chamber(level, pos).getStack().isEmpty()) {
                use(pos);
                job.setBlocked(Blocked.NONE);
                return ImbuerState.IMBUE_STAGE;
            }
        }
        if (!anyBigEnough) {
            return blocked(Blocked.PEDESTALS, PEDESTALS_KEY);
        }
        setDelay(RETRY_DELAY);                       // every suitable chamber is busy: try again shortly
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
     * Stages the recipe's source (M3a): draws what the jars beside the chamber don't already hold from the colony's
     * Heart, through the queue, into those jars. Waits (polling every 5 s) while the queue says so. With no jar beside
     * the chamber there's nothing to stage into, and the chamber makes its own source, slowly.
     */
    private IAIState stageSource() {
        if (!isImbuement(currentRecipeStorage) || chamber == null) {
            return START_WORKING;
        }
        ServerLevel level = (ServerLevel) world;
        int cost = fun.dungeon.debauchery.arskingdom.imbuement.ImbuementRecipeImporter.sourceCost(level.getServer(), currentRecipeStorage.getRecipeSource());
        int needed = Math.min(StagingJars.needed(level, chamber, StagingJars.IMBUEMENT_RANGE, cost),
                StagingJars.room(level, chamber, StagingJars.IMBUEMENT_RANGE));
        if (needed > 0) {
            SourceDraw.Result draw = SourceDraw.tryDraw(building.getColony(), worker.getCitizenData().getId(), needed);
            SourceDraw.show(worker.getCitizenData(), draw);
            if (!draw.granted()) {
                setDelay(RETRY_DELAY);
                return getState();
            }
            StagingJars.deposit(building.getColony(), level, chamber, StagingJars.IMBUEMENT_RANGE, needed);
        }
        return ImbuerState.IMBUE_LOAD;
    }

    private IAIState loadChamber() {
        if (!isImbuement(currentRecipeStorage) || chamber == null) {
            return START_WORKING;
        }
        if (!walkToWorkPos(chamber)) {
            return getState();
        }
        LoadResult result = ImbuementMachine.load((ServerLevel) world, chamber, reagent(), catalysts(), worker.getInventoryCitizen());
        switch (result) {
            case LOADED -> {
                worker.getCitizenData().setVisibleStatus(VisibleCitizenStatus.WORKING);
                return ImbuerState.IMBUE_WAIT;
            }
            case BUSY -> {
                use(null);
                job.setProgress(0);
                return GET_RECIPE;                   // someone else filled it: pick again
            }
            case NO_CHAMBER -> {
                use(null);
                return START_WORKING;
            }
            case TOO_FEW_PEDESTALS -> {
                return blocked(Blocked.PEDESTALS, PEDESTALS_KEY);
            }
            default -> {
                // Missing items, full inventory, or the chamber refused the reagent: drop the craft, keep the order.
                use(null);
                job.setProgress(0);
                setDelay(RETRY_DELAY);
                return START_WORKING;
            }
        }
    }

    private IAIState waitForChamber() {
        if (!isImbuement(currentRecipeStorage) || chamber == null) {
            return START_WORKING;
        }
        ServerLevel level = (ServerLevel) world;
        if (ImbuementMachine.chamber(level, chamber) == null) {
            use(null);                          // the chamber was broken: its item dropped in the world
            return START_WORKING;
        }
        if (ImbuementMachine.chamber(level, chamber).getStack().isEmpty()) {
            use(null);                               // someone took the reagent: start over
            job.setProgress(0);
            return START_WORKING;
        }
        if (ImbuementMachine.isDone(level, chamber, currentRecipeStorage.getPrimaryOutput())) {
            return ImbuerState.IMBUE_COLLECT;
        }
        worker.getCitizenData().setVisibleStatus(ImbuementMachine.isDraining(level, chamber)
                ? VisibleCitizenStatus.WORKING : SourceStatus.NEEDS_SOURCE);
        return getState();
    }

    private IAIState collectFromChamber() {
        if (!isImbuement(currentRecipeStorage) || chamber == null) {
            return START_WORKING;
        }
        if (!walkToWorkPos(chamber)) {
            return getState();
        }
        ItemStack output = ImbuementMachine.collect((ServerLevel) world, chamber, currentRecipeStorage.getPrimaryOutput(),
                catalysts(), worker.getInventoryCitizen());
        use(null);
        worker.getCitizenData().setVisibleStatus(VisibleCitizenStatus.WORKING);
        if (output.isEmpty()) {
            job.setProgress(0);
            return START_WORKING;
        }
        currentRequest = job.getCurrentTask();
        if (currentRequest == null || currentRequest.getState() == RequestState.CANCELLED
                || currentRequest.getState() == RequestState.FAILED) {
            currentRequest = null;                   // nobody wants it any more: it goes into the hut with the rest
            incrementActionsDone(getActionRewardForCraftingSuccess());
            currentRecipeStorage = null;
            resetValues();
            return START_WORKING;
        }
        return finishCraft(output);
    }

    /** The bookkeeping MineColonies does after a craft ({@code executeCraftingAction}), for an output we made ourselves. */
    private IAIState finishCraft(ItemStack output) {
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

    /** The recipe's catalysts: its tools (inputs that come back as outputs). */
    private List<ItemStack> catalysts() {
        return currentRecipeStorage.getCraftingTools();
    }

    /** The recipe's reagent: the one input that isn't a catalyst. */
    private ItemStack reagent() {
        List<ItemStack> tools = catalysts();
        for (ItemStorage input : currentRecipeStorage.getCleanedInput()) {
            if (tools.stream().noneMatch(t -> ItemStack.isSameItem(t, input.getItemStack()))) {
                return input.getItemStack();
            }
        }
        return ItemStack.EMPTY;
    }

    @Override
    public void resetValues() {
        super.resetValues();
        use(null);
    }
}
