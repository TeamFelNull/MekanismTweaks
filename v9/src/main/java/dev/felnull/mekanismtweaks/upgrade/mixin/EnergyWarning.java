package dev.felnull.mekanismtweaks.upgrade.mixin;

import mekanism.client.gui.GuiMekanismTile;
import mekanism.client.gui.IGuiWrapper;
import mekanism.client.gui.element.GuiElement;
import mekanism.client.gui.element.GuiEnergyInfo;
import mekanism.common.recipe.machines.PressurizedRecipe;
import mekanism.common.tile.*;
import mekanism.common.tile.prefab.TileEntityElectricBlock;
import mekanism.common.tile.prefab.TileEntityMachine;
import mekanism.common.util.LangUtils;
import mekanism.common.util.MekanismUtils;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.TextFormatting;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import java.util.ArrayList;
import java.util.List;

@Mixin(value = GuiEnergyInfo.class, remap = false)
public abstract class EnergyWarning extends GuiElement {

    protected EnergyWarning(ResourceLocation resource, IGuiWrapper gui, ResourceLocation def) {
        super(resource, gui, def);
    }

    @ModifyArg(method = "renderForeground", at = @At(value = "INVOKE", target = "Lmekanism/client/gui/element/GuiEnergyInfo;displayTooltips(Ljava/util/List;II)V", ordinal = 0))
    private List<String> warnInsufficientBuffer(List<String> info) {
        if (!nin$insufficientBuffer()) return info;
        List<String> warned = new ArrayList<>(info); // Some machines give a fixed-size list (the Digital Miner's Arrays.asList).
        warned.add(TextFormatting.RED + LangUtils.localize("mekanism.gui.insufficientbuffer"));
        return warned;
    }

    /** Whether the energy for a tick is more than the machine can hold, so it cannot operate even once. */
    @Unique
    private boolean nin$insufficientBuffer() {
        if (!(guiObj instanceof GuiMekanismTile)) return false;
        TileEntity tile = ((GuiMekanismTile<?>) guiObj).getTileEntity();
        if (!(tile instanceof TileEntityElectricBlock)) return false;
        double required = Double.NaN;
        if (tile instanceof TileEntityPRC) {
            TileEntityPRC prc = (TileEntityPRC) tile;
            PressurizedRecipe recipe = prc.getRecipe();
            required = MekanismUtils.getEnergyPerTick(prc, prc.BASE_ENERGY_PER_TICK + (recipe == null ? 0 : recipe.extraEnergy));
        } else if (tile instanceof TileEntityMachine) required = ((TileEntityMachine) tile).energyPerTick;
        else if (tile instanceof TileEntityElectricPump) required = ((TileEntityElectricPump) tile).energyPerTick;
        else if (tile instanceof TileEntityFluidicPlenisher) required = ((TileEntityFluidicPlenisher) tile).energyPerTick;
        else if (tile instanceof TileEntityFormulaicAssemblicator) required = ((TileEntityFormulaicAssemblicator) tile).energyPerTick;
        return required > ((TileEntityElectricBlock) tile).getMaxEnergy(); // The Digital Miner warns of it itself.
    }

}
