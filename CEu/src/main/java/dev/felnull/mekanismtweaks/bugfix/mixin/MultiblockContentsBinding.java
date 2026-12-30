package dev.felnull.mekanismtweaks.bugfix.mixin;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.felnull.mekanismtweaks.bugfix.MultiblockContents;
import mekanism.api.Coord4D;
import mekanism.common.multiblock.MultiblockCache;
import mekanism.common.multiblock.MultiblockManager;
import mekanism.common.multiblock.SynchronizedData;
import mekanism.common.multiblock.UpdateProtocol;
import mekanism.common.multiblock.persistence.ManagedCacheStore;
import mekanism.common.multiblock.persistence.MultiblockPersistenceSession;
import mekanism.common.tile.multiblock.TileEntityMultiblock;
import net.minecraft.tileentity.TileEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.io.IOException;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Casings left with the reference of contents that have gone on to another structure, as the rest of one that was split, never form in CEu.
 * They are as good as new. Contents are known by the lowest of their casings instead of all, so that rebuilding in another size finds them, too.
 */
@Mixin(value = UpdateProtocol.class, remap = false)
public abstract class MultiblockContentsBinding<T extends SynchronizedData<T>> {

    @Shadow public T structureFound;
    @Shadow public TileEntityMultiblock<T> pointer;

    @Shadow protected abstract MultiblockManager<T> getManager();

    @Inject(method = "formFoundStructure", at = @At("HEAD"))
    private void forgetPassedOn(T previousStructure, String previousInventoryId, Set<Coord4D> previousLocations, CallbackInfo ci) {
        try {
            MultiblockPersistenceSession session = getManager().persistence(pointer.getWorld());
            if (session == null) return;
            long[] lowest = {Long.MAX_VALUE};
            for (Coord4D location : structureFound.locations) if (nin$casing(location) != null) lowest[0] = Math.min(lowest[0], location.getPos().toLong());
            lowest = bindLowest(lowest);
            for (Coord4D location : structureFound.locations) {
                TileEntityMultiblock<T> casing = nin$casing(location);
                if (casing != null && casing.cachedID != null && casing.cacheFormat >= 0 && (nin$isElsewhere(casing) || nin$isPassedOn(session, casing, lowest))) MultiblockContents.forget(casing);
            }
        } catch (IOException | IllegalArgumentException ignored) { // Which CEu comes to itself, and tells.
        }
    }

    /** As one that takes the corner of what it was split off keeps the reference. */
    @Unique
    private boolean nin$isElsewhere(TileEntityMultiblock<T> casing) {
        T bound = getManager().boundStructure(pointer.getWorld(), casing.cachedID);
        return bound != null && bound != casing.structure && !bound.destroyed;
    }

    @Unique
    private static boolean nin$isPassedOn(MultiblockPersistenceSession session, TileEntityMultiblock<?> casing, long[] lowest) throws IOException {
        UUID id = UUID.fromString(casing.cachedID);
        ManagedCacheStore.SourceKey source = casing.cacheFormat == 1 ? ManagedCacheStore.SourceKey.managed(id) : ManagedCacheStore.SourceKey.legacy(id);
        if (session.reserved(source) || (source.legacy ? session.legacyStatus(id) != MultiblockPersistenceSession.LegacyStatus.CONSUMED : session.entry(id) != null)) return false;
        return session.resolve(source, lowest) == null;
    }

    @Unique
    @SuppressWarnings("unchecked")
    private TileEntityMultiblock<T> nin$casing(Coord4D location) {
        TileEntity tile = location.getTileEntity(pointer.getWorld());
        return tile instanceof TileEntityMultiblock && ((TileEntityMultiblock<?>) tile).getManager() == getManager() ? (TileEntityMultiblock<T>) tile : null;
    }

    /** The corner, though it may be another's wall. */
    @ModifyExpressionValue(method = "formFoundStructure", at = @At(value = "INVOKE", target = "Ljava/util/stream/LongStream;toArray()[J"))
    private long[] bindLowest(long[] positions) {
        if (structureFound.minLocation != null && nin$casing(structureFound.minLocation) != null) return new long[]{structureFound.minLocation.getPos().toLong()};
        return positions.length == 0 ? positions : new long[]{positions[0]};
    }

    /** What a new structure does not hold stays where it is. */
    @ModifyExpressionValue(method = "formFoundStructure", at = @At(value = "INVOKE", target = "Lmekanism/common/multiblock/persistence/MultiblockPersistenceSession;findByBinding([J)Lmekanism/common/multiblock/persistence/ManagedCacheStore$Entry;"))
    private ManagedCacheStore.Entry takeWhatFits(ManagedCacheStore.Entry retained) throws IOException {
        if (retained == null) return null;
        MultiblockCache<T> cache = getManager().managedCache(pointer.getWorld(), retained.id.toString(), pointer);
        try {
            cache.validateCapacity(structureFound);
        } catch (IOException e) {
            return null;
        }
        return retained;
    }

}

/** Of the stores of all sizes, those written with every casing, too. */
@Mixin(value = ManagedCacheStore.Entry.class, remap = false)
class MultiblockContentsPosition {

    @Definition(id = "positions", field = "Lmekanism/common/multiblock/persistence/ManagedCacheStore$Entry;positions:[J")
    @Expression("this.positions = @(?)")
    @ModifyExpressionValue(method = "<init>", at = @At("MIXINEXTRAS:EXPRESSION"))
    private long[] keepLowest(long[] positions) {
        long lowest = positions[0];
        for (long position : positions) lowest = Math.min(lowest, position);
        return new long[]{lowest};
    }

}

/** The last of several at one position, as one that did not fit may have stayed there. */
@Mixin(value = ManagedCacheStore.View.class, remap = false)
class MultiblockContentsFinder {

    @Shadow @Final public Map<UUID, ManagedCacheStore.Entry> entries;

    @WrapMethod(method = "findByBinding")
    private ManagedCacheStore.Entry findLast(long[] positions, Operation<ManagedCacheStore.Entry> original) {
        ManagedCacheStore.Entry found = null;
        for (ManagedCacheStore.Entry entry : entries.values()) if (entry.matchesBinding(positions)) found = entry;
        return found;
    }

}
