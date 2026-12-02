package fun.dungeon.debauchery.arskingdom.orb;

import com.hollingsworth.arsnouveau.api.spell.SpellResolver;
import com.minecolonies.api.colony.IColony;
import fun.dungeon.debauchery.arskingdom.ArsKingdom;
import fun.dungeon.debauchery.arskingdom.config.AKConfig;
import fun.dungeon.debauchery.arskingdom.network.AKNetwork;
import fun.dungeon.debauchery.arskingdom.network.OrbAction;
import fun.dungeon.debauchery.arskingdom.network.OrbState;
import fun.dungeon.debauchery.arskingdom.orb.beam.BeamCasts;
import fun.dungeon.debauchery.arskingdom.orb.glyph.ActiveHeartSpell;
import fun.dungeon.debauchery.arskingdom.orb.glyph.HeartCast;
import fun.dungeon.debauchery.arskingdom.orb.glyph.HeartGlyph;
import fun.dungeon.debauchery.arskingdom.source.ColonySourceStore;
import fun.dungeon.debauchery.arskingdom.style.CircleSync;
import fun.dungeon.debauchery.arskingdom.style.KingdomStyles;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import fun.dungeon.debauchery.arskingdom.orb.beam.HeartBeamEntity;
import fun.dungeon.debauchery.arskingdom.registry.AKSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Casting with an orb: charging (the key is held), held (released, waiting to go off), firing. One spell per player, all decided here.
 *
 * <p>Each tier's source moves from the colony's store into its reserve; firing spends the reserve, anything else that ends the charge
 * refunds it. The store is read and written without touching the Heart's chunk, so the colony needn't be loaded.
 */
public final class OrbCasting {
    public enum Phase { IDLE, CHARGING, HELD, FIRING }

    private static final ResourceLocation SLOW_ID = ArsKingdom.id("orb_channeling");
    private static final int SYNC_TICKS = 5;
    private static final Map<UUID, Session> SESSIONS = new HashMap<>();
    /** A held cast repeats every 4 ticks; a gap longer than this means it was let go. */
    private static final int REPEAT_TICKS = 10;
    /** Players whose charged cast ended while they may still hold the button: the tick of their last repeat. */
    private static final Map<UUID, Integer> STILL_HELD = new HashMap<>();

    /** A heart form spell being charged: its form, what was cast, with which item, and from which hotbar slot (-1: not the main hand). */
    private record ChargedCast(HeartGlyph form, SpellResolver resolver, boolean sparesBlocks, Item tool, int slot) {
        /** Whether the player still has in hand what they cast with. */
        boolean heldBy(ServerPlayer player) {
            return tool == Items.AIR || (slot < 0 ? player.getMainHandItem().is(tool) || player.getOffhandItem().is(tool)
                    : player.getInventory().selected == slot && player.getMainHandItem().is(tool));
        }
    }

    private static final class Session {
        final ServerPlayer player;
        final BoundHeart bound;
        final HeartGlyph glyph;
        final @Nullable ChargedCast cast;
        final ServerLevel level;
        final Vec3 origin;
        Phase phase = Phase.CHARGING;
        int tier;
        /** Source in the reserve for this spell. */
        int used;
        /** Ticks towards the next tier (charging) or towards going off (held). */
        int timer;
        boolean stalled;
        @Nullable ActiveHeartSpell spell;
        @Nullable Entity focus;

        Session(ServerPlayer player, BoundHeart bound, HeartGlyph glyph, @Nullable ChargedCast cast) {
            this.player = player;
            this.bound = bound;
            this.glyph = glyph;
            this.cast = cast;
            this.level = player.serverLevel();
            this.origin = player.getEyePosition();
        }

        @Nullable IColony colony() {
            return bound.colony(player.server);
        }
    }

    private OrbCasting() {
    }

    public static void onAction(ServerPlayer player, OrbAction.Kind kind) {
        switch (kind) {
            case START -> {
                Component refusal = start(player);
                if (refusal != null) {
                    player.displayClientMessage(refusal, true);
                }
            }
            case RELEASE -> release(player, false);
            case RELEASE_CAST -> release(player, true);
            case DETONATE -> detonate(player);
            case CANCEL -> cancel(player);
        }
    }

    // ---- what the player does ------------------------------------------------------------------------------------------

    /** Starts charging with the worn orb; returns why not, or null when it started (or a spell is already under way). */
    public static @Nullable Component start(ServerPlayer player) {
        return start(player, null);
    }

    /** Starts charging a heart form ({@code form}) spell with Charge on it, as {@link #start}; it fires when the cast is let go. */
    public static @Nullable Component startCharged(ServerPlayer player, HeartGlyph form, SpellResolver resolver, boolean sparesBlocks) {
        Item tool = resolver.spellContext.getCasterTool().getItem();
        return start(player, new ChargedCast(form, resolver, sparesBlocks, tool,
                player.getMainHandItem().is(tool) ? player.getInventory().selected : -1));
    }

