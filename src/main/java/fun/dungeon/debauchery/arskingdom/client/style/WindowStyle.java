package fun.dungeon.debauchery.arskingdom.client.style;

import com.ldtteam.blockui.controls.Button;
import com.ldtteam.blockui.controls.Text;
import com.minecolonies.api.colony.permissions.Rank;
import com.minecolonies.core.client.gui.AbstractModuleWindow;
import fun.dungeon.debauchery.arskingdom.ArsKingdom;
import fun.dungeon.debauchery.arskingdom.building.modules.StyleModuleView;
import fun.dungeon.debauchery.arskingdom.compat.ArsZeroBridge;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/** The Sanctum's Style tab: what the kingdom's style covers, and the buttons that open its editors. Client only. */
public class WindowStyle extends AbstractModuleWindow<StyleModuleView> {
    public WindowStyle(StyleModuleView view) {
        super(view, ArsKingdom.id("gui/layouthuts/layoutstyle.xml"));
        registerButton("editSpells", () -> KingdomStyleScreens.openSpells(moduleView, mayEdit()));
        registerButton("editCircle", () -> KingdomStyleScreens.openCircle(moduleView, mayEdit()));
    }

    /** Owners and officers; the server checks again when a change comes in. */
    private boolean mayEdit() {
        var player = Minecraft.getInstance().player;
        Rank rank = player == null ? null : moduleView.getColony().getPermissions().getRank(player.getUUID());
        return rank != null && rank.isColonyManager();
    }

    @Override
    public void onOpened() {
        super.onOpened();
        Text changed = findPaneOfTypeByID("changed", Text.class);
        if (changed != null) {
            changed.setText(Component.translatable(moduleView.style.version() == 0 ? "com.ars_kingdom.gui.style.default"
                    : "com.ars_kingdom.gui.style.custom"));
        }
        Button circle = findPaneOfTypeByID("editCircle", Button.class);
        if (circle != null && !ArsZeroBridge.installed()) {
            circle.hide();
        }
        Text readonly = findPaneOfTypeByID("readonly", Text.class);
        if (readonly != null && mayEdit()) {
            readonly.hide();
        }
    }
}
