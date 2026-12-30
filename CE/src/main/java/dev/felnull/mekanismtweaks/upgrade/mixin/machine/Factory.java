package dev.felnull.mekanismtweaks.upgrade.mixin.machine;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.upgrade.OutputEjector;
import dev.felnull.mekanismtweaks.upgrade.Temp;
import dev.felnull.mekanismtweaks.upgrade.UseUnconvertedSecondaryFuel;
import mekanism.api.gas.GasStack;
import mekanism.api.gas.GasTank;
import mekanism.common.InfuseStorage;
import mekanism.common.base.IFactory.RecipeType;
import mekanism.common.tile.TileEntityFactory;
import net.minecraft.item.ItemStack;
import net.minecraft.util.NonNullList;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Final;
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
        if (ticksRequired < 0) {
            int process = inputSlot - getInputSlot(0);
            if (progress[process] < 0 || progress[process] >= 20)
                progress[process] = Math.max(0, progress[process] % 20);
            progress[process] -= Temp.limitTicksRequired(ticksRequired, MekanismTweaks.maxOperationsFactory);
        }
    }

    @Redirect(method = "onUpdate", at = @At(value = "FIELD", target = "Lmekanism/common/tile/TileEntityFactory;progress:[I", opcode = Opcodes.GETFIELD, ordinal = 0), slice = @Slice(from = @At(value = "INVOKE", target = "Lmekanism/common/tile/TileEntityFactory;operate(II)V"))) // The reset after an operation, not by its place among the others, which CE changed.
    private int[] modifyOperatingTicksLater(TileEntityFactory instance) {
        if (ticksRequired >= 0)
            return instance.progress;
        if (nin$resetSink == null || nin$resetSink.length != progress.length)
            nin$resetSink = new int[progress.length];
        return nin$resetSink;
    }

    @Inject(method = "onUpdate", at = @At("TAIL"))
    private void handleExcessOperations(CallbackInfo ci) {
        if (ticksRequired >= 0 || Arrays.stream(progress).allMatch(process -> process < 20))
            return;

        int secondaryEnergy = secondaryEnergyThisTick;
        secondaryEnergyThisTick = 0;
        try {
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
        } finally {
            secondaryEnergyThisTick = secondaryEnergy;
        }
    }

    @Shadow public int ticksRequired;

    @Shadow private int secondaryEnergyThisTick;

    @Shadow public int[] progress;

    @Shadow public abstract void operate(int inputSlot, int outputSlot);

    @Shadow public abstract boolean canOperate(int inputSlot, int outputSlot);

    @Shadow public abstract int getInputSlot(int operation);

    @Shadow public abstract int getOutputSlot(int operation);

    @Shadow private RecipeType recipeType;

    @Shadow @Final public InfuseStorage infuseStored;

    @Shadow @Final public GasTank gasTank;

    @Shadow public abstract GasStack getItemGas(ItemStack itemStack);

    @Inject(method = "onUpdate", at = @At(value = "FIELD", target = "Lmekanism/common/tile/TileEntityFactory;secondaryEnergyThisTick:I", opcode = Opcodes.PUTFIELD, shift = At.Shift.AFTER))
    private void fuelFromSlot(CallbackInfo ci) {
        TileEntityFactory factory = (TileEntityFactory) (Object) this;
        ItemStack fuel = factory.inventory.get(4);
        factory.inventory.set(4, UseUnconvertedSecondaryFuel.use(fuel, gasTank, getItemGas(fuel), 2 * progress.length * secondaryEnergyThisTick)); // Drawn each tick, and once more by the recipe on finishing, in each process.
    }

    @WrapMethod(method = "canOperate(II)Z")
    private boolean infuseFromSlot(int inputSlot, int outputSlot, Operation<Boolean> original) {
        NonNullList<ItemStack> inventory = ((TileEntityFactory) (Object) this).inventory;
        inventory.set(4, UseUnconvertedSecondaryFuel.use(inventory.get(4), recipeType, infuseStored, inventory.get(inputSlot)));
        return original.call(inputSlot, outputSlot);
    }

    @Inject(method = "getScaledProgress(II)I", at = @At("HEAD"), cancellable = true)
    private void getScaledProgress(int i, int process, CallbackInfoReturnable<Integer> cir) {
        cir.setReturnValue(Math.min(20, ticksRequired > 0 ? i * progress[process] / ticksRequired : progress[process]));
    }

}
