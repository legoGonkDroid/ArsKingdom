package fun.dungeon.debauchery.arskingdom.battlemage;

import com.minecolonies.api.entity.citizen.VisibleCitizenStatus;
import net.minecraft.resources.ResourceLocation;

/**
 * Citizen status icons. MineColonies numbers statuses in creation order, so they are created during mod construction
 * on both sides, never lazily.
 */
public final class BattlemageStatus {
    public static final VisibleCitizenStatus UNEQUIPPED = new VisibleCitizenStatus(
            // Our own icon (tools/gen_status_icons.py): Ars's spellbook textures are 3D model sheets, not icons.
            ResourceLocation.fromNamespaceAndPath("ars_kingdom", "textures/icons/battlemage_unequipped.png"),
            "com.ars_kingdom.gui.visiblestatus.unequipped", true);

    private BattlemageStatus() {
    }

    /** Forces class loading (and so status numbering) at a fixed point. */
    public static void init() {
    }
}
