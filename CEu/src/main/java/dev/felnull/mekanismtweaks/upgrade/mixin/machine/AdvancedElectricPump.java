package dev.felnull.mekanismtweaks.upgrade.mixin.machine;

import com.jerry.mekextras.common.tile.machine.TileEntityAdvancedElectricPump;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.RequiresMod;
import dev.felnull.mekanismtweaks.upgrade.IExcessOperations;
import dev.felnull.mekanismtweaks.upgrade.IProgressData;
import dev.felnull.mekanismtweaks.upgrade.Temp;
import mekanism.common.util.MekanismUtils;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** As ElectricPump, for Extras Legacy copies the pump. */
@RequiresMod("mekanism_extras")
@Mixin(value = TileEntityAdvancedElectricPump.class, remap = false)
public abstract class AdvancedElectricPump implements IExcessOperations.Operator {

    @Shadow public abstract void onUpdateServer();

    @ModifyExpressionValue(method = "onUpdateServer", at = @At(value = "INVOKE", target = "Lcom/jerry/mekextras/common/tile/machine/TileEntityAdvancedElectricPump;suck()Z"))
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
        TileEntityAdvancedElectricPump pump = (TileEntityAdvancedElectricPump) (Object) this;
        return MekanismUtils.canFunction(pump) && !pump.fluidTank.isEmpty() && pump.estimateIncrementAmount() > pump.fluidTank.getNeeded();
    }

    /** Adds no tick to the excess progress, as Mekanism 9 counts no tick when it operates every tick. */
    @WrapWithCondition(method = "onUpdateServer", at = @At(value = "FIELD", target = "Lcom/jerry/mekextras/common/tile/machine/TileEntityAdvancedElectricPump;operatingTicks:I", opcode = Opcodes.PUTFIELD, ordinal = 0))
    private boolean countTickBeforeOperation(TileEntityAdvancedElectricPump instance, int value) {
        return ticksRequired >= 0;
    }

    @Redirect(method = "onUpdateServer", at = @At(value = "FIELD", target = "Lcom/jerry/mekextras/common/tile/machine/TileEntityAdvancedElectricPump;operatingTicks:I", opcode = Opcodes.PUTFIELD, ordinal = 1))
    private void modifyOperatingTicksLater(TileEntityAdvancedElectricPump instance, int value) {
        Temp.modifyOperatingTicksLater((IProgressData) instance, value);
    }

    @ModifyExpressionValue(method = "onUpdateServer", at = @At(value = "FIELD", target = "Lcom/jerry/mekextras/common/tile/machine/TileEntityAdvancedElectricPump;energyPerTick:D", opcode = Opcodes.GETFIELD))
    private double correctEnergyPerTick(double energyPerTick) {
        return Temp.correctEnergyPerTick(energyPerTick);
    }

    /** The amount an operation pumps, which grows linearly to 10 times at 8 SpeedUpgrades, goes on growing beyond them. */
    @WrapOperation(method = "getPumpRatePerTick(Lnet/minecraftforge/fluids/Fluid;)I", at = @At(value = "INVOKE", target = "Ljava/lang/Math;min(II)I"))
    private int extendRate(int a, int b, Operation<Integer> original) {
        return b;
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
