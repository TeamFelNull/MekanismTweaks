package dev.felnull.mekanismtweaks.module.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.module.ModuleEmblem;
import mekanism.api.gear.config.ModuleConfigData;
import mekanism.api.text.ILangEntry;
import mekanism.client.SpecialColors;
import mekanism.client.gui.GuiMekanism;
import mekanism.client.gui.GuiModuleTweaker;
import mekanism.client.gui.GuiUtils;
import mekanism.client.gui.IGuiWrapper;
import mekanism.client.gui.element.GuiElementHolder;
import mekanism.client.gui.element.GuiSideHolder;
import mekanism.client.gui.element.button.TranslationButton;
import mekanism.client.gui.element.custom.module.GuiModuleScreen;
import mekanism.client.gui.element.scroll.GuiInstallableScrollList;
import mekanism.client.gui.element.scroll.GuiModuleScrollList;
import mekanism.client.gui.element.scroll.GuiScrollList;
import mekanism.client.gui.element.scroll.GuiScrollableElement;
import mekanism.common.content.gear.Module;
import mekanism.common.inventory.container.ModuleTweakerContainer;
import mekanism.common.inventory.container.slot.HotBarSlot;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * 16 modules tall, or as many as the screen allows: the lists from the top, the hot bar at the bottom, and the armor and the offhand outside the window on its left, framed from the
 * top of the lists.
 */
@Mixin(value = GuiModuleTweaker.class, remap = false)
abstract class ModuleTweakerLayout extends GuiMekanism<ModuleTweakerContainer> {

    @Unique private static final int nin$SIDE = 7, nin$BORDER = 3, nin$TOP = 16, nin$MODULE = 12, nin$MODULES = 16, nin$OPTIONS = 18, nin$MARGIN = 8;
    @Unique private static final int nin$REST = nin$TOP + 2 + nin$OPTIONS + 6 + 18 + nin$SIDE; // The height but the modules'.

    ModuleTweakerLayout() {
        super(null);
    }

    @Override
    public void initGui() {
        if (MekanismTweaks.moduleTweakerTweaks) {
            xSize = nin$SIDE + 120 + 108 + nin$SIDE;
            ySize = nin$REST + Math.max(1, Math.min(nin$MODULES, (height - 2 * nin$MARGIN - nin$REST) / nin$MODULE)) * nin$MODULE;
        }
        super.initGui();
    }

    @Unique
    private int nin$optionsY() {
        return ySize - nin$REST + nin$TOP + 2;
    }

    @Inject(method = "addGuiElements", at = @At("HEAD"))
    private void placeSlots(CallbackInfo ci) {
        if (!MekanismTweaks.moduleTweakerTweaks) return;
        int hotBar = 0, side = 0;
        for (Slot slot : inventorySlots.inventorySlots) {
            boolean onHotBar = slot instanceof HotBarSlot;
            slot.xPos = onHotBar ? (xSize - 9 * 18) / 2 + 1 + 18 * hotBar++ : -20;
            slot.yPos = onHotBar ? ySize - nin$SIDE - 17 : nin$TOP + 5 + 18 * side++;
        }
        addButton(GuiSideHolder.create(this, -26, nin$TOP, 98, true, true, SpecialColors.TAB_ARMOR_SLOTS));
    }

    @WrapOperation(method = "addGuiElements", at = @At(value = "NEW", target = "(Lmekanism/client/gui/IGuiWrapper;IIII)Lmekanism/client/gui/element/GuiElementHolder;"))
    private GuiElementHolder placeOptions(IGuiWrapper gui, int x, int y, int width, int height, Operation<GuiElementHolder> original) {
        return MekanismTweaks.moduleTweakerTweaks ? original.call(gui, nin$SIDE, nin$optionsY(), width, height) : original.call(gui, x, y, width, height);
    }

    @WrapOperation(method = "addGuiElements", at = @At(value = "NEW", target = "(Lmekanism/client/gui/IGuiWrapper;IIIILmekanism/api/text/ILangEntry;Ljava/lang/Runnable;)Lmekanism/client/gui/element/button/TranslationButton;"))
    private TranslationButton placeOptionsButton(IGuiWrapper gui, int x, int y, int width, int height, ILangEntry translationHelper, Runnable onPress, Operation<TranslationButton> original) {
        return MekanismTweaks.moduleTweakerTweaks ? original.call(gui, nin$SIDE + 1, nin$optionsY() + 1, width, height, translationHelper, onPress) : original.call(gui, x, y, width, height, translationHelper, onPress);
    }

    @WrapOperation(method = "addGuiElements", at = @At(value = "NEW", target = "(Lmekanism/client/gui/IGuiWrapper;IIILjava/util/function/Supplier;Ljava/util/function/Consumer;)Lmekanism/client/gui/element/scroll/GuiModuleScrollList;"))
    private GuiModuleScrollList placeModules(IGuiWrapper gui, int x, int y, int height, Supplier<ItemStack> itemSupplier, Consumer<Module<?>> callback, Operation<GuiModuleScrollList> original) {
        return MekanismTweaks.moduleTweakerTweaks ? original.call(gui, nin$SIDE, nin$TOP, nin$optionsY() - nin$TOP, itemSupplier, callback) : original.call(gui, x, y, height, itemSupplier, callback);
    }

