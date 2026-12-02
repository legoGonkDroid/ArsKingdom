package fun.dungeon.debauchery.arskingdom.orb.beam;

import com.hollingsworth.arsnouveau.api.event.SpellCastEvent;
import com.hollingsworth.arsnouveau.api.spell.SpellContext;
import com.hollingsworth.arsnouveau.api.spell.SpellResolver;
import com.minecolonies.api.colony.IColony;
import fun.dungeon.debauchery.arskingdom.orb.BoundHeart;
import fun.dungeon.debauchery.arskingdom.orb.HeartOrbItem;
import fun.dungeon.debauchery.arskingdom.orb.OrbCasting;
import fun.dungeon.debauchery.arskingdom.orb.HeartFocus;
import fun.dungeon.debauchery.arskingdom.orb.glyph.ActiveHeartSpell;
import fun.dungeon.debauchery.arskingdom.style.CircleStyle;
import fun.dungeon.debauchery.arskingdom.style.CircleSync;
import fun.dungeon.debauchery.arskingdom.style.KingdomStyles;
import fun.dungeon.debauchery.arskingdom.orb.rain.HeartRainEntity;
import fun.dungeon.debauchery.arskingdom.orb.rain.RainGlyph;
import fun.dungeon.debauchery.arskingdom.orb.rain.RainSpell;
import fun.dungeon.debauchery.arskingdom.orb.rain.RainStats;
import fun.dungeon.debauchery.arskingdom.orb.spell.HeartForm;
import fun.dungeon.debauchery.arskingdom.orb.spell.MethodHeartBeam;
import fun.dungeon.debauchery.arskingdom.orb.spell.MethodHeartSword;
import fun.dungeon.debauchery.arskingdom.orb.sword.HeartSwordEntity;
import fun.dungeon.debauchery.arskingdom.orb.sword.SwordSpell;
import fun.dungeon.debauchery.arskingdom.orb.sword.SwordStats;
import net.minecraft.world.entity.Entity;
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

/** Uncharged heart forms (beams and swords), cast as spells. A player has one at a time, an orb's or a charge included. */
public final class BeamCasts {
    private static final Map<UUID, Cast> CASTS = new HashMap<>();

    /** One spell: its entity, what it does, and where it must stay loaded. {@code beam}: the entity turns with the caster's look. */
    private record Cast(ServerPlayer caster, ServerLevel level, Vec3 origin, Entity focus, ActiveHeartSpell spell, boolean beam) {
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

    /** The color of a spell: the worn orb's kingdom, or the spell's own. */
    @SuppressWarnings("removal")
    private static int color(ServerPlayer caster, SpellResolver resolver) {
        IColony kingdom = kingdom(caster);
        return kingdom == null ? resolver.spell.color().getColor() : BeamGlyph.color(kingdom);
    }

    private static boolean free(ServerPlayer caster) {
        return !busy(caster) && caster.isAlive() && !caster.isSpectator();
    }

    /** Fires a beam from the caster's eyes; false if they have a heart spell going already. */
    public static boolean start(ServerPlayer caster, BeamStats stats, SpellResolver resolver) {
        if (!free(caster)) {
            return false;
        }
        Vec3 origin = caster.getEyePosition();
        HeartBeamEntity beam = HeartBeamEntity.create(caster, origin, color(caster, resolver), (float) stats.radius(), stats.tier());
        circle(beam, caster, resolver);
        add(new Cast(caster, caster.serverLevel(), origin, beam, new BeamSpell(caster, null, origin, stats, () -> beam, resolver), true));
        return true;
    }

    /** Swings a sword at once; false if they have a heart spell going already. */
    public static boolean startSword(ServerPlayer caster, SwordStats stats, SpellResolver resolver) {
        if (!free(caster)) {
            return false;
        }
        HeartSwordEntity sword = HeartSwordEntity.create(caster, color(caster, resolver), (float) stats.length(), stats.tier());
        circle(sword, caster, resolver);
        SwordSpell spell = new SwordSpell(caster, null, stats, () -> sword, resolver);
        add(new Cast(caster, caster.serverLevel(), spell.center(), sword, spell, false));
        return true;
    }

    /** The worn orb's kingdom's circle, or Ars Zero's default for a cast without one. */
    private static void circle(HeartFocus focus, ServerPlayer caster, SpellResolver resolver) {
        IColony kingdom = kingdom(caster);
        focus.setCircle(kingdom == null ? CircleStyle.DEFAULT : KingdomStyles.get(kingdom).circle(), CircleSync.school(resolver));
    }

    /** Opens the rain's circle above the caster and rains at once; false if they have a heart spell going already. */
    public static boolean startRain(ServerPlayer caster, RainStats stats, SpellResolver resolver) {
        if (!free(caster)) {
            return false;
        }
        Vec3 origin = caster.getEyePosition();
        HeartRainEntity rain = HeartRainEntity.create(caster, origin, color(caster, resolver), (float) stats.radius(), (float) RainGlyph.height(),
                stats.tier());
        circle(rain, caster, resolver);
        add(new Cast(caster, caster.serverLevel(), origin, rain, new RainSpell(caster, null, origin, stats, () -> rain, resolver), false));
        return true;
    }

    private static void add(Cast cast) {
        cast.level.addFreshEntity(cast.focus);
        CASTS.put(cast.caster.getUUID(), cast);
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
            if (c.beam && c.focus instanceof HeartBeamEntity beam) {
                beam.face(c.caster);
            }
            goesOn = c.spell.tick();
        }
        if (!goesOn) {
            end(c);
        }
    }

    private static void end(Cast c) {
        CASTS.remove(c.caster.getUUID(), c);
        c.spell.end();
        c.focus.discard();
    }

    /** The button repeats while it is held: those casts cost nothing, and no other mod hears of them. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onCast(SpellCastEvent event) {
        if (event.spell.getCastMethod() instanceof HeartForm && event.context.getCaster().getCasterType() == SpellContext.CasterType.PLAYER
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
