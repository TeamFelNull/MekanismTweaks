package dev.felnull.mekanismtweaks.misc.mixin;

import dev.felnull.mekanismtweaks.misc.MekaToolVeinMining.Mode;
import mekanism.api.EnumColor;
import mekanism.api.gear.ICustomModule;
import mekanism.api.gear.IModule;
import mekanism.api.gear.config.IModuleConfigItem;
import mekanism.api.radial.RadialData;
import mekanism.api.radial.mode.IRadialMode;
import mekanism.api.radial.mode.NestedRadialMode;
import mekanism.common.MekanismLang;
import mekanism.common.content.gear.Module;
import mekanism.common.content.gear.ModuleConfigItem;
import mekanism.common.content.gear.mekatool.ModuleVeinMiningUnit;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.text.ITextComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.function.Consumer;

@Mixin(value = ModuleVeinMiningUnit.class, remap = false)
abstract class MekaToolVeinRadial implements ICustomModule<ModuleVeinMiningUnit> {

    @Shadow private IModuleConfigItem<Boolean> extendedMode;

    @Unique private static final NestedRadialMode nin$veinModes = new NestedRadialMode(
            Mode.RADIAL, MekanismLang.RADIAL_VEIN, Mode.VEIN.icon(), EnumColor.AQUA);

    @Override
    public boolean canChangeModeWhenDisabled(IModule<ModuleVeinMiningUnit> module) {
        return true;
    }

    @Override
    public boolean canChangeRadialModeWhenDisabled(IModule<ModuleVeinMiningUnit> module) {
        return true;
    }

    @Inject(method = "addRadialModes", at = @At("HEAD"), cancellable = true)
    private void addVeinModes(IModule<ModuleVeinMiningUnit> _module, ItemStack stack, Consumer<NestedRadialMode> adder, CallbackInfo ci) {
        adder.accept(nin$veinModes);
        ci.cancel();
    }

    @Inject(method = "getMode", at = @At("HEAD"), cancellable = true)
    private void readVeinMode(IModule<ModuleVeinMiningUnit> _module, ItemStack stack, RadialData<?> radialData, CallbackInfoReturnable<IRadialMode> cir) {
        if (radialData == Mode.RADIAL) cir.setReturnValue(nin$mode(_module));
    }

    @Inject(method = "setMode", at = @At("HEAD"), cancellable = true)
    private void chooseVeinMode(IModule<ModuleVeinMiningUnit> _module, EntityPlayer player, ItemStack stack, RadialData<?> radialData, IRadialMode mode, CallbackInfoReturnable<Boolean> cir) {
        if (radialData != Mode.RADIAL || !(mode instanceof Mode)) return;
        nin$setMode(_module, (Mode) mode);
        cir.setReturnValue(true);
    }

    @Inject(method = "changeMode", at = @At("HEAD"), cancellable = true)
    private void cycleVeinMode(IModule<ModuleVeinMiningUnit> _module, EntityPlayer player, ItemStack stack, int shift, boolean displayChangeMessage, CallbackInfo ci) {
        Mode mode = nin$mode(_module).adjust(shift);
        nin$setMode(_module, mode);
        ci.cancel();
    }

    @Inject(method = "getModeScrollComponent", at = @At("HEAD"), cancellable = true)
    private void showScrollMode(IModule<ModuleVeinMiningUnit> _module, ItemStack stack, CallbackInfoReturnable<ITextComponent> cir) {
        cir.setReturnValue(nin$mode(_module).sliceName());
    }

    @Inject(method = "addHUDStrings", at = @At("HEAD"), cancellable = true)
    private void showVeinMode(IModule<ModuleVeinMiningUnit> _module, EntityPlayer player, Consumer<String> hudStringAdder, CallbackInfo ci) {
        hudStringAdder.accept(EnumColor.GREY + MekanismLang.RADIAL_VEIN.translate().getUnformattedText() + ": " + nin$mode(_module).sliceName().getFormattedText());
        ci.cancel();
    }

    @Unique
    private Mode nin$mode(IModule<ModuleVeinMiningUnit> module) {
        if (!module.isEnabled()) return Mode.OFF;
        return Mode.EXTENDED.isEnabled() && extendedMode.get() ? Mode.EXTENDED : Mode.VEIN;
    }

    @Unique
    @SuppressWarnings("unchecked")
    private void nin$setMode(IModule<ModuleVeinMiningUnit> module, Mode mode) {
        if (!mode.isEnabled() || mode == nin$mode(module)) return;
        boolean enabled = mode != Mode.OFF;
        if (enabled) extendedMode.set(mode == Mode.EXTENDED);
        if (enabled != module.isEnabled()) {
            for (ModuleConfigItem<?> item : ((Module<?>) module).getConfigItems()) {
                if (!Module.ENABLED_KEY.equals(item.getName())) continue;
                ((ModuleConfigItem<Boolean>) item).set(enabled);
                break;
            }
        }
    }

}
