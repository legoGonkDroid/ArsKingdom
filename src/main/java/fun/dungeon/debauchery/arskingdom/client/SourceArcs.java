package fun.dungeon.debauchery.arskingdom.client;

import com.hollingsworth.arsnouveau.client.particle.GlowParticleData;
import com.hollingsworth.arsnouveau.client.particle.ParticleColor;
import fun.dungeon.debauchery.arskingdom.network.SourceArc;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * Draws the workers' tithe ({@link SourceArc}): a glowing mote of source rising from the worker into the sky and falling into the
 * Heart, with a fading trail, and a small burst and chime when it lands. Client only.
 */
public final class SourceArcs {
    private static final class Live {
        final SourceArc arc;
        final ParticleColor color;
        int age;
        Vec3 last;

        Live(SourceArc arc) {
            this.arc = arc;
            this.color = new ParticleColor((arc.color() >> 16) & 0xFF, (arc.color() >> 8) & 0xFF, arc.color() & 0xFF);
            this.last = arc.from();
        }
    }

    private static final List<Live> LIVE = new ArrayList<>();
    private static final RandomSource RANDOM = RandomSource.create();
    /** Trail particles per tick, spread along the stretch flown that tick. */
    private static final int TRAIL = 4;
    /** More at once than this and new arcs are skipped (their source still arrives). */
    private static final int MAX_LIVE = 64;

    private SourceArcs() {
    }

    public static void accept(SourceArc arc) {
        if (LIVE.size() < MAX_LIVE) {
            LIVE.add(new Live(arc));
        }
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            LIVE.clear();
            return;
        }
        if (LIVE.isEmpty() || Minecraft.getInstance().isPaused()) {
            return;
        }
        Iterator<Live> it = LIVE.iterator();
        while (it.hasNext()) {
            Live live = it.next();
            live.age++;
            double t = Math.min(1.0, (double) live.age / live.arc.ticks());
            Vec3 now = live.arc.at(t);
            ParticleOptions head = GlowParticleData.createData(live.color, 0.25f, 0.9f, 12);
            ParticleOptions trail = GlowParticleData.createData(live.color, 0.12f, 0.6f, 20);
            for (int i = 1; i <= TRAIL; i++) {
                Vec3 p = live.last.lerp(now, (double) i / TRAIL);
                // force: seen from afar, as the arc climbs well outside the usual particle range
                level.addParticle(trail, true, p.x + jitter(0.08), p.y + jitter(0.08), p.z + jitter(0.08), 0, 0, 0);
            }
            level.addParticle(head, true, now.x, now.y, now.z, 0, 0, 0);
            live.last = now;
            if (t >= 1.0) {
                land(level, live);
                it.remove();
            }
        }
    }

    private static void land(ClientLevel level, Live live) {
        Vec3 at = live.arc.to();
        ParticleOptions spark = GlowParticleData.createData(live.color, 0.15f, 0.8f, 16);
        for (int i = 0; i < 12; i++) {
            level.addParticle(spark, true, at.x, at.y, at.z, jitter(0.12), RANDOM.nextDouble() * 0.12, jitter(0.12));
        }
        level.playLocalSound(at.x, at.y, at.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.5f,
                1.2f + RANDOM.nextFloat() * 0.4f, false);
    }

    private static double jitter(double size) {
        return (RANDOM.nextDouble() - 0.5) * 2 * size;
    }
}
