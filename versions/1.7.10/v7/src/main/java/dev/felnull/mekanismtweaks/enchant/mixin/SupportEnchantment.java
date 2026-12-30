package dev.felnull.mekanismtweaks.enchant.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Enchantment.class)
public class SupportEnchantment {

    @ModifyReturnValue(method = "canApply", at = @At("RETURN"))
    private boolean canApplyToEquipment(boolean original, ItemStack stack) {
        return EnchantmentEffect.canApply(original, stack, (Enchantment) (Object) this);
    }

}
