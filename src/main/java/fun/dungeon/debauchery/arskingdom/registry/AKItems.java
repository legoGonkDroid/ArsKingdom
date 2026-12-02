package fun.dungeon.debauchery.arskingdom.registry;

import com.minecolonies.api.items.ItemBlockHut;
import fun.dungeon.debauchery.arskingdom.ArsKingdom;
import fun.dungeon.debauchery.arskingdom.battlemage.MageSchool;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class AKItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ArsKingdom.MODID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ArsKingdom.MODID);

    /** Hut items use MineColonies' ItemBlockHut, like every MineColonies hut. */
    public static final DeferredItem<ItemBlockHut> SOURCE_SANCTUM = ITEMS.register(AKBlocks.SOURCE_SANCTUM.getId().getPath(),
            () -> new ItemBlockHut(AKBlocks.SOURCE_SANCTUM.get(), new Item.Properties()));

    /** The Heart's item renders the same GeckoLib model (client only: the renderer is made on first use). */
    public static final DeferredItem<com.hollingsworth.arsnouveau.common.items.RendererBlockItem> HEART = ITEMS.register(AKBlocks.HEART.getId().getPath(),
            () -> new com.hollingsworth.arsnouveau.common.items.RendererBlockItem(AKBlocks.HEART.get(), new Item.Properties().stacksTo(1)) {
                @Override
                public java.util.function.Supplier<net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer> getRenderer() {
                    return fun.dungeon.debauchery.arskingdom.client.HeartRendering.itemRenderer();
                }
            });

    public static final DeferredItem<fun.dungeon.debauchery.arskingdom.heart.KingdomJarItem> KINGDOM_JAR = ITEMS.register(
            AKBlocks.KINGDOM_JAR.getId().getPath(),
            () -> new fun.dungeon.debauchery.arskingdom.heart.KingdomJarItem(AKBlocks.KINGDOM_JAR.get(), new Item.Properties()));

    /** The Orb: a curio that casts with a Heart's source. */
    public static final DeferredItem<fun.dungeon.debauchery.arskingdom.orb.HeartOrbItem> HEART_ORB =
            ITEMS.register("heart_orb", fun.dungeon.debauchery.arskingdom.orb.HeartOrbItem::new);

    public static final DeferredItem<ItemBlockHut> IMBUEMENT_HALL = ITEMS.register(AKBlocks.IMBUEMENT_HALL.getId().getPath(),
            () -> new ItemBlockHut(AKBlocks.IMBUEMENT_HALL.get(), new Item.Properties()));

    public static final DeferredItem<ItemBlockHut> ARTIFICER_HALL = ITEMS.register(AKBlocks.ARTIFICER_HALL.getId().getPath(),
            () -> new ItemBlockHut(AKBlocks.ARTIFICER_HALL.get(), new Item.Properties()));

    public static final Map<MageSchool, DeferredItem<ItemBlockHut>> MAGE_TOWERS = new EnumMap<>(MageSchool.class);

    static {
        AKBlocks.MAGE_TOWERS.forEach((school, block) -> MAGE_TOWERS.put(school,
                ITEMS.register(block.getId().getPath(), () -> new ItemBlockHut(block.get(), new Item.Properties()))));
    }

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = TABS.register("ars_kingdom", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.ars_kingdom"))
            .icon(() -> SOURCE_SANCTUM.get().getDefaultInstance())
            .displayItems((params, output) -> {
                output.accept(SOURCE_SANCTUM.get());
                output.accept(HEART.get());
                output.accept(HEART_ORB.get());
                output.accept(KINGDOM_JAR.get());
                output.accept(IMBUEMENT_HALL.get());
                output.accept(ARTIFICER_HALL.get());
                MAGE_TOWERS.values().forEach(item -> output.accept(item.get()));
            })
            .build());

    private AKItems() {
    }
}
