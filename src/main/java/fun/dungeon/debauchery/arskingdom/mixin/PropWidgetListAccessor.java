package fun.dungeon.debauchery.arskingdom.mixin;

import com.hollingsworth.arsnouveau.client.gui.book.PropWidgetList;
import com.hollingsworth.arsnouveau.client.gui.buttons.PropertyButton;
import java.util.List;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Ars's property list for one style entry keeps its buttons package-private; the kingdom style screen lays them out itself. Client. */
@Mixin(value = PropWidgetList.class, remap = false)
public interface PropWidgetListAccessor {
    @Accessor("allButtons")
    List<PropertyButton> ars_kingdom$buttons();

    @Accessor("allButtons")
    void ars_kingdom$setButtons(List<PropertyButton> buttons);
}
