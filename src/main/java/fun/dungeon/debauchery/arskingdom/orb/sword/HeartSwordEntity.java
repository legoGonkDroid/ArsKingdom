package fun.dungeon.debauchery.arskingdom.orb.sword;

import fun.dungeon.debauchery.arskingdom.orb.HeartFocus;
import fun.dungeon.debauchery.arskingdom.orb.beam.HeartBeamEntity;
import fun.dungeon.debauchery.arskingdom.registry.AKEntities;
import fun.dungeon.debauchery.arskingdom.style.CircleStyle;
import fun.dungeon.debauchery.arskingdom.style.CircleSync;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * What players see of the sword: over its caster's head while charging, then swinging from where they stood. It decides nothing (the
 * {@link SwordSpell} does) and is never saved.
 *
 * <p>The swing: for the first {@link #WIND} of it the blade comes down from overhead to the caster's right, then it sweeps 180 degrees
 * through the front to the left. {@link #sweepAngle} is the blade's angle from straight ahead (positive to the right) at a point of it.
 */
public class HeartSwordEntity extends Entity implements HeartFocus {
    /** Part of the swing spent bringing the blade down to the right, before it sweeps. */
    public static final float WIND = 0.25F;
    /** Above the top of the caster's head, where the sword's grip starts. */
    public static final float OVERHEAD = 0.3F;
    private static final EntityDataAccessor<Integer> CASTER = SynchedEntityData.defineId(HeartSwordEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> COLOR = SynchedEntityData.defineId(HeartSwordEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<CompoundTag> CIRCLE = SynchedEntityData.defineId(HeartSwordEntity.class, EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<String> SCHOOL = SynchedEntityData.defineId(HeartSwordEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Float> LENGTH = SynchedEntityData.defineId(HeartSwordEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> TIER = SynchedEntityData.defineId(HeartSwordEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> SWING_YAW = SynchedEntityData.defineId(HeartSwordEntity.class, EntityDataSerializers.FLOAT);
    /** 0 while it hasn't swung. */
    private static final EntityDataAccessor<Integer> SWING_TICKS = SynchedEntityData.defineId(HeartSwordEntity.class, EntityDataSerializers.INT);

    // Client: eased towards the synced length; the swing counted from the tick it was first seen.
    private float shownLength;
    private float lastLength;
    private int swingSeen = -1;

    public HeartSwordEntity(EntityType<? extends HeartSwordEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
        noCulling = true;
        setNoGravity(true);
    }

    public static HeartSwordEntity create(ServerPlayer caster, int color, float length, int tier) {
        HeartSwordEntity sword = new HeartSwordEntity(AKEntities.HEART_SWORD.get(), caster.serverLevel());
        sword.entityData.set(CASTER, caster.getId());
        sword.entityData.set(COLOR, color);
        sword.setLength(length);
        sword.setTier(tier);
        sword.holdOver(caster);
        return sword;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(CASTER, 0).define(COLOR, 0xFFFFFF).define(CIRCLE, new CompoundTag()).define(SCHOOL, "").define(LENGTH, 0F).define(TIER, 0).define(SWING_YAW, 0F).define(SWING_TICKS, 0);
    }

    /** Server: over the caster's head. */
    public void holdOver(ServerPlayer caster) {
        setPos(caster.getX(), caster.getY() + caster.getBbHeight() + OVERHEAD, caster.getZ());
        setYRot(caster.getYRot());
    }

    /** Server: swings from {@code center}, facing {@code yaw}, over {@code ticks}. */
    public void swing(Vec3 center, float yaw, int ticks) {
        setPos(center);
        setYRot(yaw);
        entityData.set(SWING_YAW, yaw);
        entityData.set(SWING_TICKS, Math.max(1, ticks));
    }

    /** Where the swing comes from: the caster's middle. */
    public static Vec3 center(Entity caster) {
        return caster.position().add(0, caster.getBbHeight() * 0.6, 0);
    }

    /** The blade's angle from straight ahead at a point of the swing (0 to 1): +90 (right) until the sweep, then down to -90 (left). */
    public static float sweepAngle(float progress) {
        float p = Mth.clamp((progress - WIND) / (1 - WIND), 0, 1);
        return 90 - 180 * p;
    }

    /** A horizontal direction {@code angle} degrees right of {@code yaw}. */
    public static Vec3 direction(float yaw, float angle) {
        float a = (yaw + angle) * Mth.DEG_TO_RAD;
        return new Vec3(-Mth.sin(a), 0, Mth.cos(a));
    }

    /** The blade's length at its current tier. */
    public float length() {
        return entityData.get(LENGTH);
    }

    public void setLength(float length) {
        entityData.set(LENGTH, length);
    }

    @Override
    public int tier() {
        return entityData.get(TIER);
    }

    public void setTier(int tier) {
        entityData.set(TIER, tier);
    }

    @Override
    public void setCircle(CircleStyle style, String school) {
        entityData.set(CIRCLE, CircleSync.encode(style));
        entityData.set(SCHOOL, school);
    }

    public CircleStyle circle() {
        return CircleSync.decode(entityData.get(CIRCLE));
    }

    public String school() {
        return entityData.get(SCHOOL);
    }

    public int color() {
        return entityData.get(COLOR);
    }

    public float swingYaw() {
        return entityData.get(SWING_YAW);
    }

    public int swingTicks() {
        return entityData.get(SWING_TICKS);
    }

    @Override
    public boolean fired() {
        return swingTicks() > 0;
    }

    /** The swing sound's pitch: deeper the bigger the sword. */
    public static float swingPitch(int tier) {
        return 1.3F - 0.07F * Math.min(tier, HeartBeamEntity.LOUDEST_TIER);
    }

    /** Client: the caster, if this client knows them. */
    public @Nullable Entity caster() {
        return level().getEntity(entityData.get(CASTER));
    }

    /** Client: the blade's length this frame. */
    public float shownLength(float partialTick) {
        return Mth.lerp(partialTick, lastLength, shownLength);
    }

    /** Client: how far through the swing (0 to 1, more once it's over), or -1 before it. */
    public float swingProgress(float partialTick) {
        return swingSeen < 0 ? -1 : (tickCount - swingSeen + partialTick) / swingTicks();
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) {
            lastLength = shownLength;
            shownLength += (length() - shownLength) * 0.2F;
            if (swingSeen < 0 && fired()) {
                swingSeen = tickCount;
                lastLength = shownLength = length();
            }
        }
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return true;
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }
}
