package dev.felnull.mekanismtweaks.bugfix.mixin.module;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.felnull.mekanismtweaks.RequiresMod;
import mekanism.api.Action;
import mekanism.api.energy.IEnergizedItem;
import mekanism.common.util.StorageUtils;
import moremekasuitmodules.common.content.gear.mekanism.mekatool.MekaToolCombatHandler;
import moremekasuitmodules.common.content.gear.mekanism.mekatool.MekaToolSmeltingHandler;
import moremekasuitmodules.common.content.gear.mekanism.mekatool.ModuleAutomaticOreMiningUnit;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** These modules take their energy as a charger would, which the Meka-Tool refuses, so none of them works in survival. */
@RequiresMod("moremekasuitmodules")
@Mixin(value = {MekaToolCombatHandler.class, MekaToolSmeltingHandler.class, ModuleAutomaticOreMiningUnit.class}, remap = false)
class ToolModuleEnergy {

    @WrapOperation(method = "*", at = @At(value = "INVOKE", target = "Lmekanism/api/energy/IEnergizedItem;extract(Lnet/minecraft/item/ItemStack;DZ)D"))
    private static double extractAsTheTool(IEnergizedItem instance, ItemStack stack, double amount, boolean action, Operation<Double> original) {
        return StorageUtils.extractFromContainer(stack, amount, Action.get(action));
    }

}
