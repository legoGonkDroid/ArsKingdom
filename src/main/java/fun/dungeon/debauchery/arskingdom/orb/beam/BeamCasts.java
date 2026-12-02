package fun.dungeon.debauchery.arskingdom.orb.beam;

import com.hollingsworth.arsnouveau.api.event.SpellCastEvent;
import com.hollingsworth.arsnouveau.api.spell.SpellContext;
import com.hollingsworth.arsnouveau.api.spell.SpellResolver;
import com.minecolonies.api.colony.IColony;
import fun.dungeon.debauchery.arskingdom.orb.BoundHeart;
import fun.dungeon.debauchery.arskingdom.orb.HeartOrbItem;
import fun.dungeon.debauchery.arskingdom.orb.OrbCasting;
import fun.dungeon.debauchery.arskingdom.orb.spell.MethodHeartBeam;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

/** Uncharged beams, cast as spells. A player has one beam at a time, an orb's or a charge included. */
public final class BeamCasts {
    private static final Map<UUID, Cast> CASTS = new HashMap<>();

    private static final class Cast {
        final ServerPlayer caster;
        final ServerLevel level;
        final Vec3 origin;
        final HeartBeamEntity beam;
        final BeamSpell spell;

        Cast(ServerPlayer caster, BeamStats stats, SpellResolver resolver) {
            this.caster = caster;
            this.level = caster.serverLevel();
            this.origin = caster.getEyePosition();
            IColony kingdom = kingdom(caster);
            int color = kingdom == null ? resolver.spell.color().getColor() : BeamGlyph.color(kingdom);
            this.beam = HeartBeamEntity.create(caster, origin, color, (float) stats.radius(), stats.tier());
            this.spell = new BeamSpell(caster, null, origin, stats, () -> beam, resolver);
        }
    }

    private BeamCasts() {
    }

    /** The kingdom of the orb the player wears, or null. */
    private static @Nullable IColony kingdom(ServerPlayer player) {
        BoundHeart bound = HeartOrbItem.bound(HeartOrbItem.worn(player));
        return bound == null ? null : bound.colony(player.server);
    }

    public static boolean isActive(ServerPlayer player) {
        return CASTS.containsKey(player.getUUID());
    }

    /** Whether the player has a beam of any kind, charging or firing. */
    public static boolean busy(ServerPlayer player) {
        return isActive(player) || OrbCasting.phase(player) != OrbCasting.Phase.IDLE;
    }

    /** Fires a beam from the caster's eyes; false if they have one already. */
    public static boolean start(ServerPlayer caster, BeamStats stats, SpellResolver resolver) {
        if (busy(caster) || !caster.isAlive() || caster.isSpectator()) {
            return false;
        }
        Cast cast = new Cast(caster, stats, resolver);
        cast.level.addFreshEntity(cast.beam);
        CASTS.put(caster.getUUID(), cast);
        return true;
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (!CASTS.isEmpty()) {
            new ArrayList<>(CASTS.values()).forEach(BeamCasts::tick);
        }
    }

    private static void tick(Cast c) {
        boolean goesOn = c.caster.isAlive() && !c.caster.isRemoved() && c.caster.serverLevel() == c.level
                && c.level.isLoaded(BlockPos.containing(c.origin));
        if (goesOn) {
            c.beam.face(c.caster);
            goesOn = c.spell.tick();
        }
        if (!goesOn) {
            end(c);
        }
    }

    private static void end(Cast c) {
        CASTS.remove(c.caster.getUUID(), c);
        c.beam.discard();
    }

    /** The button repeats while it is held: those casts cost nothing, and no other mod hears of them. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onCast(SpellCastEvent event) {
        if (event.spell.getCastMethod() instanceof MethodHeartBeam && event.context.getCaster().getCasterType() == SpellContext.CasterType.PLAYER
                && event.getEntity() instanceof ServerPlayer player && (busy(player) || OrbCasting.isStaleRepeat(player))) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        new ArrayList<>(CASTS.values()).forEach(BeamCasts::end);
    }

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        CASTS.clear();
    }
}
