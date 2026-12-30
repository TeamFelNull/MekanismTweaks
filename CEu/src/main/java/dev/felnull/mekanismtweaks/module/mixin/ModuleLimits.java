package dev.felnull.mekanismtweaks.module.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.ref.LocalIntRef;
import com.llamalad7.mixinextras.sugar.Share;
import dev.felnull.mekanismtweaks.module.ModuleStackLimits;
import mekanism.api.Action;
import mekanism.api.gear.config.ModuleEnumData;
import mekanism.api.gear.IModule;
import mekanism.api.gear.ModuleData;
import mekanism.common.content.gear.IModuleContainerItem;
import mekanism.common.content.gear.ModuleHelper;
import mekanism.common.inventory.slot.InputInventorySlot;
import mekanism.common.item.ItemModule;
import mekanism.common.tile.TileEntityModificationStation;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = ModuleData.class, remap = false)
class ModuleDataStackLimit {

    @ModifyReturnValue(method = "getMaxStackSize", at = @At("RETURN"))
    private int configuredMaximum(int original) {
        return ModuleStackLimits.maximum(((ModuleData<?>) (Object) this).getName(), original);
    }

}

@Mixin(value = ModuleEnumData.class, remap = false)
class ModuleModeLimit {

    @ModifyVariable(method = "<init>(Ljava/lang/Enum;I)V", at = @At("HEAD"), argsOnly = true)
    private static int availableModes(int selectableCount, @Local(argsOnly = true) Enum<?> def) {
        int modes = def.getDeclaringClass().getEnumConstants().length;
        return selectableCount < 0 ? modes : Math.min(selectableCount, modes);
    }

}

/** Module items stack as any item does, however many of them can be installed. */
@Mixin(ItemModule.class)
class ModuleItemStacks {

    @ModifyExpressionValue(method = "getItemStackLimit", remap = false, at = @At(value = "INVOKE", target = "Lmekanism/api/gear/ModuleData;getMaxStackSize()I"))
    private int stackAsItems(int maximum) {
        return Integer.MAX_VALUE;
    }

}

/** The Modification Station installs as many of the stack as fit. */
@Mixin(value = TileEntityModificationStation.class, remap = false)
class ModuleStackInstall {

    @WrapOperation(method = "onUpdateServer", at = @At(value = "INVOKE", target = "Lmekanism/common/content/gear/IModuleContainerItem;addModule(Lnet/minecraft/item/ItemStack;Lmekanism/api/gear/ModuleData;)V"))
    private void installAll(IModuleContainerItem instance, ItemStack stack, ModuleData<?> type, Operation<Void> original, @Local(ordinal = 0) ItemStack moduleStack, @Share("units") LocalIntRef units) {
        IModule<?> module = ModuleHelper.get().load(stack, type);
        units.set(Math.min(moduleStack.getCount(), type.getMaxStackSize() - (module == null ? 0 : module.getInstalledCount())));
        for (int i = 0; i < units.get(); i++) original.call(instance, stack, type);
    }

    @WrapOperation(method = "onUpdateServer", at = @At(value = "INVOKE", target = "Lmekanism/common/inventory/slot/InputInventorySlot;shrinkStack(ILmekanism/api/Action;)I"))
    private int takeInstalled(InputInventorySlot instance, int amount, Action action, Operation<Integer> original, @Share("units") LocalIntRef units) {
        return original.call(instance, units.get(), action);
    }

}
