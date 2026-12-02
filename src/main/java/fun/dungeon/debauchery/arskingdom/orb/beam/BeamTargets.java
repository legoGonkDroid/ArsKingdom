package fun.dungeon.debauchery.arskingdom.orb.beam;

import com.hollingsworth.arsnouveau.api.entity.ISummon;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.IColonyManager;
import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import java.util.List;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Who a beam hits. */
public final class BeamTargets {
    private BeamTargets() {
    }

    /**
     * Friends: the caster always; unless {@code friendlyFire}, also the colony's citizens and members, teammates, anything owned by one
     * of those, and other players while PvP is off. Without a paying colony, every colony the caster is a member of counts.
     */
    public static boolean spares(ServerPlayer caster, @Nullable IColony colony, LivingEntity target, boolean friendlyFire) {
        if (target == caster) {
            return true;
        }
        if (friendlyFire) {
            return false;
        }
        List<IColony> own = colony != null ? List.of(colony) : IColonyManager.getInstance().getColonies(caster.level()).stream()
                .filter(c -> c.getPermissions().isColonyMember(caster)).toList();
        if (target.isAlliedTo(caster) || target instanceof AbstractEntityCitizen citizen
                && own.stream().anyMatch(c -> c.getID() == citizen.getCitizenColonyHandler().getColonyId())) {
            return true;
        }
        if (target instanceof Player player) {
            return own.stream().anyMatch(c -> c.getPermissions().isColonyMember(player)) || !caster.canHarmPlayer(player);
        }
        UUID owner = target instanceof OwnableEntity pet ? pet.getOwnerUUID() : target instanceof ISummon summon ? summon.getOwnerUUID() : null;
        if (owner == null) {
            return false;
        }
        if (owner.equals(caster.getUUID()) || own.stream().anyMatch(c -> c.getPermissions().getPlayers().containsKey(owner))) {
            return true;
        }
        Player online = caster.server.getPlayerList().getPlayer(owner);
        return online != null && spares(caster, colony, online, false);
    }

    /** Living things within {@code radius} of the line. */
    public static List<LivingEntity> along(ServerLevel level, Vec3 from, Vec3 to, double radius) {
        return level.getEntitiesOfClass(LivingEntity.class, new AABB(from, to).inflate(radius), e -> {
            AABB box = e.getBoundingBox().inflate(radius);
            return e.isAlive() && (box.contains(from) || box.clip(from, to).isPresent());
        });
    }
}
