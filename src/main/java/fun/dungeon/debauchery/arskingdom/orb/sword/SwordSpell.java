package fun.dungeon.debauchery.arskingdom.orb.sword;

import com.hollingsworth.arsnouveau.api.spell.SpellResolver;
import com.hollingsworth.arsnouveau.api.util.DamageUtil;
import com.hollingsworth.arsnouveau.setup.registry.DamageTypesRegistry;
import com.minecolonies.api.colony.IColony;
import fun.dungeon.debauchery.arskingdom.config.AKConfig;
import fun.dungeon.debauchery.arskingdom.orb.HeartBlockBreaker;
import fun.dungeon.debauchery.arskingdom.orb.beam.BeamTargets;
import fun.dungeon.debauchery.arskingdom.orb.glyph.ActiveHeartSpell;
import fun.dungeon.debauchery.arskingdom.style.HeartLook;
import fun.dungeon.debauchery.arskingdom.style.HeartSwordTimeline;
import fun.dungeon.debauchery.arskingdom.style.HeartTimelines;
import fun.dungeon.debauchery.arskingdom.style.KingdomStyles;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * One swing of the sword, from where the caster stood when it went off, through the half circle in front of them (right to left; see
 * {@link HeartSwordEntity}). Each creature in the blade's path is hit once; with a resolver (a spell with the Sword form) the rest of the
 * spell resolves on it. The blocks it passes through are queued and broken a budget a tick, so a huge sword finishes its cut after the
 * swing. Never loads chunks. {@code colony}: who pays for it, null when nobody does.
 */
public final class SwordSpell implements ActiveHeartSpell {
    private static final int MAX_BREAKS = 384;
    /** Ticks a cut may go on after the swing, at most. */
    private static final int MAX_AFTER = 100;

    private final ServerPlayer caster;
    private final @Nullable IColony colony;
    private final ServerLevel level;
    private final Vec3 center;
    private final float yaw;
    private final SwordStats stats;
    private final @Nullable SpellResolver resolver;
    private final HeartBlockBreaker breaker;
    private final Set<Entity> hit = new HashSet<>();
    private final LongArrayFIFOQueue cut = new LongArrayFIFOQueue();
    private final LongOpenHashSet queued = new LongOpenHashSet();
    private final HeartLook<HeartSwordTimeline> look;
    private int age;

    public SwordSpell(ServerPlayer caster, @Nullable IColony colony, SwordStats stats, Supplier<@Nullable Entity> focus, @Nullable SpellResolver resolver) {
        this.caster = caster;
        this.colony = colony;
        this.level = caster.serverLevel();
        this.center = HeartSwordEntity.center(caster);
        this.yaw = caster.getYRot();
        this.stats = stats;
        this.resolver = resolver;
        this.breaker = new HeartBlockBreaker(level, caster, colony, HeartBlockBreaker.Rules.of(stats.breaksBlocks(), stats.hardness()));
        if (focus.get() instanceof HeartSwordEntity sword) {
            sword.setLength((float) stats.length());
            sword.swing(center, yaw, stats.swingTicks());
        }
        this.look = HeartLook.of(HeartTimelines.SWORD.get(), colony != null ? colony : KingdomStyles.kingdomOf(caster), resolver, stats.tier());
        look.fire(level, center, HeartSwordEntity.swingPitch(stats.tier()));
    }

    public Vec3 center() {
        return center;
    }

    @Override
    public boolean tick() {
        age++;
        if (age <= stats.swingTicks()) {
            float from = HeartSwordEntity.sweepAngle((age - 1) / (float) stats.swingTicks());
            float to = HeartSwordEntity.sweepAngle(age / (float) stats.swingTicks());
            if (from != to) {
                sweep(to, from);
                if (look.hasTrail()) {
                    Vec3 blade = HeartSwordEntity.direction(yaw, to);
                    for (double part : new double[] {0.35, 0.7, 1}) {
                        look.trail(level, center.add(blade.scale(stats.length() * part)));
                    }
                }
            }
        }
        breakQueued();
        return age < stats.swingTicks() || !cut.isEmpty() && age < stats.swingTicks() + MAX_AFTER;
    }

