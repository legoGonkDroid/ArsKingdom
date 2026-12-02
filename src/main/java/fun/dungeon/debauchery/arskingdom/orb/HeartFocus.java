package fun.dungeon.debauchery.arskingdom.orb;

import fun.dungeon.debauchery.arskingdom.style.CircleStyle;
import net.minecraft.sounds.SoundEvent;
import org.jetbrains.annotations.Nullable;

/**
 * The entity that shows a heart spell (the beam, the sword). Clients play its sounds from these: the charge hum and tier chimes until it
 * fires, then, if it has one, its loop. (The fire sound is the spell's style's, played by the server: {@code HeartLook}.)
 */
public interface HeartFocus {
    /** The tier reached (0 until the first). */
    int tier();

    /** Whether it has gone off. */
    boolean fired();

    /** Server: the casting circle's style, and the spell's school for its auto symbol ("" for none). */
    void setCircle(CircleStyle style, String school);

    /** Played while it fires, or null. */
    default @Nullable SoundEvent firingLoop() {
        return null;
    }
}
