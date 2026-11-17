package dev.felnull.mekanismtweaks.mixin.upgrade.machine;

import dev.felnull.mekanismtweaks.IProgressData;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.Temp;
import mekanism.common.tile.TileEntityElectricPump;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = TileEntityElectricPump.class, remap = false)
public abstract class ElectricPump implements IProgressData {

    @Shadow
    public abstract void onUpdate();

    @Inject(method = "onUpdate", at = @At(value = "TAIL"))
    public void handleExcessOperations(CallbackInfo ci) {
        Temp.hasOperated.set(suckedLastOperation);
        Temp.injectProgress(this, this::onUpdate);
    }

    @Redirect(method = "onUpdate", at = @At(value = "FIELD", target = "Lmekanism/common/tile/TileEntityElectricPump;operatingTicks:I", opcode = Opcodes.PUTFIELD, ordinal = 1))
    private void modifyOperatingTicksLater(TileEntityElectricPump instance, int value) {
        Temp.modifyOperatingTicksLater((IProgressData) instance, value);
    }

    @Redirect(method = "onUpdate", at = @At(value = "FIELD", target = "Lmekanism/common/tile/TileEntityElectricPump;energyPerTick:D", opcode = Opcodes.GETFIELD))
    private double correctEnergyPerTick(TileEntityElectricPump instance) {
        return Temp.isInjecting.get() ? 0 : instance.energyPerTick;
    }

    @Shadow public int ticksRequired;

    @Shadow public int operatingTicks;

    @Shadow public boolean suckedLastOperation;

    @Override
    public int reqTime() {
        return Temp.limitReqTime(ticksRequired, MekanismTweaks.maxOperationsPump);
    }

    @Override
    public int progress() {
        return operatingTicks;
    }

    @Override
    public void setProgress(int operatingTicks) {
        this.operatingTicks = operatingTicks;
    }

}
