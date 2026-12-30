package dev.felnull.mekanismtweaks.enchant.mixin.equipment;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import mekanism.client.ClientTickHandler;
import mekanism.common.item.ItemFlamethrower;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = ClientTickHandler.class, remap = false)
public class FlamethrowerInfinity {

    @ModifyReturnValue(method = "hasFlamethrower", at = @At("RETURN"))
    private static boolean fireWithoutHydrogen(boolean original, EntityPlayer player) {
        ItemStack currentItem = player.getCurrentEquippedItem();
        return original || currentItem != null && currentItem.getItem() instanceof ItemFlamethrower && EnchantmentEffect.hasInfinity(currentItem);
    }

}
