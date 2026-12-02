package fun.dungeon.debauchery.arskingdom.gametest;

import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.IColonyManager;
import com.mojang.authlib.GameProfile;
import fun.dungeon.debauchery.arskingdom.ArsKingdom;
import fun.dungeon.debauchery.arskingdom.config.AKConfig;
import fun.dungeon.debauchery.arskingdom.data.ArsKingdomSavedData;
import fun.dungeon.debauchery.arskingdom.orb.BoundHeart;
import fun.dungeon.debauchery.arskingdom.orb.HeartOrbItem;
import fun.dungeon.debauchery.arskingdom.orb.OrbCasting;
import fun.dungeon.debauchery.arskingdom.orb.OrbCasting.Phase;
import fun.dungeon.debauchery.arskingdom.orb.glyph.HeartGlyph;
import fun.dungeon.debauchery.arskingdom.registry.AKComponents;
import fun.dungeon.debauchery.arskingdom.registry.AKHeartGlyphs;
import fun.dungeon.debauchery.arskingdom.registry.AKItems;
import fun.dungeon.debauchery.arskingdom.source.ColonySourceStore;
import fun.dungeon.debauchery.arskingdom.source.SourceOverflow;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import fun.dungeon.debauchery.arskingdom.orb.beam.BeamGlyph;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import top.theillusivec4.curios.api.CuriosApi;

/** The Orb: the source reserve, binding, and charging, holding, cancelling and firing. */
@GameTestHolder(ArsKingdom.MODID)
@PrefixGameTestTemplate(false)
public final class OrbTests {
    private static final String EMPTY = "gametest/empty";
    /** Far outside anything the tests load. */
    private static final BlockPos FAR = new BlockPos(1_000_000, 80, 1_000_000);

    private OrbTests() {
    }

    /** A colony with {@code source} in a Heart whose chunk isn't loaded, and a fake player who owns it and wears a bound orb. */
    private record Setup(GameTestHelper helper, IColony colony, ServerPlayer player, ItemStack orb) {
        int amount() {
            return ColonySourceStore.amount(colony);
        }

        int reserved() {
            return ColonySourceStore.reserved(colony);
        }

        void check(boolean ok, String message) {
            if (!ok) {
                String state = " [phase " + OrbCasting.phase(player) + ", tier " + OrbCasting.tier(player) + ", amount " + amount()
                        + ", reserved " + reserved() + "]";
                cleanUp();      // a colony left behind ends up in the saved world, and its id is reused in the next run
                helper.fail(message + state);
            }
        }

        double speed() {
            return player.getAttributeValue(Attributes.MOVEMENT_SPEED);
        }

        private void cleanUp() {
            OrbCasting.cancel(player);
            wear(player, ItemStack.EMPTY);
            IColonyManager.getInstance().deleteColonyByWorld(colony.getID(), false, helper.getLevel());
        }

        void done() {
            cleanUp();
            helper.succeed();
        }
    }

