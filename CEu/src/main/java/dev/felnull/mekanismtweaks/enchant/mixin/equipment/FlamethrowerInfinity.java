package dev.felnull.mekanismtweaks.enchant.mixin.equipment;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import mekanism.common.CommonPlayerTickHandler;
import mekanism.common.item.ItemFlamethrower;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = CommonPlayerTickHandler.class, remap = false)
public class FlamethrowerInfinity {

    @ModifyReturnValue(method = "hasFlamethrowerGas", at = @At("RETURN"))
    private static boolean fireWithoutHydrogen(boolean original, ItemStack currentItem) {
        return original || currentItem.getItem() instanceof ItemFlamethrower && EnchantmentEffect.hasInfinity(currentItem);
    }

}
