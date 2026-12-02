package fun.dungeon.debauchery.arskingdom.orb.rain;

import fun.dungeon.debauchery.arskingdom.orb.HeartFocus;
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

/**
 * What players see of the rain: the kingdom's casting circle {@link #height()} blocks above where it was cast, growing while it charges.
 * It sits on the ground at the cast point, so its sounds (charge hum, chimes) play by the caster; the circle is drawn above. It decides
 * nothing ({@link RainSpell} does) and is never saved.
 */
public class HeartRainEntity extends Entity implements HeartFocus {
    private static final EntityDataAccessor<Integer> COLOR = SynchedEntityData.defineId(HeartRainEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<CompoundTag> CIRCLE = SynchedEntityData.defineId(HeartRainEntity.class, EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<String> SCHOOL = SynchedEntityData.defineId(HeartRainEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Float> RADIUS = SynchedEntityData.defineId(HeartRainEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> HEIGHT = SynchedEntityData.defineId(HeartRainEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> TIER = SynchedEntityData.defineId(HeartRainEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> FIRED = SynchedEntityData.defineId(HeartRainEntity.class, EntityDataSerializers.BOOLEAN);

    // Client: eased towards the synced radius.
    private float shownRadius;
    private float lastRadius;

    public HeartRainEntity(EntityType<? extends HeartRainEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
        noCulling = true;
        setNoGravity(true);
    }

    public static HeartRainEntity create(ServerPlayer caster, Vec3 origin, int color, float radius, float height, int tier) {
        HeartRainEntity rain = new HeartRainEntity(AKEntities.HEART_RAIN.get(), caster.serverLevel());
        rain.setPos(origin);
        rain.entityData.set(COLOR, color);
        rain.entityData.set(HEIGHT, height);
        rain.setRadius(radius);
        rain.setTier(tier);
        return rain;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(COLOR, 0xFFFFFF).define(CIRCLE, new CompoundTag()).define(SCHOOL, "").define(RADIUS, 0F).define(HEIGHT, 30F)
                .define(TIER, 0).define(FIRED, false);
    }

    /** The middle of the circle. */
    public Vec3 center() {
        return position().add(0, height(), 0);
    }

    public float radius() {
        return entityData.get(RADIUS);
    }

    public void setRadius(float radius) {
        entityData.set(RADIUS, radius);
    }

    public float height() {
        return entityData.get(HEIGHT);
    }

    public int color() {
        return entityData.get(COLOR);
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
        return entityData.get(FIRED);
    }

    public void setFired() {
        entityData.set(FIRED, true);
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

    /** Client: the circle's radius this frame. */
    public float shownRadius(float partialTick) {
        return Mth.lerp(partialTick, lastRadius, shownRadius);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) {
            lastRadius = shownRadius;
            shownRadius += (radius() - shownRadius) * 0.2F;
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
