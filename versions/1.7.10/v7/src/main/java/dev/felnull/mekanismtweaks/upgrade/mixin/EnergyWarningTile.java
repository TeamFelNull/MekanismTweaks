package dev.felnull.mekanismtweaks.upgrade.mixin;

import mekanism.client.gui.GuiMekanism;
import mekanism.common.tile.TileEntityContainerBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The machine of a GUI, which Mekanism 7 keeps private (EnergyWarning). */
@Mixin(value = GuiMekanism.class, remap = false)
public interface EnergyWarningTile {

    @Accessor("tileEntity")
    TileEntityContainerBlock nin$tileEntity();

}
