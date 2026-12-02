package fun.dungeon.debauchery.arskingdom.network;

import fun.dungeon.debauchery.arskingdom.client.orb.ClientOrbState;
import fun.dungeon.debauchery.arskingdom.orb.OrbCasting;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Our packets. Handlers run on the main thread (NeoForge's default). */
public final class AKNetwork {
    private AKNetwork() {
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToServer(OrbAction.TYPE, OrbAction.CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) {
                OrbCasting.onAction(player, payload.kind());
            }
        });
        registrar.playToServer(StyleEdit.TYPE, StyleEdit.CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) {
                payload.apply(player);
            }
        });
        registrar.playToClient(SourceArc.TYPE, SourceArc.CODEC,
                (payload, context) -> fun.dungeon.debauchery.arskingdom.client.SourceArcs.accept(payload));
        registrar.playToClient(OrbState.TYPE, OrbState.CODEC, (payload, context) -> ClientOrbState.accept(payload));
    }

    /** Sends to a player that is really connected with our mod (not a fake or gametest player). */
    public static void send(ServerPlayer player, CustomPacketPayload payload) {
        if (player.connection != null && !player.isFakePlayer() && player.connection.hasChannel(payload)) {
            PacketDistributor.sendToPlayer(player, payload);
        }
    }
}