    /** The blade passed from {@code high} down to {@code low} (degrees right of ahead) this tick. */
    private void sweep(float low, float high) {
        hitCreatures(low, high);
        if (breaker.rules().destroys()) {
            queueBlocks(low, high);
        }
    }

    /** Degrees right of ahead that a horizontal offset from the center lies. */
    private float angleOf(double dx, double dz) {
        return Mth.wrapDegrees((float) (Mth.atan2(-dx, dz) * Mth.RAD_TO_DEG) - yaw);
    }

    /** Whether a point {@code r} out at {@code angle}, with {@code size} blocks to spare, lies in the slice the blade swept. */
    private static boolean inSlice(float angle, double r, double size, float low, float high) {
        float slack = r < 0.5 ? 180 : (float) Math.toDegrees(Math.asin(Math.min(1, size / r)));
        return angle >= low - slack && angle <= high + slack;
    }

    private void hitCreatures(float low, float high) {
        double reach = stats.length();
        AABB box = new AABB(center, center).inflate(reach + 2, stats.height() + 2, reach + 2);
        DamageSource source = DamageUtil.source(level, DamageTypesRegistry.GENERIC_SPELL_DAMAGE, caster);
        boolean friendlyFire = AKConfig.ORB_FRIENDLY_FIRE.get();
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, box, LivingEntity::isAlive)) {
            if (hit.contains(target)) {
                continue;
            }
            AABB body = target.getBoundingBox();
            double dx = body.getCenter().x - center.x;
            double dz = body.getCenter().z - center.z;
            double r = Math.sqrt(dx * dx + dz * dz);
            double size = body.getXsize() / 2;
            if (r - size > reach || body.maxY < center.y - stats.height() || body.minY > center.y + stats.height()
                    || !inSlice(angleOf(dx, dz), r, size, low, high)) {
                continue;
            }
            hit.add(target);
            if (BeamTargets.spares(caster, colony, target, friendlyFire)) {
                continue;
            }
            target.hurt(source, (float) stats.damage());
            look.impact(level, body.getCenter());
            if (r > 0.01) {
                target.knockback(stats.knockback(), -dx / r, -dz / r);      // away from the caster
            }
            if (resolver != null && target.isAlive() && caster.isAlive() && caster.serverLevel() == level) {
                target.invulnerableTime = 0;                                // or the sword's own hit would swallow the spell's damage
                resolver.getNewResolver(resolver.spellContext.clone()).onResolveEffect(level, new EntityHitResult(target, body.getCenter()));
            }
        }
    }

    /** Every block in the slice the blade swept, between the cut's top and bottom. */
    private void queueBlocks(float low, float high) {
        double reach = stats.length();
        int minY = Math.max(level.getMinBuildHeight(), Mth.floor(center.y - stats.height()));
        int maxY = Math.min(level.getMaxBuildHeight() - 1, Mth.ceil(center.y + stats.height()) - 1);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = Mth.floor(center.x - reach); x <= Mth.floor(center.x + reach); x++) {
            for (int z = Mth.floor(center.z - reach); z <= Mth.floor(center.z + reach); z++) {
                double dx = x + 0.5 - center.x;
                double dz = z + 0.5 - center.z;
                double r = Math.sqrt(dx * dx + dz * dz);
                if (r > reach || !inSlice(angleOf(dx, dz), r, 0.5, low, high) || !level.getChunkSource().hasChunk(x >> 4, z >> 4)) {
                    continue;
                }
                for (int y = minY; y <= maxY; y++) {
                    pos.set(x, y, z);
                    if (!queued.contains(pos.asLong()) && breaker.breakable(pos, level.getBlockState(pos))) {
                        queued.add(pos.asLong());
                        cut.enqueue(pos.asLong());
                    }
                }
            }
        }
    }

    private void breakQueued() {
        breaker.budget(MAX_BREAKS);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        while (!cut.isEmpty()) {
            pos.set(cut.firstLong());
            if (!level.getChunkSource().hasChunk(pos.getX() >> 4, pos.getZ() >> 4)) {
                cut.dequeueLong();
                continue;
            }
            if (!breaker.tryBreak(pos)) {
                return;
            }
            cut.dequeueLong();
        }
    }
}
