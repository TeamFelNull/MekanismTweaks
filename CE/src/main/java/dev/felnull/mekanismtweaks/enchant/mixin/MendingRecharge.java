package dev.felnull.mekanismtweaks.enchant.mixin;

import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import net.minecraft.entity.item.EntityXPOrb;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(EntityXPOrb.class)
public class MendingRecharge {

    @Shadow public int xpValue;

    /** Mekanism's equipment is never damaged, so recharge it instead of repairing. */
    @ModifyVariable(method = "onCollideWithPlayer", at = @At("STORE"))
    private ItemStack rechargeEquipment(ItemStack itemstack) {
        if (EnchantmentEffect.canRecharge(itemstack)) xpValue -= (int) EnchantmentEffect.recharge(itemstack, xpValue); // Rounded down as vanilla, so a last partial XP is free.
        return itemstack;
    }

}
