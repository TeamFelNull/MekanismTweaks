package dev.felnull.mekanismtweaks.upgrade.mixin.machine.operational;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.upgrade.IProgressData;
import dev.felnull.mekanismtweaks.upgrade.Temp;
import mekanism.common.tile.TileEntityChemicalCrystallizer;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = TileEntityChemicalCrystallizer.class, remap = false)
public abstract class ChemicalCrystallizer implements IProgressData {

    @Shadow public abstract void onUpdate();

    @Inject(method = "onUpdate", at = @At(value = "INVOKE", target = "Lmekanism/common/tile/TileEntityChemicalCrystallizer;operate(Lmekanism/common/recipe/machines/CrystallizerRecipe;)V"))
    private void confirmOperated(CallbackInfo ci) {
        Temp.hasOperated.set(true);
    }

    @Inject(method = "onUpdate", at = @At("TAIL"))
    private void handleExcessOperations(CallbackInfo ci) {
        Temp.injectProgress(this, this::onUpdate);
    }

    @Redirect(method = "onUpdate", at = @At(value = "FIELD", target = "Lmekanism/common/tile/TileEntityChemicalCrystallizer;operatingTicks:I", opcode = Opcodes.PUTFIELD, ordinal = 1))
    private void modifyOperatingTicksLater(TileEntityChemicalCrystallizer instance, int value) {
        Temp.modifyOperatingTicksLater((IProgressData) instance, value);
    }

    @ModifyExpressionValue(method = "onUpdate", at = @At(value = "FIELD", target = "Lmekanism/common/tile/TileEntityChemicalCrystallizer;energyUsage:D", opcode = Opcodes.GETFIELD))
    private double correctEnergyPerTick(double energyUsage) {
        return Temp.correctEnergyPerTick(energyUsage);
    }

    @Shadow public int ticksRequired;

    @Shadow public int operatingTicks;

    @Override
    public int nin$ticksRequired() {
        return Temp.limitTicksRequired(ticksRequired, MekanismTweaks.maxOperationsOther);
    }

    @Override
    public int nin$progress() {
        return operatingTicks;
    }

    @Override
    public void nin$setProgress(int operatingTicks) {
        this.operatingTicks = operatingTicks;
    }

    @Inject(method = "getScaledProgress", at = @At("HEAD"), cancellable = true)
    public void getScaledProgress(CallbackInfoReturnable<Double> cir) {
        cir.setReturnValue(nin$scaledProgress());
    }

}
