package dev.felnull.mekanismtweaks.upgrade.mixin.machine.operational;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.upgrade.IProgressData;
import dev.felnull.mekanismtweaks.upgrade.Temp;
import dev.felnull.mekanismtweaks.upgrade.UseUnconvertedSecondaryFuel;
import mekanism.api.infuse.InfusionInput;
import mekanism.api.infuse.InfusionOutput;
import mekanism.common.IUpgradeManagement;
import mekanism.common.recipe.RecipeHandler;
import mekanism.common.tile.TileEntityMetallurgicInfuser;
import mekanism.common.util.MekanismUtils;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = TileEntityMetallurgicInfuser.class, remap = false)
public abstract class MetallurgicInfuser implements IProgressData {

    @Shadow public abstract void onUpdate();

    @Inject(method = "onUpdate", at = @At(value = "INVOKE", target = "Lmekanism/common/tile/TileEntityMetallurgicInfuser;operate()V"))
    private void confirmOperated(CallbackInfo ci) {
        Temp.hasOperated.set(true);
    }

    @Inject(method = "onUpdate", at = @At(value = "TAIL"))
    public void handleExcessOperations(CallbackInfo ci) {
        Temp.injectProgress(this, this::onUpdate);
    }

    @Redirect(method = "onUpdate", at = @At(value = "FIELD", target = "Lmekanism/common/tile/TileEntityMetallurgicInfuser;operatingTicks:I", opcode = Opcodes.PUTFIELD, ordinal = 1))
    private void modifyOperatingTicksLater(TileEntityMetallurgicInfuser instance, int value) {
        Temp.modifyOperatingTicksLater((IProgressData) instance, value);
    }

    @ModifyExpressionValue(method = "onUpdate", at = @At(value = "INVOKE", target = "Lmekanism/common/util/MekanismUtils;getEnergyPerTick(Lmekanism/common/IUpgradeManagement;D)D"))
    private double correctEnergyPerTick(double energyPerTick) {
        return Temp.correctEnergyPerTick(energyPerTick);
    }

    @WrapMethod(method = "canOperate")
    private boolean infuseFromSlot(Operation<Boolean> original) {
        TileEntityMetallurgicInfuser infuser = (TileEntityMetallurgicInfuser) (Object) this;
        InfusionOutput output = infuser.inventory[2] == null ? null : RecipeHandler.getMetallurgicInfuserOutput(InfusionInput.getInfusion(infuser.type, infuser.infuseStored, infuser.inventory[2]), false);
        if (output != null) infuser.inventory[1] = UseUnconvertedSecondaryFuel.use(infuser.inventory[1], infuser, output, output.getInfuseRequired());
        return original.call();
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
