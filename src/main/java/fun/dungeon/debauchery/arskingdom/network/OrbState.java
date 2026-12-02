package fun.dungeon.debauchery.arskingdom.network;

import fun.dungeon.debauchery.arskingdom.ArsKingdom;
import fun.dungeon.debauchery.arskingdom.orb.OrbCasting.Phase;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Server to client: the caster's own charge, for the HUD. {@code timer} of {@code timerMax} ticks have passed towards the next tier
 * (charging) or the spell going off by itself (held); {@code stalled}: the Heart can't pay for the next tier; {@code cast}: a spell with
 * Charge, held with the use button instead of the orb's key.
 */
public record OrbState(Phase phase, String colony, int tier, int used, long nextCost, int amount, int capacity, int timer, int timerMax,
                       boolean stalled, boolean cast) implements CustomPacketPayload {
    public static final OrbState IDLE = new OrbState(Phase.IDLE, "", 0, 0, 0, 0, 0, 0, 0, false, false);
    public static final Type<OrbState> TYPE = new Type<>(ArsKingdom.id("orb_state"));
    public static final StreamCodec<FriendlyByteBuf, OrbState> CODEC = StreamCodec.ofMember(OrbState::write, OrbState::read);

    private void write(FriendlyByteBuf buf) {
        buf.writeEnum(phase);
        buf.writeUtf(colony);
        buf.writeVarInt(tier);
        buf.writeVarInt(used);
        buf.writeVarLong(nextCost);
        buf.writeVarInt(amount);
        buf.writeVarInt(capacity);
        buf.writeVarInt(timer);
        buf.writeVarInt(timerMax);
        buf.writeBoolean(stalled);
        buf.writeBoolean(cast);
    }

    private static OrbState read(FriendlyByteBuf buf) {
        return new OrbState(buf.readEnum(Phase.class), buf.readUtf(), buf.readVarInt(), buf.readVarInt(), buf.readVarLong(), buf.readVarInt(),
                buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readBoolean(), buf.readBoolean());
    }

    @Override
    public Type<OrbState> type() {
        return TYPE;
    }
}
