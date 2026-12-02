package fun.dungeon.debauchery.arskingdom.gametest;

import com.hollingsworth.arsnouveau.api.ArsNouveauAPI;
import com.hollingsworth.arsnouveau.api.spell.AbstractSpellPart;
import com.hollingsworth.arsnouveau.api.spell.Spell;
import com.hollingsworth.arsnouveau.api.spell.SpellContext;
import com.hollingsworth.arsnouveau.api.spell.SpellResolver;
import com.hollingsworth.arsnouveau.api.spell.wrapped_caster.PlayerCaster;
import com.hollingsworth.arsnouveau.common.spell.augment.AugmentAOE;
import com.hollingsworth.arsnouveau.common.spell.augment.AugmentAmplify;
import com.hollingsworth.arsnouveau.common.spell.augment.AugmentSensitive;
import com.hollingsworth.arsnouveau.common.spell.effect.EffectHarm;
import com.hollingsworth.arsnouveau.setup.registry.CapabilityRegistry;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.IColonyManager;
import com.mojang.authlib.GameProfile;
import fun.dungeon.debauchery.arskingdom.registry.AKHeartGlyphs;
import fun.dungeon.debauchery.arskingdom.ArsKingdom;
import fun.dungeon.debauchery.arskingdom.data.ArsKingdomSavedData;
import fun.dungeon.debauchery.arskingdom.orb.HeartOrbItem;
import fun.dungeon.debauchery.arskingdom.orb.OrbCasting;
import fun.dungeon.debauchery.arskingdom.orb.OrbCasting.Phase;
import fun.dungeon.debauchery.arskingdom.orb.beam.HeartBeamEntity;
import fun.dungeon.debauchery.arskingdom.orb.beam.BeamGlyph;
import fun.dungeon.debauchery.arskingdom.orb.spell.AugmentCharge;
import fun.dungeon.debauchery.arskingdom.orb.spell.ChargeValidator;
import fun.dungeon.debauchery.arskingdom.orb.spell.MethodHeartBeam;
import fun.dungeon.debauchery.arskingdom.registry.AKItems;
import fun.dungeon.debauchery.arskingdom.source.ColonySourceStore;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import top.theillusivec4.curios.api.CuriosApi;

/** Charge on the Beam form. */
@GameTestHolder(ArsKingdom.MODID)
@PrefixGameTestTemplate(false)
public final class ChargeTests {
    private static final String EMPTY = "gametest/empty";
    private static final BlockPos FAR = new BlockPos(1_000_000, 64, 1_000_000);

    private ChargeTests() {
    }

    private record Setup(GameTestHelper helper, IColony colony, ServerPlayer player) {
        void check(boolean ok, String message) {
            if (!ok) {
                String state = " [phase " + OrbCasting.phase(player) + ", tier " + OrbCasting.tier(player) + ", amount " + amount() + ", reserved "
                        + ColonySourceStore.reserved(colony) + ", mana " + mana() + "]";
                cleanUp();      // see OrbTests.Setup.check
                helper.fail(message + state);
            }
        }

        void cleanUp() {
            OrbCasting.cancel(player);
            player.setXRot(0);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            player.getInventory().selected = 0;
            wear(player, ItemStack.EMPTY);
            IColonyManager.getInstance().deleteColonyByWorld(colony.getID(), false, helper.getLevel());
        }

        void done() {
            cleanUp();
            helper.succeed();
        }

        int amount() {
            return ColonySourceStore.amount(colony);
        }

        double mana() {
            return CapabilityRegistry.getMana(player).getCurrentMana();
        }

        boolean cast(AbstractSpellPart... parts) {
            Spell spell = new Spell(parts);
            return new SpellResolver(new SpellContext(player.level(), spell, player, new PlayerCaster(player), player.getMainHandItem()))
                    .withSilent(true).onCast(player.getMainHandItem(), player.level());
        }

        boolean charge() {
            return cast(MethodHeartBeam.INSTANCE, AugmentCharge.INSTANCE, EffectHarm.INSTANCE);
        }
    }

