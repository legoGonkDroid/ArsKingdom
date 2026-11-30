package fun.dungeon.debauchery.arskingdom.client;

import com.ldtteam.blockui.controls.Text;
import com.minecolonies.core.client.gui.AbstractModuleWindow;
import fun.dungeon.debauchery.arskingdom.ArsKingdom;
import fun.dungeon.debauchery.arskingdom.building.modules.SourceStoreModuleView;
import net.minecraft.network.chat.Component;

/** The Sanctum's source tab window. Client only. */
public class WindowSourceStore extends AbstractModuleWindow<SourceStoreModuleView> {
    public WindowSourceStore(SourceStoreModuleView view) {
        super(view, ArsKingdom.id("gui/layouthuts/layoutsourcestore.xml"));
    }

    @Override
    public void onOpened() {
        super.onOpened();
        SourceStoreModuleView v = moduleView;
        set("stored", Component.translatable("com.ars_kingdom.gui.sourcestore.stored", String.format("%,d", v.amount), String.format("%,d", v.capacity)));
        set("heart", Component.translatable(v.hasHeart ? "com.ars_kingdom.gui.sourcestore.heart" : "com.ars_kingdom.gui.sourcestore.noheart"));
        set("percoal", Component.translatable("com.ars_kingdom.gui.sourcestore.percoal", String.format("%,d", v.perCoal)));
        set("perpie", Component.translatable("com.ars_kingdom.gui.sourcestore.perpie", String.format("%,d", v.perPie)));
        set("queue", Component.translatable("com.ars_kingdom.gui.sourcestore.queue", v.queue));
    }

    private void set(String id, Component text) {
        Text pane = findPaneOfTypeByID(id, Text.class);
        if (pane != null) {
            pane.setText(text);
        }
    }
}
