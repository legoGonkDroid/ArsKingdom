package fun.dungeon.debauchery.arskingdom.registry;

import com.minecolonies.api.colony.buildings.registry.BuildingEntry;
import com.minecolonies.apiimp.CommonMinecoloniesAPIImpl;
import com.minecolonies.api.entity.citizen.Skill;
import com.minecolonies.core.colony.buildings.modules.BuildingModules;
import com.minecolonies.core.colony.buildings.modules.WorkerBuildingModule;
import com.minecolonies.core.colony.buildings.moduleviews.SettingsModuleView;
import com.minecolonies.core.colony.buildings.moduleviews.WorkerBuildingModuleView;
import com.minecolonies.core.colony.buildings.views.EmptyView;
import fun.dungeon.debauchery.arskingdom.ArsKingdom;
import fun.dungeon.debauchery.arskingdom.building.BuildingSourceSanctum;
import fun.dungeon.debauchery.arskingdom.building.BuildingImbuementHall;
import fun.dungeon.debauchery.arskingdom.building.modules.ImbuerCraftingModule;
import fun.dungeon.debauchery.arskingdom.building.BuildingArtificerHall;
import fun.dungeon.debauchery.arskingdom.building.modules.ArtificerCraftingModule;
import com.minecolonies.core.colony.buildings.modules.CraftingWorkerBuildingModule;
import com.minecolonies.core.colony.buildings.moduleviews.CraftingModuleView;
import fun.dungeon.debauchery.arskingdom.building.modules.RulesSettingsModule;
import com.minecolonies.core.colony.buildings.AbstractBuildingGuards;
import com.minecolonies.core.colony.buildings.modules.GuardBuildingModule;
import com.minecolonies.core.colony.buildings.moduleviews.CombinedHiringLimitModuleView;
import fun.dungeon.debauchery.arskingdom.battlemage.BattlemageSchools;
import fun.dungeon.debauchery.arskingdom.battlemage.MageSchool;
import fun.dungeon.debauchery.arskingdom.building.BuildingMageTower;
import fun.dungeon.debauchery.arskingdom.building.modules.BattlemageBuildingModule;
import com.minecolonies.api.colony.buildings.IBuilding;
import java.util.EnumMap;
import java.util.Map;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** MineColonies building entries and module producers. Module keys are unique across all mods: prefix them. */
public final class AKBuildings {
    public static final DeferredRegister<BuildingEntry> BUILDINGS =
            DeferredRegister.create(CommonMinecoloniesAPIImpl.BUILDINGS, ArsKingdom.MODID);

    /** The Ars Kingdom rules tab (Source Sanctum). */
    public static final BuildingEntry.ModuleProducer<RulesSettingsModule, SettingsModuleView> RULES =
            new BuildingEntry.ModuleProducer<>("ars_kingdom_rules", RulesSettingsModule::new, () -> SettingsModuleView::new);

    /** The source keeper: Mana (primary: source per fuel), Focus (secondary: speed); one per Sanctum. */
    public static final BuildingEntry.ModuleProducer<WorkerBuildingModule, WorkerBuildingModuleView> SOURCE_KEEPER_WORK =
            new BuildingEntry.ModuleProducer<>("ars_kingdom_sourcekeeper_work",
                    () -> new WorkerBuildingModule(AKJobs.SOURCE_KEEPER.get(), Skill.Mana, Skill.Focus, false, b -> 1),
                    () -> WorkerBuildingModuleView::new);

    /** The Sanctum's source tab: the colony store (M3a). */
    public static final BuildingEntry.ModuleProducer<fun.dungeon.debauchery.arskingdom.building.modules.SourceStoreModule,
            fun.dungeon.debauchery.arskingdom.building.modules.SourceStoreModuleView> SOURCE_STORE =
            new BuildingEntry.ModuleProducer<>("ars_kingdom_source_store", fun.dungeon.debauchery.arskingdom.building.modules.SourceStoreModule::new,
                    () -> fun.dungeon.debauchery.arskingdom.building.modules.SourceStoreModuleView::new);

