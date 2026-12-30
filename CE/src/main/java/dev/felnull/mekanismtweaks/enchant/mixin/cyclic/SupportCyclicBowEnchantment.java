package dev.felnull.mekanismtweaks.enchant.mixin.cyclic;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.lothrazar.cyclicmagic.enchant.EnchantMultishot;
import com.lothrazar.cyclicmagic.enchant.EnchantQuickdraw;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Via the anvil, where these take only ItemBow, what the enchanting table gives them by their type. */
@Mixin({EnchantMultishot.class, EnchantQuickdraw.class})
public class SupportCyclicBowEnchantment {

    @ModifyReturnValue(method = "canApply", at = @At("RETURN"))
    private boolean appliesToEquipment(boolean original, ItemStack stack) {
        return EnchantmentEffect.canApplyPrimaryOrTreasure(original, stack, (Enchantment) (Object) this);
    }

}
