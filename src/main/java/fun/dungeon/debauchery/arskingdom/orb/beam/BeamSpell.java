package fun.dungeon.debauchery.arskingdom.orb.beam;

import com.hollingsworth.arsnouveau.api.spell.SpellResolver;
import com.hollingsworth.arsnouveau.api.util.DamageUtil;
import com.hollingsworth.arsnouveau.setup.registry.DamageTypesRegistry;
import com.minecolonies.api.colony.IColony;
import fun.dungeon.debauchery.arskingdom.config.AKConfig;
import fun.dungeon.debauchery.arskingdom.orb.HeartBlockBreaker;
import fun.dungeon.debauchery.arskingdom.orb.glyph.ActiveHeartSpell;
import fun.dungeon.debauchery.arskingdom.style.HeartBeamTimeline;
import fun.dungeon.debauchery.arskingdom.style.HeartLook;
import fun.dungeon.debauchery.arskingdom.style.HeartTimelines;
import fun.dungeon.debauchery.arskingdom.style.KingdomStyles;
import java.util.function.Supplier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * A firing beam, whoever started it: the orb (no resolver), or a spell with the Beam form, whose other glyphs resolve on everything it
 * hits and on the block that stops it. {@code colony}: who pays for it, null when nobody does.
 */
public final class BeamSpell implements ActiveHeartSpell {
    private static final int HIT_INTERVAL = 10;
    private static final int TRAIL_INTERVAL = 4;
    private static final int MAX_TRAIL_POINTS = 16;

    private final ServerPlayer caster;
    private final @Nullable IColony colony;
    private final ServerLevel level;
    private final Vec3 origin;
    private final BeamStats stats;
    private final Supplier<@Nullable Entity> focus;
    private final @Nullable SpellResolver resolver;
    private final BeamBlocks blocks;
    private final HeartLook<HeartBeamTimeline> look;
    private int age;

    public BeamSpell(ServerPlayer caster, @Nullable IColony colony, Vec3 origin, BeamStats stats, Supplier<@Nullable Entity> focus,
                     @Nullable SpellResolver resolver) {
        this.caster = caster;
        this.colony = colony;
        this.level = caster.serverLevel();
        this.origin = origin;
        this.stats = stats;
        this.focus = focus;
        this.resolver = resolver;
        this.blocks = new BeamBlocks(level, caster, colony, HeartBlockBreaker.Rules.of(stats.breaksBlocks(), stats.hardness()));
        this.look = HeartLook.of(HeartTimelines.BEAM.get(), colony != null ? colony : KingdomStyles.kingdomOf(caster), resolver, stats.tier());
        look.fire(level, origin, 1F);
    }

    @Override
    public boolean tick() {
        Vec3 look = caster.getLookAngle();
        double length = blocks.tick(origin, look, stats.range(), stats.radius());
        if (focus.get() instanceof HeartBeamEntity beam) {
            beam.setLength((float) Math.max(0.01, length));
        }
        if (age % HIT_INTERVAL == 0) {
            hit(origin.add(look.scale(length)));
        }
        if (age % TRAIL_INTERVAL == 0 && this.look.hasTrail()) {
            int points = (int) Math.min(MAX_TRAIL_POINTS, Math.max(1, length / 3));
            for (int i = 1; i <= points; i++) {
                this.look.trail(level, origin.add(look.scale(length * i / points)));
            }
        }
        return ++age < stats.ticks();
    }

    private void hit(Vec3 end) {
        DamageSource source = DamageUtil.source(level, DamageTypesRegistry.GENERIC_SPELL_DAMAGE, caster);
        boolean friendlyFire = AKConfig.ORB_FRIENDLY_FIRE.get();
        for (LivingEntity target : BeamTargets.along(level, origin, end, stats.radius())) {
            if (BeamTargets.spares(caster, colony, target, friendlyFire)) {
                continue;
            }
            target.hurt(source, (float) stats.damage());
            look.impact(level, target.getBoundingBox().getCenter());
            if (resolver != null && target.isAlive()) {
                target.invulnerableTime = 0;                     // or the beam's own hit would swallow the spell's damage
                resolve(new EntityHitResult(target, target.getBoundingBox().getCenter()));
            }
        }
        BlockHitResult block = blocks.end();
        if (block != null) {
            look.impact(level, block.getLocation());
        }
        if (resolver != null && block != null) {
            resolve(block);
        }
    }

    /** The rest of the spell, from its start, on its own copy of the context: effects keep state in it. */
    private void resolve(HitResult hit) {
        if (caster.isAlive() && caster.serverLevel() == level) {
            resolver.getNewResolver(resolver.spellContext.clone()).onResolveEffect(level, hit);
        }
    }
}
