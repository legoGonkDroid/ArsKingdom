package fun.dungeon.debauchery.arskingdom;

import com.mojang.logging.LogUtils;
import fun.dungeon.debauchery.arskingdom.colony.BuildingColors;
import fun.dungeon.debauchery.arskingdom.colony.ColonyDye;
import fun.dungeon.debauchery.arskingdom.colony.ColonyLookup;
import fun.dungeon.debauchery.arskingdom.colony.ColonyRules;
import fun.dungeon.debauchery.arskingdom.registry.AKBlockEntities;
import fun.dungeon.debauchery.arskingdom.registry.AKBlocks;
import fun.dungeon.debauchery.arskingdom.registry.AKBuildings;
import fun.dungeon.debauchery.arskingdom.registry.AKEquipmentTypes;
import fun.dungeon.debauchery.arskingdom.registry.AKGuardTypes;
import fun.dungeon.debauchery.arskingdom.battlemage.BattlemageStatus;
import fun.dungeon.debauchery.arskingdom.source.SourceStatus;
import fun.dungeon.debauchery.arskingdom.source.CraftingSourceCosts;
import fun.dungeon.debauchery.arskingdom.battlemage.BattlemageSpellGuard;
import fun.dungeon.debauchery.arskingdom.battlemage.BattlemageUpkeep;
import fun.dungeon.debauchery.arskingdom.battlemage.SchoolSpells;
import fun.dungeon.debauchery.arskingdom.battlemage.BattlemageEquipment;
import fun.dungeon.debauchery.arskingdom.ai.EntityAIBattlemage;
import fun.dungeon.debauchery.arskingdom.ai.EntityAIWorkImbuer;
import fun.dungeon.debauchery.arskingdom.imbuement.ImbuementRecipeImporter;
import fun.dungeon.debauchery.arskingdom.apparatus.ApparatusRecipeImporter;
import fun.dungeon.debauchery.arskingdom.ai.EntityAIWorkArtificer;
import fun.dungeon.debauchery.arskingdom.job.JobArtificer;
import fun.dungeon.debauchery.arskingdom.job.JobImbuer;
import com.minecolonies.api.colony.interactionhandling.InteractionValidatorRegistry;
import net.minecraft.network.chat.Component;
import fun.dungeon.debauchery.arskingdom.registry.AKItems;
import fun.dungeon.debauchery.arskingdom.registry.AKJobs;
import fun.dungeon.debauchery.arskingdom.colony.dye.ColonyDyeEvents;
import fun.dungeon.debauchery.arskingdom.colony.dye.ColonyDyeSweeps;
import fun.dungeon.debauchery.arskingdom.colony.dye.DyeSweepQueue;
import fun.dungeon.debauchery.arskingdom.command.AKCommands;
import fun.dungeon.debauchery.arskingdom.config.AKConfig;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import net.minecraft.server.MinecraftServer;
import org.slf4j.Logger;

/** Ars Kingdom: ties Ars Nouveau into MineColonies. See CLAUDE.md for the design. */
@Mod(ArsKingdom.MODID)
public final class ArsKingdom {
    public static final String MODID = "ars_kingdom";
    public static final Logger LOGGER = LogUtils.getLogger();

