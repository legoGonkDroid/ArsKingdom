package fun.dungeon.debauchery.arskingdom.client.style;

import fun.dungeon.debauchery.arskingdom.building.modules.StyleModuleView;
import net.minecraft.client.Minecraft;

/** Opens the style editors from the Sanctum's Style tab. Client only. */
public final class KingdomStyleScreens {
    private KingdomStyleScreens() {
    }

    public static void openSpells(StyleModuleView view, boolean mayEdit) {
        Minecraft mc = Minecraft.getInstance();
        mc.setScreen(new KingdomStyleScreen(view, mayEdit, mc.screen));
    }

    public static void openCircle(StyleModuleView view, boolean mayEdit) {
        Minecraft mc = Minecraft.getInstance();
        mc.setScreen(new KingdomCircleScreen(view, mayEdit, mc.screen));
    }
}
