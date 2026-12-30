package dev.felnull.mekanismtweaks.module.mixin;

import mekanism.client.gui.element.scroll.GuiScrollableElement;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = GuiScrollableElement.class, remap = false)
public interface ScrollPosition {

    @Accessor("scroll") double nin$scroll();

    @Accessor("scroll") void nin$scroll(double scroll);

}
