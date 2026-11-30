package fun.dungeon.debauchery.arskingdom.source;

import java.util.List;
import net.minecraft.core.BlockPos;

/**
 * How overflow from the Heart is shared out among the colony's jars (config {@code overflow_algorithm}). To add one, add a
 * constant and implement {@link #distribute}; the config picks it up by name. Kept free of world code so it can be gametested.
 */
public enum OverflowAlgorithm {
    /** No overflow: a full Heart just stops the keeper. */
    NONE {
        @Override
        public int distribute(Turn turn, List<? extends Jar> jars, int amount, int perJar) {
            return 0;
        }
    },

    /** Each jar in turn gets {@code perJar} (less if it fills up first), in a fixed order, then the next one. */
    ROUND_ROBIN {
        @Override
        public int distribute(Turn turn, List<? extends Jar> jars, int amount, int perJar) {
            if (jars.isEmpty()) {
                return 0;
            }
            int index = indexFrom(jars, turn.current);
            if (turn.left <= 0 || turn.current == null || !jars.get(index).pos().equals(turn.current)) {
                turn.left = perJar;                     // a new turn (first jar ever, or the current one is gone)
            }
            int placed = 0, full = 0;
            while (placed < amount && full < jars.size()) {
                Jar jar = jars.get(index);
                int want = Math.min(turn.left, amount - placed);
                int got = want <= 0 ? 0 : jar.add(Math.min(want, jar.room()));
                placed += got;
                turn.left -= got;
                full = got > 0 ? 0 : full + 1;
                turn.current = jar.pos();
                if (turn.left <= 0 || got < want) {     // its share is done, or it is full: next jar
                    index = (index + 1) % jars.size();
                    turn.current = jars.get(index).pos();
                    turn.left = perJar;
                }
            }
            return placed;
        }

        /** The current jar, or the one after its place in the order if it is gone. */
        private int indexFrom(List<? extends Jar> jars, BlockPos current) {
            for (int i = 0; current != null && i < jars.size(); i++) {
                if (jars.get(i).pos().compareTo(current) >= 0) {
                    return i;
                }
            }
            return 0;
        }
    };

    /** A jar that can take overflow. */
    public interface Jar {
        BlockPos pos();

        int room();

        /** Adds up to {@code amount}; returns how much went in. */
        int add(int amount);
    }

    /** Where a colony's distribution stands between calls. */
    public static final class Turn {
        BlockPos current;
        int left;
    }

    /** Puts up to {@code amount} into {@code jars} (sorted by position); returns how much was placed. */
    public abstract int distribute(Turn turn, List<? extends Jar> jars, int amount, int perJar);
}
