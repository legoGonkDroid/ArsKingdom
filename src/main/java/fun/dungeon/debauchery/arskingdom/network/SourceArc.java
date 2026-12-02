package fun.dungeon.debauchery.arskingdom.network;

import fun.dungeon.debauchery.arskingdom.ArsKingdom;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Server to client: a worker's tithe of source flying from {@code from} up into the sky and down into the Heart at {@code to}, in
 * {@code ticks} ticks, peaking {@code rise} blocks above the higher end, in {@code color} (RGB). Display only: the server puts the source
 * in when the same number of ticks has passed ({@code WorkTithe}).
 */
public record SourceArc(Vec3 from, Vec3 to, float rise, int ticks, int color) implements CustomPacketPayload {
    public static final Type<SourceArc> TYPE = new Type<>(ArsKingdom.id("source_arc"));
    public static final StreamCodec<FriendlyByteBuf, SourceArc> CODEC = StreamCodec.ofMember(SourceArc::write, SourceArc::read);

    /** Blocks a second along the path. */
    private static final double SPEED = 18;

    /** The arc between two points: higher the farther apart they are; its flight time follows the path's length. */
    public static SourceArc between(Vec3 from, Vec3 to, int color) {
        double horizontal = Math.sqrt(Mth.square(to.x - from.x) + Mth.square(to.z - from.z));
        float rise = (float) Mth.clamp(12 + 0.35 * horizontal, 12, 60);
        double top = Math.max(from.y, to.y) + rise;
        double length = horizontal + (top - from.y) + (top - to.y);
        int ticks = (int) Mth.clamp(Math.round(length / SPEED * 20), 30, 200);
        return new SourceArc(from, to, rise, ticks, color);
    }

    /** Where the source is at {@code t} (0 to 1): straight along the ground, a parabola in height. */
    public Vec3 at(double t) {
        double top = Math.max(from.y, to.y) + rise;
        double mid = (from.y + to.y) / 2;
        double y = Mth.lerp(t, from.y, to.y) + 4 * (top - mid) * t * (1 - t);
        return new Vec3(Mth.lerp(t, from.x, to.x), y, Mth.lerp(t, from.z, to.z));
    }

    private void write(FriendlyByteBuf buf) {
        buf.writeVec3(from);
        buf.writeVec3(to);
        buf.writeFloat(rise);
        buf.writeVarInt(ticks);
        buf.writeInt(color);
    }

    private static SourceArc read(FriendlyByteBuf buf) {
        return new SourceArc(buf.readVec3(), buf.readVec3(), buf.readFloat(), buf.readVarInt(), buf.readInt());
    }

    @Override
    public Type<SourceArc> type() {
        return TYPE;
    }
}
