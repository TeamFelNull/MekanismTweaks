package dev.felnull.mekanismtweaks.misc.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.misc.DigitalMinerBlockSet;
import dev.felnull.mekanismtweaks.misc.MiningSections;
import mekanism.api.Coord4D;
import mekanism.common.content.miner.ThreadMinerSearch;
import mekanism.common.tile.TileEntityDigitalMiner;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.BitSet;

@Mixin(value = ThreadMinerSearch.class, remap = false)
abstract class DigitalMinerSearch extends Thread {

    @Shadow public TileEntityDigitalMiner tileEntity;
    @Unique private MiningSections nin$sections;
    @Unique private int nin$startX, nin$startY, nin$startZ, nin$diameter, nin$runEnd;

    @Override
    public synchronized void start() {
        if (getState() == State.NEW) {
            Coord4D start = tileEntity.getStartingCoord();
            nin$startX = start.xCoord;
            nin$startY = start.yCoord;
            nin$startZ = start.zCoord;
            nin$diameter = tileEntity.getDiameter();
            if ((long) nin$diameter * nin$diameter <= tileEntity.getTotalSize())
                nin$sections = MiningSections.capture(tileEntity.getWorldObj(), nin$startX, nin$startZ, nin$diameter);
        }
        super.start();
    }

    /** Advances the original loop index before its bounds check and coordinate decoding. */
    @ModifyVariable(method = "run", at = @At(value = "LOAD", ordinal = 0), ordinal = 2)
    private int skipEmptySections(int index, @Local Coord4D coord, @Local(ordinal = 0) int diameter, @Local(ordinal = 1) int size) {
        if (nin$sections == null || index >= size || index < nin$runEnd) return index;
        if (index == 0 && (coord.xCoord != nin$startX || coord.yCoord != nin$startY || coord.zCoord != nin$startZ || diameter != nin$diameter)) {
            nin$sections = null;
            return index;
        }
        if (tileEntity.isInvalid()) return index;
        int next = nin$sections.nextIndex(index, coord.yCoord, size);
        if (next < size) {
            int inRow = next % diameter;
            nin$runEnd = next + Math.min(diameter - inRow, 16 - ((coord.xCoord + inRow) & 15));
        }
        return next;
    }

    @Inject(method = "run", at = @At("RETURN"))
    private void releaseSections(CallbackInfo ci) {
        nin$sections = null;
    }

}

@Mixin(value = ThreadMinerSearch.class, remap = false)
class DigitalMinerBlockCounts {

    @Redirect(method = "set", at = @At(value = "NEW", target = "()Ljava/util/BitSet;"))
    private BitSet countedCandidates() {
        return new DigitalMinerBlockSet();
    }

}
