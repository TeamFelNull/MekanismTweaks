package dev.felnull.mekanismtweaks.bugfix.mixin;

import mekanism.client.gui.GuiMekanismTile;
import mekanism.common.tile.prefab.TileEntityContainerBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** For the gauges of a screen, which are classes of their own. */
@Mixin(value = GuiMekanismTile.class, remap = false)
public interface GuiTile {

    @Accessor("tileEntity")
    TileEntityContainerBlock nin$getTile();

}