    /** The Sanctum's Style tab: how the kingdom's spells look and sound. */
    public static final BuildingEntry.ModuleProducer<fun.dungeon.debauchery.arskingdom.building.modules.StyleModule,
            fun.dungeon.debauchery.arskingdom.building.modules.StyleModuleView> STYLE =
            new BuildingEntry.ModuleProducer<>("ars_kingdom_style", fun.dungeon.debauchery.arskingdom.building.modules.StyleModule::new,
                    () -> fun.dungeon.debauchery.arskingdom.building.modules.StyleModuleView::new);

    public static final DeferredHolder<BuildingEntry, BuildingEntry> SOURCE_SANCTUM = BUILDINGS.register(BuildingSourceSanctum.SCHEMATIC,
            () -> new BuildingEntry.Builder()
                    .setBuildingBlock(AKBlocks.SOURCE_SANCTUM.get())
                    .setBuildingProducer(BuildingSourceSanctum::new)
                    .setBuildingViewProducer(() -> EmptyView::new)
                    .setRegistryName(ArsKingdom.id(BuildingSourceSanctum.SCHEMATIC))
                    .addBuildingModuleProducer(SOURCE_KEEPER_WORK)
                    .addBuildingModuleProducer(SOURCE_STORE)
                    .addBuildingModuleProducer(STYLE)
                    .addBuildingModuleProducer(RULES)
                    .addBuildingModuleProducer(BuildingModules.MIN_STOCK)
                    .addBuildingModuleProducer(BuildingModules.STATS_MODULE)
                    .createBuildingEntry());

    /** The Imbuer: Mana (primary: crafting speed), Knowledge (secondary); one per hall level (one per machine). */
    public static final BuildingEntry.ModuleProducer<CraftingWorkerBuildingModule, WorkerBuildingModuleView> IMBUER_WORK =
            new BuildingEntry.ModuleProducer<>("ars_kingdom_imbuer_work",
                    () -> new CraftingWorkerBuildingModule(AKJobs.IMBUER.get(), Skill.Mana, Skill.Knowledge, false, b -> Math.max(1, b.getBuildingLevel())),
                    () -> WorkerBuildingModuleView::new);

    /** The Imbuer's recipes ({@code imbuer_custom}), imported from Ars's imbuement recipes. */
    public static final BuildingEntry.ModuleProducer<ImbuerCraftingModule, CraftingModuleView> IMBUER_CRAFT =
            new BuildingEntry.ModuleProducer<>("ars_kingdom_imbuer_craft",
                    () -> new ImbuerCraftingModule(AKJobs.IMBUER.get()),
                    () -> CraftingModuleView::new);

    public static final DeferredHolder<BuildingEntry, BuildingEntry> IMBUEMENT_HALL = BUILDINGS.register(BuildingImbuementHall.SCHEMATIC,
            () -> new BuildingEntry.Builder()
                    .setBuildingBlock(AKBlocks.IMBUEMENT_HALL.get())
                    .setBuildingProducer(BuildingImbuementHall::new)
                    .setBuildingViewProducer(() -> EmptyView::new)
                    .setRegistryName(ArsKingdom.id(BuildingImbuementHall.SCHEMATIC))
                    .addBuildingModuleProducer(IMBUER_WORK)
                    .addBuildingModuleProducer(IMBUER_CRAFT)
                    .addBuildingModuleProducer(BuildingModules.SETTINGS_CRAFTER_RECIPE)
                    .addBuildingModuleProducer(BuildingModules.CRAFT_TASK_VIEW)
                    .addBuildingModuleProducer(BuildingModules.MIN_STOCK)
                    .addBuildingModuleProducer(BuildingModules.STATS_MODULE)
                    .createBuildingEntry());

    /** The Artificer: Mana (primary: crafting speed), Dexterity (secondary); one per hall level (one per machine). */
    public static final BuildingEntry.ModuleProducer<CraftingWorkerBuildingModule, WorkerBuildingModuleView> ARTIFICER_WORK =
            new BuildingEntry.ModuleProducer<>("ars_kingdom_artificer_work",
                    () -> new CraftingWorkerBuildingModule(AKJobs.ARTIFICER.get(), Skill.Mana, Skill.Dexterity, false, b -> Math.max(1, b.getBuildingLevel())),
                    () -> WorkerBuildingModuleView::new);

