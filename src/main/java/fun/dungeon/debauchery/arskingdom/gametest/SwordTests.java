package fun.dungeon.debauchery.arskingdom.gametest;

import com.hollingsworth.arsnouveau.api.ArsNouveauAPI;
import com.hollingsworth.arsnouveau.api.spell.AbstractSpellPart;
import com.hollingsworth.arsnouveau.api.spell.Spell;
import com.hollingsworth.arsnouveau.api.spell.SpellContext;
import com.hollingsworth.arsnouveau.api.spell.SpellResolver;
import com.hollingsworth.arsnouveau.api.spell.wrapped_caster.LivingCaster;
import com.hollingsworth.arsnouveau.api.spell.wrapped_caster.PlayerCaster;
import com.hollingsworth.arsnouveau.client.particle.ParticleColor;
import com.hollingsworth.arsnouveau.common.spell.augment.AugmentAOE;
import com.hollingsworth.arsnouveau.common.spell.augment.AugmentAmplify;
import com.hollingsworth.arsnouveau.common.spell.augment.AugmentExtendTime;
import com.hollingsworth.arsnouveau.common.spell.augment.AugmentPierce;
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
import fun.dungeon.debauchery.arskingdom.orb.spell.AugmentCharge;
import fun.dungeon.debauchery.arskingdom.orb.spell.ChargeValidator;
import fun.dungeon.debauchery.arskingdom.orb.spell.MethodHeartSword;
import fun.dungeon.debauchery.arskingdom.orb.sword.HeartSwordEntity;
import fun.dungeon.debauchery.arskingdom.orb.sword.SwordGlyph;
import fun.dungeon.debauchery.arskingdom.orb.sword.SwordStats;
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

/**
 * The Sword form. The caster stands on the floor at (4.5, 0, 4.5) facing +z (south): ahead is +z, their right -x, their left +x. At tier 1 the cut
 * reaches {@code SwordGlyph.length(1)} blocks and covers the two block rows at y 0 and 1.
 */
@GameTestHolder(ArsKingdom.MODID)
@PrefixGameTestTemplate(false)
public final class SwordTests {
    private static final String EMPTY = "gametest/empty";
    private static final BlockPos FAR = new BlockPos(1_000_000, 64, 1_000_000);

    private SwordTests() {
    }

