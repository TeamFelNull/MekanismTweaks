package dev.felnull.mekanismtweaks.upgrade.mixin.machine;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.upgrade.IProgressData;
import dev.felnull.mekanismtweaks.upgrade.Temp;
import mekanism.common.IUpgradeManagement;
import mekanism.common.tile.TileEntityChemicalDissolutionChamber;
import mekanism.common.util.MekanismUtils;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.Slice;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = TileEntityChemicalDissolutionChamber.class, remap = false)
public abstract class ChemicalDissolutionChamber implements IProgressData {

    @Shadow public abstract void onUpdate();

    @Inject(method = "onUpdate", at = @At("TAIL"))
    public void handleExcessOperations(CallbackInfo ci) {
        Temp.injectProgress(this, this::onUpdate);
    }

    @Inject(method = "onUpdate", at = @At(value = "INVOKE", target = "Lmekanism/common/recipe/RecipeHandler;getItemToGasOutput(Lnet/minecraft/item/ItemStack;ZLjava/util/HashMap;)Lmekanism/api/gas/GasStack;"))
    private void confirmOperated(CallbackInfo ci) {
        Temp.hasOperated.set(true);
    }

    @Redirect(method = "onUpdate", at = @At(value = "FIELD", target = "Lmekanism/common/tile/TileEntityChemicalDissolutionChamber;operatingTicks:I", opcode = Opcodes.PUTFIELD, ordinal = 1))
    private void modifyOperatingTicksLater(TileEntityChemicalDissolutionChamber instance, int value) {
        Temp.modifyOperatingTicksLater((IProgressData) instance, value);
    }

    @ModifyExpressionValue(method = "onUpdate", at = @At(value = "INVOKE", target = "Lmekanism/common/util/MekanismUtils;getEnergyPerTick(Lmekanism/common/IUpgradeManagement;D)D"))
    private double correctEnergyPerTick(double energyUsage) {
        return Temp.correctEnergyPerTick(energyUsage);
    }

    // Mekanism 7 draws a fixed INJECT_USAGE while progressing and when operating.
    @ModifyArg(method = "onUpdate", at = @At(value = "INVOKE", target = "Lmekanism/api/gas/GasTank;draw(IZ)Lmekanism/api/gas/GasStack;"), slice = @Slice(from = @At(value = "INVOKE", target = "Lmekanism/common/util/MekanismUtils;getTicks(Lmekanism/common/IUpgradeManagement;I)I"), to = @At(value = "FIELD", target = "Lmekanism/common/tile/TileEntityChemicalDissolutionChamber;operatingTicks:I", opcode = Opcodes.PUTFIELD, ordinal = 1)), index = 0)
    private int correctGasPerTick(int amount) {
        return Temp.isInjecting.get() ? 0 : amount;
    }

    @Shadow public int TICKS_REQUIRED;

    @Shadow public int operatingTicks;

    @Override
    public int nin$ticksRequired() {
        return Temp.limitTicksRequired(MekanismUtils.getTicks((IUpgradeManagement) this, TICKS_REQUIRED), MekanismTweaks.maxOperationsOther);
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
