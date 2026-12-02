package fun.dungeon.debauchery.arskingdom.gametest;

import com.hollingsworth.arsnouveau.api.spell.AbstractSpellPart;
import com.hollingsworth.arsnouveau.api.spell.Spell;
import com.hollingsworth.arsnouveau.api.spell.SpellContext;
import com.hollingsworth.arsnouveau.api.spell.SpellResolver;
import com.hollingsworth.arsnouveau.api.spell.SpellStats;
import com.hollingsworth.arsnouveau.api.spell.wrapped_caster.IWrappedCaster;
import com.hollingsworth.arsnouveau.api.spell.wrapped_caster.LivingCaster;
import com.hollingsworth.arsnouveau.api.spell.wrapped_caster.PlayerCaster;
import com.hollingsworth.arsnouveau.client.particle.ParticleColor;
import com.hollingsworth.arsnouveau.common.spell.augment.AugmentAOE;
import com.hollingsworth.arsnouveau.common.spell.augment.AugmentAmplify;
import com.hollingsworth.arsnouveau.common.spell.augment.AugmentExtendTime;
import com.hollingsworth.arsnouveau.common.spell.augment.AugmentPierce;
import com.hollingsworth.arsnouveau.common.spell.augment.AugmentSensitive;
import com.hollingsworth.arsnouveau.common.spell.effect.EffectBreak;
import com.hollingsworth.arsnouveau.common.spell.effect.EffectHarm;
import com.hollingsworth.arsnouveau.common.spell.effect.EffectSnare;
import com.hollingsworth.arsnouveau.setup.registry.CapabilityRegistry;
import com.hollingsworth.arsnouveau.setup.registry.ModPotions;
import com.mojang.authlib.GameProfile;
import fun.dungeon.debauchery.arskingdom.ArsKingdom;
import fun.dungeon.debauchery.arskingdom.orb.HeartBlockBreaker;
import fun.dungeon.debauchery.arskingdom.orb.beam.BeamBlocks;
import fun.dungeon.debauchery.arskingdom.orb.beam.BeamCasts;
import fun.dungeon.debauchery.arskingdom.orb.beam.BeamGlyph;
import fun.dungeon.debauchery.arskingdom.orb.beam.BeamStats;
import fun.dungeon.debauchery.arskingdom.orb.beam.HeartBeamEntity;
import fun.dungeon.debauchery.arskingdom.orb.spell.MethodHeartBeam;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The Beam form in a spell. Straight up, as in {@link HeartBeamTests}; no colony and no orb. */
@GameTestHolder(ArsKingdom.MODID)
@PrefixGameTestTemplate(false)
public final class BeamFormTests {
    private static final String EMPTY = "gametest/empty";

    private BeamFormTests() {
    }

