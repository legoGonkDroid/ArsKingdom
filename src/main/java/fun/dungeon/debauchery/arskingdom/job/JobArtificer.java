package fun.dungeon.debauchery.arskingdom.job;

import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.core.colony.jobs.AbstractJobCrafter;
import fun.dungeon.debauchery.arskingdom.ai.EntityAIWorkArtificer;

/** Artificer (Artificer's Hall): a crafter that runs real Enchanting Apparatuses. */
public class JobArtificer extends AbstractJobCrafter<EntityAIWorkArtificer, JobArtificer> {
    /** Why the Artificer can't work right now; read by the interaction validators (cleared when the cause goes away). */
    public enum Blocked { NONE, NO_APPARATUS, PEDESTALS, SOURCE }

    private Blocked blocked = Blocked.NONE;

    public JobArtificer(ICitizenData citizen) {
        super(citizen);
    }

    @Override
    public EntityAIWorkArtificer generateAI() {
        return new EntityAIWorkArtificer(this);
    }

    public Blocked getBlocked() {
        return blocked;
    }

    public void setBlocked(Blocked blocked) {
        this.blocked = blocked;
    }
}
