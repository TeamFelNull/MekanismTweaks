package dev.felnull.mekanismtweaks.upgrade.mixin;

import mekanism.api.PressurizedRecipe;
import mekanism.client.gui.GuiElement;
import mekanism.client.gui.GuiEnergyInfo;
import mekanism.client.gui.IGuiWrapper;
import mekanism.common.tile.*;
import mekanism.common.util.MekanismUtils;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.ResourceLocation;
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

    @ModifyArg(method = "renderForeground", at = @At(value = "INVOKE", target = "Lmekanism/client/gui/GuiEnergyInfo;displayTooltips(Ljava/util/List;II)V", ordinal = 0))
    private List<String> warnInsufficientBuffer(List<String> info) {
        if (!nin$insufficientBuffer()) return info;
        List<String> warned = new ArrayList<>(info); // Some machines give a fixed-size list (the Digital Miner's Arrays.asList).
        warned.add(EnumChatFormatting.RED + MekanismUtils.localize("mekanismtweaks.gui.insufficientBuffer"));
        return warned;
    }

    /** Whether the energy for a tick is more than the machine can hold, so it cannot operate even once. Mekanism 7's machines without upgrades use a fixed energy per tick. */
    @Unique
    private boolean nin$insufficientBuffer() {
        if (!(guiObj instanceof EnergyWarningTile)) return false;
        TileEntity tile = ((EnergyWarningTile) guiObj).nin$tileEntity();
        if (!(tile instanceof TileEntityElectricBlock)) return false;
        double required = Double.NaN;
        if (tile instanceof TileEntityPRC) {
            TileEntityPRC prc = (TileEntityPRC) tile;
            PressurizedRecipe recipe = prc.getRecipe();
            required = MekanismUtils.getEnergyPerTick(prc, prc.ENERGY_PER_TICK + (recipe == null ? 0 : recipe.extraEnergy));
        } else if (tile instanceof TileEntityBasicMachine) required = MekanismUtils.getEnergyPerTick((TileEntityBasicMachine) tile, ((TileEntityBasicMachine) tile).ENERGY_PER_TICK);
        else if (tile instanceof TileEntityMetallurgicInfuser) required = MekanismUtils.getEnergyPerTick((TileEntityMetallurgicInfuser) tile, ((TileEntityMetallurgicInfuser) tile).ENERGY_PER_TICK);
        else if (tile instanceof TileEntityFactory) required = MekanismUtils.getEnergyPerTick((TileEntityFactory) tile, ((TileEntityFactory) tile).ENERGY_PER_TICK);
        else if (tile instanceof TileEntityChemicalCrystallizer) required = MekanismUtils.getEnergyPerTick((TileEntityChemicalCrystallizer) tile, ((TileEntityChemicalCrystallizer) tile).ENERGY_USAGE);
        else if (tile instanceof TileEntityChemicalOxidizer) required = MekanismUtils.getEnergyPerTick((TileEntityChemicalOxidizer) tile, ((TileEntityChemicalOxidizer) tile).ENERGY_USAGE);
        else if (tile instanceof TileEntityChemicalDissolutionChamber) required = MekanismUtils.getEnergyPerTick((TileEntityChemicalDissolutionChamber) tile, ((TileEntityChemicalDissolutionChamber) tile).ENERGY_USAGE);
        else if (tile instanceof TileEntityDigitalMiner) required = ((TileEntityDigitalMiner) tile).getPerTick(); // Mekanism 1.7.10 does not warn of it, as that for 1.12.2 does.
        return required > ((TileEntityElectricBlock) tile).getMaxEnergy();
    }

}