    private static ServerPlayer player(GameTestHelper helper, String name) {
        ServerPlayer player = FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.nameUUIDFromBytes(name.getBytes()), name));
        player.setPos(helper.absoluteVec(new Vec3(4.5, 1, 4.5)));
        player.setXRot(-90);
        player.setYRot(0);
        var mana = CapabilityRegistry.getMana(player);
        mana.setMaxMana(10_000);
        mana.setMana(10_000);
        return player;
    }

    private static double mana(ServerPlayer player) {
        return CapabilityRegistry.getMana(player).getCurrentMana();
    }

    private static SpellResolver resolver(ServerPlayer player, IWrappedCaster caster, Spell spell) {
        return new SpellResolver(new SpellContext(player.level(), spell, player, caster, ItemStack.EMPTY)).withSilent(true);
    }

    private static boolean cast(ServerPlayer player, AbstractSpellPart... parts) {
        return resolver(player, new PlayerCaster(player), new Spell(parts)).onCast(ItemStack.EMPTY, player.level());
    }

    private static BeamStats stats(ServerPlayer player, AbstractSpellPart... augments) {
        SpellResolver r = resolver(player, new PlayerCaster(player), new Spell(MethodHeartBeam.INSTANCE).add(augments));
        SpellStats stats = r.getCastStats();
        return BeamStats.of(stats);
    }

    private static HeartBeamEntity beam(GameTestHelper helper, Vec3 origin) {
        List<HeartBeamEntity> found = helper.getLevel().getEntitiesOfClass(HeartBeamEntity.class, AABB.ofSize(origin, 1, 1, 1));
        return found.isEmpty() ? null : found.getFirst();
    }

    private static Cow cow(GameTestHelper helper, double y) {
        Cow cow = helper.spawnWithNoFreeWill(EntityType.COW, new Vec3(4.5, y, 4.5));
        cow.setNoGravity(true);
        return cow;
    }

    /** Tier 1 alone; each augment changes its own part. */
    @GameTest(template = EMPTY, batch = "beam_form")
    public static void augments(GameTestHelper helper) {
        ServerPlayer p = player(helper, "ak_form_augments");
        BeamStats one = BeamStats.of(1);
        helper.assertTrue(stats(p).equals(one), "tier 1 alone: " + stats(p));
        helper.assertTrue(stats(p, AugmentAOE.INSTANCE, AugmentAOE.INSTANCE).equals(BeamStats.of(3)), "AOE: a tier each");
        BeamStats amp = stats(p, AugmentAmplify.INSTANCE);
        helper.assertTrue(amp.equals(new BeamStats(1, one.damage() + 3, one.ticks(), one.range(), one.radius(), one.hardness(), true)), "Amplify: " + amp);
        BeamStats time = stats(p, AugmentExtendTime.INSTANCE);
        helper.assertTrue(time.equals(new BeamStats(1, one.damage(), one.ticks() + 40, one.range(), one.radius(), one.hardness(), true)), "Extend Time: " + time);
        BeamStats pierce = stats(p, AugmentPierce.INSTANCE);
        helper.assertTrue(pierce.equals(new BeamStats(1, one.damage(), one.ticks(), one.range() + 8, one.radius(), one.hardness(), true)), "Pierce: " + pierce);
        BeamStats sensitive = stats(p, AugmentSensitive.INSTANCE);
        helper.assertTrue(!sensitive.breaksBlocks() && !HeartBlockBreaker.Rules.of(sensitive.breaksBlocks(), sensitive.hardness()).destroys() && sensitive.damage() == one.damage(), "Sensitive");
        var item = BuiltInRegistries.ITEM.get(ArsKingdom.id("glyph_heart_beam"));
        helper.assertTrue(item == MethodHeartBeam.INSTANCE.getGlyph(), "the glyph item is registered");
        helper.succeed();
    }

    /** Harm lands on top of the beam's own damage, per hit; friends are spared both. The mana is paid once, repeats are free. */
    @GameTest(template = EMPTY, batch = "beam_form", timeoutTicks = 200)
    public static void resolvesPerHit(GameTestHelper helper) {
        ServerPlayer p = player(helper, "ak_form_hits");
        Cow cow = cow(helper, 4.5);
        cow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500);
        cow.setHealth(500);
        Wolf pet = helper.spawnWithNoFreeWill(EntityType.WOLF, new Vec3(4.5, 3.5, 4.5));
        pet.setNoGravity(true);
        pet.setTame(true, false);
        pet.setOwnerUUID(p.getUUID());
        Vec3 origin = p.getEyePosition();
        double before = mana(p);
        Spell spell = new Spell(MethodHeartBeam.INSTANCE, EffectHarm.INSTANCE, EffectSnare.INSTANCE).withColor(new ParticleColor(10, 200, 30));
        helper.assertTrue(resolver(p, new PlayerCaster(p), spell).onCast(ItemStack.EMPTY, p.level()), "cast");
        double paid = before - mana(p);
        helper.assertTrue(paid >= 150, "costs its mana: " + paid);
        HeartBeamEntity beam = beam(helper, origin);
        helper.assertTrue(beam != null && beam.color() == new ParticleColor(10, 200, 30).getColor(), "no orb: the spell's color");
        helper.assertTrue(Math.abs(beam.circleRadius() - 1.1 * BeamGlyph.radius(1)) < 1e-4, "its circle");
        helper.runAfterDelay(3, () -> {
            float lost = 500 - cow.getHealth();
            helper.assertTrue(lost > BeamGlyph.damage(1) + 1, "beam and Harm: " + lost);
            helper.assertTrue(cow.hasEffect(ModPotions.SNARE_EFFECT), "Snare");
            helper.assertTrue(pet.getHealth() == pet.getMaxHealth() && pet.getActiveEffects().isEmpty(), "the pet: neither");
            double now = mana(p);
            helper.assertTrue(!cast(p, MethodHeartBeam.INSTANCE, EffectHarm.INSTANCE) && mana(p) >= now, "a repeat is ignored and free");
            p.setPos(p.position().add(2, 0, 0));
        });
        helper.runAfterDelay(16, () -> {
            float lost = 500 - cow.getHealth();
            helper.assertTrue(lost > 2 * (BeamGlyph.damage(1) + 1), "again on the second hit, from where it was cast: " + lost);
        });
        helper.runAfterDelay(BeamGlyph.ticks(1) + 5, () -> {
            helper.assertTrue(!BeamCasts.isActive(p) && beam(helper, origin) == null, "over");
            cow.discard();
            pet.discard();
            helper.succeed();
        });
    }

    /** Sensitive: the block stops the beam unbroken, and the spell resolves on it. */
    @GameTest(template = EMPTY, batch = "beam_form", timeoutTicks = 200)
    public static void endBlock(GameTestHelper helper) {
        ServerPlayer p = player(helper, "ak_form_block");
        BlockPos at = new BlockPos(4, 4, 4);
        helper.setBlock(at, Blocks.GLASS);
        helper.setBlock(new BlockPos(4, 5, 4), Blocks.OBSIDIAN);
        Vec3 origin = p.getEyePosition();
        helper.assertTrue(cast(p, MethodHeartBeam.INSTANCE, AugmentSensitive.INSTANCE), "cast");
        helper.runAfterDelay(5, () -> {
            HeartBeamEntity beam = beam(helper, origin);
            helper.assertTrue(beam != null && Math.abs(beam.length() - (helper.absolutePos(at).getY() - origin.y)) < 0.05, "stops at the glass");
            helper.assertBlockPresent(Blocks.GLASS, at);
        });
        helper.runAfterDelay(BeamGlyph.ticks(1) + 3, () ->
                helper.assertTrue(cast(p, MethodHeartBeam.INSTANCE, AugmentSensitive.INSTANCE, EffectBreak.INSTANCE), "cast with Break"));
        helper.runAfterDelay(BeamGlyph.ticks(1) + 8, () -> {
            helper.assertBlockPresent(Blocks.AIR, at);
            p.setXRot(0);
        });
        helper.runAfterDelay(2 * BeamGlyph.ticks(1) + 12, helper::succeed);
    }

    /** Not for turrets, runes and mobs. */
    @GameTest(template = EMPTY, batch = "beam_form")
    public static void playersOnly(GameTestHelper helper) {
        ServerPlayer p = player(helper, "ak_form_players");
        boolean cast = resolver(p, new LivingCaster(p), new Spell(MethodHeartBeam.INSTANCE)).onCast(ItemStack.EMPTY, p.level());
        helper.assertTrue(!cast && !BeamCasts.isActive(p), "refused");
        helper.succeed();
    }
}
