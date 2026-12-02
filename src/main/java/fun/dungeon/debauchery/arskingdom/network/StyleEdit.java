package fun.dungeon.debauchery.arskingdom.network;

import com.hollingsworth.arsnouveau.api.particle.timelines.TimelineMap;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.IColonyManager;
import fun.dungeon.debauchery.arskingdom.ArsKingdom;
import fun.dungeon.debauchery.arskingdom.building.BuildingSourceSanctum;
import fun.dungeon.debauchery.arskingdom.orb.BoundHeart;
import fun.dungeon.debauchery.arskingdom.style.CircleStyle;
import fun.dungeon.debauchery.arskingdom.style.KingdomStyles;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

/** Client to server: a colony manager saved the kingdom's style from the Sanctum's Style tab. Checked again here. */
public record StyleEdit(ResourceKey<Level> dimension, int colonyId, TimelineMap timelines, CircleStyle circle) implements CustomPacketPayload {
    public static final Type<StyleEdit> TYPE = new Type<>(ArsKingdom.id("style_edit"));
    public static final StreamCodec<RegistryFriendlyByteBuf, StyleEdit> CODEC = StreamCodec.composite(
            ResourceKey.streamCodec(Registries.DIMENSION), StyleEdit::dimension,
            ByteBufCodecs.VAR_INT, StyleEdit::colonyId,
            TimelineMap.STREAM, StyleEdit::timelines,
            CircleStyle.STREAM_CODEC, StyleEdit::circle,
            StyleEdit::new);

    @Override
    public Type<StyleEdit> type() {
        return TYPE;
    }

    /** Applies it if the sender is an owner or officer of the colony; false (and a message) otherwise. */
    public boolean apply(ServerPlayer player) {
        IColony colony = IColonyManager.getInstance().getColonyByDimension(colonyId, dimension);
        if (colony == null || !BoundHeart.mayUse(colony, player.getUUID())) {
            player.displayClientMessage(Component.translatable("com.ars_kingdom.gui.style.denied"), true);
            return false;
        }
        if (!KingdomStyles.set(colony, timelines, CircleStyle.of(circle.enabled(), circle.rings(), circle.symbolAuto(), circle.symbol(),
                circle.speed(), circle.fadeInTicks()))) {
            return false;
        }
        for (var building : colony.getServerBuildingManager().getBuildings().values()) {
            if (building instanceof BuildingSourceSanctum) {
                building.markDirty();                            // the tab shows the new style
            }
        }
        player.displayClientMessage(Component.translatable("com.ars_kingdom.gui.style.saved"), true);
        return true;
    }
}
