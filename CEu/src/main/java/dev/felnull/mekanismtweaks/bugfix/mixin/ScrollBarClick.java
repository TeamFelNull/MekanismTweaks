package dev.felnull.mekanismtweaks.bugfix.mixin;

import mekanism.client.gui.element.scroll.GuiScrollableElement;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = GuiScrollableElement.class, remap = false)
public abstract class ScrollBarClick {

    @Shadow protected double scroll;
    @Shadow @Final protected int maxBarHeight;
    @Shadow @Final protected int barWidth;
    @Shadow protected int barX;
    @Shadow protected int barY;

    @Shadow protected abstract boolean needsScrollBars();

    @Shadow private int getMax() { throw new AssertionError(); }

    /** Moves the middle of the bar to the click, on the bar or off it, from where the click then drags it. */
    @Inject(method = "onClick", at = @At("HEAD"))
    private void moveToClick(double mouseX, double mouseY, CallbackInfo ci) {
        GuiScrollableElement element = (GuiScrollableElement) (Object) this;
        int barHeight = maxBarHeight - getMax();
        double x = mouseX - element.getGuiLeft() - barX, y = mouseY - element.getGuiTop() - barY;
        if (!needsScrollBars() || x < 0 || x > barWidth || y < 0 || y > maxBarHeight) return;
        scroll = Math.max(0, Math.min(1, (y - barHeight / 2.0) / getMax()));
    }

}
