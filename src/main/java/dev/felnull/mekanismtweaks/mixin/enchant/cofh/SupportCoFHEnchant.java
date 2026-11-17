package dev.felnull.mekanismtweaks.mixin.enchant.cofh;

import cofh.core.enchantment.EnchantmentMultishot;
import cofh.core.init.CoreEnchantments;
import cofh.core.item.IEnchantableItem;
import dev.felnull.mekanismtweaks.EnchantmentEffect;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import mekanism.common.item.ItemBlockEnergyCube;
import mekanism.common.item.ItemBlockGasTank;
import mekanism.common.item.ItemBlockMachine;
import mekanism.common.item.ItemElectricBow;
import mekanism.common.item.ItemEnergized;
import mekanism.common.item.ItemFlamethrower;
import mekanism.common.item.ItemFreeRunners;
import mekanism.common.item.ItemGasMask;
import mekanism.common.item.ItemGaugeDropper;
import mekanism.common.item.ItemJetpack;
import mekanism.common.item.ItemScubaTank;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = {ItemEnergized.class, ItemFlamethrower.class, ItemFreeRunners.class, ItemGasMask.class, ItemGaugeDropper.class, ItemJetpack.class, ItemScubaTank.class,
        ItemBlockEnergyCube.class, ItemBlockGasTank.class, ItemBlockMachine.class}, remap = false)
public class SupportCoFHEnchant implements IEnchantableItem {

    @Override
    public boolean canEnchant(ItemStack stack, Enchantment enchantment) {
        Item item = (Item) (Object) this;
        if (enchantment instanceof EnchantmentMultishot && !MekanismTweaks.enableMultishot) return false;
        if (enchantment == CoreEnchantments.insight && (item instanceof ItemElectricBow || item instanceof ItemFlamethrower)) return EnchantmentEffect.supportsEnchanting(stack); // As Thermal's bows.
        return EnchantmentEffect.canApplyEquipmentEnchantment(stack, enchantment);
    }

}
