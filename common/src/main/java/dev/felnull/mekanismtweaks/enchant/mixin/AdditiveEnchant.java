package dev.felnull.mekanismtweaks.enchant.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import dev.felnull.mekanismtweaks.module.ModuleEffect;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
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
