package fun.dungeon.debauchery.arskingdom.heart;

import com.hollingsworth.arsnouveau.common.capability.SourceStorage;
import com.hollingsworth.arsnouveau.common.block.ITickable;
import com.hollingsworth.arsnouveau.common.block.tile.SourceJarTile;
import com.minecolonies.api.colony.IColony;
import fun.dungeon.debauchery.arskingdom.orb.BoundHeart;
import fun.dungeon.debauchery.arskingdom.registry.AKBlockEntities;
import fun.dungeon.debauchery.arskingdom.registry.AKComponents;
import fun.dungeon.debauchery.arskingdom.source.ColonySourceStore;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * The Kingdom Source Jar (user, 2026-12-02): like Ars Additions' Ender Source Jar, but its source is a colony's Heart store. Bound to a
 * colony through its item (sneak-use the item on the colony's Heart), it reads and writes {@link ColonySourceStore} with the colony's
 * capacity, wherever it stands, in any dimension; relays, sourcelinks and machines see it as an ordinary jar. It holds nothing while
 * unbound, or while its colony is gone or has no Heart. It never keeps source of its own, so it drops empty (with its binding).
 *
 * <p>Clients see the amount through the update tag, re-sent once a second when the store changed.
 */
public class KingdomJarTile extends SourceJarTile implements ITickable {
    private static final String TAG_BINDING = "ak_binding", TAG_AMOUNT = "ak_amount", TAG_CAPACITY = "ak_capacity";

    private @Nullable BoundHeart bound;
    /** While Ars copies its fill component in or out: the store must not be read or written then (it would empty the colony). */
    private boolean componentsOnly;
    private int clientAmount;
    private int clientCapacity;
    private int sentAmount = -1, sentCapacity = -1;

    public KingdomJarTile(BlockPos pos, BlockState state) {
        super(AKBlockEntities.KINGDOM_JAR.get(), pos, state);
    }

    public @Nullable BoundHeart binding() {
        return bound;
    }

    public void bind(@Nullable BoundHeart binding) {
        bound = binding;
        setChanged();
        if (level != null && !level.isClientSide()) {
            updateBlock();
        }
    }

    /** The colony whose Heart this jar opens on (server side), or null. */
    public @Nullable IColony colony() {
        if (bound == null || componentsOnly || !(level instanceof ServerLevel server)) {
            return null;
        }
        IColony colony = bound.colony(server.getServer());
        return colony != null && ColonySourceStore.hasHeart(colony) ? colony : null;
    }

    @Override
    protected @NotNull SourceStorage createDefaultStorage() {
        return new JarStorage();
    }

    @Override
    public void tick() {
        if (level == null || level.isClientSide() || level.getGameTime() % 20 != 0) {
            return;
        }
        int amount = getSource(), capacity = getMaxSource();
        if (amount != sentAmount || capacity != sentCapacity) {
            updateBlock();
        }
    }

    @Override
    public boolean updateBlock() {
        if (level == null) {
            return false;
        }
        sentAmount = getSource();
        sentCapacity = getMaxSource();
        return super.updateBlock();
    }

    @Override
    public void getTooltip(List<Component> tooltip) {
        if (bound == null) {
            tooltip.add(Component.translatable("com.ars_kingdom.kingdom_jar.tooltip.unbound"));
        } else {
            tooltip.add(Component.translatable("com.ars_kingdom.kingdom_jar.tooltip.bound", bound.colonyName(), getSource(), getMaxSource()));
        }
    }

    // ---- components: the binding goes with the item, the source never does ------------------------------------------------

    @Override
    protected void applyImplicitComponents(@NotNull DataComponentInput input) {
        componentsOnly = true;
        try {
            super.applyImplicitComponents(input);
        } finally {
            componentsOnly = false;
        }
        bound = input.get(AKComponents.BOUND_HEART.get());
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.@NotNull Builder components) {
        componentsOnly = true;
        try {
            super.collectImplicitComponents(components);
        } finally {
            componentsOnly = false;
        }
        if (bound != null) {
            components.set(AKComponents.BOUND_HEART.get(), bound);
        }
    }

    @Override
    public void removeComponentsFromTag(@NotNull CompoundTag tag) {
        super.removeComponentsFromTag(tag);
        tag.remove(TAG_BINDING);
    }

    // ---- save and client sync ----------------------------------------------------------------------------------------------

    @Override
    protected void saveAdditional(@NotNull CompoundTag tag, HolderLookup.@NotNull Provider registries) {
        componentsOnly = true;                                       // Ars saves the storage's amount: keep it the jar's own (0)
        try {
            super.saveAdditional(tag, registries);
        } finally {
            componentsOnly = false;
        }
        if (bound != null) {
            BoundHeart.CODEC.encodeStart(NbtOps.INSTANCE, bound).result().ifPresent(t -> tag.put(TAG_BINDING, t));
        }
    }

    @Override
    protected void loadAdditional(@NotNull CompoundTag tag, HolderLookup.@NotNull Provider registries) {
        componentsOnly = true;
        try {
            super.loadAdditional(tag, registries);
        } finally {
            componentsOnly = false;
        }
        bound = tag.contains(TAG_BINDING) ? BoundHeart.CODEC.parse(NbtOps.INSTANCE, tag.get(TAG_BINDING)).result().orElse(null) : null;
        if (tag.contains(TAG_AMOUNT)) {
            clientAmount = tag.getInt(TAG_AMOUNT);
            clientCapacity = tag.getInt(TAG_CAPACITY);
        }
    }

    @Override
    public @NotNull CompoundTag getUpdateTag(HolderLookup.@NotNull Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        tag.putInt(TAG_AMOUNT, getSource());
        tag.putInt(TAG_CAPACITY, getMaxSource());
        return tag;
    }

    /** The colony store (server), the synced values (client); nothing while unbound. Never holds source of its own. */
    private final class JarStorage extends SourceStorage {
        JarStorage() {
            super(0, 0);
        }

        private boolean client() {
            return level != null && level.isClientSide();
        }

        @Override
        public int getSource() {
            if (client()) {
                return clientAmount;
            }
            IColony colony = colony();
            return colony == null ? 0 : ColonySourceStore.amount(colony);
        }

        @Override
        public int getSourceCapacity() {
            if (client()) {
                return clientCapacity;
            }
            IColony colony = colony();
            return colony == null ? 0 : ColonySourceStore.capacity(colony);
        }

        @Override
        public void setSource(int amount) {
            IColony colony = client() ? null : colony();
            if (colony != null) {
                ColonySourceStore.set(colony, Math.max(0, Math.min(amount, ColonySourceStore.amount(colony) + ColonySourceStore.room(colony))));
            }
        }

        @Override
        public int receiveSource(int toReceive, boolean simulate) {
            IColony colony = client() ? null : colony();
            if (colony == null || toReceive <= 0) {
                return 0;
            }
            int accepted = Math.min(ColonySourceStore.room(colony), toReceive);
            return simulate ? accepted : ColonySourceStore.add(colony, accepted);
        }

        @Override
        public int extractSource(int toExtract, boolean simulate) {
            IColony colony = client() ? null : colony();
            if (colony == null || toExtract <= 0) {
                return 0;
            }
            int available = Math.min(ColonySourceStore.amount(colony), toExtract);
            return simulate ? available : ColonySourceStore.takeUpTo(colony, available);
        }

        @Override
        public boolean canReceive() {
            return true;
        }

        @Override
        public boolean canExtract() {
            return true;
        }

        @Override
        public void onContentsChanged() {
            KingdomJarTile.this.updateBlock();
        }
    }
}
