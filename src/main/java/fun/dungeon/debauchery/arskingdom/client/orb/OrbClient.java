package fun.dungeon.debauchery.arskingdom.client.orb;

import com.mojang.blaze3d.platform.InputConstants;
import fun.dungeon.debauchery.arskingdom.ArsKingdom;
import fun.dungeon.debauchery.arskingdom.network.OrbAction;
import fun.dungeon.debauchery.arskingdom.orb.HeartOrbItem;
import fun.dungeon.debauchery.arskingdom.orb.OrbCasting.Phase;
import fun.dungeon.debauchery.arskingdom.registry.AKEntities;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/** The orb's keys: hold Channel to charge, then Detonate or Cancel. Client only. */
public final class OrbClient {
    private static final String CATEGORY = "key.categories.ars_kingdom";
    public static final KeyMapping CHANNEL = key("orb_channel", GLFW.GLFW_KEY_H);
    public static final KeyMapping DETONATE = key("orb_detonate", GLFW.GLFW_KEY_Y);
    public static final KeyMapping CANCEL = key("orb_cancel", GLFW.GLFW_KEY_O);

    private static boolean channeling;
    private static boolean casting;

    private OrbClient() {
    }

    private static KeyMapping key(String name, int key) {
        return new KeyMapping("key.ars_kingdom." + name, KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, key, CATEGORY);
    }

    public static void init(IEventBus modBus) {
        modBus.addListener((RegisterKeyMappingsEvent event) -> {
            event.register(CHANNEL);
            event.register(DETONATE);
            event.register(CANCEL);
        });
        modBus.addListener((RegisterGuiLayersEvent event) ->
                event.registerAbove(VanillaGuiLayers.HOTBAR, ArsKingdom.id("orb_charge"), OrbHud::render));
        modBus.addListener((EntityRenderersEvent.RegisterRenderers event) ->
                event.registerEntityRenderer(AKEntities.HEART_BEAM.get(), HeartBeamRenderer::new));
        modBus.addListener((EntityRenderersEvent.RegisterRenderers event) ->
                event.registerEntityRenderer(AKEntities.HEART_SWORD.get(), HeartSwordRenderer::new));
        modBus.addListener((EntityRenderersEvent.RegisterRenderers event) ->
                event.registerEntityRenderer(AKEntities.HEART_RAIN.get(), HeartRainRenderer::new));
        NeoForge.EVENT_BUS.register(OrbClient.class);
        NeoForge.EVENT_BUS.register(BeamSounds.class);
    }

    private static void send(OrbAction.Kind kind) {
        PacketDistributor.sendToServer(new OrbAction(kind));
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        ClientOrbState.tick();
        boolean down = mc.screen == null && CHANNEL.isDown();       // opening a screen lets go of it
        boolean cast = ClientOrbState.get().phase() == Phase.CHARGING && ClientOrbState.get().cast();
        if (cast && (mc.screen != null || !mc.options.keyUse.isDown())) {
            send(OrbAction.Kind.RELEASE_CAST);                   // also when it was let go before the server's answer got here
        } else if (casting && !cast) {
            mc.options.keyUse.setDown(false);                    // ended while held (cancelled, put away): don't start again
        }
        casting = cast && mc.options.keyUse.isDown();
        if (down != channeling) {
            if (!down) {
                channeling = false;
                send(OrbAction.Kind.RELEASE);
            } else if (!cast && !HeartOrbItem.worn(mc.player).isEmpty()) {
                channeling = true;
                send(OrbAction.Kind.START);
            }
        }
        Phase phase = ClientOrbState.get().phase();
        if (phase == Phase.CHARGING) {
            mc.player.setSprinting(false);
        }
        while (DETONATE.consumeClick()) {
            if (phase == Phase.HELD) {
                send(OrbAction.Kind.DETONATE);
            }
        }
        while (CANCEL.consumeClick()) {
            if (phase == Phase.HELD || phase == Phase.CHARGING) {
                send(OrbAction.Kind.CANCEL);
            }
        }
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        ClientOrbState.reset();
        channeling = false;
        casting = false;
    }
}