    private static ServerPlayer player(GameTestHelper helper, String name) {
        ServerPlayer player = FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.nameUUIDFromBytes(name.getBytes()), name));
        player.setPos(helper.absoluteVec(new Vec3(4.5, 0, 4.5)));      // on the floor, where the cows land
        player.setXRot(0);
        player.setYRot(0);
        player.setYHeadRot(0);
        player.getInventory().selected = 0;
        var mana = CapabilityRegistry.getMana(player);
        mana.setMaxMana(10_000);
        mana.setMana(10_000);
        return player;
    }

    private static SpellResolver resolver(ServerPlayer player, Spell spell) {
        return new SpellResolver(new SpellContext(player.level(), spell, player, new PlayerCaster(player), player.getMainHandItem())).withSilent(true);
    }

    private static boolean cast(ServerPlayer player, AbstractSpellPart... parts) {
        return resolver(player, new Spell(parts)).onCast(player.getMainHandItem(), player.level());
    }

    private static SwordStats stats(ServerPlayer player, AbstractSpellPart... augments) {
        return SwordStats.of(resolver(player, new Spell(MethodHeartSword.INSTANCE).add(augments)).getCastStats());
    }

    private static HeartSwordEntity sword(GameTestHelper helper, ServerPlayer near) {
        List<HeartSwordEntity> found = helper.getLevel().getEntitiesOfClass(HeartSwordEntity.class, near.getBoundingBox().inflate(4));
        return found.isEmpty() ? null : found.getFirst();
    }

    private static Cow cow(GameTestHelper helper, double x, double z) {
        Cow cow = helper.spawnWithNoFreeWill(EntityType.COW, new Vec3(x, 0, z));
        cow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500);
        cow.setHealth(500);
        return cow;
    }

    /** Tier 1 alone; AOE a tier each, Amplify, Pierce and Sensitive their own part; no Extend Time. The glyph and its rules are there. */
    @GameTest(template = EMPTY, batch = "sword")
    public static void augments(GameTestHelper helper) {
        ServerPlayer p = player(helper, "ak_sword_augments");
        SwordStats one = SwordStats.of(1);
        helper.assertTrue(stats(p).equals(one), "tier 1 alone: " + stats(p));
        helper.assertTrue(stats(p, AugmentAOE.INSTANCE, AugmentAOE.INSTANCE).equals(SwordStats.of(3)), "AOE: a tier each");
        SwordStats amp = stats(p, AugmentAmplify.INSTANCE);
        helper.assertTrue(amp.damage() == one.damage() + 5 && amp.length() == one.length(), "Amplify: " + amp);
        SwordStats pierce = stats(p, AugmentPierce.INSTANCE);
        helper.assertTrue(pierce.length() == one.length() + 3 && pierce.damage() == one.damage(), "Pierce: " + pierce);
        helper.assertTrue(!stats(p, AugmentSensitive.INSTANCE).breaksBlocks(), "Sensitive");
        helper.assertTrue(!MethodHeartSword.INSTANCE.compatibleAugments.contains(AugmentExtendTime.INSTANCE), "no Extend Time");
        SwordStats ten = SwordStats.of(10);
        helper.assertTrue(ten.length() > one.length() && ten.damage() > one.damage() && ten.swingTicks() >= one.swingTicks(), "grows with the tier");
        helper.assertTrue(BuiltInRegistries.ITEM.get(ArsKingdom.id("glyph_heart_sword")) == MethodHeartSword.INSTANCE.getGlyph(), "the glyph item");
        AbstractSpellPart form = MethodHeartSword.INSTANCE, charge = AugmentCharge.INSTANCE, harm = EffectHarm.INSTANCE;
        var validator = ArsNouveauAPI.getInstance().getSpellCastingSpellValidator();
        helper.assertTrue(validator.validate(List.of(form, charge, AugmentSensitive.INSTANCE, harm)).isEmpty(), "Charge with Sensitive");
        helper.assertTrue(validator.validate(List.of(form, charge, AugmentAmplify.INSTANCE, harm)).size() == 1, "not with Amplify");
        helper.assertTrue(ChargeValidator.INSTANCE.validate(List.of(form, charge, charge)).size() == 1, "one Charge");
        helper.succeed();
    }

    /**
     * One swing through the front half: it cuts the blocks there (not behind, above, or too hard), hits the cow ahead once with Harm on
     * top, spares the cow behind and the pet beside, and is over after its swing. A cast while it swings is refused.
     */
    @GameTest(template = EMPTY, batch = "sword_cut", timeoutTicks = 200)
    public static void swingCuts(GameTestHelper helper) {
        ServerPlayer p = player(helper, "ak_sword_cut");
        BlockPos ahead = new BlockPos(4, 1, 7), right = new BlockPos(1, 0, 4), left = new BlockPos(7, 1, 5);
        BlockPos behind = new BlockPos(2, 1, 1), above = new BlockPos(4, 3, 7), hard = new BlockPos(5, 0, 7);
        for (BlockPos pos : List.of(ahead, right, left, behind, above)) {
            helper.setBlock(pos, Blocks.STONE);
        }
        helper.setBlock(hard, Blocks.OBSIDIAN);
        Cow front = cow(helper, 3.5, 6.5);
        Cow back = cow(helper, 4.5, 1.5);
        Wolf pet = helper.spawnWithNoFreeWill(EntityType.WOLF, new Vec3(6.5, 0, 4.5));
        pet.setTame(true, false);
        pet.setOwnerUUID(p.getUUID());
        Spell spell = new Spell(MethodHeartSword.INSTANCE, EffectHarm.INSTANCE).withColor(new ParticleColor(200, 40, 30));
        helper.assertTrue(resolver(p, spell).onCast(ItemStack.EMPTY, p.level()), "cast");
        HeartSwordEntity sword = sword(helper, p);
        helper.assertTrue(sword != null && sword.fired() && sword.color() == new ParticleColor(200, 40, 30).getColor(), "swinging, in the spell's color");
        helper.assertTrue(!cast(p, MethodHeartSword.INSTANCE) && BeamCasts.busy(p), "one at a time");
        int ticks = SwordGlyph.swingTicks(1);
        helper.runAfterDelay(ticks + 3, () -> {
            for (BlockPos pos : List.of(ahead, right, left)) {
                helper.assertBlockPresent(Blocks.AIR, pos);
            }
            helper.assertBlockPresent(Blocks.STONE, behind);
            helper.assertBlockPresent(Blocks.STONE, above);
            helper.assertBlockPresent(Blocks.OBSIDIAN, hard);
            float lost = 500 - front.getHealth();
            helper.assertTrue(lost > SwordGlyph.damage(1) && lost < 2 * SwordGlyph.damage(1) + 20, "hit once, with Harm: " + lost);
            helper.assertTrue(back.getHealth() == 500, "not behind");
            helper.assertTrue(pet.getHealth() == pet.getMaxHealth(), "the pet is spared");
            helper.assertTrue(!BeamCasts.isActive(p) && sword.isRemoved(), "over");
            front.discard();
            back.discard();
            pet.discard();
            helper.succeed();
        });
    }

    /** Sensitive: the cow is still hit, the stone stays. */
    @GameTest(template = EMPTY, batch = "sword_cut", timeoutTicks = 200)
    public static void sensitive(GameTestHelper helper) {
        ServerPlayer p = player(helper, "ak_sword_sensitive");
        BlockPos ahead = new BlockPos(4, 1, 7);
        helper.setBlock(ahead, Blocks.STONE);
        Cow front = cow(helper, 5.5, 6.5);
        helper.assertTrue(cast(p, MethodHeartSword.INSTANCE, AugmentSensitive.INSTANCE), "cast");
        helper.runAfterDelay(SwordGlyph.swingTicks(1) + 3, () -> {
            helper.assertBlockPresent(Blocks.STONE, ahead);
            helper.assertTrue(front.getHealth() < 500, "still hits");
            front.discard();
            helper.succeed();
        });
    }

    /** Not for turrets, runes and mobs. */
    @GameTest(template = EMPTY, batch = "sword")
    public static void playersOnly(GameTestHelper helper) {
        ServerPlayer p = player(helper, "ak_sword_players");
        boolean cast = new SpellResolver(new SpellContext(p.level(), new Spell(MethodHeartSword.INSTANCE), p, new LivingCaster(p), ItemStack.EMPTY))
                .withSilent(true).onCast(ItemStack.EMPTY, p.level());
        helper.assertTrue(!cast && !BeamCasts.isActive(p), "refused");
        helper.succeed();
    }

    /**
     * Charged: held over the head in the kingdom's color, half a tier-1 sword until tier 1, then the tier's length; let go, it swings at
     * once for the orb's source and the mana. On the colony's own land it breaks nothing (spares_own_colony).
     */
    @GameTest(template = EMPTY, batch = "sword_charge", timeoutTicks = 400)
    public static void charged(GameTestHelper helper) {
        String name = "ak_sword_charge";
        ServerPlayer p = player(helper, name);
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
        BlockPos ahead = new BlockPos(4, 1, 7);
        helper.setBlock(ahead, Blocks.STONE);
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
        double mana = CapabilityRegistry.getMana(p).getCurrentMana();
        double speed = p.getAttributeValue(Attributes.MOVEMENT_SPEED);
        check.accept(cast(p, MethodHeartSword.INSTANCE, AugmentCharge.INSTANCE), "charging");
        check.accept(p.getAttributeValue(Attributes.MOVEMENT_SPEED) < speed * 0.5, "slowed while charging, like the beam");
        HeartSwordEntity sword = sword(helper, p);
        double overhead = p.getY() + p.getBbHeight() + HeartSwordEntity.OVERHEAD;
        check.accept(sword != null && !sword.fired() && Math.abs(sword.getY() - overhead) < 1e-3 && sword.color() == BeamGlyph.color(colony),
                "over the head, in the kingdom's color");
        check.accept(Math.abs(sword.length() - SwordGlyph.length(1) / 2) < 1e-4, "half a tier-1 sword: " + sword.length());
        int t = OrbCasting.tierTicks();
        long cost = AKHeartGlyphs.SWORD.get().costOfTier(1) + AKHeartGlyphs.SWORD.get().costOfTier(2);
        helper.runAfterDelay(2 * t + 3, () -> {
            check.accept(OrbCasting.tier(p) == 2 && sword.tier() == 2 && Math.abs(sword.length() - SwordGlyph.length(2)) < 1e-4, "tier 2's length");
            OrbCasting.release(p, true);
            check.accept(sword.fired() && OrbCasting.phase(p) == OrbCasting.Phase.FIRING, "swings at once");
            check.accept(p.getAttributeValue(Attributes.MOVEMENT_SPEED) == speed, "full speed once it swings");
            check.accept(ColonySourceStore.amount(colony) == 100_000 - cost, "the orb's source: " + ColonySourceStore.amount(colony));
            check.accept(CapabilityRegistry.getMana(p).getCurrentMana() < mana, "and the mana");
        });
        helper.runAfterDelay(2 * t + SwordGlyph.swingTicks(2) + 8, () -> {
            check.accept(OrbCasting.phase(p) == OrbCasting.Phase.IDLE && sword.isRemoved(), "over");
            check.accept(helper.getBlockState(ahead).is(Blocks.STONE), "its own colony's land is spared");
            cleanUp.run();
            helper.succeed();
        });
    }
}