    private static @Nullable Component start(ServerPlayer player, @Nullable ChargedCast cast) {
        if (SESSIONS.containsKey(player.getUUID()) || BeamCasts.isActive(player) || !player.isAlive() || player.isSpectator()) {
            return null;
        }
        ItemStack orb = HeartOrbItem.worn(player);
        if (orb.isEmpty()) {
            return Component.translatable("com.ars_kingdom.orb.not_worn");
        }
        BoundHeart bound = HeartOrbItem.bound(orb);
        if (bound == null) {
            return Component.translatable("com.ars_kingdom.orb.not_bound");
        }
        IColony colony = bound.colony(player.server);
        if (colony == null || !ColonySourceStore.hasHeart(colony)) {
            return Component.translatable("com.ars_kingdom.orb.no_heart", bound.colonyName());
        }
        if (!BoundHeart.mayUse(colony, player.getUUID())) {
            return Component.translatable("com.ars_kingdom.orb.no_permission", colony.getName());
        }
        if (!AKConfig.ORB_ANY_DIMENSION.get() && player.level().dimension() != bound.dimension()) {
            return Component.translatable("com.ars_kingdom.orb.wrong_dimension");
        }
        Session s = new Session(player, bound, cast == null ? HeartOrbItem.glyph() : cast.form(), cast);
        SESSIONS.put(player.getUUID(), s);
        slow(player, true);
        tickFocus(s, colony);
        sync(s);
        return null;
    }

    /** Whether a cast is only the button of an ended charge, still held (a cancelled charge mustn't start again by itself). */
    public static boolean isStaleRepeat(ServerPlayer player) {
        Integer last = STILL_HELD.get(player.getUUID());
        int now = player.server.getTickCount();
        if (last == null) {
            return false;
        }
        if (now - last > REPEAT_TICKS) {
            STILL_HELD.remove(player.getUUID());
            return false;
        }
        STILL_HELD.put(player.getUUID(), now);
        return true;
    }

    /** The orb's key was let go: the spell is ready. Before the first tier there is nothing to cast. */
    public static void release(ServerPlayer player) {
        release(player, false);
    }

    /** The orb's key or ({@code cast}) the cast was let go; a charged cast fires at once. */
    public static void release(ServerPlayer player, boolean cast) {
        Session s = SESSIONS.get(player.getUUID());
        if (s == null || s.phase != Phase.CHARGING || cast != (s.cast != null)) {
            return;
        }
        if (s.tier == 0) {
            end(s, null);
            STILL_HELD.remove(player.getUUID());
            return;
        }
        if (cast) {
            slow(player, false);
            fire(s);
            return;
        }
        s.phase = Phase.HELD;
        s.timer = 0;
        s.stalled = false;
        slow(player, false);
        sync(s);
    }

    public static void detonate(ServerPlayer player) {
        Session s = SESSIONS.get(player.getUUID());
        if (s != null && s.phase == Phase.HELD) {
            fire(s);
        }
    }

    /** Calls off a spell that hasn't fired; its source goes back to the Heart. */
    public static void cancel(ServerPlayer player) {
        Session s = SESSIONS.get(player.getUUID());
        if (s != null && (s.phase == Phase.CHARGING || s.phase == Phase.HELD)) {
            end(s, Component.translatable("com.ars_kingdom.orb.cancelled", s.used));
        }
    }

    // ---- state, for tests and the HUD ------------------------------------------------------------------------------------

    public static Phase phase(ServerPlayer player) {
        Session s = SESSIONS.get(player.getUUID());
        return s == null ? Phase.IDLE : s.phase;
    }

    public static int tier(ServerPlayer player) {
        Session s = SESSIONS.get(player.getUUID());
        return s == null ? 0 : s.tier;
    }

    /** Where the player's spell comes from: where they started charging. */
    public static @Nullable Vec3 origin(ServerPlayer player) {
        Session s = SESSIONS.get(player.getUUID());
        return s == null ? null : s.origin;
    }

    public static int tierTicks() {
        return Math.max(1, (int) Math.round(AKConfig.ORB_TIER_SECONDS.get() * 20));
    }

    public static int holdTicks() {
        return Math.max(1, (int) Math.round(AKConfig.ORB_HOLD_SECONDS.get() * 20));
    }

