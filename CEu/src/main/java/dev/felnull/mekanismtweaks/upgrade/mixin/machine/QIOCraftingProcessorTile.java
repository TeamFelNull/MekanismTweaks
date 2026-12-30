package dev.felnull.mekanismtweaks.upgrade.mixin.machine;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = mekanism.qioprocessing.common.processor.QIOCraftingProcessorTile.class, remap = false)
public abstract class QIOCraftingProcessorTile {

    /** Takes over 64 upgrades, which QIO Processing refuses, as MaxSpeed and MaxEnergy allow them. */
    @WrapMethod(method = "boundedUpgrade")
    private static int takeOver64(int value, int limit, Operation<Integer> original) {
        return Math.min(Math.max(0, value), limit);
    }

}
