package fun.dungeon.debauchery.arskingdom.orb.rain;

import com.hollingsworth.arsnouveau.api.spell.AbstractAugment;
import com.hollingsworth.arsnouveau.api.spell.AbstractSpellPart;
import com.hollingsworth.arsnouveau.api.spell.Spell;
import com.hollingsworth.arsnouveau.api.spell.SpellContext;
import com.hollingsworth.arsnouveau.api.spell.SpellResolver;
import com.hollingsworth.arsnouveau.api.spell.wrapped_caster.PlayerCaster;
import com.hollingsworth.arsnouveau.client.particle.ParticleColor;
import com.hollingsworth.arsnouveau.common.spell.method.MethodProjectile;
import com.minecolonies.api.colony.IColony;
import fun.dungeon.debauchery.arskingdom.orb.beam.BeamGlyph;
import fun.dungeon.debauchery.arskingdom.orb.glyph.ActiveHeartSpell;
import fun.dungeon.debauchery.arskingdom.style.CircleStyle;
import fun.dungeon.debauchery.arskingdom.style.HeartLook;
import fun.dungeon.debauchery.arskingdom.style.HeartRainTimeline;
import fun.dungeon.debauchery.arskingdom.style.HeartTimelines;
import fun.dungeon.debauchery.arskingdom.style.KingdomStyle;
import fun.dungeon.debauchery.arskingdom.style.KingdomStyles;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The rain once it is let go: {@link RainStats#drops()} projectiles over {@link RainStats#ticks()} ticks, each falling straight down from a
 * random point of the circle. A drop is a spell projectile carrying the rest of the spell (the effects after the form), drawn in the
 * projectile style: the kingdom's for a kingdom cast, in the colony's color. {@code colony}: who pays for it, null when nobody does.
 */
public final class RainSpell implements ActiveHeartSpell {
    private static final int TRAIL_INTERVAL = 4;

    private final ServerPlayer caster;
    private final @Nullable IColony colony;
    private final ServerLevel level;
    private final Vec3 center;
    private final RainStats stats;
    private final HeartLook<HeartRainTimeline> look;
    private final Spell dropSpell;
    private final ParticleColor color;
    private int age;
    private int spawned;

    public RainSpell(ServerPlayer caster, @Nullable IColony colony, Vec3 origin, RainStats stats, Supplier<@Nullable Entity> focus,
                     @Nullable SpellResolver resolver) {
        this.caster = caster;
        this.colony = colony;
        this.level = caster.serverLevel();
        this.center = origin.add(0, RainGlyph.height(), 0);
        this.stats = stats;
        IColony kingdom = colony != null ? colony : KingdomStyles.kingdomOf(caster);
        this.look = HeartLook.of(HeartTimelines.RAIN.get(), kingdom, resolver, stats.tier());
        this.color = kingdom != null ? ParticleColor.fromInt(BeamGlyph.color(kingdom))
                : resolver != null ? resolver.spellContext.getColors() : ParticleColor.defaultParticleColor();
        Spell drop = dropSpell(resolver);
        KingdomStyle style = kingdom != null ? KingdomStyles.get(kingdom)
                : new KingdomStyle(resolver != null ? resolver.spellContext.getSpell().particleTimeline() : drop.particleTimeline(), CircleStyle.DEFAULT, 0);
        this.dropSpell = drop.withTimeline(KingdomStyles.forSpell(style, drop, color)).withColor(color);
        if (focus.get() instanceof HeartRainEntity rain) {
            rain.setRadius((float) stats.radius());
            rain.setFired();
        }
        look.fire(level, center, 1F);
    }

    /** A projectile, then the cast's effects (everything after the form and the form's own augments). */
    private static Spell dropSpell(@Nullable SpellResolver resolver) {
        List<AbstractSpellPart> parts = new ArrayList<>();
        parts.add(MethodProjectile.INSTANCE);
        if (resolver != null) {
            List<AbstractSpellPart> recipe = new ArrayList<>();
            resolver.spellContext.getSpell().recipe().forEach(recipe::add);
            int i = 1;
            while (i < recipe.size() && (recipe.get(i) == null || recipe.get(i) instanceof AbstractAugment)) {
                i++;
            }
            for (; i < recipe.size(); i++) {
                if (recipe.get(i) != null) {
                    parts.add(recipe.get(i));
                }
            }
        }
        return new Spell(parts);
    }

    @Override
    public boolean tick() {
        age++;
        int due = (int) Math.min(stats.drops(), (long) stats.drops() * age / stats.ticks());
        for (; spawned < due; spawned++) {
            drop();
        }
        if (age % TRAIL_INTERVAL == 0 && look.hasTrail()) {
            for (int i = 0; i < 3; i++) {
                float a = level.random.nextFloat() * Mth.TWO_PI;
                look.trail(level, center.add(Mth.cos(a) * stats.radius(), 0, Mth.sin(a) * stats.radius()));
            }
        }
        return age < stats.ticks();
    }

    /** One drop from a random point of the circle (evenly over its area), if its chunk is loaded. */
    private void drop() {
        double r = stats.radius() * Math.sqrt(level.random.nextDouble());
        double a = level.random.nextDouble() * Mth.TWO_PI;
        Vec3 at = center.add(Math.cos(a) * r, -0.5, Math.sin(a) * r);
        if (!level.isLoaded(BlockPos.containing(at)) || !caster.isAlive() || caster.serverLevel() != level) {
            return;
        }
        SpellResolver resolver = new SpellResolver(new SpellContext(level, dropSpell, caster, new PlayerCaster(caster), ItemStack.EMPTY)
                .withColors(color)).withSilent(true);
        level.addFreshEntity(new HeartRainDrop(caster, colony, stats, look, resolver, at));
    }
}
