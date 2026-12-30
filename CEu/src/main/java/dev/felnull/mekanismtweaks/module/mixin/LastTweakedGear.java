package dev.felnull.mekanismtweaks.module.mixin;

import dev.felnull.mekanismtweaks.MekanismTweaks;
import mekanism.api.gear.ModuleData;
import mekanism.client.gui.GuiModuleTweaker;
import mekanism.client.gui.element.custom.module.GuiModuleScreen;
import mekanism.client.gui.element.scroll.GuiModuleScrollList;
import mekanism.common.content.gear.ModuleHelper;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.HashMap;
import java.util.Map;

/** The Module Tweaker opens at the gear chosen last, and shows each gear as it was left: the module chosen and how far its lists were scrolled. */
@Mixin(value = GuiModuleTweaker.class, remap = false)
abstract class LastTweakedGear {

    @Unique private static final Map<Item, ModuleData<?>> nin$modules = new HashMap<>();
    @Unique private static final Map<Item, double[]> nin$scrolls = new HashMap<>();
    @Unique private static Item nin$lastGear;
    @Unique private static int nin$lastSlot;
    @Unique private boolean nin$opened;

    @Shadow private GuiModuleScrollList scrollList;
    @Shadow private GuiModuleScreen moduleScreen;
    @Shadow private int selected;

    @Shadow private void select(int index) { throw new AssertionError(); }
    @Shadow private boolean isValidItem(int index) { throw new AssertionError(); }
    @Shadow private ItemStack getStack(int index) { throw new AssertionError(); }

    @Inject(method = "addGuiElements", at = @At("TAIL"))
    private void openAtLast(CallbackInfo ci) {
        if (nin$opened || !MekanismTweaks.moduleTweakerTweaks) return;
        nin$opened = true;
        int slot = nin$findLast();
        if (slot != -1) select(slot);
    }

    /** Where it was, or wherever else such gear is, or -1. */
    @Unique
    private int nin$findLast() {
        if (nin$lastGear == null) return -1;
        int slots = ((GuiModuleTweaker) (Object) this).inventorySlots.inventorySlots.size();
        if (nin$lastSlot < slots && getStack(nin$lastSlot).getItem() == nin$lastGear) return nin$lastSlot;
        for (int slot = 0; slot < slots; slot++) if (getStack(slot).getItem() == nin$lastGear) return slot;
        return -1;
    }

    @Inject(method = "select", at = @At("TAIL"))
    private void showAsLeft(int index, CallbackInfo ci) {
        if (!MekanismTweaks.moduleTweakerTweaks) return;
        ItemStack stack = getStack(selected);
        ModuleData<?> module = nin$modules.get(stack.getItem());
        if (module != null && ModuleHelper.get().load(stack, module) != null) ((ModuleSelection) scrollList).callSetSelected(module);
        double[] scrolls = nin$scrolls.getOrDefault(stack.getItem(), new double[2]);
        ((ScrollPosition) scrollList).nin$scroll(scrolls[0]);
        ((ScrollPosition) moduleScreen).nin$scroll(scrolls[1]);
    }

    @Inject(method = "drawForegroundText", at = @At("TAIL"))
    private void rememberShown(int mouseX, int mouseY, CallbackInfo ci) {
        if (!isValidItem(selected)) return;
        nin$lastGear = getStack(selected).getItem();
        nin$lastSlot = selected;
        nin$modules.put(nin$lastGear, scrollList.getSelection());
        nin$scrolls.put(nin$lastGear, new double[]{((ScrollPosition) scrollList).nin$scroll(), ((ScrollPosition) moduleScreen).nin$scroll()});
    }

}
