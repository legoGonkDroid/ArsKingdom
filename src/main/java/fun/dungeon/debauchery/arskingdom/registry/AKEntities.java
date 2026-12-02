package fun.dungeon.debauchery.arskingdom.registry;

import fun.dungeon.debauchery.arskingdom.ArsKingdom;
import fun.dungeon.debauchery.arskingdom.orb.beam.HeartBeamEntity;
import fun.dungeon.debauchery.arskingdom.orb.rain.HeartRainEntity;
import fun.dungeon.debauchery.arskingdom.orb.sword.HeartSwordEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class AKEntities {
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, ArsKingdom.MODID);

    /** The beam heart glyph's circle and beam. */
    public static final DeferredHolder<EntityType<?>, EntityType<HeartBeamEntity>> HEART_BEAM = ENTITIES.register("heart_beam",
            () -> EntityType.Builder.<HeartBeamEntity>of(HeartBeamEntity::new, MobCategory.MISC).sized(0.1F, 0.1F).noSave().noSummon()
                    .fireImmune().clientTrackingRange(16).updateInterval(1).build("heart_beam"));

    /** The sword heart glyph's sword. */
    public static final DeferredHolder<EntityType<?>, EntityType<HeartSwordEntity>> HEART_SWORD = ENTITIES.register("heart_sword",
            () -> EntityType.Builder.<HeartSwordEntity>of(HeartSwordEntity::new, MobCategory.MISC).sized(0.1F, 0.1F).noSave().noSummon()
                    .fireImmune().clientTrackingRange(16).updateInterval(1).build("heart_sword"));

    /** The rain heart glyph's circle (drops are Ars's own spell projectiles). */
    public static final DeferredHolder<EntityType<?>, EntityType<HeartRainEntity>> HEART_RAIN = ENTITIES.register("heart_rain",
            () -> EntityType.Builder.<HeartRainEntity>of(HeartRainEntity::new, MobCategory.MISC).sized(0.1F, 0.1F).noSave().noSummon()
                    .fireImmune().clientTrackingRange(16).updateInterval(1).build("heart_rain"));

    private AKEntities() {
    }
}
