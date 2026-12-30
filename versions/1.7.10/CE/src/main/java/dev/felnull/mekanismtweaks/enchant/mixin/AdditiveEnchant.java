package dev.felnull.mekanismtweaks.enchant.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.felnull.mekanismtweaks.RequiresMod;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import dev.felnull.mekanismtweaks.module.IModularGear;
import dev.felnull.mekanismtweaks.module.ModuleEffect;
import mekanism.mekasuit.api.gear.ModuleData;
import mekanism.mekasuit.api.gear.ModuleTarget;
import mekanism.mekasuit.common.content.gear.MekaSuitMobilityHelper;
import mekanism.mekasuit.common.content.gear.MekaSuitModules;
import mekanism.mekasuit.common.content.gear.MekaToolModuleHelper;
import mekanism.mekasuit.common.integration.EtFuturumFrostWalkerCompat;
import mekanism.mekasuit.common.item.ItemMekaSuitArmor;
import mekanism.mekasuit.common.item.ItemMekaTool;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;

/** Modular gear's own enchantments and its modules' levels add up as they are read, or the higher works without AllowAdditiveEnchantModularGear. */
@Mixin(EnchantmentHelper.class)
class AdditiveEnchant {

    @ModifyReturnValue(method = "getEnchantmentLevel", at = @At("RETURN"))
    private static int addModules(int level, int enchID, ItemStack stack) {
        int modules = ModuleEffect.moduleLevel(stack, enchID);
        return modules > 0 && EnchantmentEffect.isModularGear(stack.getItem()) ? level + modules : Math.max(level, modules);
    }

    @Inject(method = "setEnchantments", at = @At("TAIL"))
    private static void keepModules(Map<Integer, Integer> enchMap, ItemStack stack, CallbackInfo ci) {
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
    @Inject(method = {"readFromNBT", "setTagCompound"}, at = @At("TAIL"))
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
        if (stack != null && stack.getItem() instanceof IModularGear) {
            ModuleEffect.setModuleLevel(stack, Enchantment.silkTouch, MekaToolModuleHelper.hasSilkTouch(stack) ? 1 : 0);
            ModuleEffect.setModuleLevel(stack, Enchantment.fortune, MekaToolModuleHelper.getFortuneLevel(stack));
            return;
        }
        original.call(stack);
    }

}

/** As AdditiveEnchantHarvest, for the MekaSuit's Frost Walker, which Et Futurum Requiem adds. */
@RequiresMod("mekanismmekasuit")
@Mixin(value = EtFuturumFrostWalkerCompat.class, remap = false)
class AdditiveEnchantMovement {

    @Shadow private static Enchantment frostWalker;

    @WrapMethod(method = "synchronize")
    private static void setModuleLevel(ItemStack boots, ModuleData module, Operation<Void> original) {
        if (frostWalker == null || !(boots.getItem() instanceof IModularGear)) {
            original.call(boots, module);
            return;
        }
        ModuleEffect.setModuleLevel(boots, frostWalker, module != null && module.isEnabled() ? module.getInstalledCount() : 0);
    }

}

/** The gear whose modules' levels are apart from its own. */
@RequiresMod("mekanismmekasuit")
@Mixin(value = ItemMekaTool.class, remap = false)
abstract class AdditiveEnchantTool implements IModularGear {

    @Override
    public void nin$splitModuleLevels(ItemStack stack) {
        ModuleEffect.takeLevels(stack, Enchantment.silkTouch, MekaToolModuleHelper.hasSilkTouch(stack) ? 1 : 0);
        ModuleEffect.takeLevels(stack, Enchantment.fortune, MekaToolModuleHelper.getFortuneLevel(stack));
        MekaToolModuleHelper.synchronizeHarvestEnchantments(stack);
    }

}

@RequiresMod("mekanismmekasuit")
@Mixin(value = ItemMekaSuitArmor.class, remap = false)
abstract class AdditiveEnchantArmor implements IModularGear {

    @Override
    public void nin$splitModuleLevels(ItemStack stack) {
        NBTTagCompound grant = stack.getTagCompound().getCompoundTag("MekaSuitFrostWalker"); // Where Mekanism CE keeps what was on the boots before its own.
        if (!EtFuturumFrostWalkerCompat.isAvailable() || grant.hasNoTags()) return;
        ModuleEffect.takeLevels(stack, Enchantment.enchantmentsList[grant.getShort("id")], grant.getShort("lvl") - grant.getShort("original"));
        stack.getTagCompound().removeTag("MekaSuitFrostWalker");
        EtFuturumFrostWalkerCompat.synchronize(stack, MekaSuitMobilityHelper.getEnabled(stack, ModuleTarget.BOOTS, MekaSuitModules.FROST_WALKER_UNIT));
    }

}
