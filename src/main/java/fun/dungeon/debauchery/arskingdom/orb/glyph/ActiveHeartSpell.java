package fun.dungeon.debauchery.arskingdom.orb.glyph;

/** A heart spell in progress. */
public interface ActiveHeartSpell {
    /** Runs one server tick; returns false once the spell is over. */
    boolean tick();

    /** The spell is over, on its own or cut short. Called once. */
    default void end() {
    }
}