    private static void wear(ServerPlayer player, ItemStack stack) {
        CuriosApi.getCuriosInventory(player).orElseThrow().setEquippedCurio(HeartOrbItem.SLOT, 0, stack);
    }

    private static Setup setup(GameTestHelper helper, String name) {
        ServerPlayer player = FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.nameUUIDFromBytes(name.getBytes()), name));
        player.setPos(helper.absoluteVec(new Vec3(4.5, 1, 4.5)));
        player.setXRot(-90);
        player.setYRot(0);
        player.getInventory().selected = 0;
        player.setItemInHand(InteractionHand.MAIN_HAND, Items.BOOK.getDefaultInstance());
        var mana = CapabilityRegistry.getMana(player);
        mana.setMaxMana(10_000);
        mana.setMana(10_000);
        IColony colony = IColonyManager.getInstance().createColony(helper.getLevel(), helper.absolutePos(new BlockPos(4, 1, 4)), player, name,
                "Ars Kingdom (Archwood Collective)");
        helper.assertTrue(colony != null, "colony not created");
        ArsKingdomSavedData.get(helper.getLevel()).forgetColony(colony.getID());
        ColonySourceStore.setHeart(colony, FAR);
        ColonySourceStore.set(colony, 100_000);
        ItemStack orb = AKItems.HEART_ORB.get().getDefaultInstance();
        HeartOrbItem.bind(orb, colony, player);
        wear(player, orb);
        return new Setup(helper, colony, player);
    }

    private static String key(Component refusal) {
        return refusal != null && refusal.getContents() instanceof TranslatableContents t ? t.getKey() : "none";
    }

    /** Amplify and AOE can't join Charge on the Beam; Sensitive can, and so can augments of later effects. At the table and at the cast. */
    @GameTest(template = EMPTY, batch = "charge")
    public static void rules(GameTestHelper helper) {
        AbstractSpellPart beam = MethodHeartBeam.INSTANCE, charge = AugmentCharge.INSTANCE, harm = EffectHarm.INSTANCE, amp = AugmentAmplify.INSTANCE;
        var api = ArsNouveauAPI.getInstance();
        for (var validator : List.of(api.getSpellCraftingSpellValidator(), api.getSpellCastingSpellValidator())) {
            helper.assertTrue(validator.validate(List.of(beam, charge, harm)).isEmpty(), "Charge");
            helper.assertTrue(validator.validate(List.of(beam, charge, AugmentSensitive.INSTANCE, harm)).isEmpty(), "with Sensitive");
            helper.assertTrue(validator.validate(List.of(beam, charge, harm, amp, amp)).isEmpty(), "Amplify on Harm");
            helper.assertTrue(validator.validate(List.of(beam, amp, AugmentAOE.INSTANCE, harm, amp)).isEmpty(), "no Charge");
            var after = validator.validate(List.of(beam, charge, amp, harm));
            helper.assertTrue(after.size() == 1 && after.getFirst().getPosition() == 2 && after.getFirst().getSpellPart() == amp, "Amplify after Charge");
            var before = validator.validate(List.of(beam, AugmentAOE.INSTANCE, charge, harm));
            helper.assertTrue(before.size() == 1 && before.getFirst().getPosition() == 2 && before.getFirst().getSpellPart() == charge, "Charge after AOE");
        }
        helper.assertTrue(ChargeValidator.INSTANCE.validate(List.of(beam, charge, charge)).size() == 1, "only one Charge");
        helper.assertTrue(!api.getSpellCraftingSpellValidator().validate(List.of(beam, harm, charge)).isEmpty(), "only on the Beam");
        helper.assertTrue(api.getSpellCastingSpellValidator() == api.getSpellCastingSpellValidator(), "wrapped once");
        List<AbstractSpellPart> gaps = new ArrayList<>(Arrays.asList(beam, null, charge, null, amp));
        helper.assertTrue(ChargeValidator.INSTANCE.validate(gaps).size() == 1, "empty slots");
        helper.succeed();
    }

    /** No orb, an unbound one, or no rank: refused with the orb's messages, for free. */
    @GameTest(template = EMPTY, batch = "charge")
    public static void refusals(GameTestHelper helper) {
        Setup s = setup(helper, "ak_charge_refuse");
        ItemStack bound = HeartOrbItem.worn(s.player).copy();
        wear(s.player, ItemStack.EMPTY);
        s.check(!s.charge() && s.mana() == 10_000, "no orb");
        SpellResolver r = new SpellResolver(new SpellContext(s.player.level(), new Spell(MethodHeartBeam.INSTANCE, AugmentCharge.INSTANCE), s.player,
                new PlayerCaster(s.player), ItemStack.EMPTY));
        s.check("com.ars_kingdom.orb.not_worn".equals(key(OrbCasting.startCharged(s.player, AKHeartGlyphs.BEAM.get(), r, false))), "says so");
        wear(s.player, AKItems.HEART_ORB.get().getDefaultInstance());
        s.check("com.ars_kingdom.orb.not_bound".equals(key(OrbCasting.startCharged(s.player, AKHeartGlyphs.BEAM.get(), r, false))), "unbound");
        wear(s.player, bound);
        s.colony.getPermissions().setPlayerRank(s.player.getUUID(), s.colony.getPermissions().getRankFriend(), helper.getLevel());
        ServerPlayer other = FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.nameUUIDFromBytes("ak_charge_o".getBytes()), "ak_charge_o"));
        other.setPos(s.player.position());
        wear(other, bound.copy());
        String stranger = key(OrbCasting.startCharged(other, AKHeartGlyphs.BEAM.get(), r, false));
        wear(other, ItemStack.EMPTY);
        s.check("com.ars_kingdom.orb.no_permission".equals(stranger), "a stranger: " + stranger);
        s.check(OrbCasting.phase(s.player) == Phase.IDLE && s.amount() == 100_000 && s.mana() == 10_000, "nothing spent");
        s.done();
    }

    /** Let go before the first tier: nothing. At tier 2: fires at once, for the orb's price and the spell's mana, once. */
    @GameTest(template = EMPTY, batch = "charge", timeoutTicks = 400)
    public static void holdAndRelease(GameTestHelper helper) {
        Setup s = setup(helper, "ak_charge_hold");
        int cost = new Spell(MethodHeartBeam.INSTANCE, AugmentCharge.INSTANCE, EffectHarm.INSTANCE).getCost();
        Cow cow = helper.spawnWithNoFreeWill(EntityType.COW, new Vec3(4.5, 4.5, 4.5));
        cow.setNoGravity(true);
        cow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(900);
        cow.setHealth(900);
        int t = OrbCasting.tierTicks();
        s.check(s.charge() && OrbCasting.phase(s.player) == Phase.CHARGING && s.mana() == 10_000, "charging, no mana yet");
        helper.runAfterDelay(t / 2, () -> {
            OrbCasting.release(s.player, true);
            s.check(OrbCasting.phase(s.player) == Phase.IDLE && s.amount() == 100_000 && s.mana() == 10_000 && cow.getHealth() == 900,
                    "let go before tier 1: free");
            s.check(s.charge(), "again");
        });
        helper.runAfterDelay(t / 2 + 2 * t + 5, () -> {
            s.check(OrbCasting.tier(s.player) == 2 && s.amount() == 100_000 - 12_500, "tier 2, the orb's price");
            s.check(!s.charge() && s.mana() == 10_000, "repeats are ignored");
            OrbCasting.release(s.player, false);
            s.check(OrbCasting.phase(s.player) == Phase.CHARGING, "letting go of the orb's key is nothing to it");
            OrbCasting.detonate(s.player);
            s.check(OrbCasting.phase(s.player) == Phase.CHARGING, "nor is Detonate");
            OrbCasting.release(s.player, true);
            s.check(OrbCasting.phase(s.player) == Phase.FIRING, "fires at once");
            s.check(Math.abs(10_000 - s.mana() - cost) < 1 && ColonySourceStore.reserved(s.colony) == 0, "mana once, source spent");
        });
        helper.runAfterDelay(t / 2 + 2 * t + 9, () -> {
            s.check(900 - cow.getHealth() > BeamGlyph.damage(2) + 1, "tier 2 and Harm: " + (900 - cow.getHealth()));
            List<HeartBeamEntity> beams = helper.getLevel().getEntitiesOfClass(HeartBeamEntity.class, AABB.ofSize(s.player.getEyePosition(), 1, 1, 1));
            s.check(beams.size() == 1 && beams.getFirst().color() == BeamGlyph.color(s.colony), "in the kingdom's color");
        });
        helper.runAfterDelay(t / 2 + 2 * t + 10 + BeamGlyph.ticks(2), () -> {
            s.check(OrbCasting.phase(s.player) == Phase.IDLE && s.amount() == 100_000 - 12_500, "over");
            cow.discard();
            s.done();
        });
    }

    /** Putting the spellbook away fires it, taking the orb off or cancelling refunds it. */
    @GameTest(template = EMPTY, batch = "charge", timeoutTicks = 400)
    public static void otherEnds(GameTestHelper helper) {
        Setup s = setup(helper, "ak_charge_ends");
        int t = OrbCasting.tierTicks();
        s.check(s.charge(), "charging");
        helper.runAfterDelay(t + 5, () -> {
            OrbCasting.cancel(s.player);
            s.check(OrbCasting.phase(s.player) == Phase.IDLE && s.amount() == 100_000 && s.mana() == 10_000, "cancelled: refunded");
            s.check(!s.charge(), "the button still held doesn't start again");
        });
        for (int i = 1; i <= 5; i++) {
            helper.runAfterDelay(t + 5 + 4 * i, () -> s.check(!s.charge(), "nor later"));
        }
        helper.runAfterDelay(t + 40, () -> s.check(s.charge(), "pressed again"));
        helper.runAfterDelay(2 * t + 45, () -> {
            s.check(OrbCasting.tier(s.player) == 1, "tier 1");
            wear(s.player, ItemStack.EMPTY);
        });
        helper.runAfterDelay(2 * t + 62, () -> {
            s.check(OrbCasting.phase(s.player) == Phase.IDLE && s.amount() == 100_000 && s.mana() == 10_000, "orb off: refunded");
            ItemStack orb = AKItems.HEART_ORB.get().getDefaultInstance();
            HeartOrbItem.bind(orb, s.colony, s.player);
            wear(s.player, orb);
            s.check(s.charge(), "once more");
        });
        helper.runAfterDelay(3 * t + 67, () -> {
            s.check(OrbCasting.tier(s.player) == 1, "tier 1 again");
            s.player.getInventory().selected = 3;
        });
        helper.runAfterDelay(3 * t + 69, () -> s.check(OrbCasting.phase(s.player) == Phase.FIRING && s.amount() == 95_000, "another slot: it fires"));
        helper.runAfterDelay(3 * t + 74 + BeamGlyph.ticks(1), s::done);
    }

    /** Sensitive on a charged Beam breaks nothing. */
    @GameTest(template = EMPTY, batch = "charge_sensitive", timeoutTicks = 300)
    public static void sensitive(GameTestHelper helper) {
        Setup s = setup(helper, "ak_charge_sensitive");
        BlockPos at = new BlockPos(4, 4, 4);
        helper.setBlock(at, Blocks.DIRT);
        s.check(s.cast(MethodHeartBeam.INSTANCE, AugmentCharge.INSTANCE, AugmentSensitive.INSTANCE), "charging");
        int t = OrbCasting.tierTicks();
        Vec3 origin = s.player.getEyePosition();
        helper.runAfterDelay(t + 5, () -> OrbCasting.release(s.player, true));
        helper.runAfterDelay(t + 12, () -> {
            List<HeartBeamEntity> beams = helper.getLevel().getEntitiesOfClass(HeartBeamEntity.class, AABB.ofSize(origin, 1, 1, 1));
            s.check(beams.size() == 1 && Math.abs(beams.getFirst().length() - (helper.absolutePos(at).getY() - origin.y)) < 0.05, "stopped by the dirt");
        });
        helper.runAfterDelay(t + 10 + BeamGlyph.ticks(1), () -> {
            s.check(helper.getBlockState(at).is(Blocks.DIRT), "unbroken");
            s.done();
        });
    }
}
