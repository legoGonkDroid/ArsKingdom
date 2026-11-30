package fun.dungeon.debauchery.arskingdom.building;

import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.api.colony.buildings.IBuilding;
import com.minecolonies.api.colony.buildings.modules.IAssignsJob;
import com.minecolonies.core.colony.jobs.AbstractJobCrafter;
import java.util.HashMap;
import java.util.Map;
import java.util.function.IntPredicate;
import net.minecraft.core.BlockPos;

/**
 * Which worker of a machine hall is using which machine (one worker per machine). Without this a worker would treat a
 * coworker's running craft as leftovers and take it apart. In memory only: after a restart everyone starts unclaimed, and
 * what is left on the machines is recovered as after any interruption. A worker holds at most one machine, and a claim
 * counts only while {@code active} accepts its worker (still employed here, with an order in hand), so a fired, dead or idle
 * worker never blocks a machine.
 */
public final class MachineClaims {
    private final Map<BlockPos, Integer> claims = new HashMap<>();
    private final IntPredicate active;

    public MachineClaims(IntPredicate active) {
        this.active = active;
    }

    /** Claims for a hall: a claim lasts while its citizen works in the building and has an order. */
    public static MachineClaims of(IBuilding building) {
        return new MachineClaims(id -> {
            for (IAssignsJob module : building.getModulesByType(IAssignsJob.class)) {
                for (ICitizenData citizen : module.getAssignedCitizen()) {
                    if (citizen.getId() == id) {
                        return citizen.getJob() instanceof AbstractJobCrafter<?, ?> job && job.getCurrentTask() != null;
                    }
                }
            }
            return false;
        });
    }

    /** Claims {@code pos} for the citizen, letting go of any machine it held. False if a coworker holds it. */
    public boolean claim(BlockPos pos, int citizenId) {
        if (heldByOther(pos, citizenId)) {
            return false;
        }
        release(citizenId);
        claims.put(pos.immutable(), citizenId);
        return true;
    }

    public void release(int citizenId) {
        claims.values().removeIf(id -> id == citizenId);
    }

    public boolean heldByOther(BlockPos pos, int citizenId) {
        Integer holder = claims.get(pos);
        return holder != null && holder != citizenId && active.test(holder);
    }

    /** Whether any coworker is using a machine. */
    public boolean othersBusy(int citizenId) {
        return claims.values().stream().anyMatch(id -> id != citizenId && active.test(id));
    }
}
