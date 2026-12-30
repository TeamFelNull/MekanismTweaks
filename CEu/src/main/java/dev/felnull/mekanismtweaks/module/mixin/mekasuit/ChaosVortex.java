package dev.felnull.mekanismtweaks.module.mixin.mekasuit;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.RequiresMod;
import mekanism.api.gear.IModule;
import mekanism.api.gear.ModuleData;
import mekanism.common.content.gear.IModuleContainerItem;
import moremekasuitmodules.common.content.gear.integration.draconicevolution.ModuleChaosVortexStabilizationUnit;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

/** Each implosion stopped takes the energy of absorbing its damage, or goes on without it. */
@RequiresMod("draconicevolution")
@Mixin(value = ModuleChaosVortexStabilizationUnit.class, remap = false)
class ChaosVortexEnergy {

    @ModifyExpressionValue(method = "removedVortex", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;getEntitiesWithinAABB(Ljava/lang/Class;Lnet/minecraft/util/math/AxisAlignedBB;)Ljava/util/List;", remap = true))
    private List<Entity> leaveOutUnpowered(List<Entity> implosions, @Local(argsOnly = true) IModule<ModuleChaosVortexStabilizationUnit> module, @Local(argsOnly = true) EntityPlayer player) {
        double usage = MekanismTweaks.energyUsageChaosVortex;
        return usage == 0 || player.isCreative() ? implosions : implosions.subList(0, (int) Math.min(implosions.size(), module.getContainerEnergy() / usage));
    }

    @WrapOperation(method = "removedVortex", at = @At(value = "INVOKE", target = "Lmekanism/common/content/gear/IModuleContainerItem;removeModule(Lnet/minecraft/item/ItemStack;Lmekanism/api/gear/ModuleData;)V"))
    private void payForImplosion(IModuleContainerItem item, ItemStack stack, ModuleData<?> type, Operation<Void> original, @Local(argsOnly = true) IModule<ModuleChaosVortexStabilizationUnit> module, @Local(argsOnly = true) EntityPlayer player) {
        module.useEnergy(player, MekanismTweaks.energyUsageChaosVortex);
        original.call(item, stack, type);
    }

}

/** It does nothing but at an implosion, and is of no use turned on after it. */
@RequiresMod("moremekasuitmodules")
@Mixin(value = ModuleData.class, remap = false)
class ChaosVortexSwitch {

    @ModifyReturnValue(method = "isDisabledByDefault", at = @At("RETURN"))
    private boolean startEnabled(boolean original) {
        return original && !((ModuleData<?>) (Object) this).getName().equals("chaos_vortex_stabilization_unit");
    }

}
