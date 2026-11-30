package fun.dungeon.debauchery.arskingdom.building.modules;

import com.ldtteam.blockui.views.BOWindow;
import com.minecolonies.api.colony.buildings.modules.AbstractBuildingModuleView;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.jetbrains.annotations.NotNull;

/** Client side of the Sanctum's source tab ({@link SourceStoreModule}). */
public class SourceStoreModuleView extends AbstractBuildingModuleView {
    public int amount;
    public int capacity;
    public int perCoal;
    public int perPie;
    public int queue;
    public boolean hasHeart;

    @Override
    public void deserialize(@NotNull RegistryFriendlyByteBuf buf) {
        amount = buf.readVarInt();
        capacity = buf.readVarInt();
        perCoal = buf.readVarInt();
        perPie = buf.readVarInt();
        queue = buf.readVarInt();
        hasHeart = buf.readBoolean();
    }

    @OnlyIn(Dist.CLIENT)
    @Override
    public BOWindow getWindow() {
        return new fun.dungeon.debauchery.arskingdom.client.WindowSourceStore(this);
    }

    @Override
    public ResourceLocation getIconResourceLocation() {
        return ResourceLocation.fromNamespaceAndPath("ars_nouveau", "textures/item/source_gem.png");
    }

    @Override
    public Component getDesc() {
        return Component.translatable("com.ars_kingdom.gui.sourcestore");
    }
}
