package fun.dungeon.debauchery.arskingdom.network;

import fun.dungeon.debauchery.arskingdom.ArsKingdom;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.util.ByIdMap;

/** Client to server: what the player did with the orb keys. */
public record OrbAction(Kind kind) implements CustomPacketPayload {
    public enum Kind {
        START, RELEASE, DETONATE, CANCEL, RELEASE_CAST;

        private static final java.util.function.IntFunction<Kind> BY_ID =
                ByIdMap.continuous(Kind::ordinal, values(), ByIdMap.OutOfBoundsStrategy.CLAMP);
    }

    public static final Type<OrbAction> TYPE = new Type<>(ArsKingdom.id("orb_action"));
    public static final StreamCodec<ByteBuf, OrbAction> CODEC =
            ByteBufCodecs.idMapper(Kind.BY_ID, Kind::ordinal).map(OrbAction::new, OrbAction::kind);

    @Override
    public Type<OrbAction> type() {
        return TYPE;
    }
}
