package dev.felnull.mekanismtweaks.upgrade.mixin.machine;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.RequiresMod;
import dev.felnull.mekanismtweaks.upgrade.IExcessOperations;
import dev.felnull.mekanismtweaks.upgrade.IProgressData;
import dev.felnull.mekanismtweaks.upgrade.Temp;
import mekanism.common.util.MekanismUtils;
import mekceumoremachine.common.tile.machine.TileEntityTierElectricPump;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** As ElectricPump, for MoreMachine copies the pump, which counts ticks as Mekanism 9. */
@RequiresMod("mekceumoremachine")
@Mixin(value = TileEntityTierElectricPump.class, remap = false)
public abstract class TierElectricPump implements IExcessOperations.Operator {

    @Shadow public abstract void onUpdateServer();

    @ModifyExpressionValue(method = "onUpdateServer", at = @At(value = "INVOKE", target = "Lmekceumoremachine/common/tile/machine/TileEntityTierElectricPump;suck()Z"))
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
        TileEntityTierElectricPump pump = (TileEntityTierElectricPump) (Object) this;
        return MekanismUtils.canFunction(pump) && !pump.fluidTank.isEmpty() && pump.estimateIncrementAmount() > pump.fluidTank.getNeeded();
    }

    @Redirect(method = "onUpdateServer", at = @At(value = "FIELD", target = "Lmekceumoremachine/common/tile/machine/TileEntityTierElectricPump;operatingTicks:I", opcode = Opcodes.PUTFIELD, ordinal = 1))
    private void modifyOperatingTicksLater(TileEntityTierElectricPump instance, int value) {
        Temp.modifyOperatingTicksLater((IProgressData) instance, value);
    }

    @ModifyExpressionValue(method = "onUpdateServer", at = @At(value = "FIELD", target = "Lmekceumoremachine/common/tile/machine/TileEntityTierElectricPump;energyPerTick:D", opcode = Opcodes.GETFIELD))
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
