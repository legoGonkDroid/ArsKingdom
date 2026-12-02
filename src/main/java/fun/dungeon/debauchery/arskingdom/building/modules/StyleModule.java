package fun.dungeon.debauchery.arskingdom.building.modules;

import com.minecolonies.api.colony.buildings.modules.AbstractBuildingModule;
import fun.dungeon.debauchery.arskingdom.orb.beam.BeamGlyph;
import fun.dungeon.debauchery.arskingdom.style.KingdomStyle;
import fun.dungeon.debauchery.arskingdom.style.KingdomStyles;
import net.minecraft.network.RegistryFriendlyByteBuf;
import org.jetbrains.annotations.NotNull;

/** The Sanctum's Style tab: sends the kingdom's style to the client, for the tab and its editors. Edits come back as {@code StyleEdit}. */
public class StyleModule extends AbstractBuildingModule {
    @Override
    public void serializeToView(@NotNull RegistryFriendlyByteBuf buf) {
        KingdomStyle.STREAM_CODEC.encode(buf, KingdomStyles.get(getBuilding().getColony()));
        buf.writeInt(BeamGlyph.color(getBuilding().getColony()));         // the previews show the kingdom's color
    }
}