    public ArsKingdom(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.SERVER, AKConfig.SPEC);
        container.registerConfig(ModConfig.Type.CLIENT, fun.dungeon.debauchery.arskingdom.config.AKClientConfig.SPEC);
        AKBlocks.BLOCKS.register(modBus);
        fun.dungeon.debauchery.arskingdom.registry.AKComponents.COMPONENTS.register(modBus);
        fun.dungeon.debauchery.arskingdom.registry.AKHeartGlyphs.GLYPHS.register(modBus);
        fun.dungeon.debauchery.arskingdom.registry.AKEntities.ENTITIES.register(modBus);
        fun.dungeon.debauchery.arskingdom.registry.AKSounds.SOUNDS.register(modBus);
        fun.dungeon.debauchery.arskingdom.style.HeartTimelines.TIMELINES.register(modBus);
        fun.dungeon.debauchery.arskingdom.style.HeartSpellSounds.init();
        AKItems.ITEMS.register(modBus);
        AKItems.TABS.register(modBus);
        AKBlockEntities.BLOCK_ENTITIES.register(modBus);
        AKBuildings.BUILDINGS.register(modBus);
        AKJobs.JOBS.register(modBus);
        AKEquipmentTypes.EQUIPMENT_TYPES.register(modBus);
        AKGuardTypes.GUARD_TYPES.register(modBus);
        BattlemageStatus.init();
        SourceStatus.init();
        BuildingColors.init();
        com.hollingsworth.arsnouveau.api.registry.GlyphRegistry.registerSpell(fun.dungeon.debauchery.arskingdom.orb.spell.MethodHeartBeam.INSTANCE);
        com.hollingsworth.arsnouveau.api.registry.GlyphRegistry.registerSpell(fun.dungeon.debauchery.arskingdom.orb.spell.MethodHeartSword.INSTANCE);
        com.hollingsworth.arsnouveau.api.registry.GlyphRegistry.registerSpell(fun.dungeon.debauchery.arskingdom.orb.spell.MethodHeartRain.INSTANCE);
        com.hollingsworth.arsnouveau.api.registry.GlyphRegistry.registerSpell(fun.dungeon.debauchery.arskingdom.orb.spell.AugmentCharge.INSTANCE);
        modBus.addListener(ArsKingdom::onConfig);
        modBus.addListener(ArsKingdom::onConfigReload);
        modBus.addListener(ArsKingdom::onCommonSetup);
        modBus.addListener(AKBlockEntities::registerCapabilities);
        modBus.addListener(fun.dungeon.debauchery.arskingdom.network.AKNetwork::register);
        if (net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) {
            modBus.addListener(fun.dungeon.debauchery.arskingdom.client.HeartRendering::registerRenderers);
            fun.dungeon.debauchery.arskingdom.client.orb.OrbClient.init(modBus);
            NeoForge.EVENT_BUS.register(fun.dungeon.debauchery.arskingdom.client.SourceArcs.class);
        }

