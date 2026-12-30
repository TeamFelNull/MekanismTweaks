package dev.felnull.mekanismtweaks.module.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.felnull.mekanismtweaks.module.UnitLevels;
import mekanism.api.gear.config.ModuleConfigData;
import mekanism.api.gear.config.ModuleEnumData;
import mekanism.api.gear.EnchantmentBasedModule;
import mekanism.api.gear.IModule;
import mekanism.common.content.gear.Module;
import mekanism.common.content.gear.ModuleConfigItem;
import net.minecraft.nbt.NBTTagCompound;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

import java.util.List;

/** Gives Fortune, Frost Walker and Luck of the Sea units a slider for their level. */
@Mixin(value = Module.class, remap = false)
abstract class UnitLevelSliders implements UnitLevels.Chosen {

    @Shadow @Final private List<ModuleConfigItem<?>> configItems;
    @Unique private ModuleConfigItem<?> nin$slider;

    @Shadow public abstract int getInstalledCount();

    @Inject(method = "init", at = @At("TAIL"))
    private void addSlider(CallbackInfo ci) {
        nin$slider = UnitLevels.slider((Module<?>) (Object) this);
        if (nin$slider != null) configItems.add(nin$slider);
    }

    @Override
    public int nin$level() {
        if (nin$slider == null) return getInstalledCount();
        return nin$slider.get() instanceof UnitLevels.FrostingRadius ? Math.max(1, nin$chosen(getInstalledCount() + 1) - 1) : nin$chosen(getInstalledCount() - 1) + 1;
    }

    @Override
    public int nin$frostingRadius() {
        return nin$chosen(getInstalledCount() + 1);
    }

    /** Where the slider is up to its end for the units there are now, as it still has that for those before one was added or removed. */
    @Unique
    private int nin$chosen(int last) {
        int chosen = ((Enum<?>) nin$slider.get()).ordinal();
        return chosen == ((ModuleEnumData<?>) nin$slider.getData()).getEnums().size() - 1 ? last : Math.min(chosen, last);
    }

}

@Mixin(value = ModuleConfigItem.class, remap = false)
class UnitLevelLast {

    @Shadow @Final private String name;
    @Shadow @Final private ModuleConfigData<?> data;

    @WrapMethod(method = "write")
    private void leaveOutLast(NBTTagCompound tag, Operation<Void> original) {
        if (data.get() instanceof UnitLevels.Step && ((Enum<?>) data.get()).ordinal() == ((ModuleEnumData<?>) data).getEnums().size() - 1) tag.removeTag(name);
        else original.call(tag);
    }

}

@Mixin(value = EnchantmentBasedModule.class, remap = false)
class UnitLevelEnchantment {

    @ModifyExpressionValue(method = {"onAdded", "onRemoved", "onEnabledStateChange"}, at = @At(value = "INVOKE", target = "Lmekanism/api/gear/IModule;getInstalledCount()I"))
    private int giveChosenLevel(int units, IModule<?> module) {
        return UnitLevels.of(module);
    }

}
