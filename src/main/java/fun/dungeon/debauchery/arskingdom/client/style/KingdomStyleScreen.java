package fun.dungeon.debauchery.arskingdom.client.style;

import com.hollingsworth.arsnouveau.api.documentation.DocAssets;
import com.hollingsworth.arsnouveau.api.documentation.DocClientUtils;
import com.hollingsworth.arsnouveau.api.particle.configurations.ParticleConfigWidgetProvider;
import com.hollingsworth.arsnouveau.api.particle.configurations.properties.ColorProperty;
import com.hollingsworth.arsnouveau.api.particle.timelines.IParticleTimeline;
import com.hollingsworth.arsnouveau.api.particle.timelines.IParticleTimelineType;
import com.hollingsworth.arsnouveau.api.particle.timelines.TimelineMap;
import com.hollingsworth.arsnouveau.api.registry.ParticleTimelineRegistry;
import com.hollingsworth.arsnouveau.api.spell.AbstractEffect;
import com.hollingsworth.arsnouveau.client.gui.book.BaseBook;
import com.hollingsworth.arsnouveau.client.gui.book.ParticlePreviewWidget;
import com.hollingsworth.arsnouveau.client.gui.book.PropWidgetList;
import com.hollingsworth.arsnouveau.client.gui.buttons.ClearButton;
import com.hollingsworth.arsnouveau.client.gui.buttons.GuiImageButton;
import com.hollingsworth.arsnouveau.client.gui.buttons.GuiSpellSlot;
import com.hollingsworth.arsnouveau.client.gui.buttons.PropertyButton;
import com.hollingsworth.arsnouveau.client.gui.buttons.SelectableButton;
import com.hollingsworth.arsnouveau.client.gui.documentation.DocEntryButton;
import fun.dungeon.debauchery.arskingdom.building.modules.StyleModuleView;
import fun.dungeon.debauchery.arskingdom.mixin.PropWidgetListAccessor;
import fun.dungeon.debauchery.arskingdom.network.StyleEdit;
import fun.dungeon.debauchery.arskingdom.orb.spell.HeartForm;
import fun.dungeon.debauchery.arskingdom.style.KingdomStyles;
import com.hollingsworth.arsnouveau.client.particle.ParticleColor;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/**
 * The kingdom's spell style, edited like a spellbook's style page: groups of style entries down the book's edge (battlemages, lights,
 * Heart spells, the effects in Heart spells) in place of spell slots, Ars's own property lists and editors on the pages, and its live
 * preview. Color properties are left out: the kingdom's spells keep their colony's (or school's) color whatever is set. Only the owner and
 * officers get Save and Clear; others can look and preview. Client only.
 */
public class KingdomStyleScreen extends BaseBook {
    /** A tab down the book's edge: the style entries it shows. */
    private record Group(Component name, List<IParticleTimelineType<?>> types) {
    }

    private static final int ROWS = 9;

    private final StyleModuleView view;
    private final boolean mayEdit;
    private final @Nullable Screen parent;
    private final List<Group> groups;
    private final TimelineMap.MutableTimelineMap timelines;
    private int group;
    private List<PropWidgetList> lists = new ArrayList<>();
    /** Each list's style entry, and the header naming it (the glyph it belongs to). */
    private final Map<PropWidgetList, IParticleTimelineType<?>> typeOf = new IdentityHashMap<>();
    private final Map<PropWidgetList, DocEntryButton> headers = new IdentityHashMap<>();
    /** Ars's preview plays one entry at a time: the rest of this tab's wait here. */
    private final java.util.ArrayDeque<IParticleTimeline<?>> previewQueue = new java.util.ArrayDeque<>();
    private final List<AbstractWidget> rightPage = new ArrayList<>();
    private final Map<AbstractWidget, Boolean> hiddenByPreview = new IdentityHashMap<>();
    private @Nullable ParticleConfigWidgetProvider editor;
    private ParticlePreviewWidget preview;
    private GuiImageButton up;
    private GuiImageButton down;
    private GuiImageButton previewButton;
    private SelectableButton expandButton;
    private boolean expanded;
    private int rowOffset;
    private boolean more;

    public KingdomStyleScreen(StyleModuleView view, boolean mayEdit, @Nullable Screen parent) {
        this.view = view;
        this.mayEdit = mayEdit;
        this.parent = parent;
        this.timelines = view.style.timelines().mutable();
        this.groups = groups();
    }

