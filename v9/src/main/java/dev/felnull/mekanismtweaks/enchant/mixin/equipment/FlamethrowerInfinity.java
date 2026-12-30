package dev.felnull.mekanismtweaks.enchant.mixin.equipment;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import mekanism.client.ClientTickHandler;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = ClientTickHandler.class, remap = false)
public class FlamethrowerInfinity {

    @ModifyReturnValue(method = "hasFlamethrower", at = @At(value = "RETURN", ordinal = 0))
    private static boolean fireWithoutHydrogen(boolean original, @Local ItemStack currentItem) {
        return original || EnchantmentEffect.hasInfinity(currentItem);
    }

}