        NeoForge.EVENT_BUS.register(ColonyLookup.class);
        NeoForge.EVENT_BUS.register(ColonyRules.class);
        NeoForge.EVENT_BUS.register(BuildingColors.class);
        NeoForge.EVENT_BUS.register(AKCommands.class);
        NeoForge.EVENT_BUS.register(ColonyDyeEvents.class);
        NeoForge.EVENT_BUS.register(DyeSweepQueue.class);
        NeoForge.EVENT_BUS.register(ColonyDyeSweeps.class);
        NeoForge.EVENT_BUS.register(BattlemageUpkeep.class);
        NeoForge.EVENT_BUS.register(fun.dungeon.debauchery.arskingdom.style.KingdomStyles.class);
        NeoForge.EVENT_BUS.register(SchoolSpells.class);
        NeoForge.EVENT_BUS.register(BattlemageSpellGuard.class);
        NeoForge.EVENT_BUS.register(CraftingSourceCosts.class);
        NeoForge.EVENT_BUS.register(ImbuementRecipeImporter.class);
        NeoForge.EVENT_BUS.register(ApparatusRecipeImporter.class);
        NeoForge.EVENT_BUS.register(fun.dungeon.debauchery.arskingdom.heart.HeartEvents.class);
        NeoForge.EVENT_BUS.register(fun.dungeon.debauchery.arskingdom.source.HeartSync.class);
        NeoForge.EVENT_BUS.register(fun.dungeon.debauchery.arskingdom.source.WorkTithe.class);
        NeoForge.EVENT_BUS.register(fun.dungeon.debauchery.arskingdom.orb.OrbCasting.class);
        NeoForge.EVENT_BUS.register(fun.dungeon.debauchery.arskingdom.orb.beam.BeamCasts.class);
        NeoForge.EVENT_BUS.register(fun.dungeon.debauchery.arskingdom.research.ResearchEffects.class);
    }

    private static void onCommonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(ColonyDyeSweeps::subscribeMineColonies);
        event.enqueueWork(AKJobs::registerCitizenSounds);
        event.enqueueWork(() -> {
            fun.dungeon.debauchery.arskingdom.orb.spell.MethodHeartBeam.INSTANCE.addAddonAugments();
            fun.dungeon.debauchery.arskingdom.orb.spell.MethodHeartSword.INSTANCE.addAddonAugments();
            fun.dungeon.debauchery.arskingdom.orb.spell.MethodHeartRain.INSTANCE.addAddonAugments();
        });
        event.enqueueWork(fun.dungeon.debauchery.arskingdom.heart.HeartEvents::subscribeMineColonies);
        // The Heart dyes like a source relay: Ars Deco's 16 relay textures (M3a).
        event.enqueueWork(() -> fun.dungeon.debauchery.arskingdom.compat.ArsDecoBridge.registerTarget(
                AKBlocks.HEART.get(), AKItems.HEART.get(), "source_relay"));
        // The keeper's "needs a Heart" message clears once the colony has one.
        event.enqueueWork(() -> InteractionValidatorRegistry.registerStandardPredicate(
                Component.translatable(fun.dungeon.debauchery.arskingdom.ai.EntityAIWorkSourceKeeper.NO_HEART_KEY),
                citizen -> !fun.dungeon.debauchery.arskingdom.source.ColonySourceStore.hasHeart(citizen.getColony())));
        // Waiting-for-source messages clear once the citizen's draw is granted (or the cause goes away).
        for (var status : java.util.List.of(fun.dungeon.debauchery.arskingdom.source.SourceDraw.Status.WAITING,
                fun.dungeon.debauchery.arskingdom.source.SourceDraw.Status.NO_HEART, fun.dungeon.debauchery.arskingdom.source.SourceDraw.Status.TOO_BIG)) {
            String key = switch (status) {
                case WAITING -> fun.dungeon.debauchery.arskingdom.source.SourceDraw.WAITING_KEY;
                case NO_HEART -> fun.dungeon.debauchery.arskingdom.source.SourceDraw.NO_HEART_KEY;
                default -> fun.dungeon.debauchery.arskingdom.source.SourceDraw.TOO_BIG_KEY;
            };
            event.enqueueWork(() -> InteractionValidatorRegistry.registerStandardPredicate(Component.translatable(key),
                    citizen -> fun.dungeon.debauchery.arskingdom.source.SourceDraw.isBlocked(citizen, status)));
        }
        // The battlemage's "not allowed to work" message clears itself once it is fully equipped.
        event.enqueueWork(() -> InteractionValidatorRegistry.registerStandardPredicate(
                Component.translatable(EntityAIBattlemage.NOT_ALLOWED_KEY), BattlemageEquipment::isUnequippedBattlemage));
        // The Imbuer's "no chamber" / "not enough pedestals" messages clear once it gets past that point.
        event.enqueueWork(() -> InteractionValidatorRegistry.registerStandardPredicate(
                Component.translatable(EntityAIWorkImbuer.NO_CHAMBER_KEY),
                citizen -> citizen.getJob() instanceof JobImbuer job && job.getBlocked() == JobImbuer.Blocked.NO_CHAMBER));
        event.enqueueWork(() -> InteractionValidatorRegistry.registerStandardPredicate(
                Component.translatable(EntityAIWorkImbuer.PEDESTALS_KEY),
                citizen -> citizen.getJob() instanceof JobImbuer job && job.getBlocked() == JobImbuer.Blocked.PEDESTALS));
        // The Artificer's "no apparatus" / "not enough pedestals" / "not enough source" messages, likewise.
        event.enqueueWork(() -> InteractionValidatorRegistry.registerStandardPredicate(
                Component.translatable(EntityAIWorkArtificer.NO_APPARATUS_KEY),
                citizen -> citizen.getJob() instanceof JobArtificer job && job.getBlocked() == JobArtificer.Blocked.NO_APPARATUS));
        event.enqueueWork(() -> InteractionValidatorRegistry.registerStandardPredicate(
                Component.translatable(EntityAIWorkArtificer.PEDESTALS_KEY),
                citizen -> citizen.getJob() instanceof JobArtificer job && job.getBlocked() == JobArtificer.Blocked.PEDESTALS));
        event.enqueueWork(() -> InteractionValidatorRegistry.registerStandardPredicate(
                Component.translatable(EntityAIWorkArtificer.SOURCE_KEY),
                citizen -> citizen.getJob() instanceof JobArtificer job && job.getBlocked() == JobArtificer.Blocked.SOURCE));
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MODID, path);
    }

    private static void onConfig(ModConfigEvent.Loading event) {
        if (event.getConfig().getSpec() == AKConfig.SPEC) {
            ColonyDye.reload();
        }
    }

    private static void onConfigReload(ModConfigEvent.Reloading event) {
        if (event.getConfig().getSpec() == AKConfig.SPEC) {
            ColonyDye.reload();
            SchoolSpells.invalidate();                  // battlemage spell tuning may have changed
            // Reloads arrive on the config watcher thread: re-sweep from the server thread.
            MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
            if (server != null) {
                server.execute(() -> ColonyDyeSweeps.applyConfigChanges(server));
            }
        }
    }
}
