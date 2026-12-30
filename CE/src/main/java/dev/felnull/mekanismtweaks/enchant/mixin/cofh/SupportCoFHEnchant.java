package dev.felnull.mekanismtweaks.enchant.mixin.cofh;

import cofh.core.enchantment.EnchantmentHolding;
import cofh.core.enchantment.EnchantmentMultishot;
import cofh.core.init.CoreEnchantments;
import cofh.core.item.IEnchantableItem;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import mekanism.common.item.*;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = {ItemEnergized.class, ItemFlamethrower.class, ItemFreeRunners.class, ItemGasMask.class, ItemGaugeDropper.class, ItemJetpack.class, ItemScubaTank.class,
        ItemBlockEnergyCube.class, ItemBlockGasTank.class, ItemBlockMachine.class, ItemBlockBasic.class}, remap = false)
public class SupportCoFHEnchant implements IEnchantableItem {

    @Override
    public boolean canEnchant(ItemStack stack, Enchantment enchantment) {
        Item item = (Item) (Object) this;
        if (enchantment instanceof EnchantmentMultishot && !MekanismTweaks.enableMultishot) return false;
        if (enchantment == CoreEnchantments.insight && (item instanceof ItemElectricBow || item instanceof ItemFlamethrower)) return EnchantmentEffect.supportsEnchanting(stack); // As Thermal's bows.
        return EnchantmentEffect.canApplyPrimaryOrTreasure(false, stack, enchantment);
    }

}

/** CoFH's own predicate is shared by the anvil and the enchanting table. */
@Mixin(EnchantmentHolding.class)
abstract class SupportCoFHHolding {

    @ModifyReturnValue(method = "canApply", at = @At("RETURN"))
    private boolean canHoldEquipment(boolean original, ItemStack stack) {
        return EnchantmentEffect.supportsEnchanting(stack) ? EnchantmentHolding.enable && EnchantmentEffect.canHold(stack) : original;
    }

}
