package dev.felnull.mekanismtweaks.enchant.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import dev.felnull.mekanismtweaks.module.IModularGear;
import dev.felnull.mekanismtweaks.module.ModuleEffect;
import dev.felnull.mekanismtweaks.module.UnitLevels;
import mekanism.api.gear.EnchantmentBasedModule;
import mekanism.api.gear.IModule;
import mekanism.client.render.RenderTickHandler;
import mekanism.common.content.gear.IModuleContainerItem;
import mekanism.common.content.gear.Module;
import mekanism.common.content.gear.ModuleHelper;
import mekanism.common.item.ItemMekaFishingRod;
import mekanism.common.item.ItemMekaTool;
import mekanism.common.item.armor.ItemMekaSuitArmor;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;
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

/** Mekanism's modules set their enchantment's level to their own; on modular gear that is the modules' part of the level. */
@Mixin(value = EnchantmentBasedModule.class, remap = false)
abstract class AdditiveEnchantModule {

    @Shadow public abstract Enchantment getEnchantment();

    @WrapMethod(method = "onAdded")
    private void addModuleLevel(IModule<?> module, boolean first, Operation<Void> original) {
        if (!nin$setModuleLevel(module, module.isEnabled())) original.call(module, first);
    }

    /** The count has changed already, except for the last, which goes with its level. */
    @WrapMethod(method = "onRemoved")
    private void removeModuleLevel(IModule<?> module, boolean last, Operation<Void> original) {
        if (!nin$setModuleLevel(module, !last && module.isEnabled())) original.call(module, last);
    }

    @WrapMethod(method = "onEnabledStateChange")
    private void switchModuleLevel(IModule<?> module, Operation<Void> original) {
        if (!nin$setModuleLevel(module, module.isEnabled())) original.call(module);
    }

    @Unique
    private boolean nin$setModuleLevel(IModule<?> module, boolean works) {
        ItemStack stack = module.getContainer();
        if (!(stack.getItem() instanceof IModularGear)) return false;
        ModuleEffect.setModuleLevel(stack, getEnchantment(), works ? UnitLevels.of(module) : 0);
        return true;
    }

}

/** Mekanism takes an enchantment at a module's count for the module's, which are apart from the gear's own. */
@Mixin(value = ItemMekaSuitArmor.class, remap = false)
class AdditiveEnchantGlint {

    @SideOnly(Side.CLIENT)
    @WrapOperation(method = "hasEffect", at = @At(value = "INVOKE", target = "Lmekanism/common/content/gear/IModuleContainerItem;hasOtherEnchants(Lnet/minecraft/item/ItemStack;)Z", remap = false), remap = true)
    private boolean enchantedBeyondModules(ItemStack stack, Operation<Boolean> original) {
        return stack.getItem() instanceof IModularGear || original.call(stack);
    }

}

/** Mekanism leaves the modules' enchantments out of the tooltip, where modular gear's own are apart from them. */
@Mixin(value = RenderTickHandler.class, remap = false)
class AdditiveEnchantFilter {

    @WrapOperation(method = "filterTooltips", at = @At(value = "INVOKE", target = "Lmekanism/common/content/gear/IModuleContainerItem;filterTooltips(Lnet/minecraft/item/ItemStack;Ljava/util/List;)V"))
    private void keepShownEnchantments(IModuleContainerItem instance, ItemStack stack, List<String> tooltips, Operation<Void> original) {
        if (!(stack.getItem() instanceof IModularGear)) original.call(instance, stack, tooltips);
    }

}

/** The gear whose modules' levels are apart from its own. */
@Mixin(value = {ItemMekaTool.class, ItemMekaSuitArmor.class, ItemMekaFishingRod.class}, remap = false)
abstract class AdditiveEnchantGear implements IModularGear {

    @Override
    public void nin$splitModuleLevels(ItemStack stack) {
        for (Module<? extends EnchantmentBasedModule> module : ModuleHelper.get().loadAll(stack, EnchantmentBasedModule.class)) {
            if (!module.isEnabled()) continue;
            ModuleEffect.takeLevels(stack, module.getCustomInstance().getEnchantment(), UnitLevels.of(module));
            UnitLevels.relevel(module);
        }
    }

}
