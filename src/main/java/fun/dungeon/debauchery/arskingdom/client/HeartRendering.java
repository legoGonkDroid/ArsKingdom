package fun.dungeon.debauchery.arskingdom.client;

import com.hollingsworth.arsnouveau.client.renderer.tile.GenericModel;
import com.hollingsworth.arsnouveau.client.renderer.tile.GenericTileRenderer;
import fun.dungeon.debauchery.arskingdom.ArsKingdom;
import fun.dungeon.debauchery.arskingdom.heart.HeartTile;
import fun.dungeon.debauchery.arskingdom.registry.AKBlockEntities;
import java.util.function.Supplier;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/**
 * Client rendering for the Heart of the Kingdom: Ars's {@link GenericTileRenderer} with {@link HeartModel}, as Ars
 * draws its source relay. Client only.
 */
public final class HeartRendering {
    private HeartRendering() {
    }

    /**
     * Our geometry and animation on Ars's {@code source_relay} texture. Only the model and animation locations change:
     * {@code getTextureResource} is left alone, since that's where Ars Deco swaps in the dyed relay texture.
     */
    public static final class HeartModel extends GenericModel<HeartTile> {
        public HeartModel() {
            super("source_relay");
            this.modelLocation = ArsKingdom.id("geo/heart_of_the_kingdom.geo.json");
            this.animationLoc = ArsKingdom.id("animations/heart_of_the_kingdom_animations.json");
        }
    }

    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(AKBlockEntities.HEART.get(), ctx -> new GenericTileRenderer<>(ctx, new HeartModel()));
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    public static Supplier<BlockEntityWithoutLevelRenderer> itemRenderer() {
        return GenericTileRenderer.getISTER((GenericModel) new HeartModel());
    }
}
