package fun.dungeon.debauchery.arskingdom.ai;

import static com.minecolonies.api.entity.ai.statemachine.states.AIWorkerState.DECIDE;
import static com.minecolonies.api.entity.ai.statemachine.states.AIWorkerState.IDLE;
import static com.minecolonies.api.entity.ai.statemachine.states.AIWorkerState.START_WORKING;

import com.google.common.reflect.TypeToken;
import com.hollingsworth.arsnouveau.client.particle.ParticleColor;
import com.hollingsworth.arsnouveau.common.entity.EntityFollowProjectile;
import com.minecolonies.api.colony.interactionhandling.ChatPriority;
import com.minecolonies.api.colony.requestsystem.requestable.Burnable;
import com.minecolonies.api.entity.ai.statemachine.AITarget;
import com.minecolonies.api.entity.ai.statemachine.states.IAIState;
import com.minecolonies.api.util.InventoryUtils;
import com.minecolonies.core.colony.interactionhandling.StandardInteraction;
import com.minecolonies.core.entity.ai.workers.AbstractEntityAIInteract;
import fun.dungeon.debauchery.arskingdom.building.BuildingSourceSanctum;
import fun.dungeon.debauchery.arskingdom.building.SourceKeeping;
import fun.dungeon.debauchery.arskingdom.colony.ColonyRules;
import fun.dungeon.debauchery.arskingdom.compat.ArsDecoBridge;
import fun.dungeon.debauchery.arskingdom.job.JobSourceKeeper;
import fun.dungeon.debauchery.arskingdom.research.ArcanaResearch;
import fun.dungeon.debauchery.arskingdom.source.ColonySourceStore;
import fun.dungeon.debauchery.arskingdom.source.SourceOverflow;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

/**
 * The source keeper's work loop (Chunk 11b / M3a): it turns fuel and food into source in the colony's Heart of the
 * Kingdom.
 * <ol>
 *   <li>DECIDE: is there a Heart, and room in the store? Something to burn in hand? In the Sanctum? Otherwise request
 *   fuel (players can also stock source berry pies through the Sanctum's minimum stock).</li>
 *   <li>GET_FUEL: walk to the hut and take up to a stack of fuel or food from the Sanctum's storage.</li>
 *   <li>FILL_HEART: walk to the Heart and burn one item into the store (particles in the Heart's dye).</li>
 * </ol>
 * Full store: the overflow goes into the colony's jars ({@link SourceOverflow}); with those full too, it idles. No Heart: a BLOCKING message, cleared once a Heart is placed.
 */
public class EntityAIWorkSourceKeeper extends AbstractEntityAIInteract<JobSourceKeeper, BuildingSourceSanctum> {
    public static final String NO_HEART_KEY = "com.ars_kingdom.interaction.sourcekeeper.noheart";

    private enum KeeperState implements IAIState {
        GET_FUEL, FILL_HEART;

        @Override
        public boolean isOkayToEat() {
            return true;
        }
    }

    /** Fuel to ask couriers for at once. */
    private static final int FUEL_REQUEST = 16;
    private static final int IDLE_DELAY = 100;

    @SuppressWarnings("unchecked")
    public EntityAIWorkSourceKeeper(JobSourceKeeper job) {
        super(job);
        super.registerTargets(
                new AITarget<IAIState>(IDLE, START_WORKING, 20),
                new AITarget<IAIState>(START_WORKING, DECIDE, 20),
                new AITarget<IAIState>(DECIDE, this::decide, 20),
                new AITarget<IAIState>(KeeperState.GET_FUEL, this::getFuel, 20),
                new AITarget<IAIState>(KeeperState.FILL_HEART, this::fillHeart, 20));
        worker.setCanPickUpLoot(true);
    }

    @Override
    public Class<BuildingSourceSanctum> getExpectedBuildingClass() {
        return BuildingSourceSanctum.class;
    }

    private boolean hasBurnableInHand() {
        return InventoryUtils.getItemCountInItemHandler(getInventory(), SourceKeeping::isBurnable) > 0;
    }

    private IAIState decide() {
        var colony = building.getColony();
        if (!ColonySourceStore.hasHeart(colony)) {
            worker.getCitizenData().triggerInteraction(new StandardInteraction(Component.translatable(NO_HEART_KEY), ChatPriority.BLOCKING));
            setDelay(IDLE_DELAY);
            return IDLE;
        }
        if (!SourceOverflow.hasRoom(colony)) {
            setDelay(IDLE_DELAY);                  // the store is full, and so are the jars
            return IDLE;
        }
        if (hasBurnableInHand()) {
            return KeeperState.FILL_HEART;
        }
        if (InventoryUtils.hasItemInProvider(building, SourceKeeping::isBurnable)) {
            return KeeperState.GET_FUEL;
        }
        requestFuel();
        setDelay(IDLE_DELAY);
        return IDLE;
    }

    private void requestFuel() {
        boolean open = !building.getOpenRequestsOfType(worker.getCitizenData().getId(), TypeToken.of(Burnable.class)).isEmpty();
        if (!open) {
            worker.getCitizenData().createRequestAsync(new Burnable(FUEL_REQUEST));
        }
    }

    private IAIState getFuel() {
        if (!walkToBuilding()) {
            return KeeperState.GET_FUEL;
        }
        InventoryUtils.transferXOfFirstSlotInProviderWithIntoNextFreeSlotInItemHandler(building, SourceKeeping::isBurnable, 64, getInventory());
        return DECIDE;
    }

    private IAIState fillHeart() {
        var colony = building.getColony();
        BlockPos heart = ColonySourceStore.heart(colony);
        if (heart == null) {
            return DECIDE;
        }
        if (!walkToWorkPos(heart)) {
            return KeeperState.FILL_HEART;
        }
        int slot = InventoryUtils.findFirstSlotInItemHandlerWith(getInventory(), SourceKeeping::isBurnable);
        if (slot < 0) {
            return DECIDE;
        }
        ItemStack item = getInventory().getStackInSlot(slot);
        int source = SourceKeeping.sourceFor(item, ColonySourceStore.sanctumLevel(colony), getPrimarySkillLevel(),
                ArcanaResearch.strength(colony, ArcanaResearch.SANCTUM_EFFICIENCY));
        getInventory().extractItem(slot, 1, false);
        SourceOverflow.add(colony, source);         // what the Heart can't hold goes to the colony's jars
        spawnParticles(heart);

        worker.getCitizenExperienceHandler().addExperience(0.5);
        incrementActionsDoneAndDecSaturation();
        // Focus (the secondary skill) makes the keeper quicker between items.
        setDelay(Math.max(20, 60 - getSecondarySkillLevel() / 2));
        return DECIDE;
    }

    /** Source flies from the keeper into the Heart, in its dye colour when the colony's rule allows it. */
    private void spawnParticles(BlockPos heart) {
        ServerLevel level = (ServerLevel) world;
        BlockPos from = worker.blockPosition().above();
        ParticleColor color = ArsDecoBridge.getColor(level, heart)
                .filter(d -> ColonyRules.recolorTransferParticles(building.getColony()))
                .map(ArsDecoBridge::particleColor)
                .orElse(new ParticleColor(255, 25, 180));
        EntityFollowProjectile.spawn(level, from, heart, color.getRedInt(), color.getGreenInt(), color.getBlueInt());
    }
}
