package dev.felnull.mekanismtweaks.upgrade.mixin.machine;


import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.upgrade.IProgressData;
import dev.felnull.mekanismtweaks.upgrade.Temp;
import mekanism.common.tile.machine.TileEntityFluidicPlenisher;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = TileEntityFluidicPlenisher.class, remap = false)
public abstract class FluidicPlenisher implements IProgressData {

    @Shadow public abstract void onUpdateServer();

    @Inject(method = "onUpdateServer", at = @At(value = "INVOKE", target = "Lmekanism/common/tile/machine/TileEntityFluidicPlenisher;doPlenish()V"))
    private void confirmOperated(CallbackInfo ci) {
        Temp.hasOperated.set(true);
    }

    @Inject(method = "onUpdateServer", at = @At(value = "TAIL"))
    public void handleExcessOperations(CallbackInfo ci) {
        Temp.injectProgress(this, this::onUpdateServer);
    }

    /** Adds no tick to the excess progress, as Mekanism 9 counts no tick when it operates every tick. */
    @WrapWithCondition(method = "onUpdateServer", at = @At(value = "FIELD", target = "Lmekanism/common/tile/machine/TileEntityFluidicPlenisher;operatingTicks:I", opcode = Opcodes.PUTFIELD, ordinal = 0))
    private boolean countTickBeforeOperation(TileEntityFluidicPlenisher instance, int value) {
        return ticksRequired >= 0;
    }

    @Redirect(method = "onUpdateServer", at = @At(value = "FIELD", target = "Lmekanism/common/tile/machine/TileEntityFluidicPlenisher;operatingTicks:I", opcode = Opcodes.PUTFIELD, ordinal = 1))
    private void modifyOperatingTicksLater(TileEntityFluidicPlenisher instance, int value) {
        Temp.modifyOperatingTicksLater((IProgressData) instance, value);
    }

    @ModifyExpressionValue(method = "onUpdateServer", at = @At(value = "FIELD", target = "Lmekanism/common/tile/machine/TileEntityFluidicPlenisher;energyPerTick:D", opcode = Opcodes.GETFIELD))
    private double correctEnergyPerTick(double energyPerTick) {
        return Temp.correctEnergyPerTick(energyPerTick);
    }

    @Shadow public int ticksRequired;

    @Shadow public int operatingTicks;

    @Override
    public int nin$ticksRequired() {
        return Temp.limitTicksRequired(ticksRequired, MekanismTweaks.maxOperationsPlenisher);
    }

    @Override
    public int nin$progress() {
        return operatingTicks;
    }

    @Override
    public void nin$setProgress(int operatingTicks) {
        this.operatingTicks = operatingTicks;
    }

}
