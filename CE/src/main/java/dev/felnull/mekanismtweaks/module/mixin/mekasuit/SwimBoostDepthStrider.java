package dev.felnull.mekanismtweaks.module.mixin.mekasuit;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.felnull.mekanismtweaks.RequiresMod;
import dev.felnull.mekanismtweaks.module.ModuleEffect;
import mekanism.mekasuit.common.content.gear.MekaSuitMobilityHelper;
import mekanism.mekasuit.common.item.ItemMekaSuitArmor;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The swim speed takes the place of the module's Depth Strider, which is left to enchanting. */
@RequiresMod("mekanismmekasuit")
@Mixin(value = MekaSuitMobilityHelper.class, remap = false)
class SwimBoostDepthStrider {

    @WrapOperation(method = "synchronizeMovementEnchantments", at = @At(value = "INVOKE", target = "Lmekanism/mekasuit/common/content/gear/MekaSuitMobilityHelper;synchronizeEnchantment(Lnet/minecraft/item/ItemStack;Lnet/minecraft/enchantment/Enchantment;I)V", ordinal = 0))
    private static void dropDepthStrider(ItemStack pants, Enchantment enchantment, int level, Operation<Void> original) {
        if (pants.getItem() instanceof ItemMekaSuitArmor) ModuleEffect.setModuleLevel(pants, enchantment, 0);
    }

}
