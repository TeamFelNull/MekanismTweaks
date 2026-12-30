package dev.felnull.mekanismtweaks.bugfix.mixin.module;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.module.InactiveUnits;
import mekanism.api.gear.ModuleData;
import mekanism.common.content.gear.IModuleContainerItem;
import mekanism.common.content.gear.Module;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Units past the limit do nothing but stay, for when the limit is raised again. */
@Mixin(value = Module.class, remap = false)
abstract class ModuleInstalledCount implements InactiveUnits {

    @Shadow private int installed;
    @Shadow public abstract ModuleData<?> getData();
    @Unique private int nin$inactiveUnits;

    @ModifyExpressionValue(method = "read", at = @At(value = "INVOKE", target = "Lnet/minecraft/nbt/NBTTagCompound;getInteger(Ljava/lang/String;)I", remap = true))
    private int usableInstalledCount(int count) {
        int usable = Math.max(1, Math.min(count, getData().getMaxStackSize()));
        nin$inactiveUnits = count > usable ? count - usable : 0;
        return usable;
    }

    @ModifyArg(method = "save", at = @At(value = "INVOKE", target = "Lnet/minecraft/nbt/NBTTagCompound;setInteger(Ljava/lang/String;I)V", remap = true), index = 1)
    private int preserveInactiveUnits(int count) {
        return count + nin$inactiveUnits;
    }

    /** Those that do nothing are taken out first. */
    @ModifyVariable(method = "setInstalledCount", at = @At("HEAD"), argsOnly = true)
    private int takeInactiveUnits(int count) {
        int taken = Math.max(0, Math.min(installed - count, nin$inactiveUnits));
        nin$inactiveUnits -= taken;
        return count + taken;
    }

    @Override
    public int nin$getInactiveUnits() {
        return nin$inactiveUnits;
    }

}

@Mixin(value = IModuleContainerItem.class, remap = false)
interface ModuleLastUnit {

    /** The module goes with its last unit, not with the last that works. */
    @ModifyExpressionValue(method = "removeModule", at = @At(value = "INVOKE", target = "Lmekanism/common/content/gear/Module;getInstalledCount()I", ordinal = 0))
    static int countInactiveUnits(int count, @Local Module<?> module) {
        return count + ((InactiveUnits) (Object) module).nin$getInactiveUnits();
    }

}
