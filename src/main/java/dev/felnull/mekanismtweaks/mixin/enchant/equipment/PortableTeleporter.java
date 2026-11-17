package dev.felnull.mekanismtweaks.mixin.enchant.equipment;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import dev.felnull.mekanismtweaks.EnchantmentEffect;
import mekanism.common.item.ItemPortableTeleporter;
import mekanism.common.network.PacketPortableTeleporter;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = PacketPortableTeleporter.class, remap = false)
public class PortableTeleporter {

    @WrapWithCondition(method = "lambda$onMessage$0", at = @At(value = "INVOKE", target = "Lmekanism/common/item/ItemPortableTeleporter;setEnergy(Lnet/minecraft/item/ItemStack;D)V"))
    private boolean saveEnergy(ItemPortableTeleporter instance, ItemStack itemStack, double amount) {
        return !EnchantmentEffect.negateDamage(itemStack);
    }

}
