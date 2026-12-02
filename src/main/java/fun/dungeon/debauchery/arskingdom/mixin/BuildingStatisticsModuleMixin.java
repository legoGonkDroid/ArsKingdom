package fun.dungeon.debauchery.arskingdom.mixin;

import com.minecolonies.api.colony.buildings.modules.AbstractBuildingModule;
import com.minecolonies.core.colony.buildings.modules.BuildingStatisticsModule;
import fun.dungeon.debauchery.arskingdom.source.WorkTithe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The workers' tithe: every worker hut's statistics module is bumped by its AI each time the worker crafts, harvests, places a
 * block, delivers and so on. MineColonies has no event for that, so this forwards each bump to {@link WorkTithe}. Server side only
 * (clients have the module's view instead).
 */
@Mixin(value = BuildingStatisticsModule.class, remap = false)
public abstract class BuildingStatisticsModuleMixin {
    @Inject(method = "increment(Ljava/lang/String;)V", at = @At("HEAD"))
    private void ars_kingdom$tithe(String stat, CallbackInfo ci) {
        WorkTithe.onStat(((AbstractBuildingModule) (Object) this).getBuilding(), stat, 1);
    }

    @Inject(method = "incrementBy(Ljava/lang/String;I)V", at = @At("HEAD"))
    private void ars_kingdom$titheBy(String stat, int count, CallbackInfo ci) {
        WorkTithe.onStat(((AbstractBuildingModule) (Object) this).getBuilding(), stat, count);
    }
}
