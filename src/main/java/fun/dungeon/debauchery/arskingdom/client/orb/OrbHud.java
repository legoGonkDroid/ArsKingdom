package fun.dungeon.debauchery.arskingdom.client.orb;

import com.hollingsworth.arsnouveau.client.ClientInfo;
import fun.dungeon.debauchery.arskingdom.config.AKClientConfig;
import fun.dungeon.debauchery.arskingdom.network.OrbState;
import fun.dungeon.debauchery.arskingdom.orb.OrbCasting.Phase;
import java.text.NumberFormat;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * The Heart's source bar while an orb is charging or charged, in Ars's own mana bar. From left to right: the source that stays, what
 * the next tier will take (pulsing, red if there isn't enough), and what the spell has taken (white-pink). Client only.
 */
public final class OrbHud {
    private static final ResourceLocation BORDER = ResourceLocation.fromNamespaceAndPath("ars_nouveau", "textures/gui/manabar_gui_border.png");
    private static final ResourceLocation MANA = ResourceLocation.fromNamespaceAndPath("ars_nouveau", "textures/gui/manabar_gui_mana.png");
    private static final int BAR = 96;
    private static final int USED = 0xFFFFC8F0, NEXT = 0xFFC060, SHORT = 0xFF4040;

    private OrbHud() {
    }

    static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        OrbState s = ClientOrbState.get();
        if (mc.options.hideGui || mc.player == null || s.phase() != Phase.CHARGING && s.phase() != Phase.HELD || s.capacity() <= 0) {
            return;
        }
        Font font = mc.font;
        int cx = g.guiWidth() / 2 + AKClientConfig.ORB_HUD_X.get();
        int top = g.guiHeight() - 92 - AKClientConfig.ORB_HUD_Y.get();
        int left = cx - 54, barX = left + 9, barY = top + 9;

        // Lengths along the bar. The whole is the capacity (or what there is, if that is more).
        double whole = Math.max(s.capacity(), (double) s.amount() + s.used());
        int held = px(s.amount(), whole);
        int used = Math.min(BAR - held, Math.max(s.used() > 0 ? 1 : 0, px(s.used(), whole)));
        int next = s.phase() == Phase.CHARGING ? Math.min(held, Math.max(1, px(s.nextCost(), whole))) : 0;

        g.blit(BORDER, left, top, 0, 0, 108, 18, 256, 256);
        int scroll = (int) (((ClientInfo.ticksInGame + delta.getGameTimeDeltaTicks()) / 3 % 33)) * 6;
        g.blit(MANA, barX, barY, 0, scroll, held, 6, 256, 256);
        g.fill(barX + held, barY, barX + held + used, barY + 6, USED);
        if (next > 0) {
            float partial = delta.getGameTimeDeltaPartialTick(false);
            int alpha = (int) (110 + 90 * Mth.sin((ClientOrbState.age() + ClientInfo.ticksInGame + partial) * 0.25f));
            g.fill(barX + held - next, barY, barX + held, barY + 6, alpha << 24 | (s.stalled() ? SHORT : NEXT));
        }
        g.blit(BORDER, left, top + 1, 0, 18, 108, 20, 256, 256);

        NumberFormat n = NumberFormat.getIntegerInstance();
        float shownTimer = Math.min(s.timerMax(), s.timer() + ClientOrbState.age());
        g.drawCenteredString(font, Component.translatable("com.ars_kingdom.orb.hud.title", s.colony(), s.tier()), cx, top - 22, 0xFFE6B8FF);
        g.drawCenteredString(font, Component.translatable("com.ars_kingdom.orb.hud.stored", n.format(s.amount()), n.format(s.capacity())), cx, top - 11, 0xFFFFFFFF);
        int below = top + 20;
        if (s.phase() == Phase.CHARGING) {
            boolean stalled = s.stalled();
            g.drawCenteredString(font, Component.translatable(stalled ? "com.ars_kingdom.orb.hud.stalled" : "com.ars_kingdom.orb.hud.charging",
                    n.format(s.used()), n.format(s.nextCost())), cx, below, stalled ? 0xFFFF6060 : 0xFFFFD890);
        } else {
            String seconds = String.format("%.1f", Math.max(0, s.timerMax() - shownTimer) / 20f);
            g.drawCenteredString(font, Component.translatable("com.ars_kingdom.orb.hud.held", n.format(s.used()), seconds,
                    OrbClient.DETONATE.getTranslatedKeyMessage(), OrbClient.CANCEL.getTranslatedKeyMessage()), cx, below, 0xFFFFD890);
        }
        // Progress towards the next tier, or towards going off.
        int progress = s.timerMax() <= 0 ? 0 : (int) (BAR * shownTimer / s.timerMax());
        g.fill(barX, top + 17, barX + BAR, top + 18, 0x80000000);
        g.fill(barX, top + 17, barX + (s.phase() == Phase.HELD ? BAR - progress : progress), top + 18, 0xFFFFD890);
    }

    private static int px(double value, double whole) {
        return (int) Mth.clamp(Math.round(BAR * value / whole), 0, BAR);
    }
}
