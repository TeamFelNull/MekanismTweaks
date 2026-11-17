package dev.felnull.mekanismtweaks.mixin.enchant;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.felnull.mekanismtweaks.EnchantmentEffect;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Enchantment.class)
public class SupportAnvilEnchant {

    @ModifyReturnValue(method = "canApply", at = @At("RETURN"))
    private boolean canApplyToEquipment(boolean original, ItemStack stack) {
        return original || EnchantmentEffect.canApplyEquipmentEnchantment(stack, (Enchantment) (Object) this);
    }

}
