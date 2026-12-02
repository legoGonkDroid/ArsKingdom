package fun.dungeon.debauchery.arskingdom.registry;

import fun.dungeon.debauchery.arskingdom.ArsKingdom;
import fun.dungeon.debauchery.arskingdom.orb.beam.HeartBeamEntity;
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

    private AKEntities() {
    }
}