    // ---- ticking -------------------------------------------------------------------------------------------------------

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (!SESSIONS.isEmpty()) {
            new ArrayList<>(SESSIONS.values()).forEach(OrbCasting::tick);
        }
    }

    private static void tick(Session s) {
        // Death, logging out and changing dimension all show here (a respawned player is a new entity).
        if (!s.player.isAlive() || s.player.isRemoved() || s.player.serverLevel() != s.level) {
            end(s, s.phase == Phase.FIRING ? null : Component.translatable("com.ars_kingdom.orb.lost"));
            return;
        }
        IColony colony = s.colony();
        tickFocus(s, colony);
        if (s.phase == Phase.FIRING) {
            if (s.spell == null || !s.level.isLoaded(BlockPos.containing(s.origin)) || !s.spell.tick()) {
                end(s, null);
            }
            return;
        }
        if (colony == null || !ColonySourceStore.hasHeart(colony) || !s.bound.equals(HeartOrbItem.bound(HeartOrbItem.worn(s.player)))) {
            end(s, Component.translatable("com.ars_kingdom.orb.lost"));
            return;
        }
        if (s.cast != null && !s.cast.heldBy(s.player)) {
            release(s.player, true);                             // put the spellbook away
            return;
        }
        if (s.phase == Phase.CHARGING) {
            charge(s, colony);
        } else if (++s.timer >= holdTicks()) {
            fire(s);
            return;
        }
        if (s.player.server.getTickCount() % SYNC_TICKS == 0) {
            sync(s);
        }
    }

    /** Keeps the glyph's entity at the charge point up to date; one lost with its chunk comes back with it. */
    private static void tickFocus(Session s, @Nullable IColony colony) {
        if ((s.focus == null || s.focus.isRemoved()) && colony != null && s.level.isPositionEntityTicking(BlockPos.containing(s.origin))) {
            s.focus = s.glyph.createFocus(s.player, colony, s.origin, s.tier);
            if (s.focus instanceof HeartFocus focus) {
                focus.setCircle(KingdomStyles.get(colony).circle(), CircleSync.school(s.cast == null ? null : s.cast.resolver));
            }
            if (s.focus != null) {
                s.level.addFreshEntity(s.focus);
            }
        }
        if (s.focus != null) {
            s.glyph.tickFocus(s.focus, s.player, s.tier);
        }
    }

    private static void charge(Session s, IColony colony) {
        s.player.setSprinting(false);
        int max = AKConfig.ORB_MAX_TIER.get();
        long cost = s.glyph.costOfTier(s.tier + 1);
        boolean was = s.stalled;
        s.stalled = max > 0 && s.tier >= max || cost > ColonySourceStore.amount(colony);
        if (s.stalled != was) {
            sync(s);
        }
        if (s.timer < tierTicks()) {
            s.timer++;                                           // a stalled charge waits at the end of its interval
        }
        if (s.timer >= tierTicks() && !s.stalled && ColonySourceStore.reserve(colony, (int) cost)) {
            s.tier++;
            s.used += (int) cost;
            s.timer = 0;
            sync(s);
        }
    }

    private static void fire(Session s) {
        IColony colony = s.colony();
        if (colony == null || !s.level.isLoaded(BlockPos.containing(s.origin))) {
            end(s, Component.translatable("com.ars_kingdom.orb.lost"));
            return;
        }
        ColonySourceStore.consume(colony, s.used);
        s.used = 0;
        s.phase = Phase.FIRING;
        HeartCast cast = new HeartCast(s.player, colony, s.level, s.origin, s.tier, () -> s.focus);
        if (s.cast == null) {
            s.spell = s.glyph.fire(cast);
        } else {
            s.cast.resolver.expendMana();
            s.spell = s.glyph.fireCharged(cast, s.cast.resolver, s.cast.sparesBlocks);
        }
        sync(s);
    }

    /** Ends the session; source that wasn't spent goes back to the Heart. */
    private static void end(Session s, @Nullable Component message) {
        SESSIONS.remove(s.player.getUUID(), s);
        if (s.cast != null && s.phase == Phase.CHARGING) {
            STILL_HELD.put(s.player.getUUID(), s.player.server.getTickCount());
        }
        IColony colony = s.colony();
        if (colony != null && s.used > 0) {
            ColonySourceStore.refund(colony, s.used);
        }
        s.used = 0;
        if ((s.phase == Phase.CHARGING || s.phase == Phase.HELD) && s.focus != null) {
            s.level.playSound(null, s.origin.x, s.origin.y, s.origin.z, AKSounds.ORB_CANCEL.get(), SoundSource.PLAYERS,
                    HeartBeamEntity.loudness(s.tier), 1F);              // called off before firing (the loops and chimes are the client's)
        }
        s.phase = Phase.IDLE;
        slow(s.player, false);
        if (s.spell != null) {
            s.spell.end();
        }
        if (s.focus != null) {
            s.focus.discard();
        }
        if (message != null) {
            s.player.displayClientMessage(message, true);
        }
        AKNetwork.send(s.player, OrbState.IDLE);
    }

    private static void slow(ServerPlayer player, boolean on) {
        AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed == null) {
            return;
        }
        speed.removeModifier(SLOW_ID);
        if (on) {
            speed.addTransientModifier(new AttributeModifier(SLOW_ID, -AKConfig.ORB_CHARGE_SLOW.get(), AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
    }

    private static void sync(Session s) {
        IColony colony = s.colony();
        if (colony == null) {
            return;
        }
        AKNetwork.send(s.player, s.phase == Phase.FIRING ? OrbState.IDLE : new OrbState(s.phase, colony.getName(), s.tier, s.used,
                s.glyph.costOfTier(s.tier + 1), ColonySourceStore.amount(colony), ColonySourceStore.capacity(colony), s.timer,
                s.phase == Phase.CHARGING ? tierTicks() : holdTicks(), s.stalled, s.cast != null));
    }

    /** Before the world is saved: unfinished spells give their source back. */
    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        new ArrayList<>(SESSIONS.values()).forEach(s -> end(s, null));
    }

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        SESSIONS.clear();
        STILL_HELD.clear();
    }
}
