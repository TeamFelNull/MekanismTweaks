package dev.felnull.mekanismtweaks.enchant.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import net.minecraft.enchantment.EnumEnchantmentType;
import net.minecraft.item.Item;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = {"net.minecraft.enchantment.EnumEnchantmentType$7", "net.minecraft.enchantment.EnumEnchantmentType$8", "net.minecraft.enchantment.EnumEnchantmentType$11"}) // WEAPON, DIGGER and BOW, each its own class.
public class SupportEnchantmentType {

    @ModifyReturnValue(method = "canEnchantItem", at = @At("RETURN"))
    private boolean typeIncludesEquipment(boolean original, Item itemIn) {
        return original || EnchantmentEffect.typeIncludes((EnumEnchantmentType) (Object) this, itemIn);
    }

}
