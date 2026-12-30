package dev.felnull.mekanismtweaks.enchant.mixin.equipment;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EntityPlayer.class)
public class AtomicDisassemblerEfficiency {

    /** Efficiency multiplies the Atomic Disassembler's and the Meka-Tool's own efficiency instead. */
    @ModifyExpressionValue(method = "getBreakSpeed(Lnet/minecraft/block/Block;ZIIII)F", at = @At(value = "INVOKE", target = "Lnet/minecraft/enchantment/EnchantmentHelper;getEfficiencyModifier(Lnet/minecraft/entity/EntityLivingBase;)I", remap = true), remap = false)
    private int skipAddedEfficiency(int original) {
        ItemStack held = ((EntityPlayer) (Object) this).getCurrentEquippedItem();
        return MekanismTweaks.enableEfficiencyAtomicDisassembler && held != null && EnchantmentEffect.takesDisassemblerEnchant(held.getItem()) ? 0 : original;
    }

}
