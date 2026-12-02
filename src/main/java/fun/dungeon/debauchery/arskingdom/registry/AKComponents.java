package fun.dungeon.debauchery.arskingdom.registry;

import fun.dungeon.debauchery.arskingdom.ArsKingdom;
import fun.dungeon.debauchery.arskingdom.orb.BoundHeart;
import com.mojang.serialization.Codec;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.core.registries.Registries;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Item data components. */
public final class AKComponents {
    public static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ArsKingdom.MODID);

    /** The colony an orb is bound to. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<BoundHeart>> BOUND_HEART = COMPONENTS.registerComponentType(
            "bound_heart", b -> b.persistent(BoundHeart.CODEC).networkSynchronized(BoundHeart.STREAM_CODEC));

    /** The color of a bound orb's kingdom (RGB), kept current by the server so the client can tint the orb's heart. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> ORB_COLOR = COMPONENTS.registerComponentType(
            "orb_color", b -> b.persistent(Codec.INT).networkSynchronized(ByteBufCodecs.INT));

    private AKComponents() {
    }
}
