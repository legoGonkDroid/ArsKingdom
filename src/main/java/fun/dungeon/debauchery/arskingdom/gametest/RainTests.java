package fun.dungeon.debauchery.arskingdom.gametest;

import com.hollingsworth.arsnouveau.api.ArsNouveauAPI;
import com.hollingsworth.arsnouveau.api.spell.AbstractSpellPart;
import com.hollingsworth.arsnouveau.api.spell.Spell;
import com.hollingsworth.arsnouveau.api.spell.SpellContext;
import com.hollingsworth.arsnouveau.api.spell.SpellResolver;
import com.hollingsworth.arsnouveau.api.spell.wrapped_caster.PlayerCaster;
import com.hollingsworth.arsnouveau.common.entity.EntityProjectileSpell;
import com.hollingsworth.arsnouveau.common.spell.augment.AugmentAOE;
import com.hollingsworth.arsnouveau.common.spell.augment.AugmentAccelerate;
import com.hollingsworth.arsnouveau.common.spell.augment.AugmentAmplify;
import com.hollingsworth.arsnouveau.common.spell.augment.AugmentExtendTime;
import com.hollingsworth.arsnouveau.common.spell.augment.AugmentSensitive;
import com.hollingsworth.arsnouveau.common.spell.effect.EffectHarm;
import com.hollingsworth.arsnouveau.setup.registry.CapabilityRegistry;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.IColonyManager;
import com.mojang.authlib.GameProfile;
import fun.dungeon.debauchery.arskingdom.ArsKingdom;
import fun.dungeon.debauchery.arskingdom.data.ArsKingdomSavedData;
import fun.dungeon.debauchery.arskingdom.orb.HeartOrbItem;
import fun.dungeon.debauchery.arskingdom.orb.OrbCasting;
import fun.dungeon.debauchery.arskingdom.orb.beam.BeamCasts;
import fun.dungeon.debauchery.arskingdom.orb.beam.BeamGlyph;
import fun.dungeon.debauchery.arskingdom.orb.rain.HeartRainEntity;
import fun.dungeon.debauchery.arskingdom.orb.rain.RainGlyph;
import fun.dungeon.debauchery.arskingdom.orb.rain.RainSpell;
import fun.dungeon.debauchery.arskingdom.orb.rain.RainStats;
import fun.dungeon.debauchery.arskingdom.orb.spell.AugmentCharge;
import fun.dungeon.debauchery.arskingdom.orb.spell.MethodHeartRain;
import fun.dungeon.debauchery.arskingdom.registry.AKHeartGlyphs;
import fun.dungeon.debauchery.arskingdom.registry.AKItems;
import fun.dungeon.debauchery.arskingdom.source.ColonySourceStore;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import top.theillusivec4.curios.api.CuriosApi;

/** The Rain form. Hits are tested with a tiny circle, so every drop lands on its mark. */
@GameTestHolder(ArsKingdom.MODID)
@PrefixGameTestTemplate(false)
public final class RainTests {
    private static final String EMPTY = "gametest/empty";
    private static final BlockPos FAR = new BlockPos(1_000_000, 64, 1_000_000);

    private RainTests() {
    }

