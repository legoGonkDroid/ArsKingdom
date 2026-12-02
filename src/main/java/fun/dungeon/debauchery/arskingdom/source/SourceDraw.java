package fun.dungeon.debauchery.arskingdom.source;

import java.util.HashMap;
import fun.dungeon.debauchery.arskingdom.colony.ColonyKey;
import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.interactionhandling.ChatPriority;
import com.minecolonies.api.entity.citizen.VisibleCitizenStatus;
import com.minecolonies.core.colony.interactionhandling.StandardInteraction;
import fun.dungeon.debauchery.arskingdom.config.AKConfig;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.network.chat.Component;

/**
 * Drawing source from the colony store for crafting (M3a): a strict FIFO queue per colony. Only the head of the queue
 * can be granted, even if a smaller request behind it would fit; callers poll again about every 5 s. The queue lives
 * in memory: after a restart citizens simply queue again.
 *
 * <p>Entries not polled for 30 s, or whose citizen lost its job, are dropped, so a stuck citizen can't block the queue.
 * Battlemage refills don't queue at all ({@link ColonySourceStore#takeUpTo}).
 */
public final class SourceDraw {
    /** An entry not polled for this long is dropped. */
    public static final long STALE_TICKS = 30 * 20;

    public enum Status { GRANTED, WAITING, NO_HEART, TOO_BIG }

    /** The outcome of a draw: the status, and while waiting, the 1-based queue position and how long it has waited. */
    public record Result(Status status, int position, long waitedTicks, int amount, int capacity) {
        public boolean granted() {
            return status == Status.GRANTED;
        }
    }

    private record Entry(int amount, long since, long lastPoll) {
    }

    private static final Map<ColonyKey, LinkedHashMap<Integer, Entry>> QUEUES = new HashMap<>();

    private SourceDraw() {
    }

    private static LinkedHashMap<Integer, Entry> queue(IColony colony) {
        return QUEUES.computeIfAbsent(ColonyKey.of(colony), k -> new LinkedHashMap<>());
    }

    /** Drops stale entries: not polled for {@link #STALE_TICKS}, or the citizen is gone or jobless. */
    private static void prune(IColony colony, LinkedHashMap<Integer, Entry> queue, long now) {
        Iterator<Map.Entry<Integer, Entry>> it = queue.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Integer, Entry> e = it.next();
            ICitizenData citizen = colony.getCitizenManager().getCivilian(e.getKey());
            if (now - e.getValue().lastPoll() > STALE_TICKS || citizen == null || citizen.getJob() == null) {
                it.remove();
            }
        }
    }

    /**
     * Asks for {@code amount} source for {@code citizenId}. Granted only at the head of the queue and only if the store
     * holds it all; the source is then taken at once and the entry leaves the queue.
     */
    public static Result tryDraw(IColony colony, int citizenId, int amount) {
        long now = colony.getWorld().getGameTime();
        int capacity = ColonySourceStore.capacity(colony);
        LinkedHashMap<Integer, Entry> queue = queue(colony);
        prune(colony, queue, now);
        if (amount <= 0) {
            queue.remove(citizenId);
            return new Result(Status.GRANTED, 0, 0, amount, capacity);
        }
        if (!ColonySourceStore.hasHeart(colony)) {
            queue.remove(citizenId);
            return new Result(Status.NO_HEART, 0, 0, amount, capacity);
        }
        if (amount > capacity) {
            queue.remove(citizenId);
            return new Result(Status.TOO_BIG, 0, 0, amount, capacity);
        }
        Entry entry = queue.get(citizenId);
        long since = entry == null ? now : entry.since();
        queue.put(citizenId, new Entry(amount, since, now));
        int position = 1;
        for (Integer id : queue.keySet()) {
            if (id == citizenId) {
                break;
            }
            position++;
        }
        if (position == 1 && ColonySourceStore.tryTake(colony, amount)) {
            queue.remove(citizenId);
            return new Result(Status.GRANTED, 0, now - since, amount, capacity);
        }
        return new Result(Status.WAITING, position, now - since, amount, capacity);
    }

    /** Leaves the queue (the craft was dropped). */
    public static void cancel(IColony colony, int citizenId) {
        LinkedHashMap<Integer, Entry> queue = QUEUES.get(ColonyKey.of(colony));
        if (queue != null) {
            queue.remove(citizenId);
        }
    }

    public static int queueLength(IColony colony) {
        LinkedHashMap<Integer, Entry> queue = QUEUES.get(ColonyKey.of(colony));
        if (queue == null) {
            return 0;
        }
        prune(colony, queue, colony.getWorld().getGameTime());
        return queue.size();
    }

    /** Clears every queue (server start). */
    public static void reset() {
        QUEUES.clear();
    }

    // ---- what the waiting citizen shows ------------------------------------------------------------------------------

    public static final String WAITING_KEY = "com.ars_kingdom.interaction.source.waiting";
    public static final String NO_HEART_KEY = "com.ars_kingdom.interaction.source.noheart";
    public static final String TOO_BIG_KEY = "com.ars_kingdom.interaction.source.toobig";

    /** A citizen of a colony. */
    private record CitizenKey(ColonyKey colony, int citizen) {
        static CitizenKey of(ICitizenData citizen) {
            return new CitizenKey(ColonyKey.of(citizen.getColony()), citizen.getId());
        }
    }

    /** Per citizen, the blocking message it currently has (for the interaction validators); absent once granted. */
    private static final Map<CitizenKey, Status> BLOCKED = new HashMap<>();

    /**
     * Shows a draw's outcome on the citizen: the "Needs source" status while waiting, and a BLOCKING message straight
     * away for no Heart or too big, or once it has waited longer than {@code source_wait_blocked_seconds}. A granted draw
     * clears both.
     */
    public static void show(ICitizenData citizen, Result result) {
        CitizenKey id = CitizenKey.of(citizen);
        switch (result.status()) {
            case GRANTED -> {
                BLOCKED.remove(id);
                citizen.setVisibleStatus(VisibleCitizenStatus.WORKING);
            }
            case NO_HEART -> {
                citizen.setVisibleStatus(SourceStatus.NEEDS_SOURCE);
                BLOCKED.put(id, Status.NO_HEART);
                citizen.triggerInteraction(new StandardInteraction(Component.translatable(NO_HEART_KEY), ChatPriority.BLOCKING));
            }
            case TOO_BIG -> {
                citizen.setVisibleStatus(SourceStatus.NEEDS_SOURCE);
                BLOCKED.put(id, Status.TOO_BIG);
                citizen.triggerInteraction(new StandardInteraction(Component.translatable(TOO_BIG_KEY + ".detail", result.amount(), result.capacity()),
                        Component.translatable(TOO_BIG_KEY), ChatPriority.BLOCKING));
            }
            case WAITING -> {
                citizen.setVisibleStatus(SourceStatus.NEEDS_SOURCE);
                if (result.waitedTicks() >= AKConfig.SOURCE_WAIT_BLOCKED_SECONDS.get() * 20L) {
                    BLOCKED.put(id, Status.WAITING);
                    citizen.triggerInteraction(new StandardInteraction(
                            Component.translatable(WAITING_KEY + ".detail", result.amount(), result.position()),
                            Component.translatable(WAITING_KEY), ChatPriority.BLOCKING));
                }
            }
        }
    }

    /** Whether the citizen's message for {@code status} still stands (interaction validators). */
    public static boolean isBlocked(ICitizenData citizen, Status status) {
        return BLOCKED.get(CitizenKey.of(citizen)) == status;
    }
}
