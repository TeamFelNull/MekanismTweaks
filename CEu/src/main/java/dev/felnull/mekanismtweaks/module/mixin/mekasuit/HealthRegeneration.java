package dev.felnull.mekanismtweaks.module.mixin.mekasuit;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import mekanism.api.gear.IModule;
import mekanism.common.content.gear.mekasuit.ModuleHealthRegenerationUnit;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.Mixin;

/** Takes energy by the health restored, as far as there is energy for, rather than the same for any. */
@Mixin(value = ModuleHealthRegenerationUnit.class, remap = false)
class HealthRegeneration {

    @ModifyExpressionValue(method = "tickServer", at = @At(value = "INVOKE", target = "Lmekanism/api/gear/IModule;hasEnoughEnergy(D)Z"))
    private boolean healWithAnyEnergy(boolean enough, @Local(argsOnly = true) IModule<ModuleHealthRegenerationUnit> module) {
        return MekanismTweaks.energyUsageHealthRegeneration == 0 || module.getContainerEnergy() > 0;
    }

    @WrapOperation(method = "tickServer", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/player/EntityPlayer;heal(F)V", remap = true))
    private void payForHealth(EntityPlayer player, float amount, Operation<Void> original, @Local(argsOnly = true) IModule<ModuleHealthRegenerationUnit> module) {
        double usage = player.isCreative() ? 0 : MekanismTweaks.energyUsageHealthRegeneration;
        float before = player.getHealth();
        original.call(player, usage == 0 ? amount : (float) Math.min(amount, module.getContainerEnergy() / usage));
        double restored = player.getHealth() - before;
        if (restored > 0) module.useEnergy(player, restored * usage);
    }

    @WrapOperation(method = "tickServer", at = @At(value = "INVOKE", target = "Lmekanism/api/gear/IModule;useEnergy(Lnet/minecraft/entity/EntityLivingBase;D)D"))
    private double usedByHealth(IModule<?> module, EntityLivingBase wearer, double energy, Operation<Double> original) {
        return 0;
    }

}
