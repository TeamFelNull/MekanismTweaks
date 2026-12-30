package dev.felnull.mekanismtweaks.enchant.mixin.cofh;

import cofh.core.proxy.EventHandler;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.Mixin;

/** Electric Bow already uses energy for a shot, besides the durability CoFH Core takes from any bow. */
@Mixin(value = EventHandler.class, remap = false)
public class BowCost {

    @WrapWithCondition(method = "handleArrowLooseEvent", at = @At(value = "INVOKE", target = "Lnet/minecraft/item/ItemStack;damageItem(ILnet/minecraft/entity/EntityLivingBase;)V", remap = true))
    private boolean wearsByShot(ItemStack instance, int amount, EntityLivingBase entityIn) {
        return !EnchantmentEffect.paysDurability(instance);
    }

}
