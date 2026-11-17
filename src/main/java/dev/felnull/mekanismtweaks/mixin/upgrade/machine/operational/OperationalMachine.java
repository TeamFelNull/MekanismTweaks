package dev.felnull.mekanismtweaks.mixin.upgrade.machine.operational;

import dev.felnull.mekanismtweaks.IProgressData;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.Temp;
import mekanism.common.tile.prefab.TileEntityOperationalMachine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = TileEntityOperationalMachine.class, remap = false)
public class OperationalMachine implements IProgressData {

    @Shadow public int ticksRequired;

    @Shadow public int operatingTicks;

    @Override
    public int reqTime() {
        return Temp.limitReqTime(ticksRequired, MekanismTweaks.maxOperationsOther);
    }

    @Override
    public int progress() {
        return operatingTicks;
    }

    @Override
    public void setProgress(int operatingTicks) {
        this.operatingTicks = operatingTicks;
    }

    @Inject(method = "getScaledProgress", at = @At("HEAD"), cancellable = true)
    public void getScaledProgress(CallbackInfoReturnable<Double> cir) {
        cir.setReturnValue(scaledProgress());
    }

}