    /** Battlemages (their attack and heal forms), lights, Heart spell forms, and every effect that can follow a Heart form. */
    private static List<Group> groups() {
        List<IParticleTimelineType<?>> heart = new ArrayList<>();
        List<IParticleTimelineType<?>> effects = new ArrayList<>();
        for (IParticleTimelineType<?> type : ParticleTimelineRegistry.PARTICLE_TIMELINE_REGISTRY) {
            if (type.getSpellPart() instanceof HeartForm) {
                heart.add(type);
            } else if (type.getSpellPart() instanceof AbstractEffect && type != ParticleTimelineRegistry.LIGHT_TIMELINE.get()) {
                effects.add(type);
            }
        }
        List<Group> groups = new ArrayList<>();
        groups.add(new Group(Component.translatable("com.ars_kingdom.gui.style.group.battlemages"),
                List.of(ParticleTimelineRegistry.PROJECTILE_TIMELINE.get(), ParticleTimelineRegistry.SELF_TIMELINE.get())));
        groups.add(new Group(Component.translatable("com.ars_kingdom.gui.style.group.lights"), List.of(ParticleTimelineRegistry.LIGHT_TIMELINE.get())));
        if (!heart.isEmpty()) {
            heart.add(ParticleTimelineRegistry.PROJECTILE_TIMELINE.get());   // Heart Rain's drops (the same entry as the battlemages')
            groups.add(new Group(Component.translatable("com.ars_kingdom.gui.style.group.heart"), heart));
        }
        groups.add(new Group(Component.translatable("com.ars_kingdom.gui.style.group.effects"), effects));
        return groups;
    }

    private List<IParticleTimelineType<?>> types() {
        return groups.get(group).types();
    }

    @Override
    public void init() {
        super.init();
        rightPage.clear();
        editor = null;
        if (preview == null) {
            preview = new ParticlePreviewWidget(bookLeft + RIGHT_PAGE_OFFSET, bookTop + PAGE_TOP_OFFSET, ONE_PAGE_WIDTH, ONE_PAGE_HEIGHT);
        } else {
            preview.setX(bookLeft + RIGHT_PAGE_OFFSET);
            preview.setY(bookTop + PAGE_TOP_OFFSET);
        }
        up = addRenderableWidget(new GuiImageButton(bookLeft + LEFT_PAGE_OFFSET + 87, bookBottom - 30, DocAssets.BUTTON_UP, b -> scroll(-1))
                .withHoverImage(DocAssets.BUTTON_UP_HOVER));
        down = addRenderableWidget(new GuiImageButton(bookLeft + LEFT_PAGE_OFFSET + 103, bookBottom - 30, DocAssets.BUTTON_DOWN, b -> scroll(1))
                .withHoverImage(DocAssets.BUTTON_DOWN_HOVER));
        expandButton = addRenderableWidget(new SelectableButton(bookLeft + LEFT_PAGE_OFFSET + 12, bookBottom - 30, DocAssets.EXPAND_ICON,
                DocAssets.COLLAPSE_ICON, b -> {
                    expanded = !expanded;
                    expandButton.isSelected = expanded;
                    layout();
                }));
        expandButton.withTooltip(Component.translatable("ars_nouveau.expand_button"));
        expandButton.isSelected = expanded;
        previewButton = addRenderableWidget(new GuiImageButton(bookLeft + LEFT_PAGE_OFFSET + 35, bookBottom - 31, DocAssets.TEST_ICON, b -> playPreview())
                .withTooltip(Component.translatable("ars_nouveau.preview")));
        addBackButton(parent);
        if (mayEdit) {
            addRenderableWidget(new ClearButton(bookRight - 129, bookBottom - 13, Component.translatable("ars_nouveau.spell_book_gui.clear"), b -> clear()));
            addSaveButton(b -> PacketDistributor.sendToServer(new StyleEdit(view.getColony().getDimension(), view.getColony().getID(),
                    timelines.immutable(), view.style.circle())));
        }
        for (int i = 0; i < groups.size(); i++) {
            int index = i;
            GuiSpellSlot tab = new GuiSpellSlot(bookLeft + 281, bookTop - 1 + 15 * (i + 1), i, groups.get(i).name().getString(), b -> selectGroup(index));
            tab.isSelected = i == group;
            addRenderableWidget(tab);
        }
        buildLists();
    }

    private void selectGroup(int index) {
        if (index != group) {
            group = index;
            rowOffset = 0;
            previewQueue.clear();
            preview.dismiss();
            rebuildWidgets();
        }
    }

    private void buildLists() {
        lists = new ArrayList<>();
        typeOf.clear();
        headers.clear();
        for (IParticleTimelineType<?> type : types()) {
            PropWidgetList list = new PropWidgetList(bookLeft + LEFT_PAGE_OFFSET + 13, bookLeft + RIGHT_PAGE_OFFSET, bookTop + PAGE_TOP_OFFSET,
                    this::onPropertySelected, b -> refreshLists(), null);
            lists.add(list);
            typeOf.put(list, type);
            headers.put(list, new DocEntryButton(bookLeft + LEFT_PAGE_OFFSET, 0, type.getSpellPart().glyphItem.getDefaultInstance(),
                    Component.translatable(type.getSpellPart().getLocaleName()), b -> {
                    }));
        }
        refreshLists();
    }

    /** (Re)builds each entry's property buttons from the timelines, without the color ones. */
    private void refreshLists() {
        for (PropWidgetList list : lists) {
            PropWidgetListAccessor access = (PropWidgetListAccessor) list;
            removeWidget(headers.get(list));
            access.ars_kingdom$buttons().forEach(this::removeWidget);
            list.init(timelines.getOrCreate(typeOf.get(list)).getProperties());
            List<PropertyButton> buttons = new ArrayList<>(access.ars_kingdom$buttons());
            buttons.removeIf(isColor());
            access.ars_kingdom$setButtons(buttons);
            addRenderableWidget(headers.get(list));
            buttons.forEach(this::addRenderableWidget);
        }
        layout();
    }

