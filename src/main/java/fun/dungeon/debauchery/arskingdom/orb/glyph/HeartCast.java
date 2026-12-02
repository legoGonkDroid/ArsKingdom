package fun.dungeon.debauchery.arskingdom.orb.glyph;

import com.minecolonies.api.colony.IColony;
import java.util.function.Supplier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** A charged spell going off: {@code origin} is where the caster started charging, {@code focus} the glyph's entity there now, if any. */
public record HeartCast(ServerPlayer caster, IColony colony, ServerLevel level, Vec3 origin, int tier, Supplier<@Nullable Entity> focus) {
}
