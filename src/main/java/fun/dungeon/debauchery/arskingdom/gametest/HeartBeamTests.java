package fun.dungeon.debauchery.arskingdom.gametest;

import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.IColonyManager;
import com.mojang.authlib.GameProfile;
import fun.dungeon.debauchery.arskingdom.ArsKingdom;
import fun.dungeon.debauchery.arskingdom.colony.ColonyLookup;
import fun.dungeon.debauchery.arskingdom.data.ArsKingdomSavedData;
import fun.dungeon.debauchery.arskingdom.orb.HeartBlockBreaker;
import fun.dungeon.debauchery.arskingdom.orb.HeartOrbItem;
import fun.dungeon.debauchery.arskingdom.orb.OrbCasting;
import fun.dungeon.debauchery.arskingdom.orb.beam.BeamBlocks;
import fun.dungeon.debauchery.arskingdom.orb.beam.BeamGlyph;
import fun.dungeon.debauchery.arskingdom.orb.beam.BeamStats;
import fun.dungeon.debauchery.arskingdom.orb.beam.BeamTargets;
import fun.dungeon.debauchery.arskingdom.orb.beam.HeartBeamEntity;
import fun.dungeon.debauchery.arskingdom.registry.AKBlocks;
import fun.dungeon.debauchery.arskingdom.registry.AKItems;
import fun.dungeon.debauchery.arskingdom.source.ColonySourceStore;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import top.theillusivec4.curios.api.CuriosApi;

/**
 * The beam heart glyph. Beams point straight up: the tests next door are closer than a beam's range. Neighbouring tests' colonies own each
 * other's land, so a test about claims has a batch to itself.
 */
@GameTestHolder(ArsKingdom.MODID)
@PrefixGameTestTemplate(false)
public final class HeartBeamTests {
    private static final String EMPTY = "gametest/empty";
    private static final BlockPos FAR = new BlockPos(1_000_000, 64, 1_000_000);
    private static final Vec3 UP = new Vec3(0, 1, 0);
    private static final HeartBlockBreaker.Rules BREAKS = new HeartBlockBreaker.Rules(true, false, false, false, 4.5);

    private HeartBeamTests() {
    }

    private record Setup(GameTestHelper helper, IColony colony, ServerPlayer player) {
        void check(boolean ok, String message) {
            if (!ok) {
                cleanUp();      // see OrbTests.Setup.check
                helper.fail(message);
            }
        }

        void cleanUp() {
            OrbCasting.cancel(player);
            player.setXRot(0);
            CuriosApi.getCuriosInventory(player).orElseThrow().setEquippedCurio(HeartOrbItem.SLOT, 0, ItemStack.EMPTY);
            IColonyManager.getInstance().deleteColonyByWorld(colony.getID(), false, helper.getLevel());
        }

        void done() {
            cleanUp();
            helper.succeed();
        }

        Vec3 at(double x, double y, double z) {
            return helper.absoluteVec(new Vec3(x, y, z));
        }

        <T extends Mob> T mob(EntityType<T> type, double x, double y, double z) {
            T mob = helper.spawnWithNoFreeWill(type, new Vec3(x, y, z));
            mob.setNoGravity(true);
            return mob;
        }
    }

