package fun.dungeon.debauchery.arskingdom.building.modules;

import com.ldtteam.blockui.views.BOWindow;
import com.minecolonies.api.colony.buildings.modules.AbstractBuildingModuleView;
import fun.dungeon.debauchery.arskingdom.style.KingdomStyle;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.jetbrains.annotations.NotNull;

/** Client side of the Sanctum's Style tab ({@link StyleModule}). */
public class StyleModuleView extends AbstractBuildingModuleView {
    public KingdomStyle style = KingdomStyle.DEFAULT;
    /** The kingdom's color (RGB), for previews. */
    public int color = 0xFF19B4;

    @Override
    public void deserialize(@NotNull RegistryFriendlyByteBuf buf) {
        style = KingdomStyle.STREAM_CODEC.decode(buf);
        color = buf.readInt();
    }

    @OnlyIn(Dist.CLIENT)
    @Override
    public BOWindow getWindow() {
        return new fun.dungeon.debauchery.arskingdom.client.style.WindowStyle(this);
    }

    @Override
    public ResourceLocation getIconResourceLocation() {
        return ResourceLocation.fromNamespaceAndPath("ars_nouveau", "textures/item/ars_stencil.png");
    }

    @Override
    public Component getDesc() {
        return Component.translatable("com.ars_kingdom.gui.style");
    }
}