    /** A color property, or anything under one. */
    private static Predicate<PropertyButton> isColor() {
        return button -> {
            for (PropertyButton b = button; b != null; b = b.parent) {
                if (b.property instanceof ColorProperty) {
                    return true;
                }
            }
            return false;
        };
    }

    private void layout() {
        List<AbstractWidget> all = new ArrayList<>();
        for (PropWidgetList list : lists) {
            PropWidgetListAccessor access = (PropWidgetListAccessor) list;
            all.add(headers.get(list));
            all.addAll(access.ars_kingdom$buttons());
        }
        List<AbstractWidget> shown = all.stream().filter(w -> !(w instanceof PropertyButton b) || expanded || b.isExpanded() || b.nestLevel == 0).toList();
        if (rowOffset >= shown.size()) {
            rowOffset = 0;
        }
        for (AbstractWidget widget : all) {
            widget.active = false;
            widget.visible = false;
            if (widget instanceof PropertyButton b) {
                b.showMarkers = !expanded;
            }
        }
        for (int i = 0; i < Math.min(ROWS, shown.size() - rowOffset); i++) {
            AbstractWidget widget = shown.get(rowOffset + i);
            widget.setY(bookTop + 36 + 13 * i);
            widget.active = true;
            widget.visible = true;
        }
        more = rowOffset + ROWS < shown.size();
        up.visible = up.active = rowOffset > 0;
        down.visible = down.active = more;
        previewButton.visible = previewButton.active = types().stream().anyMatch(IParticleTimelineType::hasPreview);
    }

    private void scroll(int by) {
        if (by > 0 ? more : rowOffset > 0) {
            rowOffset += by;
            layout();
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (editor != null && mouseX >= editor.x && mouseX < editor.x + editor.width && mouseY >= editor.y && mouseY < editor.y + editor.height
                && editor.mouseScrolled(mouseX, mouseY, scrollX, scrollY)) {
            return true;
        }
        scroll(scrollY < 0 ? 1 : -1);
        return true;
    }

    private void onPropertySelected(PropertyButton button) {
        previewQueue.clear();
        preview.dismiss();
        clearRightPage();
        editor = button.property.buildWidgets(bookLeft + RIGHT_PAGE_OFFSET, bookTop + PAGE_TOP_OFFSET, ONE_PAGE_WIDTH, ONE_PAGE_HEIGHT);
        List<AbstractWidget> widgets = new ArrayList<>();
        editor.addWidgets(widgets);
        widgets.forEach(w -> {
            rightPage.add(w);
            addRenderableWidget(w);
        });
        layout();
    }

    private void clearRightPage() {
        rightPage.forEach(this::removeWidget);
        rightPage.clear();
        editor = null;
    }

    private void playPreview() {
        previewQueue.clear();
        for (IParticleTimelineType<?> type : types()) {
            if (type.hasPreview()) {
                previewQueue.add(KingdomStyles.recolor(timelines.getOrCreate(type), ParticleColor.fromInt(view.color)));   // as the kingdom will see it
            }
        }
        preview.dismiss();
        playNext();
    }

    private void playNext() {
        IParticleTimeline<?> next = previewQueue.poll();
        if (next != null) {
            preview.play(next);
        }
    }

    private boolean previewing() {
        return preview.isPlaying() || !previewQueue.isEmpty();
    }

    /** Back to Ars's defaults for the entries on this tab (saved with Save). */
    private void clear() {
        types().forEach(timelines::remove);
        previewQueue.clear();
        preview.dismiss();
        clearRightPage();
        lists.forEach(PropWidgetList::resetSelected);
        refreshLists();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        boolean previewing = previewing();
        for (AbstractWidget widget : rightPage) {
            if (previewing) {
                hiddenByPreview.putIfAbsent(widget, widget.visible);
                widget.visible = false;
            } else if (hiddenByPreview.containsKey(widget)) {
                widget.visible = hiddenByPreview.get(widget);
            }
        }
        if (!previewing) {
            hiddenByPreview.clear();
        }
        super.render(graphics, mouseX, mouseY, partialTicks);
        preview.render(graphics, mouseX, mouseY, partialTicks);
        DocClientUtils.drawHeader(groups.get(group).name(), graphics, bookLeft + LEFT_PAGE_OFFSET, bookTop + PAGE_TOP_OFFSET, ONE_PAGE_WIDTH,
                mouseX, mouseY, partialTicks);
        if (editor != null && !previewing) {
            editor.render(graphics, mouseX, mouseY, partialTicks);
        }
    }

    @Override
    public void drawBackgroundElements(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        super.drawBackgroundElements(graphics, mouseX, mouseY, partialTicks);
        if (editor != null && !previewing()) {
            editor.renderBg(graphics, mouseX, mouseY, partialTicks);
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (editor != null) {
            editor.tick();
        }
        preview.tick();
        if (!preview.isPlaying()) {
            playNext();
        }
    }
}
