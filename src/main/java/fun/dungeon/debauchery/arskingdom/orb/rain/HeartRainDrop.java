package fun.dungeon.debauchery.arskingdom.orb.rain;

import com.hollingsworth.arsnouveau.api.spell.SpellResolver;
import com.hollingsworth.arsnouveau.api.util.DamageUtil;
import com.hollingsworth.arsnouveau.common.entity.EntityProjectileSpell;
import com.hollingsworth.arsnouveau.setup.registry.DamageTypesRegistry;
import com.minecolonies.api.colony.IColony;
import fun.dungeon.debauchery.arskingdom.config.AKConfig;
import fun.dungeon.debauchery.arskingdom.orb.HeartBlockBreaker;
import fun.dungeon.debauchery.arskingdom.orb.beam.BeamTargets;
import fun.dungeon.debauchery.arskingdom.style.HeartLook;
import fun.dungeon.debauchery.arskingdom.style.HeartRainTimeline;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * One drop of the rain: Ars's own spell projectile, so every client draws it as one, in the spell's projectile style (the kingdom's, in
 * the colony's color, for a kingdom cast). Only the server knows it is ours: it adds the drop's damage and block breaking, and lets the
 * rain's friends (and other drops) through. The rest of the spell resolves where it hits, as for any projectile. Never saved.
 */
public class HeartRainDrop extends EntityProjectileSpell {
    private static final int MAX_BREAKS = 64;

    private final ServerPlayer caster;
    private final @Nullable IColony colony;
    private final RainStats stats;
    private final HeartLook<HeartRainTimeline> look;
    private final HeartBlockBreaker breaker;

    public HeartRainDrop(ServerPlayer caster, @Nullable IColony colony, RainStats stats, HeartLook<HeartRainTimeline> look, SpellResolver resolver,
                         Vec3 at) {
        super(caster.serverLevel(), resolver);
        this.caster = caster;
        this.colony = colony;
        this.stats = stats;
        this.look = look;
        this.breaker = new HeartBlockBreaker(caster.serverLevel(), caster, colony, HeartBlockBreaker.Rules.of(stats.breaksBlocks(), stats.hardness()));
        setOwner(caster);
        setPos(at);
        setGravity(false);
        shoot(0, -1, 0, (float) stats.speed(), 0);
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        if (entity == caster || entity instanceof Projectile) {
            return false;
        }
        if (entity instanceof LivingEntity living && BeamTargets.spares(caster, colony, living, AKConfig.ORB_FRIENDLY_FIRE.get())) {
            return false;                                    // falls on through
        }
        return super.canHitEntity(entity);
    }

    @Override
    protected void onHit(HitResult hit) {
        if (!(level() instanceof ServerLevel level) || isRemoved()) {
            super.onHit(hit);
            return;
        }
        if (hit instanceof EntityHitResult entityHit && entityHit.getEntity() instanceof LivingEntity target) {
            target.invulnerableTime = 0;                     // drops come thick and fast: the last one's hit mustn't swallow this one
            target.hurt(DamageUtil.source(level, DamageTypesRegistry.GENERIC_SPELL_DAMAGE, caster), (float) stats.damage());
            target.invulnerableTime = 0;                     // nor this hit the spell's damage
            look.impact(level, target.getBoundingBox().getCenter());
            super.onHit(hit);
        } else if (hit instanceof BlockHitResult blockHit && hit.getType() == HitResult.Type.BLOCK) {
            super.onHit(hit);                                // first, while the block is there: Ars resolves on it and ends the drop
            breakAround(blockHit.getBlockPos());
            look.impact(level, hit.getLocation());
            discard();                                       // never falls on through the hole it made
        } else {
            super.onHit(hit);
        }
    }

    /** The block it hit and those within its blast, as the rules allow. */
    private void breakAround(BlockPos center) {
        if (!breaker.rules().destroys()) {
            return;
        }
        breaker.budget(MAX_BREAKS);
        int r = stats.blast();
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-r, -r, -r), center.offset(r, r, r))) {
            if (pos.distSqr(center) <= r * r + 0.5 && !breaker.tryBreak(pos)) {
                return;
            }
        }
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }
}
