package dev.felnull.mekanismtweaks.enchant.mixin.equipment;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import mekanism.common.content.gear.mekatool.ModuleFarmingUnit;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.Mixin;

/** Tilling a block already uses energy, besides its durability. */
@Mixin(value = ModuleFarmingUnit.class, remap = false)
public class TillingCost {

    @WrapWithCondition(method = "setBlock", at = @At(value = "INVOKE", target = "Lnet/minecraft/item/ItemStack;damageItem(ILnet/minecraft/entity/EntityLivingBase;)V", remap = true))
    private boolean wearsByTilling(ItemStack instance, int amount, EntityLivingBase entityIn) {
        return !EnchantmentEffect.paysDurability(instance);
    }

}
