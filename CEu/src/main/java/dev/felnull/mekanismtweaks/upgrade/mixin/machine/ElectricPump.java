package dev.felnull.mekanismtweaks.upgrade.mixin.machine;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.upgrade.IExcessOperations;
import dev.felnull.mekanismtweaks.upgrade.IProgressData;
import dev.felnull.mekanismtweaks.upgrade.Temp;
import mekanism.common.tile.machine.TileEntityElectricPump;
import mekanism.common.util.MekanismUtils;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = TileEntityElectricPump.class, remap = false)
public abstract class ElectricPump implements IExcessOperations.Operator {

    @Shadow public abstract void onUpdateServer();

    @ModifyExpressionValue(method = "onUpdateServer", at = @At(value = "INVOKE", target = "Lmekanism/common/tile/machine/TileEntityElectricPump;suck()Z"))
    private boolean confirmOperated(boolean operated) {
        Temp.hasOperated.set(operated);
        return operated;
    }

    @Inject(method = "onUpdateServer", at = @At(value = "TAIL"))
    public void handleExcessOperations(CallbackInfo ci) {
        IExcessOperations.Laps.operate(this);
    }

    @Override
    public void nin$operate() {
        onUpdateServer();
    }

    @Override
    public boolean nin$outputFull() {
        TileEntityElectricPump pump = (TileEntityElectricPump) (Object) this;
        return MekanismUtils.canFunction(pump) && !pump.fluidTank.isEmpty() && pump.estimateIncrementAmount() > pump.fluidTank.getNeeded();
    }

    /** Adds no tick to the excess progress, as Mekanism 9 counts no tick when it operates every tick. */
    @WrapWithCondition(method = "onUpdateServer", at = @At(value = "FIELD", target = "Lmekanism/common/tile/machine/TileEntityElectricPump;operatingTicks:I", opcode = Opcodes.PUTFIELD, ordinal = 0))
    private boolean countTickBeforeOperation(TileEntityElectricPump instance, int value) {
        return ticksRequired >= 0;
    }

    @Redirect(method = "onUpdateServer", at = @At(value = "FIELD", target = "Lmekanism/common/tile/machine/TileEntityElectricPump;operatingTicks:I", opcode = Opcodes.PUTFIELD, ordinal = 1))
    private void modifyOperatingTicksLater(TileEntityElectricPump instance, int value) {
        Temp.modifyOperatingTicksLater((IProgressData) instance, value);
    }

    @ModifyExpressionValue(method = "onUpdateServer", at = @At(value = "FIELD", target = "Lmekanism/common/tile/machine/TileEntityElectricPump;energyPerTick:D", opcode = Opcodes.GETFIELD))
    private double correctEnergyPerTick(double energyPerTick) {
        return Temp.correctEnergyPerTick(energyPerTick);
    }

    @Shadow public int ticksRequired;

    @Shadow public int operatingTicks;

    @Override
    public int nin$ticksRequired() {
        return Temp.limitTicksRequired(ticksRequired, MekanismTweaks.maxOperationsPump);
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
