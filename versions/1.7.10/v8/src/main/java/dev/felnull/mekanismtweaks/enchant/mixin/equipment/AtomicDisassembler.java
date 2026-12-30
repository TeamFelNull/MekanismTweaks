package dev.felnull.mekanismtweaks.enchant.mixin.equipment;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import dev.felnull.mekanismtweaks.misc.AtomicDisassemblerContinuousMining;
import dev.felnull.mekanismtweaks.misc.MiningPower;
import mekanism.api.EnumColor;
import mekanism.common.item.ItemAtomicDisassembler;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(value = ItemAtomicDisassembler.class, remap = false)
public abstract class AtomicDisassembler {

    @Shadow public abstract int getEfficiency(ItemStack itemStack);

    @ModifyExpressionValue(method = "getDigSpeed", at = @At(value = "INVOKE", target = "Lmekanism/common/item/ItemAtomicDisassembler;getEfficiency(Lnet/minecraft/item/ItemStack;)I"))
    private int enchantedSpeed(int efficiency, @Local(argsOnly = true) ItemStack itemstack) {
        ItemAtomicDisassembler tool = (ItemAtomicDisassembler) (Object) this;
        return (int) MiningPower.available(EnchantmentEffect.disassemblerEfficiency(itemstack, efficiency),
                AtomicDisassemblerContinuousMining.energyPerEfficiency(tool), tool.getEnergy(itemstack));
    }

    @ModifyExpressionValue(method = "onBlockDestroyed", at = @At(value = "INVOKE", target = "Lmekanism/common/item/ItemAtomicDisassembler;getEfficiency(Lnet/minecraft/item/ItemStack;)I", remap = false), remap = true)
    private int enchantedEnergy(int efficiency, @Local(argsOnly = true) ItemStack itemstack) {
        return EnchantmentEffect.disassemblerEfficiency(itemstack, efficiency);
    }

    @ModifyExpressionValue(method = "onBlockStartBreak", at = @At(value = "INVOKE", target = "Lmekanism/common/item/ItemAtomicDisassembler;getEfficiency(Lnet/minecraft/item/ItemStack;)I"))
    private int enchantedVeinEnergy(int efficiency, @Local(argsOnly = true) ItemStack itemstack) {
        return EnchantmentEffect.disassemblerEfficiency(itemstack, efficiency);
    }

    @ModifyArg(method = "onItemRightClick", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/ChatComponentText;<init>(Ljava/lang/String;)V"), remap = true)
    private String showEnchantedEfficiency(String msg, @Local(argsOnly = true) ItemStack itemstack) {
        int efficiency = getEfficiency(itemstack);
        String formula = EnchantmentEffect.disassemblerEfficiencyFormula(itemstack, efficiency);
        String original = EnumColor.AQUA + " (" + efficiency + ")";
        if (formula == null || !msg.endsWith(original)) return msg;
        return msg.substring(0, msg.length() - original.length()) + EnumColor.AQUA + " (" + formula + EnumColor.AQUA + ")";
    }

    @SideOnly(Side.CLIENT)
    @ModifyArg(method = "addInformation", at = @At(value = "INVOKE", target = "Ljava/util/List;add(Ljava/lang/Object;)Z", ordinal = 1, remap = false), remap = true)
    private Object showEnchantedEfficiencyInTooltip(Object e, @Local(argsOnly = true) ItemStack itemstack) {
        int efficiency = getEfficiency(itemstack);
        String formula = EnchantmentEffect.disassemblerEfficiencyFormula(itemstack, efficiency);
        String line = (String) e;
        String original = EnumColor.INDIGO.toString() + efficiency;
        if (formula == null || !line.endsWith(original)) return e;
        return line.substring(0, line.length() - original.length()) + formula;
    }

}
