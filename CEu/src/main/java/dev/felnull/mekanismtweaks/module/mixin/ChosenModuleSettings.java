package dev.felnull.mekanismtweaks.module.mixin;

import mekanism.api.gear.config.ModuleConfigData;
import mekanism.api.gear.IModule;
import mekanism.client.gui.element.custom.module.GuiModuleScreen;
import mekanism.common.content.gear.Module;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

import java.util.HashMap;
import java.util.Map;
import java.util.function.BiConsumer;

/** Shows the settings as chosen here, as long as the module is open: the server sends the item back with each of the choices in turn. */
@Mixin(value = GuiModuleScreen.class, remap = false)
public class ChosenModuleSettings {

    @Shadow @Final @Mutable BiConsumer<Integer, ModuleConfigData<?>> saveCallback;
    @Shadow private IModule<?> currentModule;
    @Unique private final Map<Integer, Object> nin$chosen = new HashMap<>(); // By the setting's index in the module.

    @Inject(method = "<init>(Lmekanism/client/gui/IGuiWrapper;IIIILjava/util/function/Supplier;Ljava/util/function/BiConsumer;Lmekanism/client/gui/GuiModuleTweaker$ArmorPreview;)V", at = @At("RETURN"))
    private void rememberChosen(CallbackInfo ci) {
        BiConsumer<Integer, ModuleConfigData<?>> save = saveCallback;
        saveCallback = (dataIndex, configData) -> {
            nin$chosen.put(dataIndex, configData.get());
            save.accept(dataIndex, configData);
        };
    }

    @SuppressWarnings("unchecked")
    @Inject(method = "setModule", at = @At("HEAD"))
    private void keepChosen(Module<?> module, CallbackInfo ci) {
        if (module != null && currentModule != null && module.getData() == currentModule.getData())
            nin$chosen.forEach((dataIndex, value) -> ((ModuleConfigData<Object>) module.getConfigItems().get(dataIndex).getData()).set(value));
        else nin$chosen.clear();
    }

}
