package fun.dungeon.debauchery.arskingdom.source;

import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.IColonyManager;
import com.minecolonies.api.colony.buildings.IBuilding;
import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import fun.dungeon.debauchery.arskingdom.building.BuildingSourceSanctum;
import fun.dungeon.debauchery.arskingdom.colony.ColonyKey;
import fun.dungeon.debauchery.arskingdom.config.AKConfig;
import fun.dungeon.debauchery.arskingdom.network.AKNetwork;
import fun.dungeon.debauchery.arskingdom.network.SourceArc;
import fun.dungeon.debauchery.arskingdom.orb.beam.BeamGlyph;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * The workers' tithe (user, 2026-12-02): whenever a worker does its job, the colony's Heart gains a little source.
 *
 * <p>"Doing its job" is MineColonies' per-hut statistics: every worker hut has a statistics module that its AI bumps for each craft,
 * harvest, block placed, delivery, kill and so on ({@code BuildingStatisticsModuleMixin} forwards them here). Each statistic is worth
 * the source set in {@code [work_tithe] rates} per count. A hut's worth is tallied, and every {@code interval_seconds} what it has
 * earned flies from one of its workers (or the hut) up into the sky and down into the Heart ({@link SourceArc}, drawn by clients);
 * the source goes in when it arrives, past a full Heart into the colony's jars as the keeper's does ({@link SourceOverflow}).
 * Nothing is tallied without a bound Heart, nor while the Heart and the jars are full. Server side; in memory (on stop, what is in
 * flight or tallied goes straight in).
 */
public final class WorkTithe {
    /** A hut's tally. */
    private static final class Tally {
        final ColonyKey colony;
        final BlockPos hut;
        double earned;
        long nextFlight;

        Tally(ColonyKey colony, BlockPos hut) {
            this.colony = colony;
            this.hut = hut;
        }
    }

    /** Source on its way to a Heart. */
    record Flight(ColonyKey colony, int amount, long arrives) {
    }

    private record HutKey(ColonyKey colony, BlockPos hut) {
    }

    private static final Map<HutKey, Tally> TALLIES = new HashMap<>();
    private static final List<Flight> FLIGHTS = new ArrayList<>();
    private static final RandomSource RANDOM = RandomSource.create();
    /** Parsed {@code rates}, rebuilt when the config list changes. */
    private static @Nullable List<? extends String> parsedFrom;
    private static Map<String, Double> rates = Map.of();
    private static long now;

    /** Players this far (blocks) from either end of an arc see it. */
    private static final double VIEW_DISTANCE = 160;

    private WorkTithe() {
    }

    // ---- rates -----------------------------------------------------------------------------------------------------------------

    /** Source per count of a statistic key ({@code id} or {@code id;item name}: the part before {@code ;} picks the rate). */
    public static double rate(String statKey) {
        if (!AKConfig.SPEC.isLoaded()) {
            return 0;
        }
        List<? extends String> list = AKConfig.TITHE_RATES.get();
        if (list != parsedFrom) {
            rates = parse(list);
            parsedFrom = list;
        }
        int cut = statKey.indexOf(';');
        Double rate = rates.get(cut < 0 ? statKey : statKey.substring(0, cut));
        return rate == null ? 0 : rate * AKConfig.TITHE_MULTIPLIER.get();
    }

    /** {@code "stat=amount"} lines; bad lines are skipped (the config validator already refuses them). */
    static Map<String, Double> parse(List<? extends String> lines) {
        Map<String, Double> map = new HashMap<>();
        for (String line : lines) {
            String[] parts = line.split("=", 2);
            if (parts.length == 2) {
                try {
                    map.put(parts[0].trim(), Math.max(0, Double.parseDouble(parts[1].trim())));
                } catch (NumberFormatException ignored) {
                    // skip
                }
            }
        }
        return map;
    }

    public static boolean validRate(Object o) {
        if (!(o instanceof String s)) {
            return false;
        }
        String[] parts = s.split("=", 2);
        try {
            return parts.length == 2 && !parts[0].isBlank() && Double.parseDouble(parts[1].trim()) >= 0;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    // ---- tallying --------------------------------------------------------------------------------------------------------------

    /** A hut's statistic went up by {@code count} (called from MineColonies' statistics module, server thread). */
    public static void onStat(@Nullable IBuilding building, String statKey, int count) {
        if (building == null || count <= 0 || !AKConfig.SPEC.isLoaded() || !AKConfig.TITHE_ENABLED.get()
                || building instanceof BuildingSourceSanctum) {
            return;
        }
        IColony colony = building.getColony();
        if (colony == null || !(colony.getWorld() instanceof ServerLevel) || !ColonySourceStore.hasHeart(colony)) {
            return;
        }
        double worth = rate(statKey) * count;
        if (worth <= 0) {
            return;
        }
        ColonyKey key = ColonyKey.of(colony);
        BlockPos hut = building.getPosition().immutable();
        Tally tally = TALLIES.computeIfAbsent(new HutKey(key, hut), k -> {
            Tally t = new Tally(key, hut);
            t.nextFlight = now + intervalTicks() + RANDOM.nextInt(40);   // staggered, so huts don't all fly at once
            return t;
        });
        tally.earned += worth;
    }

    private static int intervalTicks() {
        return Math.max(1, (int) Math.round(AKConfig.TITHE_INTERVAL_SECONDS.get() * 20));
    }

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        TALLIES.clear();
        FLIGHTS.clear();
        now = 0;
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        now++;
        land(false);
        if (now % 10 == 0 && !TALLIES.isEmpty()) {
            launchDue(false);
        }
    }

    /** Whatever is tallied or flying goes straight in: nothing is lost to a restart. */
    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        launchDue(true);
        land(true);
        TALLIES.clear();
    }

