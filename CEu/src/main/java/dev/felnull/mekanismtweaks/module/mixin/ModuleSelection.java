package dev.felnull.mekanismtweaks.module.mixin;

import mekanism.api.gear.ModuleData;
import mekanism.client.gui.element.scroll.GuiModuleScrollList;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = GuiModuleScrollList.class, remap = false)
public interface ModuleSelection {

    @Invoker void callSetSelected(ModuleData<?> newSelection);

}
