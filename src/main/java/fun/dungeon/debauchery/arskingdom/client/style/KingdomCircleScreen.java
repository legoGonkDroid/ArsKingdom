package fun.dungeon.debauchery.arskingdom.client.style;

import com.hollingsworth.arsnouveau.api.documentation.DocClientUtils;
import com.hollingsworth.arsnouveau.client.gui.BookSlider;
import com.hollingsworth.arsnouveau.client.gui.book.BaseBook;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import fun.dungeon.debauchery.arskingdom.building.modules.StyleModuleView;
import fun.dungeon.debauchery.arskingdom.client.orb.KingdomCircle;
import fun.dungeon.debauchery.arskingdom.network.StyleEdit;
import fun.dungeon.debauchery.arskingdom.style.CircleStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Checkbox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/**
 * The kingdom's casting circle (Heart spells), set up as on Ars Zero's casting-circle page: on or off, which rings show, the symbol in the
 * middle (the spell's school, none, or one picked), how fast it turns and how long it takes to fade in, with a live preview in the
 * kingdom's color. No color or placement: the colony's color, and fixed spots. Our own screen; it needs Ars Zero's model to draw. Client only.
 */
public class KingdomCircleScreen extends BaseBook {
    private final StyleModuleView view;
    private final boolean mayEdit;
    private final @Nullable Screen parent;
    private boolean enabled;
    private final Set<String> rings;
    private boolean symbolAuto;
    private Optional<String> symbol;
    private float speed;
    private int fadeIn;
    private int age;

    public KingdomCircleScreen(StyleModuleView view, boolean mayEdit, @Nullable Screen parent) {
        this.view = view;
        this.mayEdit = mayEdit;
        this.parent = parent;
        CircleStyle style = view.style.circle();
        this.enabled = style.enabled();
        this.rings = new TreeSet<>(style.rings());
        this.symbolAuto = style.symbolAuto();
        this.symbol = style.symbol();
        this.speed = style.speed();
        this.fadeIn = style.fadeInTicks();
    }

    private CircleStyle style() {
        return CircleStyle.of(enabled, rings, symbolAuto, symbol, speed, fadeIn);
    }

    private static Component ring(String bone) {
        return Component.translatable("com.ars_kingdom.gui.circle.ring." + bone);
    }

    private Component symbolLabel() {
        Component name = symbolAuto ? Component.translatable("com.ars_kingdom.gui.circle.symbol.auto")
                : symbol.map(s -> Component.translatable("com.ars_kingdom.gui.circle.symbol." + s))
                .orElse(Component.translatable("com.ars_kingdom.gui.circle.symbol.none"));
        return Component.translatable("com.ars_kingdom.gui.circle.symbol", name);
    }

    /** Auto, None, then each school, round and round. */
    private void nextSymbol(Button button) {
        List<Optional<String>> order = new ArrayList<>();
        order.add(Optional.empty());
        CircleStyle.SYMBOLS.forEach(s -> order.add(Optional.of(s)));
        if (symbolAuto) {
            symbolAuto = false;
            symbol = Optional.empty();
        } else {
            int at = order.indexOf(symbol);
            if (at == order.size() - 1) {
                symbolAuto = true;
                symbol = Optional.empty();
            } else {
                symbol = order.get(at + 1);
            }
        }
        button.setMessage(symbolLabel());
    }

    @Override
    public void init() {
        super.init();
        int left = bookLeft + LEFT_PAGE_OFFSET + 4;
        int y = bookTop + 34;
        addRenderableWidget(Checkbox.builder(Component.translatable("com.ars_kingdom.gui.circle.enabled"), font).pos(left, y).selected(enabled)
                .onValueChange((box, on) -> enabled = on).build()).active = mayEdit;
        y += 22;
        for (String bone : CircleStyle.RINGS) {
            addRenderableWidget(Checkbox.builder(ring(bone), font).pos(left, y).selected(rings.contains(bone)).onValueChange((box, on) -> {
                if (on) {
                    rings.add(bone);
                } else {
                    rings.remove(bone);
                }
            }).build()).active = mayEdit;
            y += 13;
        }
        int right = bookLeft + RIGHT_PAGE_OFFSET + 9;
        addRenderableWidget(Button.builder(symbolLabel(), this::nextSymbol).bounds(right, bookTop + 104, 100, 18).build()).active = mayEdit;
        addRenderableWidget(new BookSlider(right, bookTop + 132, 100, 20, Component.translatable("com.ars_kingdom.gui.circle.speed"), Component.empty(),
                CircleStyle.MIN_SPEED, CircleStyle.MAX_SPEED, speed, 0.1, 1, true, v -> speed = v.floatValue())).active = mayEdit;
        addRenderableWidget(new BookSlider(right, bookTop + 154, 100, 20, Component.translatable("com.ars_kingdom.gui.circle.fade_in"), Component.empty(),
                0, CircleStyle.MAX_FADE_IN, fadeIn, 1, 0, true, v -> {
                    fadeIn = v.intValue();
                    age = 0;
                })).active = mayEdit;
        addBackButton(parent);
        if (mayEdit) {
            addSaveButton(b -> PacketDistributor.sendToServer(new StyleEdit(view.getColony().getDimension(), view.getColony().getID(),
                    view.style.timelines(), style())));
        }
    }

    @Override
    public void tick() {
        super.tick();
        age++;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        super.render(graphics, mouseX, mouseY, partialTicks);
        DocClientUtils.drawHeader(Component.translatable("com.ars_kingdom.gui.circle"), graphics, bookLeft + LEFT_PAGE_OFFSET, bookTop + PAGE_TOP_OFFSET,
                ONE_PAGE_WIDTH, mouseX, mouseY, partialTicks);
        if (!KingdomCircle.available()) {
            return;
        }
        // The preview: tilted towards the viewer, in the kingdom's color, with the fire school standing in for an auto symbol.
        PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.translate(bookLeft + RIGHT_PAGE_OFFSET + ONE_PAGE_WIDTH / 2F, bookTop + 62, 150);
        pose.scale(20, -20, 20);
        pose.mulPose(Axis.XP.rotationDegrees(-55));
        KingdomCircle.render(pose, graphics.bufferSource(), style(), "fire", 2F, age + partialTicks, view.color);
        graphics.flush();
        pose.popPose();
    }
}
