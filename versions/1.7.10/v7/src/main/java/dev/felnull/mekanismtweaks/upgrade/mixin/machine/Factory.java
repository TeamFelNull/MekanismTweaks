package dev.felnull.mekanismtweaks.upgrade.mixin.machine;

import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.upgrade.OutputEjector;
import dev.felnull.mekanismtweaks.upgrade.Temp;
import dev.felnull.mekanismtweaks.upgrade.UseUnconvertedSecondaryFuel;
import mekanism.api.gas.GasTank;
import mekanism.common.IFactory.RecipeType;
import mekanism.common.IUpgradeManagement;
import mekanism.common.tile.TileEntityFactory;
import mekanism.common.util.MekanismUtils;
import net.minecraft.item.ItemStack;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.Slice;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Arrays;

@Mixin(value = TileEntityFactory.class, remap = false)
public abstract class Factory {

    @Unique private int[] nin$resetSink;

    @Redirect(method = "onUpdate", at = @At(value = "INVOKE", target = "Lmekanism/common/tile/TileEntityFactory;operate(II)V"))
    private void accumulateExcessProgress(TileEntityFactory instance, int inputSlot, int outputSlot) {
        instance.operate(inputSlot, outputSlot);
        if (nin$ticksRequired() < 0) {
            int process = inputSlot - getInputSlot(0);
            if (progress[process] < 0 || progress[process] >= 20)
                progress[process] = Math.max(0, progress[process] % 20);
            progress[process] -= Temp.limitTicksRequired(nin$ticksRequired(), MekanismTweaks.maxOperationsFactory);
        }
    }

    @Redirect(method = "onUpdate", at = @At(value = "FIELD", target = "Lmekanism/common/tile/TileEntityFactory;progress:[I", opcode = Opcodes.GETFIELD, ordinal = 0), slice = @Slice(from = @At(value = "INVOKE", target = "Lmekanism/common/tile/TileEntityFactory;operate(II)V"))) // The reset after an operation, not by its place among the others, which CE changed.
    private int[] modifyOperatingTicksLater(TileEntityFactory instance) {
        if (nin$ticksRequired() >= 0)
            return instance.progress;
        if (nin$resetSink == null || nin$resetSink.length != progress.length)
            nin$resetSink = new int[progress.length];
        return nin$resetSink;
    }

    @Inject(method = "onUpdate", at = @At("TAIL"))
    private void handleExcessOperations(CallbackInfo ci) {
        if (nin$ticksRequired() >= 0 || Arrays.stream(progress).allMatch(process -> process < 20))
            return;

        boolean operated;
        do {
            operated = false;
            for (int process = 0; process < progress.length; process++) {
                if (progress[process] < 20)
                    continue;

                int inputSlot = getInputSlot(process);
                int outputSlot = getOutputSlot(process);
                if (canOperate(inputSlot, outputSlot)) {
                    progress[process] -= 20;
                    operate(inputSlot, outputSlot);
                    operated = true;
                }
            }
        } while (operated || OutputEjector.eject(this));
        for (int process = 0; process < progress.length; process++)
            if (progress[process] >= 20)
                progress[process] %= 20;
    }

    @Shadow public int TICKS_REQUIRED;

    @Shadow public int[] progress;

    @Shadow public abstract void operate(int inputSlot, int outputSlot);

    @Shadow public abstract boolean canOperate(int inputSlot, int outputSlot);

    @Shadow public abstract int getInputSlot(int operation);

    @Shadow public abstract int getOutputSlot(int operation);

    @Shadow public int recipeType;

    @Shadow public GasTank gasTank;

    @Shadow public abstract int getSecondaryEnergyPerTick();

    /** Mekanism 7 gets the ticks of an operation from its upgrades each time. */
    @Unique
    private int nin$ticksRequired() {
        return MekanismUtils.getTicks((IUpgradeManagement) this, TICKS_REQUIRED);
    }

    @Inject(method = "onUpdate", at = @At(value = "INVOKE", target = "Lmekanism/common/tile/TileEntityFactory;handleSecondaryFuel()V", shift = At.Shift.AFTER))
    private void fuelFromSlot(CallbackInfo ci) {
        ItemStack[] inventory = ((TileEntityFactory) (Object) this).inventory;
        if (inventory[4] != null) inventory[4] = UseUnconvertedSecondaryFuel.use(inventory[4], gasTank, RecipeType.values()[recipeType].getItemGas(inventory[4]), progress.length * getSecondaryEnergyPerTick()); // Drawn each tick in each process.
    }

    @Inject(method = "getScaledProgress(II)I", at = @At("HEAD"), cancellable = true)
    private void getScaledProgress(int i, int process, CallbackInfoReturnable<Integer> cir) {
        cir.setReturnValue(Math.min(20, nin$ticksRequired() > 0 ? i * progress[process] / nin$ticksRequired() : progress[process]));
    }

}