    /** Sends every hut whose turn it is (all of them when {@code all}) on its way. */
    static void launchDue(boolean all) {
        Iterator<Tally> it = TALLIES.values().iterator();
        while (it.hasNext()) {
            Tally tally = it.next();
            if (!all && now < tally.nextFlight) {
                continue;
            }
            int amount = (int) Math.floor(tally.earned);
            if (amount < 1) {
                if (now > tally.nextFlight + 6000) {
                    it.remove();                                     // idle for five minutes: forget it
                }
                continue;
            }
            tally.earned -= amount;
            tally.nextFlight = now + intervalTicks();
            IColony colony = colony(tally.colony);
            if (colony == null || !ColonySourceStore.hasHeart(colony)) {
                it.remove();
                continue;
            }
            if (!all && ColonySourceStore.room(colony) <= 0 && !SourceOverflow.hasRoom(colony)) {
                continue;                                            // all full: it isn't kept for later
            }
            launch(colony, tally.hut, amount, !all);
        }
    }

    private static void launch(IColony colony, BlockPos hut, int amount, boolean animate) {
        BlockPos heart = ColonySourceStore.heart(colony);
        ServerLevel level = (ServerLevel) colony.getWorld();
        if (heart == null) {
            return;
        }
        Vec3 from = origin(colony, hut);
        Vec3 to = Vec3.atCenterOf(heart);
        SourceArc arc = SourceArc.between(from, to, BeamGlyph.color(colony));
        FLIGHTS.add(new Flight(ColonyKey.of(colony), amount, now + (animate ? arc.ticks() : 0)));
        if (animate) {
            for (ServerPlayer player : level.players()) {
                if (player.position().closerThan(from, VIEW_DISTANCE) || player.position().closerThan(to, VIEW_DISTANCE)) {
                    AKNetwork.send(player, arc);
                }
            }
        }
    }

    /** Where the source rises from: one of the hut's workers when it's out and about, else just above the hut block. */
    private static Vec3 origin(IColony colony, BlockPos hut) {
        IBuilding building = colony.getServerBuildingManager().getBuilding(hut);
        List<AbstractEntityCitizen> workers = new ArrayList<>();
        if (building != null) {
            for (ICitizenData citizen : building.getAllAssignedCitizen()) {
                citizen.getEntity().filter(e -> e.isAlive() && e.level() == colony.getWorld()).ifPresent(workers::add);
            }
        }
        if (workers.isEmpty()) {
            return Vec3.atCenterOf(hut).add(0, 1, 0);
        }
        AbstractEntityCitizen worker = workers.get(RANDOM.nextInt(workers.size()));
        return worker.position().add(0, worker.getBbHeight() + 0.3, 0);
    }

    /** Puts in the source that has arrived (all of it when {@code all}). */
    static void land(boolean all) {
        if (FLIGHTS.isEmpty()) {
            return;
        }
        Iterator<Flight> it = FLIGHTS.iterator();
        while (it.hasNext()) {
            Flight flight = it.next();
            if (all || now >= flight.arrives()) {
                it.remove();
                IColony colony = colony(flight.colony());
                if (colony != null && ColonySourceStore.hasHeart(colony)) {
                    SourceOverflow.add(colony, flight.amount());
                }
            }
        }
    }

    private static @Nullable IColony colony(ColonyKey key) {
        return IColonyManager.getInstance().getColonyByDimension(key.id(), key.dimension());
    }

    // ---- for gametests ---------------------------------------------------------------------------------------------------------

    /** Source a colony's huts have earned and not yet sent. */
    public static double tallied(IColony colony) {
        ColonyKey key = ColonyKey.of(colony);
        return TALLIES.values().stream().filter(t -> t.colony.equals(key)).mapToDouble(t -> t.earned).sum();
    }

    /** Source on its way to a colony's Heart. */
    public static int inFlight(IColony colony) {
        ColonyKey key = ColonyKey.of(colony);
        return FLIGHTS.stream().filter(f -> f.colony().equals(key)).mapToInt(Flight::amount).sum();
    }

    /** Launches a colony's tallies now, whatever their turn, with the arc's real flight time. */
    public static void launchNow(IColony colony) {
        ColonyKey key = ColonyKey.of(colony);
        TALLIES.values().stream().filter(t -> t.colony.equals(key)).forEach(t -> t.nextFlight = now);
        launchDue(false);
    }

    /** Forgets a colony's tallies and flights (test cleanup). */
    public static void forget(IColony colony) {
        ColonyKey key = ColonyKey.of(colony);
        TALLIES.values().removeIf(t -> t.colony.equals(key));
        FLIGHTS.removeIf(f -> f.colony().equals(key));
    }
}
