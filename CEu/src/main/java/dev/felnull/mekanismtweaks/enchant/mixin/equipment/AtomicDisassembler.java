package dev.felnull.mekanismtweaks.enchant.mixin.equipment;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import dev.felnull.mekanismtweaks.misc.MiningPower;
import mekanism.api.EnumColor;
import mekanism.common.item.ItemAtomicDisassembler;
import mekanism.common.item.ItemAtomicDisassembler.DisassemblerMode;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.EnumCreatureAttribute;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentString;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import java.util.function.Supplier;

@Mixin(value = ItemAtomicDisassembler.class, remap = false)
public abstract class AtomicDisassembler {

    @ModifyReturnValue(method = "getDestroySpeed", at = @At(value = "RETURN", ordinal = 1), remap = true)
    private float partialChargeSpeed(float speed, @Local(argsOnly = true) ItemStack stack,
                                     @Local(name = "energyRequired") double energyRequired, @Local(name = "energyAvailable") double energyAvailable) {
        ItemAtomicDisassembler tool = (ItemAtomicDisassembler) (Object) this;
        int configured = EnchantmentEffect.disassemblerEfficiency(stack, tool.getMode(stack).getEfficiency());
        return (float) MiningPower.availableForCost(configured, energyRequired, energyAvailable);
    }

    @ModifyReturnValue(method = "getDestroySpeed", at = @At(value = "RETURN", ordinal = 2), remap = true)
    private float enchantedSpeed(float speed, @Local(argsOnly = true) ItemStack stack) {
        return EnchantmentEffect.disassemblerEfficiency(stack, (int) speed);
    }

    @ModifyExpressionValue(method = "getDestroyEnergy(Lnet/minecraft/item/ItemStack;)D", at = @At(value = "INVOKE", target = "Lmekanism/common/item/ItemAtomicDisassembler$DisassemblerMode;getEfficiency()I"))
    private int enchantedEnergy(int efficiency, @Local(argsOnly = true) ItemStack itemStack) {
        return EnchantmentEffect.disassemblerEfficiency(itemStack, efficiency);
    }

    @ModifyArg(method = "changeMode", at = @At(value = "INVOKE", target = "Lmekanism/common/item/interfaces/IModeItem$DisplayChange;sendMessage(Lnet/minecraft/entity/player/EntityPlayer;Ljava/util/function/Supplier;)V"))
    private Supplier<ITextComponent> showEnchantedEfficiency(Supplier<ITextComponent> message, @Local(argsOnly = true) ItemStack stack, @Local(ordinal = 1) DisassemblerMode newMode) {
        return () -> {
            ITextComponent originalMessage = message.get();
            String msg = originalMessage.getUnformattedComponentText();
            int efficiency = newMode.getEfficiency();
            String formula = EnchantmentEffect.disassemblerEfficiencyFormula(stack, efficiency);
            String original = EnumColor.AQUA + " (" + efficiency + ")";
            if (formula == null || !msg.endsWith(original)) return originalMessage;
            return new TextComponentString(msg.substring(0, msg.length() - original.length()) + " " + formula);
        };
    }

    @SideOnly(Side.CLIENT)
    @ModifyArg(method = "addInformation", at = @At(value = "INVOKE", target = "Ljava/util/List;add(Ljava/lang/Object;)Z", ordinal = 1, remap = false), remap = true)
    private Object showEnchantedEfficiencyInTooltip(Object e, @Local(argsOnly = true) ItemStack stack, @Local DisassemblerMode mode) {
        return nin$efficiencyLine(e, stack, mode);
    }

    @ModifyArg(method = "addHUDStrings", at = @At(value = "INVOKE", target = "Ljava/util/List;add(Ljava/lang/Object;)Z", ordinal = 1))
    private Object showEnchantedEfficiencyInHud(Object e, @Local(argsOnly = true) ItemStack stack, @Local DisassemblerMode mode) {
        return nin$efficiencyLine(e, stack, mode);
    }

    @Unique
    private static Object nin$efficiencyLine(Object e, ItemStack stack, DisassemblerMode mode) {
        int efficiency = mode.getEfficiency();
        String formula = EnchantmentEffect.disassemblerEfficiencyFormula(stack, efficiency);
        String line = (String) e;
        String original = EnumColor.INDIGO.toString() + efficiency;
        if (formula == null || !line.endsWith(original)) return e;
        return line.substring(0, line.length() - original.length()) + formula;
    }

}

/** CEu's hit is the attack damage alone, the Meka-Tool's too. Attacks, tooltips and other mods all ask here what the enchantments add to it. */
@Mixin(EnchantmentHelper.class)
class AtomicDisassemblerMelee {

    @ModifyReturnValue(method = "getModifierForCreature", at = @At("RETURN"))
    private static float enchantedDamage(float modifier, ItemStack stack, EnumCreatureAttribute creatureAttribute) {
        return EnchantmentEffect.toolMeleeBonus(stack, creatureAttribute, modifier);
    }

}
