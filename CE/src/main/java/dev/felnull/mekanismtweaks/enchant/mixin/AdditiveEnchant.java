package dev.felnull.mekanismtweaks.enchant.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.felnull.mekanismtweaks.RequiresMod;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import dev.felnull.mekanismtweaks.module.IModularGear;
import dev.felnull.mekanismtweaks.module.ModuleEffect;
import mekanism.mekasuit.common.content.gear.MekaSuitMobilityHelper;
import mekanism.mekasuit.common.content.gear.MekaToolModuleHelper;
import mekanism.mekasuit.common.item.ItemMekaSuitArmor;
import mekanism.mekasuit.common.item.ItemMekaTool;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.init.Enchantments;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;

/** Modular gear's own enchantments and its modules' levels add up as they are read, or the higher works without AllowAdditiveEnchantModularGear. */
@Mixin(EnchantmentHelper.class)
class AdditiveEnchant {

    @ModifyReturnValue(method = "getEnchantmentLevel", at = @At("RETURN"))
    private static int addModules(int level, Enchantment enchID, ItemStack stack) {
        int modules = ModuleEffect.moduleLevel(stack, enchID);
        return modules > 0 && EnchantmentEffect.isModularGear(stack.getItem()) ? level + modules : Math.max(level, modules);
    }

    @Inject(method = "setEnchantments", at = @At("TAIL"))
    private static void keepModules(Map<Enchantment, Integer> enchMap, ItemStack stack, CallbackInfo ci) {
        ModuleEffect.keepModuleLevels(stack);
    }

}

@Mixin(ItemStack.class)
class AdditiveEnchantAdded {

    @Inject(method = "addEnchantment", at = @At("TAIL"))
    private void keepModules(CallbackInfo ci) {
        ModuleEffect.keepModuleLevels((ItemStack) (Object) this);
    }

    /** Every stack kept in the world, or sent, comes this way with its tag. */
    @Inject(method = {"<init>(Lnet/minecraft/nbt/NBTTagCompound;)V", "setTagCompound"}, at = @At("TAIL"))
    private void splitModules(CallbackInfo ci) {
        ModuleEffect.splitModuleLevels((ItemStack) (Object) this);
    }

}

/** Mekanism CE sets the Meka-Tool's Silk Touch and Fortune to its modules'; on modular gear that is the modules' part of the levels. */
@RequiresMod("mekanismmekasuit")
@Mixin(value = MekaToolModuleHelper.class, remap = false)
class AdditiveEnchantHarvest {

    @WrapMethod(method = "synchronizeHarvestEnchantments")
    private static void setModuleLevels(ItemStack stack, Operation<Void> original) {
        if (stack != null && !stack.isEmpty() && stack.getItem() instanceof IModularGear) {
            ModuleEffect.setModuleLevel(stack, Enchantments.SILK_TOUCH, MekaToolModuleHelper.hasSilkTouch(stack) ? 1 : 0);
            ModuleEffect.setModuleLevel(stack, Enchantments.FORTUNE, MekaToolModuleHelper.getFortuneLevel(stack));
            return;
        }
        original.call(stack);
    }

}

/** As AdditiveEnchantHarvest, for the MekaSuit's enchantments. */
@RequiresMod("mekanismmekasuit")
@Mixin(value = MekaSuitMobilityHelper.class, remap = false)
class AdditiveEnchantMovement {

    @WrapMethod(method = "synchronizeEnchantment")
    private static void setModuleLevel(ItemStack stack, Enchantment enchantment, int level, Operation<Void> original) {
        if (stack != null && !stack.isEmpty() && stack.getItem() instanceof IModularGear) {
            ModuleEffect.setModuleLevel(stack, enchantment, level);
            return;
        }
        original.call(stack, enchantment, level);
    }

}

/** The gear whose modules' levels are apart from its own. */
@RequiresMod("mekanismmekasuit")
@Mixin(value = ItemMekaTool.class, remap = false)
abstract class AdditiveEnchantTool implements IModularGear {

    @Override
    public void nin$splitModuleLevels(ItemStack stack) {
        ModuleEffect.takeLevels(stack, Enchantments.SILK_TOUCH, MekaToolModuleHelper.hasSilkTouch(stack) ? 1 : 0);
        ModuleEffect.takeLevels(stack, Enchantments.FORTUNE, MekaToolModuleHelper.getFortuneLevel(stack));
        MekaToolModuleHelper.synchronizeHarvestEnchantments(stack);
    }

}

@RequiresMod("mekanismmekasuit")
@Mixin(value = ItemMekaSuitArmor.class, remap = false)
abstract class AdditiveEnchantArmor implements IModularGear {

    @Override
    public void nin$splitModuleLevels(ItemStack stack) {
        EntityEquipmentSlot slot = ((ItemArmor) (Object) this).armorType;
        ItemStack pants = slot == EntityEquipmentSlot.LEGS ? stack : ItemStack.EMPTY, boots = slot == EntityEquipmentSlot.FEET ? stack : ItemStack.EMPTY;
        ModuleEffect.takeLevels(pants, Enchantments.DEPTH_STRIDER, Math.min(3, MekaSuitMobilityHelper.getHydrostaticLevel(pants)));
        ModuleEffect.takeLevels(boots, Enchantments.FROST_WALKER, MekaSuitMobilityHelper.getFrostWalkerLevel(boots));
        MekaSuitMobilityHelper.synchronizeMovementEnchantments(pants, boots);
    }

}
