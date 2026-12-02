package fun.dungeon.debauchery.arskingdom.client.orb;

import fun.dungeon.debauchery.arskingdom.network.OrbState;

/** The player's own charge as the server last sent it. Holds no client classes: the packet handlers name it on both sides. */
public final class ClientOrbState {
    private static OrbState state = OrbState.IDLE;
    /** Client ticks since {@link #state} arrived. */
    private static int age;

    private ClientOrbState() {
    }

    public static void accept(OrbState received) {
        state = received;
        age = 0;
    }

    public static void reset() {
        accept(OrbState.IDLE);
    }

    static void tick() {
        age++;
    }

    public static OrbState get() {
        return state;
    }

    static int age() {
        return age;
    }
}