    private static ServerPlayer player(GameTestHelper helper, String name, double x, double z) {
        ServerPlayer player = FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.nameUUIDFromBytes(name.getBytes()), name));
        player.setPos(helper.absoluteVec(new Vec3(x, 0, z)));
        player.getInventory().selected = 0;
        var mana = CapabilityRegistry.getMana(player);
        mana.setMaxMana(10_000);
        mana.setMana(10_000);
        return player;
    }

    private static SpellResolver resolver(ServerPlayer player, Spell spell) {
        return new SpellResolver(new SpellContext(player.level(), spell, player, new PlayerCaster(player), player.getMainHandItem())).withSilent(true);
    }

    private static RainStats stats(ServerPlayer player, AbstractSpellPart... augments) {
        return RainStats.of(resolver(player, new Spell(MethodHeartRain.INSTANCE).add(augments)).getCastStats());
    }

    /** A tiny, quick rain of {@code drops}: every drop falls within a quarter block of the middle. */
    private static RainStats pinpoint(int drops, double damage, boolean breaks) {
        return new RainStats(1, 0.25, drops, 10, 2.0, damage, 10, 0, breaks);
    }

    /**
     * The cast point for a circle at {@code circle}. The test framework roofs each test with barriers, which a circle 30 blocks up would
     * be above, so the hit tests open it just over their mark.
     */
    private static Vec3 below(Vec3 circle) {
        return circle.subtract(0, RainGlyph.height(), 0);
    }

    /** Runs a rain like the spell's caster would, a tick at a time. */
    private static void run(GameTestHelper helper, RainSpell rain) {
        boolean[] going = {true};
        helper.onEachTick(() -> {
            if (going[0]) {
                going[0] = rain.tick();
            }
        });
    }

    /** Each tier: wider, more drops, longer, faster, harder hitting. Each augment its own part; the glyph and its Charge rule are there. */
    @GameTest(template = EMPTY, batch = "rain")
    public static void numbers(GameTestHelper helper) {
        RainStats one = RainStats.of(1);
        RainStats ten = RainStats.of(10);
        helper.assertTrue(ten.radius() > one.radius() && ten.drops() > one.drops() && ten.ticks() > one.ticks() && ten.speed() > one.speed()
                && ten.damage() > one.damage(), "charging raises everything: " + one + " -> " + ten);
        ServerPlayer p = player(helper, "ak_rain_numbers", 4.5, 4.5);
        java.util.function.ToDoubleFunction<RainStats> density = r -> r.drops() / (Math.PI * r.radius() * r.radius() * r.ticks() / 20.0);
        helper.assertTrue(density.applyAsDouble(RainStats.of(2)) > density.applyAsDouble(one)
                && density.applyAsDouble(ten) > density.applyAsDouble(RainStats.of(5)), "charged: thicker with every tier, not sparser");
        RainStats twenty = RainStats.of(20);
        helper.assertTrue(twenty.drops() <= Math.round(100 * twenty.ticks() / 20.0) + 1, "within the per-second cap: " + twenty.drops());
        RainStats plain = RainStats.uncharged(1);
        helper.assertTrue(stats(p).equals(plain) && plain.drops() == 18, "uncharged: tier 1 alone, as before");
        helper.assertTrue(stats(p, AugmentAOE.INSTANCE).equals(RainStats.uncharged(2)) && RainStats.uncharged(2).drops() == 24,
                "uncharged AOE: a tier, the same count as before");
        helper.assertTrue(Math.abs(one.drops() - plain.drops()) <= 1, "charged tier 1 rains like an uncharged one");
        helper.assertTrue(stats(p, AugmentAmplify.INSTANCE).damage() == plain.damage() + 2, "Amplify");
        RainStats longer = stats(p, AugmentExtendTime.INSTANCE);
        helper.assertTrue(longer.ticks() == plain.ticks() + 40 && longer.drops() > plain.drops(), "Extend Time: longer, as many a second");
        helper.assertTrue(stats(p, AugmentAccelerate.INSTANCE).speed() > plain.speed(), "Accelerate");
        helper.assertTrue(!stats(p, AugmentSensitive.INSTANCE).breaksBlocks(), "Sensitive");
        helper.assertTrue(BuiltInRegistries.ITEM.get(ArsKingdom.id("glyph_heart_rain")) == MethodHeartRain.INSTANCE.getGlyph(), "the glyph item");
        var validator = ArsNouveauAPI.getInstance().getSpellCastingSpellValidator();
        helper.assertTrue(validator.validate(List.of(MethodHeartRain.INSTANCE, AugmentCharge.INSTANCE, AugmentSensitive.INSTANCE)).isEmpty(), "Charge + Sensitive");
        helper.assertTrue(validator.validate(List.of(MethodHeartRain.INSTANCE, AugmentCharge.INSTANCE, AugmentAmplify.INSTANCE)).size() == 1, "not + Amplify");
        helper.succeed();
    }

    /** Drops fall from the circle and hit what is beneath: the drop's damage and the rest of the spell (Harm) on top. */
    @GameTest(template = EMPTY, batch = "rain_hit", timeoutTicks = 200)
    public static void hits(GameTestHelper helper) {
        ServerPlayer p = player(helper, "ak_rain_hits", 1.5, 1.5);
        Cow cow = helper.spawnWithNoFreeWill(EntityType.COW, new Vec3(4.5, 0, 4.5));
        cow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500);
        cow.setHealth(500);
        cow.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);   // Harm's knockback would push it out from under the drops
        Vec3 origin = below(cow.position().add(0, 3, 0));
        SpellResolver harm = resolver(p, new Spell(MethodHeartRain.INSTANCE, EffectHarm.INSTANCE));
        RainSpell rain = new RainSpell(p, null, origin, pinpoint(4, 5, false), () -> null, harm);
        run(helper, rain);
        helper.runAfterDelay(80, () -> {
            float lost = 500 - cow.getHealth();
            helper.assertTrue(lost > 4 * 5, "four drops, each with Harm on top: " + lost);
            cow.discard();
            helper.succeed();
        });
    }

    /** A drop breaks the block it lands on; with Sensitive it doesn't; a pet in the way is let through, unhurt. */
    @GameTest(template = EMPTY, batch = "rain_blocks", timeoutTicks = 200)
    public static void blocksAndFriends(GameTestHelper helper) {
        ServerPlayer p = player(helper, "ak_rain_blocks", 1.5, 1.5);
        BlockPos breaks = new BlockPos(4, 1, 4), stays = new BlockPos(7, 1, 4);
        helper.setBlock(breaks, Blocks.STONE);
        helper.setBlock(stays, Blocks.STONE);
        Wolf pet = helper.spawnWithNoFreeWill(EntityType.WOLF, new Vec3(4.5, 2, 4.5));
        pet.setTame(true, false);
        pet.setOwnerUUID(p.getUUID());
        pet.setNoGravity(true);
        run(helper, new RainSpell(p, null, below(Vec3.atCenterOf(helper.absolutePos(breaks)).add(0, 3, 0)), pinpoint(1, 5, true), () -> null,
                resolver(p, new Spell(MethodHeartRain.INSTANCE))));
        run(helper, new RainSpell(p, null, below(Vec3.atCenterOf(helper.absolutePos(stays)).add(0, 3, 0)), pinpoint(1, 5, false), () -> null,
                resolver(p, new Spell(MethodHeartRain.INSTANCE))));
        helper.runAfterDelay(80, () -> {
            helper.assertBlockPresent(Blocks.AIR, breaks);
            helper.assertBlockPresent(Blocks.STONE, stays);
            helper.assertTrue(pet.getHealth() == pet.getMaxHealth(), "the pet is spared");
            pet.discard();
            helper.succeed();
        });
    }

    /**
     * Charged: the circle opens {@code height} blocks above the cast point and grows with each tier while the caster is slowed; let go, it
     * rains at once for the orb's source, and the circle goes when the rain is over.
     */
    @GameTest(template = EMPTY, batch = "rain_charge", timeoutTicks = 600)
    public static void charged(GameTestHelper helper) {
        String name = "ak_rain_charge";
        ServerPlayer p = player(helper, name, 4.5, 4.5);
        p.setItemInHand(InteractionHand.MAIN_HAND, Items.BOOK.getDefaultInstance());
        IColony colony = IColonyManager.getInstance().createColony(helper.getLevel(), helper.absolutePos(new BlockPos(4, 1, 4)), p, name,
                "Ars Kingdom (Archwood Collective)");
        helper.assertTrue(colony != null, "colony not created");
        ArsKingdomSavedData.get(helper.getLevel()).forgetColony(colony.getID());
        ColonySourceStore.setHeart(colony, FAR);
        ColonySourceStore.set(colony, 100_000);
        ItemStack orb = AKItems.HEART_ORB.get().getDefaultInstance();
        HeartOrbItem.bind(orb, colony, p);
        var curios = CuriosApi.getCuriosInventory(p).orElseThrow();
        curios.setEquippedCurio(HeartOrbItem.SLOT, 0, orb);
        Runnable cleanUp = () -> {
            OrbCasting.cancel(p);
            p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            curios.setEquippedCurio(HeartOrbItem.SLOT, 0, ItemStack.EMPTY);
            IColonyManager.getInstance().deleteColonyByWorld(colony.getID(), false, helper.getLevel());
        };
        java.util.function.BiConsumer<Boolean, String> check = (ok, message) -> {
            if (!ok) {
                cleanUp.run();
                helper.fail(message + " [phase " + OrbCasting.phase(p) + ", tier " + OrbCasting.tier(p) + "]");
            }
        };
        double speed = p.getAttributeValue(Attributes.MOVEMENT_SPEED);
        boolean cast = resolver(p, new Spell(MethodHeartRain.INSTANCE, AugmentCharge.INSTANCE)).onCast(p.getMainHandItem(), p.level());
        check.accept(cast, "charging");
        List<HeartRainEntity> found = helper.getLevel().getEntitiesOfClass(HeartRainEntity.class, p.getBoundingBox().inflate(3));
        check.accept(found.size() == 1, "the circle's entity");
        HeartRainEntity rain = found.getFirst();
        check.accept(rain.center().y - p.getEyeY() == RainGlyph.height() && rain.color() == BeamGlyph.color(colony), "high above, in the kingdom's color");
        check.accept(Math.abs(rain.radius() - RainGlyph.radius(1) / 2) < 1e-4 && !rain.fired(), "half a tier-1 circle");
        check.accept(p.getAttributeValue(Attributes.MOVEMENT_SPEED) < speed * 0.5, "slowed while charging");
        int t = OrbCasting.tierTicks();
        long cost = AKHeartGlyphs.RAIN.get().costOfTier(1) + AKHeartGlyphs.RAIN.get().costOfTier(2);
        helper.runAfterDelay(2 * t + 3, () -> {
            check.accept(OrbCasting.tier(p) == 2 && Math.abs(rain.radius() - RainGlyph.radius(2)) < 1e-4, "tier 2's circle");
            OrbCasting.release(p, true);
            check.accept(rain.fired() && OrbCasting.phase(p) == OrbCasting.Phase.FIRING, "rains at once");
            check.accept(ColonySourceStore.amount(colony) == 100_000 - cost, "the orb's source: " + ColonySourceStore.amount(colony));
            check.accept(p.getAttributeValue(Attributes.MOVEMENT_SPEED) == speed, "full speed again");
        });
        helper.runAfterDelay(2 * t + RainGlyph.ticks(2) + 10, () -> {
            check.accept(OrbCasting.phase(p) == OrbCasting.Phase.IDLE && rain.isRemoved() && !BeamCasts.busy(p), "over");
            cleanUp.run();
            helper.succeed();
        });
    }
}
