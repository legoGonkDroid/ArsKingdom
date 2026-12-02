package fun.dungeon.debauchery.arskingdom.gametest;

import com.hollingsworth.arsnouveau.api.particle.PropertyParticleOptions;
import com.hollingsworth.arsnouveau.api.particle.configurations.HelixMotion;
import com.hollingsworth.arsnouveau.api.particle.configurations.SpiralMotion;
import com.hollingsworth.arsnouveau.api.particle.configurations.properties.ColorProperty;
import com.hollingsworth.arsnouveau.api.particle.configurations.properties.ParticleTypeProperty;
import com.hollingsworth.arsnouveau.api.particle.configurations.properties.PropMap;
import com.hollingsworth.arsnouveau.api.registry.ParticlePropertyRegistry;
import com.hollingsworth.arsnouveau.api.particle.timelines.LightTimeline;
import com.hollingsworth.arsnouveau.api.particle.timelines.ProjectileTimeline;
import com.hollingsworth.arsnouveau.api.particle.timelines.TimelineEntryData;
import com.hollingsworth.arsnouveau.api.particle.timelines.TimelineMap;
import com.hollingsworth.arsnouveau.api.registry.ParticleTimelineRegistry;
import com.hollingsworth.arsnouveau.client.particle.ParticleColor;
import com.hollingsworth.arsnouveau.client.registry.ModParticles;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.IColonyManager;
import com.mojang.authlib.GameProfile;
import fun.dungeon.debauchery.arskingdom.ArsKingdom;
import fun.dungeon.debauchery.arskingdom.battlemage.MageSchool;
import fun.dungeon.debauchery.arskingdom.battlemage.SchoolSpells;
import fun.dungeon.debauchery.arskingdom.colony.dye.ColonyDyer;
import fun.dungeon.debauchery.arskingdom.colony.dye.DyeDecider.Action;
import fun.dungeon.debauchery.arskingdom.compat.ArsDecoBridge;
import fun.dungeon.debauchery.arskingdom.compat.ArsLightBridge;
import fun.dungeon.debauchery.arskingdom.data.ArsKingdomSavedData;
import fun.dungeon.debauchery.arskingdom.network.StyleEdit;
import fun.dungeon.debauchery.arskingdom.style.CircleStyle;
import fun.dungeon.debauchery.arskingdom.style.HeartBeamTimeline;
import fun.dungeon.debauchery.arskingdom.style.HeartLook;
import fun.dungeon.debauchery.arskingdom.style.HeartTimelines;
import fun.dungeon.debauchery.arskingdom.style.KingdomStyle;
import fun.dungeon.debauchery.arskingdom.style.KingdomStyles;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The kingdom's style (Sanctum Style tab): stored, edited by managers only, recolored, and used by battlemages and lights. */
@GameTestHolder(ArsKingdom.MODID)
@PrefixGameTestTemplate(false)
public final class StyleTests {
    private static final String EMPTY = "gametest/empty";
    private static final ParticleColor RED = new ParticleColor(255, 10, 10);
    private static final ParticleColor BLUE = new ParticleColor(10, 20, 255);

    private StyleTests() {
    }

