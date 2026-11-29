package fun.dungeon.debauchery.arskingdom.job;

import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.core.colony.jobs.AbstractJobCrafter;
import fun.dungeon.debauchery.arskingdom.ai.EntityAIWorkImbuer;

/** Imbuer (Imbuement Hall): a crafter that runs real Imbuement Chambers. */
public class JobImbuer extends AbstractJobCrafter<EntityAIWorkImbuer, JobImbuer> {
    /** Why the Imbuer can't work right now; read by the interaction validators (cleared when the cause goes away). */
    public enum Blocked { NONE, NO_CHAMBER, PEDESTALS }

    private Blocked blocked = Blocked.NONE;

    public JobImbuer(ICitizenData citizen) {
        super(citizen);
    }

    @Override
    public EntityAIWorkImbuer generateAI() {
        return new EntityAIWorkImbuer(this);
    }

    public Blocked getBlocked() {
        return blocked;
    }

    public void setBlocked(Blocked blocked) {
        this.blocked = blocked;
    }
}
