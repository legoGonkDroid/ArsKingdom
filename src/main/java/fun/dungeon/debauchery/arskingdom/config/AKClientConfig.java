package fun.dungeon.debauchery.arskingdom.config;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Client config: where the orb's source bar is drawn. */
public final class AKClientConfig {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.IntValue ORB_HUD_X;
    public static final ModConfigSpec.IntValue ORB_HUD_Y;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.comment("The source bar shown while charging an orb.").push("orb_hud");
        ORB_HUD_X = b.comment("Pixels right of the middle of the screen.").defineInRange("x_offset", 0, -4000, 4000);
        ORB_HUD_Y = b.comment("Pixels above its usual place over the hotbar.").defineInRange("y_offset", 0, -4000, 4000);
        b.pop();
        SPEC = b.build();
    }

    private AKClientConfig() {
    }
}
