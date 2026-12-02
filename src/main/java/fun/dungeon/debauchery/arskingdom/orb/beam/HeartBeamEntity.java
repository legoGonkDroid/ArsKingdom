package fun.dungeon.debauchery.arskingdom.orb.beam;

import fun.dungeon.debauchery.arskingdom.orb.HeartFocus;
import fun.dungeon.debauchery.arskingdom.registry.AKEntities;
import fun.dungeon.debauchery.arskingdom.registry.AKSounds;
import net.minecraft.sounds.SoundEvent;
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

/**
 * What players see of the beam: the rune circle at the point where charging started, and the beam itself once it fires. It decides
 * nothing (the caster's session does) and is never saved. It points wherever its caster looks.
 */
public class HeartBeamEntity extends Entity implements HeartFocus {
    /** The rune circle's radius over the beam's. */
    public static final float CIRCLE_SCALE = 1.1F;
    /** The circle and the beam start this far from the charge point, so a caster still standing there sees them. */
    public static final float BASE_OFFSET = 1.0F;
    private static final EntityDataAccessor<Integer> CASTER = SynchedEntityData.defineId(HeartBeamEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> COLOR = SynchedEntityData.defineId(HeartBeamEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<CompoundTag> CIRCLE = SynchedEntityData.defineId(HeartBeamEntity.class, EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<String> SCHOOL = SynchedEntityData.defineId(HeartBeamEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Float> RADIUS = SynchedEntityData.defineId(HeartBeamEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> LENGTH = SynchedEntityData.defineId(HeartBeamEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> TIER = SynchedEntityData.defineId(HeartBeamEntity.class, EntityDataSerializers.INT);
    /** Sounds reach full volume at this tier and stay there. */
    public static final int LOUDEST_TIER = 10;

    // Client: eased towards the synced values.
    private float shownRadius;
    private float lastRadius;
    private float shownLength;
    private float lastLength;

    public HeartBeamEntity(EntityType<? extends HeartBeamEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
        noCulling = true;
        setNoGravity(true);
    }

    /**
     * How loud its sounds play at a tier: 0.3 at tier 0, rising to 1.0 (a sound file's own level, never more) at {@link #LOUDEST_TIER}.
     * Volumes over 1 would only carry further, not play louder, so bigger beams are heard further through the sounds' range instead.
     */
    public static float loudness(int tier) {
        return 0.3F + 0.7F * Math.min(Math.max(tier, 0), LOUDEST_TIER) / LOUDEST_TIER;
    }

    public static HeartBeamEntity create(ServerPlayer caster, Vec3 origin, int color, float radius, int tier) {
        HeartBeamEntity beam = new HeartBeamEntity(AKEntities.HEART_BEAM.get(), caster.serverLevel());
        beam.setPos(origin);
        beam.entityData.set(CASTER, caster.getId());
        beam.entityData.set(COLOR, color);
        beam.setRadius(radius);
        beam.setTier(tier);
        beam.face(caster);
        return beam;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(CASTER, 0).define(COLOR, 0xFFFFFF).define(CIRCLE, new CompoundTag()).define(SCHOOL, "").define(RADIUS, 0F).define(LENGTH, 0F).define(TIER, 0);
    }

    /** Server: the direction for clients that don't know the caster. */
    public void face(ServerPlayer caster) {
        setYRot(caster.getYRot());
        setXRot(caster.getXRot());
    }

    /** The beam's radius at the current tier. */
    public float radius() {
        return entityData.get(RADIUS);
    }

    public void setRadius(float radius) {
        entityData.set(RADIUS, radius);
    }

    public float circleRadius() {
        return radius() * CIRCLE_SCALE;
    }

    /** How far the beam reaches; 0 while it hasn't fired. */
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
    public boolean fired() {
        return length() > 0;
    }

    @Override
    public SoundEvent firingLoop() {
        return AKSounds.BEAM_LOOP.get();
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

    /** Client: where it points this frame. */
    public Vec3 direction(float partialTick) {
        Entity caster = level().getEntity(entityData.get(CASTER));
        return caster == null ? getViewVector(partialTick) : caster.getViewVector(partialTick);
    }

    /** Client: the beam's radius this frame. */
    public float shownRadius(float partialTick) {
        return Mth.lerp(partialTick, lastRadius, shownRadius);
    }

    /** Client: the beam's length this frame. */
    public float shownLength(float partialTick) {
        return Math.min(Mth.lerp(partialTick, lastLength, shownLength), length());
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) {
            lastRadius = shownRadius;
            shownRadius += (radius() - shownRadius) * 0.2F;
            lastLength = shownLength;
            shownLength = Math.min(length(), shownLength + 16F);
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
