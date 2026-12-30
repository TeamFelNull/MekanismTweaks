package dev.felnull.mekanismtweaks.enchant.mixin.equipment;

import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import mekanism.common.item.ItemFlamethrower;
import mekanism.common.item.ItemJetpack;
import mekanism.common.item.ItemScubaTank;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = {ItemFlamethrower.class, ItemJetpack.class, ItemScubaTank.class}, remap = false)
public class GasEquipment {

    @Inject(method = "useGas(Lnet/minecraft/item/ItemStack;)V", at = @At("HEAD"), cancellable = true)
    private void saveGas(ItemStack stack, CallbackInfo ci) {
        if (EnchantmentEffect.hasInfinity(stack) || EnchantmentEffect.negateDamage(stack)) ci.cancel();
    }

}