    @WrapOperation(method = "addGuiElements", at = @At(value = "NEW", target = "(Lmekanism/client/gui/IGuiWrapper;IILjava/util/function/Supplier;Ljava/util/function/BiConsumer;Lmekanism/client/gui/GuiModuleTweaker$ArmorPreview;)Lmekanism/client/gui/element/custom/module/GuiModuleScreen;"))
    private GuiModuleScreen placeSettings(IGuiWrapper gui, int x, int y, Supplier<ItemStack> itemSupplier, BiConsumer<Integer, ModuleConfigData<?>> saveCallback, GuiModuleTweaker.ArmorPreview armorPreview, Operation<GuiModuleScreen> original) {
        return MekanismTweaks.moduleTweakerTweaks ? original.call(gui, nin$SIDE + 120, nin$TOP, itemSupplier, saveCallback, armorPreview) : original.call(gui, x, y, itemSupplier, saveCallback, armorPreview);
    }

    @ModifyArg(method = "drawForegroundText", at = @At(value = "INVOKE", target = "Lmekanism/client/gui/GuiModuleTweaker;drawTitleTextWithOffset(Lnet/minecraft/util/text/ITextComponent;FFF)V"), index = 1)
    private float centerTitle(float x) {
        return MekanismTweaks.moduleTweakerTweaks ? 0 : x;
    }

    /** In the middle of the space between the border and the lists, by the 7 dots a capital is high. */
    @ModifyArg(method = "drawForegroundText", at = @At(value = "INVOKE", target = "Lmekanism/client/gui/GuiModuleTweaker;drawTitleTextWithOffset(Lnet/minecraft/util/text/ITextComponent;FFF)V"), index = 2)
    private float raiseTitle(float y) {
        return MekanismTweaks.moduleTweakerTweaks ? nin$BORDER + (nin$TOP - nin$BORDER - 7) / 2 : y;
    }

}

/** Down to the bottom of the options button beside it. */
@Mixin(value = GuiModuleScreen.class, remap = false)
abstract class ModuleTweakerSettingsHeight {

    @ModifyExpressionValue(method = "<init>(Lmekanism/client/gui/IGuiWrapper;IILjava/util/function/Supplier;Ljava/util/function/BiConsumer;Lmekanism/client/gui/GuiModuleTweaker$ArmorPreview;)V", at = @At(value = "CONSTANT", args = "intValue=134"))
    private static int stretch(int height, @Local(argsOnly = true) IGuiWrapper gui, @Local(argsOnly = true, ordinal = 1) int y) {
        return MekanismTweaks.moduleTweakerTweaks ? gui.getHeight() - y - 6 - 18 - 7 : height;
    }

}

/** The bars beside the modules and their settings are as long as the share shown. */
@Mixin(value = GuiScrollableElement.class, remap = false)
abstract class ModuleTweakerScrollBar {

    @Shadow @Final protected int maxBarHeight;

    @Shadow protected abstract int getMaxElements();

    @Shadow protected abstract int getFocusedElements();

    @ModifyExpressionValue(method = {"getMax", "onClick", "drawScrollBar"}, at = @At(value = "FIELD", target = "Lmekanism/client/gui/element/scroll/GuiScrollableElement;barHeight:I", opcode = Opcodes.GETFIELD))
    private int fitShown(int barHeight) {
        if (!nin$fits()) return barHeight;
        int shown = getFocusedElements();
        return Math.max(barHeight, maxBarHeight * shown / Math.max(shown, getMaxElements()));
    }

    @WrapOperation(method = "drawScrollBar", at = @At(value = "INVOKE", target = "Lmekanism/client/gui/GuiUtils;blit(IIFFIIII)V", ordinal = 2))
    private void stretchBar(int x, int y, float uOffset, float vOffset, int width, int height, int textureWidth, int textureHeight, Operation<Void> original) {
        if (nin$fits()) GuiUtils.blitNineSlicedSized(GuiScrollList.SCROLL_LIST, x, y, width, height, 1, 4, 4, (int) uOffset, (int) vOffset, textureWidth, textureHeight);
        else original.call(x, y, uOffset, vOffset, width, height, textureWidth, textureHeight);
    }

    @Unique
    private boolean nin$fits() {
        return MekanismTweaks.moduleTweakerTweaks && ((Object) this instanceof GuiModuleScrollList || (Object) this instanceof GuiModuleScreen);
    }

}

@Mixin(value = GuiInstallableScrollList.class, remap = false)
abstract class ModuleEmblems {

    @WrapOperation(method = "renderElements", at = @At(value = "INVOKE", target = "Lmekanism/client/gui/IGuiWrapper;renderItem(Lnet/minecraft/item/ItemStack;IIF)V"))
    private void drawEmblem(IGuiWrapper gui, ItemStack stack, int xAxis, int yAxis, float scale, Operation<Void> original) {
        if (MekanismTweaks.moduleTweakerTweaks && (Object) this instanceof GuiModuleScrollList) ModuleEmblem.draw(stack, xAxis, yAxis);
        else original.call(gui, stack, xAxis, yAxis, scale);
    }

}
