package dev.felnull.mekanismtweaks.enchant.mixin.equipment;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import dev.felnull.mekanismtweaks.misc.MiningPower;
import mekanism.api.EnumColor;
import mekanism.api.energy.IEnergizedItem;
import mekanism.common.config.MekanismConfig;
import mekanism.common.item.ItemAtomicDisassembler.Mode;
import mekanism.common.item.ItemAtomicDisassembler;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumHand;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(value = ItemAtomicDisassembler.class, remap = false)
public abstract class AtomicDisassembler {

    @ModifyExpressionValue(method = "getDestroySpeed", at = @At(value = "INVOKE", target = "Lmekanism/common/item/ItemAtomicDisassembler$Mode;getEfficiency()I", remap = false), remap = true)
    private int enchantedSpeed(int efficiency, @Local(argsOnly = true) ItemStack itemstack) {
        double rate = MekanismConfig.current().general.disassemblerEnergyUsage.val();
        double stored = ((IEnergizedItem) this).getEnergy(itemstack);
        return (int) MiningPower.available(EnchantmentEffect.disassemblerEfficiency(itemstack, efficiency), rate, stored);
    }

    @ModifyExpressionValue(method = "getDestroyEnergy", at = @At(value = "INVOKE", target = "Lmekanism/common/item/ItemAtomicDisassembler$Mode;getEfficiency()I"))
    private int enchantedEnergy(int efficiency, @Local(argsOnly = true) ItemStack itemStack) {
        return EnchantmentEffect.disassemblerEfficiency(itemStack, efficiency);
    }

    @ModifyArg(method = "onItemRightClick", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/text/TextComponentString;<init>(Ljava/lang/String;)V"), remap = true)
    private String showEnchantedEfficiency(String msg, @Local(argsOnly = true) EntityPlayer entityplayer, @Local(argsOnly = true) EnumHand hand, @Local Mode mode) {
        ItemStack stack = entityplayer.getHeldItem(hand);
        int efficiency = mode.getEfficiency();
        String formula = EnchantmentEffect.disassemblerEfficiencyFormula(stack, efficiency);
        String original = EnumColor.AQUA + " (" + efficiency + ")";
        if (formula == null || !msg.endsWith(original)) return msg;
        return msg.substring(0, msg.length() - original.length()) + EnumColor.AQUA + " (" + formula + EnumColor.AQUA + ")";
    }

    @SideOnly(Side.CLIENT)
    @ModifyArg(method = "addInformation", at = @At(value = "INVOKE", target = "Ljava/util/List;add(Ljava/lang/Object;)Z", ordinal = 1, remap = false), remap = true)
    private Object showEnchantedEfficiencyInTooltip(Object e, @Local(argsOnly = true) ItemStack itemstack, @Local Mode mode) {
        int efficiency = mode.getEfficiency();
        String formula = EnchantmentEffect.disassemblerEfficiencyFormula(itemstack, efficiency);
        String line = (String) e;
        String original = EnumColor.INDIGO.toString() + efficiency;
        if (formula == null || !line.endsWith(original)) return e;
        return line.substring(0, line.length() - original.length()) + formula;
    }

}