    private static ServerPlayer player(GameTestHelper helper, String name) {
        return FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.nameUUIDFromBytes(name.getBytes()), name));
    }

    private static IColony colony(GameTestHelper helper, ServerPlayer owner, String name) {
        IColony colony = IColonyManager.getInstance().createColony(helper.getLevel(), helper.absolutePos(new BlockPos(4, 1, 4)), owner, name,
                "Ars Kingdom (Archwood Collective)");
        helper.assertTrue(colony != null, "colony not created");
        ArsKingdomSavedData.get(helper.getLevel()).forgetColony(colony.getID());
        return colony;
    }

    private static void delete(GameTestHelper helper, IColony colony) {
        IColonyManager.getInstance().deleteColonyByWorld(colony.getID(), false, helper.getLevel());
    }

    /** A light that swirls in a helix, its particles in {@code color} and untinted: what a player might pick in the editor. */
    private static LightTimeline helixLight(ParticleColor color) {
        PropMap sub = new PropMap();
        sub.set(ParticlePropertyRegistry.COLOR_PROPERTY.get(), new ColorProperty(color, true));
        PropertyParticleOptions options = new PropertyParticleOptions(new PropMap());
        options.map.set(ParticlePropertyRegistry.TYPE_PROPERTY.get(), new ParticleTypeProperty(ModParticles.NEW_GLOW_TYPE.get(), sub));
        return new LightTimeline(new TimelineEntryData(new HelixMotion(new PropMap()), options));
    }

    private static ProjectileTimeline spiralProjectile() {
        ProjectileTimeline timeline = new ProjectileTimeline();
        timeline.trailEffect.setMotion(new SpiralMotion(new PropMap()));
        timeline.trailEffect.particleOptions().colorProp().particleColor = RED;
        return timeline;
    }

    /** Saved and read back alike; every particle color painted over, tinting back on, a particle choice without a type given one. */
    @GameTest(template = EMPTY, batch = "style")
    public static void codecAndRecolor(GameTestHelper helper) {
        TimelineMap timelines = new TimelineMap().put(ParticleTimelineRegistry.LIGHT_TIMELINE.get(), helixLight(RED));
        KingdomStyle style = new KingdomStyle(timelines, CircleStyle.of(true, Set.of("pentagram_big", "nonsense"), false,
                Optional.of("school_fire"), 9F, 500), 3);
        var encoded = KingdomStyle.CODEC.encodeStart(NbtOps.INSTANCE, style).getOrThrow();
        KingdomStyle back = KingdomStyle.CODEC.parse(NbtOps.INSTANCE, encoded).getOrThrow();
        helper.assertTrue(back.version() == 3 && back.circle().equals(style.circle()), "the circle and version survive");
        helper.assertTrue(KingdomStyle.CODEC.encodeStart(NbtOps.INSTANCE, back).getOrThrow().equals(encoded), "the timelines survive");
        helper.assertTrue(style.circle().rings().equals(Set.of("pentagram_big")) && style.circle().speed() == CircleStyle.MAX_SPEED
                && style.circle().fadeInTicks() == CircleStyle.MAX_FADE_IN, "unknown rings dropped, numbers clamped: " + style.circle());

        LightTimeline light = KingdomStyles.recolor(helixLight(RED), BLUE);
        helper.assertTrue(light.onTickEffect.motion() instanceof HelixMotion, "the motion stays");
        helper.assertTrue(light.onTickEffect.particleOptions().colorProp().particleColor.getColor() == BLUE.getColor()
                && !light.onTickEffect.particleOptions().colorProp().isTintDisabled(), "blue, tinted: "
                + LightTimeline.CODEC.codec().encodeStart(NbtOps.INSTANCE, helixLight(RED)).getOrThrow() + " -> "
                + LightTimeline.CODEC.codec().encodeStart(NbtOps.INSTANCE, light).getOrThrow());
        LightTimeline bare = KingdomStyles.recolor(new LightTimeline(), BLUE);
        helper.assertTrue(bare.onTickEffect.particleOptions().colorProp().particleColor.getColor() == BLUE.getColor(),
                "a light with no particle type gets a blue glow");
        ProjectileTimeline projectile = KingdomStyles.recolor((new TimelineMap()
                .put(ParticleTimelineRegistry.PROJECTILE_TIMELINE.get(), spiralProjectile())), BLUE).get(ParticleTimelineRegistry.PROJECTILE_TIMELINE.get());
        for (TimelineEntryData entry : java.util.List.of(projectile.trailEffect, projectile.onSpawnEffect, projectile.onResolvingEffect, projectile.flairEffect)) {
            helper.assertTrue(entry.particleOptions().colorProp().particleColor.getColor() == BLUE.getColor(), "every stage blue");
        }
        helper.succeed();
    }

    /** Only the owner and officers may change it; a change is saved, versioned and read back; a deleted colony's style goes. */
    @GameTest(template = EMPTY, batch = "style")
    public static void edits(GameTestHelper helper) {
        ServerPlayer owner = player(helper, "ak_style_owner");
        ServerPlayer stranger = player(helper, "ak_style_stranger");
        IColony colony = colony(helper, owner, "ak_style_owner");
        try {
            helper.assertTrue(KingdomStyles.get(colony).version() == 0, "starts with Ars's defaults");
            TimelineMap timelines = new TimelineMap().put(ParticleTimelineRegistry.LIGHT_TIMELINE.get(), helixLight(RED));
            StyleEdit edit = new StyleEdit(colony.getDimension(), colony.getID(), timelines, CircleStyle.DEFAULT);
            helper.assertTrue(!edit.apply(stranger) && KingdomStyles.get(colony).version() == 0, "a stranger can't");
            helper.assertTrue(edit.apply(owner) && KingdomStyles.get(colony).version() == 1, "the owner can");
            helper.assertTrue(KingdomStyles.get(colony).timelines().get(ParticleTimelineRegistry.LIGHT_TIMELINE.get()).onTickEffect.motion()
                    instanceof HelixMotion, "read back");
            helper.assertTrue(edit.apply(owner) && KingdomStyles.get(colony).version() == 2, "each change counts");
            ArsKingdomSavedData.get(helper.getLevel()).forgetColony(colony.getID());
            helper.assertTrue(KingdomStyles.get(colony).version() == 0, "gone with the colony");
        } finally {
            delete(helper, colony);
        }
        helper.succeed();
    }

    /** Battlemages cast in the kingdom's style, in their school's color; before any change, as before. */
    @GameTest(template = EMPTY, batch = "style")
    public static void battlemages(GameTestHelper helper) {
        ServerPlayer owner = player(helper, "ak_style_mages");
        IColony colony = colony(helper, owner, "ak_style_mages");
        try {
            helper.assertTrue(SchoolSpells.get(MageSchool.BLUE, 1, colony) == SchoolSpells.get(MageSchool.BLUE, 1), "default: the plain spell");
            KingdomStyles.set(colony, new TimelineMap().put(ParticleTimelineRegistry.PROJECTILE_TIMELINE.get(), spiralProjectile()), CircleStyle.DEFAULT);
            var spell = SchoolSpells.get(MageSchool.BLUE, 1, colony);
            ProjectileTimeline projectile = spell.particleTimeline().get(ParticleTimelineRegistry.PROJECTILE_TIMELINE.get());
            int blue = SchoolSpells.color(MageSchool.BLUE).getColor();
            helper.assertTrue(projectile.trailEffect.motion() instanceof SpiralMotion, "the kingdom's trail");
            helper.assertTrue(projectile.trailEffect.particleOptions().colorProp().particleColor.getColor() == blue && spell.color().getColor() == blue,
                    "in the school's color, not the style's red");
            var heal = SchoolSpells.heal(1, MageSchool.BLUE, colony);
            helper.assertTrue(heal.isEmpty() || heal.particleTimeline().get(ParticleTimelineRegistry.SELF_TIMELINE.get()).onResolvingEffect
                    .particleOptions().colorProp().particleColor.getColor() == blue, "the heal too");
        } finally {
            delete(helper, colony);
        }
        helper.succeed();
    }

    /** The colony's lights take its light style in its color, and follow a change; a player's own light is left alone. */
    @GameTest(template = EMPTY, batch = "style")
    public static void lights(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos rel = new BlockPos(1, 1, 1);
        helper.setBlock(rel, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("ars_nouveau", "magelight_torch")));
        BlockPos pos = helper.absolutePos(rel);
        Optional<DyeColor> lime = Optional.of(DyeColor.LIME);
        ParticleColor limeColor = ArsDecoBridge.particleColor(DyeColor.LIME);

        Action a = ColonyDyer.processLightWith(level, pos, lime, false, true, helixLight(RED));
        BlockEntity be = level.getBlockEntity(pos);
        helper.assertTrue(a == Action.APPLY && ArsLightBridge.color(be).equals(Optional.of(limeColor.getColor())), "lime: " + a + " "
                + ArsLightBridge.color(be).map(Integer::toHexString) + " want " + Integer.toHexString(limeColor.getColor()) + " "
                + be.saveWithoutMetadata(level.registryAccess()));
        helper.assertTrue(ArsLightBridge.hasStyle(be, helixLight(RED), limeColor), "in the helix style");

        LightTimeline spiral = new LightTimeline(new TimelineEntryData(new SpiralMotion(new PropMap()), new PropertyParticleOptions()));
        a = ColonyDyer.processLightWith(level, pos, lime, false, true, spiral);
        be = level.getBlockEntity(pos);
        helper.assertTrue(a == Action.APPLY && ArsLightBridge.hasStyle(be, spiral, limeColor), "restyled: " + a);
        helper.assertTrue(ArsLightBridge.color(be).equals(Optional.of(limeColor.getColor())), "still lime");
        helper.assertTrue(ColonyDyer.processLightWith(level, pos, lime, false, true, spiral) == Action.NONE, "nothing more to do");

        ArsLightBridge.setColor(be, new ParticleColor(200, 10, 10));
        a = ColonyDyer.processLightWith(level, pos, lime, false, true, helixLight(RED));
        helper.assertTrue(a == Action.FORGET && !ArsLightBridge.hasStyle(level.getBlockEntity(pos), helixLight(RED), limeColor),
                "a player's light keeps its look: " + a);
        helper.succeed();
    }

    /**
     * A styled light follows the colony's color through every dye, also after the chunk saved and loaded it again (user's bug,
     * 2026-12-02: styled magelights stopped following a team color change).
     */
    @GameTest(template = EMPTY, batch = "style")
    public static void styledLightsFollowColor(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos rel = new BlockPos(1, 1, 1);
        helper.setBlock(rel, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("ars_nouveau", "magelight_torch")));
        BlockPos pos = helper.absolutePos(rel);
        StringBuilder bad = new StringBuilder();
        DyeColor previous = null;
        for (DyeColor dye : DyeColor.values()) {
            if (dye == DyeColor.PURPLE) {
                continue;
            }
            Action a = ColonyDyer.processLightWith(level, pos, Optional.of(dye), false, true, helixLight(RED));
            if (previous != null && a != Action.APPLY) {
                bad.append(previous).append("->").append(dye).append(": ").append(a).append("; ");
            }
            BlockEntity be = level.getBlockEntity(pos);
            // as a chunk save and load would
            be.loadWithComponents(be.saveWithoutMetadata(level.registryAccess()), level.registryAccess());
            if (!ArsLightBridge.color(be).equals(Optional.of(ArsDecoBridge.particleColor(dye).getColor()))) {
                bad.append(dye).append(" reads back as ").append(ArsLightBridge.color(be).map(Integer::toHexString)).append(" want ")
                        .append(Integer.toHexString(ArsDecoBridge.particleColor(dye).getColor())).append("; ");
            }
            previous = dye;
        }
        helper.assertTrue(bad.isEmpty(), bad.toString());

        // A light the bug already lost: orange, reloaded (1 off), its record gone. The colony takes it back and recolors it.
        ColonyDyer.processLightWith(level, pos, Optional.of(DyeColor.ORANGE), false, true, helixLight(RED));
        BlockEntity be = level.getBlockEntity(pos);
        be.loadWithComponents(be.saveWithoutMetadata(level.registryAccess()), level.registryAccess());
        fun.dungeon.debauchery.arskingdom.colony.dye.AutoDyedData.lights(level).remove(pos);
        Action a = ColonyDyer.processLightWith(level, pos, Optional.of(DyeColor.BLUE), false, true, helixLight(RED));
        helper.assertTrue(a == Action.APPLY && ArsLightBridge.color(level.getBlockEntity(pos))
                .equals(Optional.of(ArsDecoBridge.particleColor(DyeColor.BLUE).getColor())), "a lost orange light is taken back: " + a);
        // a player's exact orange is still theirs
        ArsLightBridge.setColor(level.getBlockEntity(pos), ArsDecoBridge.particleColor(DyeColor.ORANGE));
        fun.dungeon.debauchery.arskingdom.colony.dye.AutoDyedData.lights(level).remove(pos);
        helper.assertTrue(ColonyDyer.processLightWith(level, pos, Optional.of(DyeColor.BLUE), false, true, helixLight(RED)) == Action.NONE,
                "a player's exact orange light is left alone");
        helper.succeed();
    }

    /**
     * A Heart cast by a player wearing an orb bound to the kingdom resolves in the kingdom's style and color, and the Beam's own look is the
     * kingdom's; without the orb, the spell keeps its own style. The circle style is the kingdom's.
     */
    @GameTest(template = EMPTY, batch = "style")
    public static void heartCasts(GameTestHelper helper) {
        ServerPlayer owner = player(helper, "ak_style_heart");
        IColony colony = colony(helper, owner, "ak_style_heart");
        var curios = top.theillusivec4.curios.api.CuriosApi.getCuriosInventory(owner).orElseThrow();
        try {
            HeartBeamTimeline beamLook = new HeartBeamTimeline();
            beamLook.impact.setMotion(new HelixMotion(new PropMap()));
            CircleStyle circle = CircleStyle.of(true, Set.of("pentagram_big"), false, Optional.of("school_fire"), 2F, 5);
            KingdomStyles.set(colony, new TimelineMap().put(ParticleTimelineRegistry.LIGHT_TIMELINE.get(), helixLight(RED))
                    .put(HeartTimelines.BEAM.get(), beamLook), circle);
            int kingdomColor = fun.dungeon.debauchery.arskingdom.orb.beam.BeamGlyph.color(colony);

            var spell = new com.hollingsworth.arsnouveau.api.spell.Spell(fun.dungeon.debauchery.arskingdom.orb.spell.MethodHeartBeam.INSTANCE,
                    com.hollingsworth.arsnouveau.common.spell.effect.EffectLight.INSTANCE);
            var resolver = new com.hollingsworth.arsnouveau.api.spell.SpellResolver(new com.hollingsworth.arsnouveau.api.spell.SpellContext(
                    owner.level(), spell, owner, new com.hollingsworth.arsnouveau.api.spell.wrapped_caster.PlayerCaster(owner), net.minecraft.world.item.ItemStack.EMPTY));
            helper.assertTrue(KingdomStyles.kingdomOf(owner) == null, "no orb: not the kingdom's");
            var own = HeartLook.of(HeartTimelines.BEAM.get(), null, resolver, 1);
            helper.assertTrue(!(own.timeline().impact.motion() instanceof HelixMotion), "its own look");

            var orb = fun.dungeon.debauchery.arskingdom.registry.AKItems.HEART_ORB.get().getDefaultInstance();
            fun.dungeon.debauchery.arskingdom.orb.HeartOrbItem.bind(orb, colony, owner);
            curios.setEquippedCurio(fun.dungeon.debauchery.arskingdom.orb.HeartOrbItem.SLOT, 0, orb);
            helper.assertTrue(KingdomStyles.kingdomOf(owner) == colony, "with the orb: the kingdom's");
            KingdomStyles.styleCast(colony, resolver);
            LightTimeline light = resolver.spellContext.getParticleTimeline(ParticleTimelineRegistry.LIGHT_TIMELINE.get());
            helper.assertTrue(light.onTickEffect.motion() instanceof HelixMotion, "the rest of the spell in the kingdom's style");
            helper.assertTrue(light.onTickEffect.particleOptions().colorProp().particleColor.getColor()
                    == ParticleColor.fromInt(kingdomColor).getColor(), "in the kingdom's color, not the style's red");
            var look = HeartLook.of(HeartTimelines.BEAM.get(), colony, resolver, 1);
            helper.assertTrue(look.timeline().impact.motion() instanceof HelixMotion, "the Beam's own look is the kingdom's");
            helper.assertTrue(KingdomStyles.get(colony).circle().equals(circle), "and its circle");
        } finally {
            curios.setEquippedCurio(fun.dungeon.debauchery.arskingdom.orb.HeartOrbItem.SLOT, 0, net.minecraft.world.item.ItemStack.EMPTY);
            delete(helper, colony);
        }
        helper.succeed();
    }

    /**
     * A finished hut's lights: the construction sweep (the same chunk sweep) gives them the kingdom's light style in the colony's color,
     * and, in a colony that colors no lights (Dark Purple), in Ars's purple. Its own batch: it needs to own its land.
     */
    @GameTest(template = EMPTY, batch = "style_built")
    public static void builtHutLights(GameTestHelper helper) {
        ServerPlayer owner = player(helper, "ak_style_built");
        IColony colony = colony(helper, owner, "ak_style_built");
        var level = helper.getLevel();
        try {
            KingdomStyles.set(colony, new TimelineMap().put(ParticleTimelineRegistry.LIGHT_TIMELINE.get(), helixLight(RED)), CircleStyle.DEFAULT);
            colony.setColonyColor(net.minecraft.ChatFormatting.GREEN);
            BlockPos torchRel = new BlockPos(2, 1, 2), sconceRel = new BlockPos(6, 1, 6);
            helper.setBlock(torchRel, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("ars_nouveau", "magelight_torch")));
            helper.setBlock(sconceRel, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("ars_nouveau", "archwood_sconce")));
            BlockPos torch = helper.absolutePos(torchRel), sconce = helper.absolutePos(sconceRel);
            Runnable sweep = () -> {
                for (BlockPos pos : java.util.List.of(torch, sconce)) {
                    fun.dungeon.debauchery.arskingdom.colony.dye.DyeSweepQueue.sweepChunk(level, level.getChunkAt(pos));
                }
            };
            sweep.run();
            var dye = fun.dungeon.debauchery.arskingdom.colony.ColonyDye.zoneDye(level, torch);
            helper.assertTrue(dye.isPresent(), "the colony has a dye");
            ParticleColor green = ArsDecoBridge.particleColor(dye.get());
            for (BlockPos pos : java.util.List.of(torch, sconce)) {
                helper.assertTrue(ArsLightBridge.hasStyle(level.getBlockEntity(pos), helixLight(RED), green), pos + ": styled, in the colony's color");
            }

            colony.setColonyColor(net.minecraft.ChatFormatting.DARK_PURPLE);       // colors no lights
            sweep.run();                                                            // our color comes off
            sweep.run();                                                            // and the style goes on in Ars's purple
            for (BlockPos pos : java.util.List.of(torch, sconce)) {
                BlockEntity be = level.getBlockEntity(pos);
                helper.assertTrue(ArsLightBridge.color(be).isEmpty() && ArsLightBridge.hasStyle(be, helixLight(RED), ParticleColor.defaultParticleColor()),
                        pos + ": styled in Ars's purple");
            }
        } finally {
            delete(helper, colony);
        }
        helper.succeed();
    }
}