    private static ServerPlayer player(GameTestHelper helper, String name) {
        ServerPlayer player = FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.nameUUIDFromBytes(name.getBytes()), name));
        player.setPos(helper.absoluteVec(new Vec3(4.5, 1, 4.5)));
        player.setXRot(-90);
        player.setYRot(0);
        return player;
    }

    private static Setup setup(GameTestHelper helper, String name) {
        ServerPlayer player = player(helper, name);
        IColony colony = IColonyManager.getInstance().createColony(helper.getLevel(), helper.absolutePos(new BlockPos(4, 1, 4)), player, name,
                "Ars Kingdom (Archwood Collective)");
        helper.assertTrue(colony != null, "colony not created");
        ArsKingdomSavedData.get(helper.getLevel()).forgetColony(colony.getID());
        ColonySourceStore.setHeart(colony, FAR);
        ColonySourceStore.set(colony, 100_000);
        ItemStack orb = AKItems.HEART_ORB.get().getDefaultInstance();
        HeartOrbItem.bind(orb, colony, player);
        CuriosApi.getCuriosInventory(player).orElseThrow().setEquippedCurio(HeartOrbItem.SLOT, 0, orb);
        return new Setup(helper, colony, player);
    }

    private static HeartBeamEntity circle(Setup s, Vec3 origin) {
        List<HeartBeamEntity> found = s.helper.getLevel().getEntitiesOfClass(HeartBeamEntity.class, AABB.ofSize(origin, 1, 1, 1));
        return found.isEmpty() ? null : found.getFirst();
    }

    /** Everything grows linearly with the tier. */
    @GameTest(template = EMPTY, batch = "beam")
    public static void linear(GameTestHelper helper) {
        helper.assertTrue(BeamGlyph.damage(20) == 44 && BeamGlyph.ticks(20) == 260 && BeamGlyph.range(20) == 136, "tier 20");
        helper.assertTrue(Math.abs(BeamGlyph.radius(20) - 4.5) < 1e-6, "tier 20 radius");
        helper.assertTrue(BeamStats.of(20).hardness() >= 50 && BeamStats.of(1).hardness() < 50, "obsidian by tier 20");
        helper.succeed();
    }

    /** The circle: at the charge point from the start, in the kingdom's color, 110% of the beam, growing with the tiers, gone at the end. */
    @GameTest(template = EMPTY, batch = "beam", timeoutTicks = 300)
    public static void circleGrows(GameTestHelper helper) {
        Setup s = setup(helper, "ak_beam_circle");
        s.check(OrbCasting.start(s.player) == null, "started");
        Vec3 origin = OrbCasting.origin(s.player);
        HeartBeamEntity first = circle(s, origin);
        s.check(first != null && first.length() == 0 && first.color() == BeamGlyph.color(s.colony), "circle at the charge point, in the kingdom's color");
        float start = first.circleRadius();
        s.player.setPos(s.player.position().add(2, 0, 0));
        int t = OrbCasting.tierTicks();
        helper.runAfterDelay(t + 5, () -> {
            HeartBeamEntity c = circle(s, origin);
            s.check(c == first && OrbCasting.tier(s.player) == 1 && c.tier() == 1, "still there at tier 1, and clients are told the tier");
            s.check(c.circleRadius() > start && Math.abs(c.circleRadius() - 1.1 * BeamGlyph.radius(1)) < 1e-4, "110% of tier 1: " + c.circleRadius());
        });
        helper.runAfterDelay(2 * t + 5, () -> {
            s.check(Math.abs(circle(s, origin).circleRadius() - 1.1 * BeamGlyph.radius(2)) < 1e-4, "110% of tier 2");
            OrbCasting.cancel(s.player);
            s.check(first.isRemoved(), "gone when cancelled");
            s.done();
        });
    }

    /** Its sounds get louder with the tier, but never past a sound file's own level (volume 1). */
    @GameTest(template = EMPTY, batch = "beam")
    public static void loudness(GameTestHelper helper) {
        for (int tier = 0; tier < 40; tier++) {
            float now = HeartBeamEntity.loudness(tier);
            float next = HeartBeamEntity.loudness(tier + 1);
            helper.assertTrue(now > 0 && next >= now && next <= 1F, "tier " + tier + ": " + now + " -> " + next);
        }
        helper.assertTrue(HeartBeamEntity.loudness(1) < HeartBeamEntity.loudness(HeartBeamEntity.LOUDEST_TIER), "louder as it charges");
        helper.assertTrue(HeartBeamEntity.loudness(HeartBeamEntity.LOUDEST_TIER) == 1F, "full volume at the loudest tier");
        helper.succeed();
    }

    /** It hits along its length from the charge point, wherever the caster went, and spares pets and bystanders beside it. */
    @GameTest(template = EMPTY, batch = "beam", timeoutTicks = 400)
    public static void hits(GameTestHelper helper) {
        Setup s = setup(helper, "ak_beam_hits");
        Cow target = s.mob(EntityType.COW, 4.5, 4.5, 4.5);
        Cow beside = s.mob(EntityType.COW, 7.5, 4.5, 4.5);
        Wolf pet = s.mob(EntityType.WOLF, 4.5, 3.5, 4.5);
        pet.setTame(true, false);
        pet.setOwnerUUID(s.player.getUUID());
        s.check(OrbCasting.start(s.player) == null, "started");
        Vec3 origin = OrbCasting.origin(s.player);
        int t = OrbCasting.tierTicks();
        helper.runAfterDelay(t + 5, () -> {
            OrbCasting.release(s.player);
            s.player.setPos(s.at(1.5, 1, 1.5));
            OrbCasting.detonate(s.player);
            s.check(OrbCasting.phase(s.player) == OrbCasting.Phase.FIRING, "firing");
        });
        helper.runAfterDelay(t + 10, () -> {
            s.check(target.getHealth() < target.getMaxHealth(), "hit above the charge point");
            s.check(beside.getHealth() == beside.getMaxHealth() && pet.getHealth() == pet.getMaxHealth(), "beside it and the pet: untouched");
            HeartBeamEntity beam = circle(s, origin);
            s.check(beam != null && beam.length() > 3, "the beam shows: " + (beam == null ? "none" : beam.length()));
            s.player.setXRot(90);
        });
        helper.runAfterDelay(t + 15, () -> {
            HeartBeamEntity beam = circle(s, origin);
            s.check(beam != null && beam.length() < 2.9, "it follows the look, down to the floor");
        });
        helper.runAfterDelay(t + 10 + BeamGlyph.ticks(1), () -> {
            s.check(OrbCasting.phase(s.player) == OrbCasting.Phase.IDLE && circle(s, origin) == null, "over");
            s.check(!helper.getLevel().getBlockState(helper.absolutePos(new BlockPos(4, -1, 4))).isAir(), "the own colony's floor is spared");
            target.discard();
            beside.discard();
            pet.discard();
            s.done();
        });
    }

    /** Friends and everyone else. */
    @GameTest(template = EMPTY, batch = "beam")
    public static void friends(GameTestHelper helper) {
        Setup s = setup(helper, "ak_beam_friends");
        ServerPlayer member = player(helper, "ak_beam_member");
        s.colony.getPermissions().addPlayer(member.getUUID(), "ak_beam_member", s.colony.getPermissions().getRankFriend());
        ServerPlayer stranger = player(helper, "ak_beam_stranger");
        Wolf wolf = s.mob(EntityType.WOLF, 2, 2, 2);
        s.check(!BeamTargets.spares(s.player, s.colony, wolf, false), "a wild wolf");
        wolf.setOwnerUUID(member.getUUID());
        s.check(BeamTargets.spares(s.player, s.colony, wolf, false), "a member's wolf");
        s.check(!BeamTargets.spares(s.player, s.colony, wolf, true), "friendly fire");
        wolf.setOwnerUUID(stranger.getUUID());
        s.check(!BeamTargets.spares(s.player, s.colony, wolf, false), "a stranger's wolf");
        s.check(BeamTargets.spares(s.player, s.colony, member, false), "a member");
        s.check(BeamTargets.spares(s.player, s.colony, s.player, true), "the caster, always");
        s.check(BeamTargets.spares(s.player, s.colony, stranger, false) == !s.player.canHarmPlayer(stranger), "a stranger, by PvP");
        wolf.discard();
        s.done();
    }

    /** Breaks what it may, stops at what it can't, and leaves chests, huts, fluids and blocks beside it alone. */
    @GameTest(template = EMPTY, batch = "beam_breaks")
    public static void breaks(GameTestHelper helper) {
        Setup s = setup(helper, "ak_beam_breaks");
        put(helper, 4, 3, 4, Blocks.DIRT);
        put(helper, 4, 4, 4, Blocks.STONE);
        put(helper, 7, 4, 4, Blocks.STONE);
        put(helper, 4, 6, 4, Blocks.OBSIDIAN);
        put(helper, 4, 7, 4, Blocks.DIRT);
        put(helper, 5, 4, 4, Blocks.CHEST);
        Vec3 origin = s.at(4.5, 2.5, 4.5);
        double length = new BeamBlocks(helper.getLevel(), s.player, s.colony, BREAKS).tick(origin, UP, 20, 1.2);
        s.check(air(helper, 4, 3, 4) && air(helper, 4, 4, 4), "dirt and stone");
        s.check(!air(helper, 7, 4, 4) && !air(helper, 5, 4, 4), "a block beside it and a chest stay");
        s.check(!air(helper, 4, 6, 4) && !air(helper, 4, 7, 4) && Math.abs(length - 3.5) < 0.01, "stopped by obsidian: " + length);
        HeartBlockBreaker.Rules strong = new HeartBlockBreaker.Rules(true, true, false, false, 50);
        put(helper, 4, 5, 4, AKBlocks.SOURCE_SANCTUM.get());
        new BeamBlocks(helper.getLevel(), s.player, s.colony, strong).tick(origin, UP, 20, 1.2);
        s.check(air(helper, 5, 4, 4) && !air(helper, 4, 5, 4) && !air(helper, 4, 6, 4), "the chest if allowed, never a hut, and nothing behind it");
        put(helper, 4, 5, 4, Blocks.AIR);
        new BeamBlocks(helper.getLevel(), s.player, s.colony, strong).tick(origin, UP, 20, 1.2);
        s.check(air(helper, 4, 6, 4) && air(helper, 4, 7, 4), "obsidian at a high tier");
        s.done();
    }

    /** Claims: the own colony (by config) and colonies where the caster may not break. */
    @GameTest(template = EMPTY, batch = "beam_claims")
    public static void claims(GameTestHelper helper) {
        Setup s = setup(helper, "ak_beam_claims");
        s.check(ColonyLookup.colonyId(helper.getLevel(), helper.absolutePos(new BlockPos(4, 3, 4))) != ColonyLookup.NO_COLONY, "claimed");
        put(helper, 4, 4, 4, Blocks.DIRT);
        Vec3 origin = s.at(4.5, 2.5, 4.5);
        ServerPlayer stranger = player(helper, "ak_beam_stranger");
        IColony elsewhere = IColonyManager.getInstance().createColony(helper.getLevel(), helper.absolutePos(new BlockPos(4, 1, 4)), stranger,
                "ak_beam_elsewhere", "Ars Kingdom (Archwood Collective)");
        new BeamBlocks(helper.getLevel(), stranger, elsewhere, BREAKS).tick(origin, UP, 10, 0.7);
        boolean kept = !air(helper, 4, 4, 4);
        IColonyManager.getInstance().deleteColonyByWorld(elsewhere.getID(), false, helper.getLevel());
        s.check(kept, "another colony's block, no permission");
        new BeamBlocks(helper.getLevel(), s.player, s.colony, new HeartBlockBreaker.Rules(true, true, false, true, 50)).tick(origin, UP, 10, 0.7);
        s.check(!air(helper, 4, 4, 4), "the own colony is spared");
        new BeamBlocks(helper.getLevel(), s.player, s.colony, BREAKS).tick(origin, UP, 10, 0.7);
        s.check(air(helper, 4, 4, 4), "unless the config says otherwise");
        s.done();
    }

    private static void put(GameTestHelper helper, int x, int y, int z, Block block) {
        helper.setBlock(new BlockPos(x, y, z), block);
    }

    private static boolean air(GameTestHelper helper, int x, int y, int z) {
        return helper.getBlockState(new BlockPos(x, y, z)).isAir();
    }
}
