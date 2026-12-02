package fun.dungeon.debauchery.arskingdom.orb;

import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.IColonyManager;
import com.minecolonies.api.colony.permissions.Rank;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.UUID;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/** The colony an orb is bound to (item data). The name is only for display. */
public record BoundHeart(ResourceKey<Level> dimension, int colonyId, String colonyName) {
    public static final Codec<BoundHeart> CODEC = RecordCodecBuilder.create(i -> i.group(
            ResourceKey.codec(Registries.DIMENSION).fieldOf("dimension").forGetter(BoundHeart::dimension),
            Codec.INT.fieldOf("colony").forGetter(BoundHeart::colonyId),
            Codec.STRING.fieldOf("name").forGetter(BoundHeart::colonyName)).apply(i, BoundHeart::new));

    public static final StreamCodec<ByteBuf, BoundHeart> STREAM_CODEC = StreamCodec.composite(
            ResourceKey.streamCodec(Registries.DIMENSION), BoundHeart::dimension,
            ByteBufCodecs.VAR_INT, BoundHeart::colonyId,
            ByteBufCodecs.STRING_UTF8, BoundHeart::colonyName, BoundHeart::new);

    public static BoundHeart of(IColony colony) {
        return new BoundHeart(colony.getDimension(), colony.getID(), colony.getName());
    }

    /** The colony, from MineColonies' saved data: loads no chunks, and works with the whole colony unloaded. */
    public @Nullable IColony colony(MinecraftServer server) {
        if (server.getLevel(dimension) == null) {
            return null;
        }
        IColony colony = IColonyManager.getInstance().getColonyByDimension(colonyId, dimension);
        return colony == null || colony.getWorld() == null ? null : colony;
    }

    /** Owners and officers (any rank MineColonies marks as a colony manager) may bind and use an orb. */
    public static boolean mayUse(IColony colony, UUID player) {
        Rank rank = colony.getPermissions().getRank(player);
        return rank != null && rank.isColonyManager();
    }
}