    private static ServerPlayer player(GameTestHelper helper, String name) {
        ServerPlayer player = FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.nameUUIDFromBytes(name.getBytes()), name));
        player.setPos(Vec3.atCenterOf(helper.absolutePos(new BlockPos(4, 2, 4))));
        return player;
    }

    private static void wear(ServerPlayer player, ItemStack stack) {
        CuriosApi.getCuriosInventory(player).orElseThrow().setEquippedCurio(HeartOrbItem.SLOT, 0, stack);
    }

    private static Setup setup(GameTestHelper helper, String name, int source) {
        ServerPlayer player = player(helper, name);
        IColony colony = IColonyManager.getInstance().createColony(helper.getLevel(), helper.absolutePos(new BlockPos(1, 1, 1)), player, name,
                "Ars Kingdom (Archwood Collective)");
        helper.assertTrue(colony != null, "colony not created");
        ArsKingdomSavedData.get(helper.getLevel()).forgetColony(colony.getID());
        ColonySourceStore.setHeart(colony, FAR);
        ColonySourceStore.set(colony, source);
        ItemStack orb = AKItems.HEART_ORB.get().getDefaultInstance();
        HeartOrbItem.bind(orb, colony, player);
        wear(player, orb);
        return new Setup(helper, colony, player, orb);
    }

    private static void begin(Setup s) {
        var refusal = OrbCasting.start(s.player);
        s.check(refusal == null, "refused: " + refusal);
    }

    /** Binding a held orb also binds an unbound worn one (creative wears a copy), but leaves a bound one alone. */
    @GameTest(template = EMPTY, batch = "orb")
    public static void bindsWornOrb(GameTestHelper helper) {
        Setup s = setup(helper, "ak_orb_worn", 0);
        ItemStack worn = AKItems.HEART_ORB.get().getDefaultInstance();
        wear(s.player, worn);
        s.check(OrbCasting.start(s.player) != null, "an unbound worn orb refuses");
        ItemStack held = AKItems.HEART_ORB.get().getDefaultInstance();
        HeartOrbItem.bind(held, s.colony, s.player);
        s.check(HeartOrbItem.bound(held) != null && HeartOrbItem.bound(HeartOrbItem.worn(s.player)) != null, "both bound");
        begin(s);
        OrbCasting.cancel(s.player);
        BoundHeart other = new BoundHeart(Level.OVERWORLD, 9999, "elsewhere");
        HeartOrbItem.worn(s.player).set(AKComponents.BOUND_HEART.get(), other);
        HeartOrbItem.bind(held, s.colony, s.player);
        s.check(other.equals(HeartOrbItem.bound(HeartOrbItem.worn(s.player))), "a worn orb bound elsewhere keeps its Heart");
        s.done();
    }

    /** A bound orb carries its kingdom's color for the client; it follows a team color change, and goes when unbound. */
    @GameTest(template = EMPTY, batch = "orb")
    public static void orbColor(GameTestHelper helper) {
        Setup s = setup(helper, "ak_orb_color", 0);
        var server = helper.getLevel().getServer();
        ItemStack worn = HeartOrbItem.worn(s.player);
        s.check(Integer.valueOf(BeamGlyph.color(s.colony)).equals(HeartOrbItem.color(worn)), "binding sets the color");
        s.colony.setColonyColor(ChatFormatting.GREEN);
        HeartOrbItem.refreshColor(worn, server);
        s.check(Integer.valueOf(BeamGlyph.color(s.colony)).equals(HeartOrbItem.color(worn)), "follows the team color");
        s.check(HeartOrbItem.color(AKItems.HEART_ORB.get().getDefaultInstance()) == null, "an unbound orb has none");
        worn.remove(AKComponents.BOUND_HEART.get());
        HeartOrbItem.refreshColor(worn, server);
        s.check(HeartOrbItem.color(worn) == null, "unbinding removes it");
        s.done();
    }

    /** 5,000 x 1.5 per tier, and no overflow far out. */
    @GameTest(template = EMPTY, batch = "orb")
    public static void tierCosts(GameTestHelper helper) {
        HeartGlyph beam = AKHeartGlyphs.BEAM.get();
        helper.assertTrue(beam.costOfTier(1) == 5000 && beam.costOfTier(2) == 7500 && beam.costOfTier(3) == 11250, "first tiers");
        long total = 0;
        for (int i = 1; i <= 20; i++) {
            total += beam.costOfTier(i);
        }
        helper.assertTrue(total > 33_000_000 && total < 33_500_000, "20 tiers cost about 33.2M: " + total);
        helper.assertTrue(beam.costOfTier(10_000) == Long.MAX_VALUE, "far tiers saturate");
        helper.succeed();
    }

    /** Reserving, refunding, spending; the reserve counts as full for the keeper; what's reserved at a crash comes back on load. */
    @GameTest(template = EMPTY, batch = "orb")
    public static void reserve(GameTestHelper helper) {
        Setup s = setup(helper, "ak_orb_reserve", 10_000);
        s.check(ColonySourceStore.room(s.colony) == 0, "full");
        s.check(!ColonySourceStore.reserve(s.colony, 10_001), "can't reserve more than there is");
        s.check(ColonySourceStore.reserve(s.colony, 6000) && s.amount() == 4000 && s.reserved() == 6000, "reserved 6000");
        s.check(ColonySourceStore.add(s.colony, 1000) == 0 && !SourceOverflow.hasRoom(s.colony), "the reserve's room isn't free");
        ColonySourceStore.consume(s.colony, 1000);
        s.check(s.reserved() == 5000 && ColonySourceStore.room(s.colony) == 1000, "spending makes room");
        ColonySourceStore.add(s.colony, 99_999);
        ColonySourceStore.refund(s.colony, 5000);
        s.check(s.amount() == 10_000 && s.reserved() == 0, "the refund fits after the keeper filled the rest");

        ColonySourceStore.reserve(s.colony, 7000);
        ServerLevel level = helper.getLevel();
        CompoundTag tag = ArsKingdomSavedData.get(level).save(new CompoundTag(), level.registryAccess());
        ArsKingdomSavedData loaded = ArsKingdomSavedData.load(tag, level.registryAccess());
        s.check(loaded.colonySource(s.colony.getID()) == 10_000 && loaded.colonyReserved(s.colony.getID()) == 0, "back in the store after a reload");
        ColonySourceStore.refund(s.colony, 7000);
        s.done();
    }

    /** Only managers bind; unbound and missing orbs, and lost rights, are refused; the dimension toggle holds. */
    @GameTest(template = EMPTY, batch = "orb")
    public static void refusals(GameTestHelper helper) {
        Setup s = setup(helper, "ak_orb_refuse", 10_000);
        ServerPlayer other = player(helper, "ak_orb_stranger");
        ItemStack theirs = AKItems.HEART_ORB.get().getDefaultInstance();
        wear(other, theirs);
        HeartOrbItem.bind(theirs, s.colony, other);
        s.check(HeartOrbItem.bound(theirs) == null, "a stranger can't bind");
        s.check(OrbCasting.start(other) != null, "an unbound orb does nothing");
        HeartOrbItem.bind(theirs, s.colony, s.player);
        wear(other, theirs);
        s.check(OrbCasting.start(other) != null && OrbCasting.phase(other) == Phase.IDLE, "a stranger can't use a bound orb");
        wear(other, ItemStack.EMPTY);
        s.check(OrbCasting.start(other) != null, "no orb worn");

        ServerLevel nether = helper.getLevel().getServer().getLevel(Level.NETHER);
        ServerPlayer abroad = FakePlayerFactory.get(nether, s.player.getGameProfile());
        wear(abroad, s.orb.copy());
        boolean was = AKConfig.ORB_ANY_DIMENSION.get();
        try {
            AKConfig.ORB_ANY_DIMENSION.set(false);
            s.check(OrbCasting.start(abroad) != null, "only its own dimension");
            AKConfig.ORB_ANY_DIMENSION.set(true);
            s.check(OrbCasting.start(abroad) == null && OrbCasting.phase(abroad) == Phase.CHARGING, "any dimension");
        } finally {
            AKConfig.ORB_ANY_DIMENSION.set(was);
            OrbCasting.cancel(abroad);
            wear(abroad, ItemStack.EMPTY);
        }
        s.done();
    }

    /** A tier per interval, slowed; letting go holds it at full speed; cancelling gives it all back. The Heart's chunk stays unloaded. */
    @GameTest(template = EMPTY, batch = "orb", timeoutTicks = 400)
    public static void chargeHoldCancel(GameTestHelper helper) {
        Setup s = setup(helper, "ak_orb_charge", 100_000);
        double walking = s.speed();
        Vec3 origin = s.player.getEyePosition();
        s.check(OrbCasting.start(s.player) == null && OrbCasting.phase(s.player) == Phase.CHARGING, "started");
        s.check(s.speed() < walking * 0.5, "slowed");
        s.check(s.amount() == 100_000, "nothing spent yet");
        s.player.setPos(s.player.position().add(3, 0, 0));
        int t = OrbCasting.tierTicks();
        helper.runAfterDelay(t + t / 2, () -> s.check(OrbCasting.tier(s.player) == 1 && s.amount() == 95_000 && s.reserved() == 5000, "tier 1"));
        helper.runAfterDelay(2 * t + t / 2, () -> {
            s.check(OrbCasting.tier(s.player) == 2 && s.amount() == 87_500 && s.reserved() == 12_500, "tier 2");
            OrbCasting.release(s.player);
            s.check(OrbCasting.phase(s.player) == Phase.HELD && s.speed() == walking, "held, at full speed");
            s.check(origin.equals(OrbCasting.origin(s.player)), "the origin stays where charging started");
        });
        helper.runAfterDelay(4 * t, () -> {
            s.check(OrbCasting.tier(s.player) == 2 && s.amount() == 87_500, "no more charging while held");
            OrbCasting.cancel(s.player);
            s.check(OrbCasting.phase(s.player) == Phase.IDLE && s.amount() == 100_000 && s.reserved() == 0, "all refunded");
            s.check(helper.getLevel().getChunkSource().getChunkNow(FAR.getX() >> 4, FAR.getZ() >> 4) == null, "the Heart's chunk was never loaded");
            s.done();
        });
    }

    /** Releasing before the first tier costs nothing. A charge that can't pay stalls, and goes on when source arrives. */
    @GameTest(template = EMPTY, batch = "orb", timeoutTicks = 400)
    public static void stallAndResume(GameTestHelper helper) {
        Setup s = setup(helper, "ak_orb_stall", 5000);
        begin(s);
        OrbCasting.release(s.player);
        s.check(OrbCasting.phase(s.player) == Phase.IDLE && s.amount() == 5000, "nothing spent before the first tier");
        begin(s);
        int t = OrbCasting.tierTicks();
        helper.runAfterDelay(3 * t, () -> {
            s.check(OrbCasting.phase(s.player) == Phase.CHARGING && OrbCasting.tier(s.player) == 1 && s.amount() == 0, "stalled at tier 1");
            ColonySourceStore.set(s.colony, 8000);
        });
        helper.runAfterDelay(3 * t + 5, () -> {
            s.check(OrbCasting.tier(s.player) == 2 && s.amount() == 500 && s.reserved() == 12_500, "went on when source arrived");
            s.done();
        });
    }

    /** Detonating spends the source once and fires; a spell that is firing can't be cancelled, and ends by itself. */
    @GameTest(template = EMPTY, batch = "orb", timeoutTicks = 400)
    public static void detonate(GameTestHelper helper) {
        Setup s = setup(helper, "ak_orb_fire", 50_000);
        begin(s);
        OrbCasting.detonate(s.player);
        s.check(OrbCasting.phase(s.player) == Phase.CHARGING, "can't detonate while charging");
        int t = OrbCasting.tierTicks();
        helper.runAfterDelay(t + 5, () -> {
            OrbCasting.release(s.player);
            OrbCasting.detonate(s.player);
            s.check(OrbCasting.phase(s.player) == Phase.FIRING && s.amount() == 45_000 && s.reserved() == 0, "fired and spent");
            OrbCasting.cancel(s.player);
            s.check(OrbCasting.phase(s.player) == Phase.FIRING && s.amount() == 45_000, "no cancelling a spell that went off");
            s.check(OrbCasting.start(s.player) == null && OrbCasting.phase(s.player) == Phase.FIRING, "one spell at a time");
        });
        helper.runAfterDelay(t + 200, () -> {
            s.check(OrbCasting.phase(s.player) == Phase.IDLE && s.amount() == 45_000, "over");
            s.done();
        });
    }

    /** Not detonated, it goes off by itself. */
    @GameTest(template = EMPTY, batch = "orb", timeoutTicks = 600)
    public static void autoFire(GameTestHelper helper) {
        Setup s = setup(helper, "ak_orb_auto", 50_000);
        begin(s);
        int t = OrbCasting.tierTicks();
        helper.runAfterDelay(t + 5, () -> OrbCasting.release(s.player));
        helper.runAfterDelay(t + 5 + OrbCasting.holdTicks() - 10, () -> s.check(OrbCasting.phase(s.player) == Phase.HELD, "still held"));
        helper.runAfterDelay(t + 5 + OrbCasting.holdTicks() + 10, () -> {
            s.check(OrbCasting.phase(s.player) == Phase.FIRING && s.amount() == 45_000 && s.reserved() == 0, "went off by itself");
            s.done();
        });
    }

    /** Taking the orb off, or dying, ends the charge: refunded, and no longer slowed. */
    @GameTest(template = EMPTY, batch = "orb", timeoutTicks = 400)
    public static void lostCharge(GameTestHelper helper) {
        Setup s = setup(helper, "ak_orb_lost", 50_000);
        double walking = s.speed();
        begin(s);
        int t = OrbCasting.tierTicks();
        helper.runAfterDelay(t + 5, () -> {
            s.check(s.reserved() == 5000, "tier 1");
            wear(s.player, ItemStack.EMPTY);
        });
        helper.runAfterDelay(t + 10, () -> {
            s.check(OrbCasting.phase(s.player) == Phase.IDLE && s.amount() == 50_000 && s.reserved() == 0 && s.speed() == walking, "orb taken off");
            wear(s.player, s.orb);
            begin(s);
        });
        helper.runAfterDelay(2 * t + 15, () -> {
            s.check(s.reserved() == 5000, "tier 1 again");
            s.player.setHealth(0);
        });
        helper.runAfterDelay(2 * t + 20, () -> {
            s.check(OrbCasting.phase(s.player) == Phase.IDLE && s.amount() == 50_000 && s.reserved() == 0 && s.speed() == walking, "died");
            s.player.setHealth(20);
            s.done();
        });
    }

    /** Leaving the dimension, and a deleted colony, end it too. */
    @GameTest(template = EMPTY, batch = "orb", timeoutTicks = 400)
    public static void leftOrDeleted(GameTestHelper helper) {
        Setup s = setup(helper, "ak_orb_left", 50_000);
        begin(s);
        int t = OrbCasting.tierTicks();
        helper.runAfterDelay(t + 5, () -> {
            s.check(s.reserved() == 5000, "tier 1");
            s.player.setServerLevel(helper.getLevel().getServer().getLevel(Level.NETHER));
        });
        helper.runAfterDelay(t + 10, () -> {
            s.check(OrbCasting.phase(s.player) == Phase.IDLE && s.amount() == 50_000 && s.reserved() == 0, "left the dimension");
            s.player.setServerLevel(helper.getLevel());
            begin(s);
            IColonyManager.getInstance().deleteColonyByWorld(s.colony.getID(), false, helper.getLevel());
        });
        helper.runAfterDelay(t + 15, () -> {
            helper.assertTrue(OrbCasting.phase(s.player) == Phase.IDLE, "colony deleted");
            wear(s.player, ItemStack.EMPTY);
            helper.succeed();
        });
    }

    /** The orb's recipe, slot and glyph registry are there, and no heart glyph is in Ars's registry. */
    @GameTest(template = EMPTY, batch = "orb")
    public static void data(GameTestHelper helper) {
        var recipe = helper.getLevel().getServer().getRecipeManager().byKey(ArsKingdom.id("heart_orb")).orElse(null);
        helper.assertTrue(recipe != null && recipe.value() instanceof com.hollingsworth.arsnouveau.common.crafting.recipes.EnchantingApparatusRecipe r
                && r.sourceCost() == 10_000 && r.pedestalItems().size() == 8, "the orb's apparatus recipe loads");
        helper.assertTrue(CuriosApi.getPlayerSlots(helper.getLevel()).containsKey(HeartOrbItem.SLOT), "players have an orb slot");
        for (var id : AKHeartGlyphs.REGISTRY.keySet()) {
            helper.assertTrue(com.hollingsworth.arsnouveau.api.registry.GlyphRegistry.getSpellpartMap().get(id) == null, id + " is not a spellbook glyph");
        }
        helper.succeed();
    }
}