    /** The Artificer's recipes ({@code artificer_custom}), imported from Ars's apparatus recipes. */
    public static final BuildingEntry.ModuleProducer<ArtificerCraftingModule, CraftingModuleView> ARTIFICER_CRAFT =
            new BuildingEntry.ModuleProducer<>("ars_kingdom_artificer_craft",
                    () -> new ArtificerCraftingModule(AKJobs.ARTIFICER.get()),
                    () -> CraftingModuleView::new);

    public static final DeferredHolder<BuildingEntry, BuildingEntry> ARTIFICER_HALL = BUILDINGS.register(BuildingArtificerHall.SCHEMATIC,
            () -> new BuildingEntry.Builder()
                    .setBuildingBlock(AKBlocks.ARTIFICER_HALL.get())
                    .setBuildingProducer(BuildingArtificerHall::new)
                    .setBuildingViewProducer(() -> EmptyView::new)
                    .setRegistryName(ArsKingdom.id(BuildingArtificerHall.SCHEMATIC))
                    .addBuildingModuleProducer(ARTIFICER_WORK)
                    .addBuildingModuleProducer(ARTIFICER_CRAFT)
                    .addBuildingModuleProducer(BuildingModules.SETTINGS_CRAFTER_RECIPE)
                    .addBuildingModuleProducer(BuildingModules.CRAFT_TASK_VIEW)
                    .addBuildingModuleProducer(BuildingModules.MIN_STOCK)
                    .addBuildingModuleProducer(BuildingModules.STATS_MODULE)
                    .createBuildingEntry());

    /** Battlemage work modules: one battlemage per tower level. */
    public static final Map<MageSchool, BuildingEntry.ModuleProducer<GuardBuildingModule, CombinedHiringLimitModuleView>> BATTLEMAGE_WORK =
            new EnumMap<>(MageSchool.class);

    /**
     * Mage Towers, one per registered school, with a Guard Tower's modules. {@code GUARD_TOOL} is the guard scepter's tab (manual
     * patrol points and guard position), not equipment.
     */
    public static final Map<MageSchool, DeferredHolder<BuildingEntry, BuildingEntry>> MAGE_TOWERS = new EnumMap<>(MageSchool.class);

    static {
        for (BattlemageSchools.Entry entry : BattlemageSchools.REGISTERED) {
            MageSchool school = entry.school();
            BuildingEntry.ModuleProducer<GuardBuildingModule, CombinedHiringLimitModuleView> work = new BuildingEntry.ModuleProducer<>(
                    school.workModuleKey(),
                    () -> new BattlemageBuildingModule(AKGuardTypes.BATTLEMAGES.get(school).get(), true, IBuilding::getBuildingLevel),
                    () -> CombinedHiringLimitModuleView::new);
            BATTLEMAGE_WORK.put(school, work);
            MAGE_TOWERS.put(school, BUILDINGS.register(school.hutId(), () -> new BuildingEntry.Builder()
                    .setBuildingBlock(AKBlocks.MAGE_TOWERS.get(school).get())
                    .setBuildingProducer((colony, pos) -> new BuildingMageTower(colony, pos, school))
                    .setBuildingViewProducer(() -> AbstractBuildingGuards.View::new)
                    .setRegistryName(ArsKingdom.id(school.hutId()))
                    .addBuildingModuleProducer(work)
                    .addBuildingModuleProducer(BuildingModules.GUARD_TOOL)
                    .addBuildingModuleProducer(BuildingModules.GUARD_ENTITY_LIST)
                    .addBuildingModuleProducer(BuildingModules.GUARD_SETTINGS)
                    .addBuildingModuleProducer(BuildingModules.MIN_STOCK)
                    .addBuildingModuleProducer(BuildingModules.BED)
                    .addBuildingModuleProducer(BuildingModules.STATS_MODULE)
                    .createBuildingEntry()));
        }
    }

    private AKBuildings() {
    }
}
