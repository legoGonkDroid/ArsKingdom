package fun.dungeon.debauchery.arskingdom.heart;

import com.hollingsworth.arsnouveau.common.block.tile.SourceJarTile;
import com.hollingsworth.arsnouveau.common.capability.SourceStorage;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.IColonyManager;
import fun.dungeon.debauchery.arskingdom.data.ArsKingdomSavedData;
import fun.dungeon.debauchery.arskingdom.registry.AKBlockEntities;
import fun.dungeon.debauchery.arskingdom.source.ColonySourceStore;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoBlockEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * The Heart's block entity. Its source storage is <b>bound</b> when the Heart is its colony's registered Heart
 * ({@code heartPos}): every read and write goes to {@link ColonySourceStore}, with the colony's capacity, so Ars relays,
 * sourcelinks and machines treat the colony store as an ordinary jar. Unbound, it is exactly a 10,000-source jar.
 *
 * <p>The client sees the bound amount and capacity through the update tag ({@link HeartSync} re-sends it, at most once
 * a second, when the store changes).
 */
public class HeartTile extends SourceJarTile implements GeoBlockEntity {
    private static final String TAG_BOUND = "ak_bound", TAG_AMOUNT = "ak_amount", TAG_CAPACITY = "ak_capacity";

    private boolean clientBound;
    private int clientAmount;
    private int clientCapacity = 10000;
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    public HeartTile(BlockPos pos, BlockState state) {
        super(AKBlockEntities.HEART.get(), pos, state);
    }

    /** The colony this Heart is the registered Heart of (server side), or null when unbound. */
    public @Nullable IColony boundColony() {
        if (!(level instanceof ServerLevel server)) {
            return null;
        }
        int id = ArsKingdomSavedData.get(server).colonyWithHeartAt(worldPosition);
        return id == 0 ? null : IColonyManager.getInstance().getColonyByDimension(id, server.dimension());
    }

    public boolean isBound() {
        return level != null && level.isClientSide() ? clientBound : boundColony() != null;
    }

    /** The source held by the jar itself (what it carries when unbound, e.g. from its item). */
    public int localSource() {
        return ((HeartStorage) getSourceStorage()).local();
    }

    @Override
    protected @NotNull SourceStorage createDefaultStorage() {
        return new HeartStorage();
    }

    /** No {@code fill} blockstate: just send the update (the client reads the amount from the tag). */
    @Override
    public boolean updateBlock() {
        if (level != null) {
            BlockState state = getBlockState();
            level.sendBlockUpdated(worldPosition, state, state, 3);
            setChanged();
            return true;
        }
        return false;
    }

    @Override
    public void getTooltip(List<Component> tooltip) {
        if (isBound()) {
            tooltip.add(Component.translatable("com.ars_kingdom.heart.tooltip.bound", getSource(), getMaxSource()));
        } else {
            tooltip.add(Component.translatable("com.ars_kingdom.heart.tooltip.unbound", getSource(), getMaxSource()));
        }
    }

    /** A bound Heart drops empty: its source belongs to the colony. */
    @Override
    protected void collectImplicitComponents(DataComponentMap.@NotNull Builder components) {
        if (boundColony() == null) {
            super.collectImplicitComponents(components);
        }
    }

    // ---- client sync -------------------------------------------------------------------------------------------------

    @Override
    public @NotNull CompoundTag getUpdateTag(HolderLookup.@NotNull Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        IColony colony = boundColony();
        tag.putBoolean(TAG_BOUND, colony != null);
        tag.putInt(TAG_AMOUNT, getSource());
        tag.putInt(TAG_CAPACITY, getMaxSource());
        return tag;
    }

    @Override
    protected void loadAdditional(@NotNull CompoundTag tag, HolderLookup.@NotNull Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains(TAG_BOUND)) {
            clientBound = tag.getBoolean(TAG_BOUND);
            clientAmount = tag.getInt(TAG_AMOUNT);
            clientCapacity = tag.getInt(TAG_CAPACITY);
        }
    }

    // ---- GeckoLib: the frame turns one way, the core the other, the whole heart bobs (see the animation file) ------

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "spin", 0, state -> state.setAndContinue(RawAnimation.begin().thenLoop("spin"))));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }

    /** Bound: the colony store. Unbound: a 10,000 jar. On the client: the synced values. */
    private final class HeartStorage extends SourceStorage {
        HeartStorage() {
            super(10000, 10000);
        }

        int local() {
            return source;
        }

        private @Nullable IColony colony() {
            return boundColony();
        }

        @Override
        public int getSource() {
            if (level != null && level.isClientSide()) {
                return clientBound ? clientAmount : source;
            }
            IColony colony = colony();
            return colony == null ? source : ColonySourceStore.amount(colony);
        }

        @Override
        public int getSourceCapacity() {
            if (level != null && level.isClientSide()) {
                return clientBound ? clientCapacity : capacity;
            }
            IColony colony = colony();
            return colony == null ? capacity : ColonySourceStore.capacity(colony);
        }

        @Override
        public void setSource(int amount) {
            IColony colony = colony();
            if (colony == null) {
                super.setSource(amount);
            } else {
                ColonySourceStore.set(colony, Math.min(amount,
                        ColonySourceStore.amount(colony) + ColonySourceStore.room(colony)));
            }
        }

        @Override
        public int receiveSource(int toReceive, boolean simulate) {
            IColony colony = colony();
            if (colony == null) {
                return super.receiveSource(toReceive, simulate);
            }
            if (toReceive <= 0) {
                return 0;
            }
            int room = ColonySourceStore.room(colony);
            int accepted = Math.min(room, toReceive);
            return simulate ? accepted : ColonySourceStore.add(colony, accepted);
        }

        @Override
        public int extractSource(int toExtract, boolean simulate) {
            IColony colony = colony();
            if (colony == null) {
                return super.extractSource(toExtract, simulate);
            }
            if (toExtract <= 0) {
                return 0;
            }
            int available = Math.min(ColonySourceStore.amount(colony), toExtract);
            return simulate ? available : ColonySourceStore.takeUpTo(colony, available);
        }

        @Override
        public void onContentsChanged() {
            HeartTile.this.updateBlock();
        }
    }
}
