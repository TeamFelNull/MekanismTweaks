package dev.felnull.mekanismtweaks.enchant.mixin.equipment;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import dev.felnull.mekanismtweaks.misc.MiningPower;
import mekanism.api.EnumColor;
import mekanism.api.gear.IModule;
import mekanism.common.MekanismLang;
import mekanism.common.MekanismModules;
import mekanism.common.config.MekanismConfig;
import mekanism.common.content.gear.mekatool.ModuleExcavationEscalationUnit;
import mekanism.common.item.ItemMekaTool;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(value = ModuleExcavationEscalationUnit.class, remap = false)
abstract class MekaToolEfficiency {

    @Shadow public abstract float getEfficiency();

    @ModifyArg(method = "addHUDStrings", at = @At(value = "INVOKE", target = "Ljava/util/function/Consumer;accept(Ljava/lang/Object;)V"))
    private Object showEnchantedEfficiency(Object line, @Local(argsOnly = true) IModule<?> module) {
        int base = (int) getEfficiency();
        int multiplier = EnchantmentEffect.disassemblerEfficiencyMultiplier(module.getContainer());
        String speed = EnumColor.INDIGO.toString() + base;
        if (base > 0 && multiplier > 1) {
            speed = EnumColor.PINK.toString() + (base * multiplier) + EnumColor.GREY + "=" + speed + EnumColor.GREY + "x" + EnumColor.PINK + multiplier;
        }
        return MekanismLang.DISASSEMBLER_EFFICIENCY.translateColored(EnumColor.GREY).getFormattedText() + " " + speed;
    }

}

@Mixin(ItemMekaTool.class)
class MekaToolMiningEfficiency {

    @ModifyReturnValue(method = "getDestroySpeed", at = @At(value = "RETURN", ordinal = 1))
    private float partialChargeSpeed(float speed, @Local(argsOnly = true) ItemStack stack,
                                     @Local(name = "energyRequired") double energyRequired, @Local(name = "energyAvailable") double energyAvailable) {
        ItemMekaTool tool = (ItemMekaTool) (Object) this;
        int multiplier = EnchantmentEffect.disassemblerEfficiencyMultiplier(stack);
        IModule<ModuleExcavationEscalationUnit> module = tool.getModule(stack, MekanismModules.EXCAVATION_ESCALATION_UNIT);
        float base = module == null || !module.isEnabled() ? MekanismConfig.current().meka.mekaToolBaseEfficiency.val() : module.getCustomInstance().getEfficiency();
        return (float) MiningPower.availableForCost(base * multiplier, energyRequired, energyAvailable);
    }

    @ModifyReturnValue(method = "getDestroySpeed", at = @At(value = "RETURN", ordinal = 2))
    private float applyEfficiencyMultiplier(float speed, @Local(argsOnly = true) ItemStack stack) {
        return speed * EnchantmentEffect.disassemblerEfficiencyMultiplier(stack);
    }

    @ModifyReturnValue(method = "getDestroyEnergy(Lnet/minecraft/item/ItemStack;Z)D", at = @At("RETURN"), remap = false)
    private double applyEfficiencyToEnergy(double energy, @Local(argsOnly = true) ItemStack stack) {
        return energy * EnchantmentEffect.disassemblerEfficiencyMultiplier(stack);
    }

}
