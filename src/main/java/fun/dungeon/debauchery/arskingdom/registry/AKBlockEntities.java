package fun.dungeon.debauchery.arskingdom.registry;

import fun.dungeon.debauchery.arskingdom.ArsKingdom;
import fun.dungeon.debauchery.arskingdom.hut.AKTileEntityColonyBuilding;
import java.util.ArrayList;
import net.minecraft.core.Direction;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class AKBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ArsKingdom.MODID);

    /** One type for every Ars Kingdom hut. Add each new hut block to the valid blocks here. */
    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AKTileEntityColonyBuilding>> BUILDING =
            BLOCK_ENTITIES.register("colony_building", () -> BlockEntityType.Builder
                    .of(AKTileEntityColonyBuilding::new, hutBlocks())
                    .build(null));

    /** The Heart of the Kingdom's block entity (M3a). */
    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<fun.dungeon.debauchery.arskingdom.heart.HeartTile>> HEART =
            BLOCK_ENTITIES.register("heart_of_the_kingdom", () -> BlockEntityType.Builder
                    .of(fun.dungeon.debauchery.arskingdom.heart.HeartTile::new, AKBlocks.HEART.get())
                    .build(null));

    /** The Kingdom Source Jar's block entity. */
    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<fun.dungeon.debauchery.arskingdom.heart.KingdomJarTile>> KINGDOM_JAR =
            BLOCK_ENTITIES.register("kingdom_source_jar", () -> BlockEntityType.Builder
                    .of(fun.dungeon.debauchery.arskingdom.heart.KingdomJarTile::new, AKBlocks.KINGDOM_JAR.get())
                    .build(null));

    private static Block[] hutBlocks() {
        List<Block> blocks = new ArrayList<>();
        blocks.add(AKBlocks.SOURCE_SANCTUM.get());
        blocks.add(AKBlocks.IMBUEMENT_HALL.get());
        blocks.add(AKBlocks.ARTIFICER_HALL.get());
        AKBlocks.MAGE_TOWERS.values().forEach(block -> blocks.add(block.get()));
        return blocks.toArray(Block[]::new);
    }

    /**
     * MineColonies registers the hut inventory capability only for its own block entity types. Without this, anything
     * that reads a hut through the capability (a worker taking materials from its hut, couriers delivering into it)
     * sees our huts as empty.
     */
    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, BUILDING.get(),
                (be, side) -> be.getItemHandlerCap((Direction) side));
        // Ars finds source through this capability: without it relays, sourcelinks and machines wouldn't see the Heart.
        event.registerBlockEntity(com.hollingsworth.arsnouveau.setup.registry.CapabilityRegistry.SOURCE_CAPABILITY, HEART.get(),
                (heart, side) -> heart.getSourceStorage());
        event.registerBlockEntity(com.hollingsworth.arsnouveau.setup.registry.CapabilityRegistry.SOURCE_CAPABILITY, KINGDOM_JAR.get(),
                (jar, side) -> jar.getSourceStorage());
    }

    private AKBlockEntities() {
    }
}
