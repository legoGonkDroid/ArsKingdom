package fun.dungeon.debauchery.arskingdom.source;

import com.minecolonies.api.entity.citizen.VisibleCitizenStatus;
import net.minecraft.resources.ResourceLocation;

/**
 * The "needs source" status icon, shown by any citizen waiting for source (Imbuer, Artificer). MineColonies numbers statuses in creation order, so this is created during
 * mod construction on both sides, never lazily.
 */
public final class SourceStatus {
    public static final VisibleCitizenStatus NEEDS_SOURCE = new VisibleCitizenStatus(
            ResourceLocation.fromNamespaceAndPath("ars_nouveau", "textures/item/source_gem.png"),
            "com.ars_kingdom.gui.visiblestatus.needs_source", true);

    private SourceStatus() {
    }

    /** Forces class loading (and so status numbering) at a fixed point. */
    public static void init() {
    }
}
