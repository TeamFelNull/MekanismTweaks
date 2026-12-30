package dev.felnull.mekanismtweaks.upgrade.mixin;

import mekanism.client.gui.GuiMekanism;
import mekanism.client.gui.IGuiWrapper;
import mekanism.client.gui.element.GuiElement;
import mekanism.client.gui.element.GuiEnergyInfo;
import mekanism.common.recipe.machines.PressurizedRecipe;
import mekanism.common.tile.*;
import mekanism.common.util.LangUtils;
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

    @ModifyArg(method = "renderForeground", at = @At(value = "INVOKE", target = "Lmekanism/client/gui/element/GuiEnergyInfo;displayTooltips(Ljava/util/List;II)V", ordinal = 0))
    private List<String> warnInsufficientBuffer(List<String> info) {
        if (!nin$insufficientBuffer()) return info;
        List<String> warned = new ArrayList<>(info); // Some machines give a fixed-size list (the Digital Miner's Arrays.asList).
        warned.add(EnumChatFormatting.RED + LangUtils.localize("mekanismtweaks.gui.insufficientBuffer"));
        return warned;
    }

    /** Whether the energy for a tick is more than the machine can hold, so it cannot operate even once. */
    @Unique
    private boolean nin$insufficientBuffer() {
        if (!(guiObj instanceof GuiMekanism)) return false;
        TileEntity tile = ((GuiMekanism) guiObj).getTileEntity();
        if (!(tile instanceof TileEntityElectricBlock)) return false;
        double required = Double.NaN;
        if (tile instanceof TileEntityPRC) {
            TileEntityPRC prc = (TileEntityPRC) tile;
            PressurizedRecipe recipe = prc.getRecipe();
            required = MekanismUtils.getEnergyPerTick(prc, prc.BASE_ENERGY_PER_TICK + (recipe == null ? 0 : recipe.extraEnergy));
        } else if (tile instanceof TileEntityBasicMachine) required = ((TileEntityBasicMachine<?, ?, ?>) tile).energyPerTick;
        else if (tile instanceof TileEntityMetallurgicInfuser) required = ((TileEntityMetallurgicInfuser) tile).energyPerTick;
        else if (tile instanceof TileEntityChemicalInfuser) required = ((TileEntityChemicalInfuser) tile).energyPerTick;
        else if (tile instanceof TileEntityChemicalWasher) required = ((TileEntityChemicalWasher) tile).energyPerTick;
        else if (tile instanceof TileEntityElectrolyticSeparator) required = ((TileEntityElectrolyticSeparator) tile).energyPerTick;
        else if (tile instanceof TileEntityRotaryCondensentrator) required = ((TileEntityRotaryCondensentrator) tile).energyPerTick;
        else if (tile instanceof TileEntityFactory) required = ((TileEntityFactory) tile).energyPerTick;
        else if (tile instanceof TileEntityChemicalCrystallizer) required = ((TileEntityChemicalCrystallizer) tile).energyUsage;
        else if (tile instanceof TileEntityChemicalOxidizer) required = ((TileEntityChemicalOxidizer) tile).energyUsage;
        else if (tile instanceof TileEntityChemicalDissolutionChamber) required = ((TileEntityChemicalDissolutionChamber) tile).energyUsage;
        else if (tile instanceof TileEntityElectricPump) required = ((TileEntityElectricPump) tile).energyPerTick;
        else if (tile instanceof TileEntityFluidicPlenisher) required = ((TileEntityFluidicPlenisher) tile).energyPerTick;
        else if (tile instanceof TileEntityFormulaicAssemblicator) required = ((TileEntityFormulaicAssemblicator) tile).energyPerTick;
        else if (tile instanceof TileEntityDigitalMiner) required = ((TileEntityDigitalMiner) tile).getPerTick(); // Mekanism 1.7.10 does not warn of it, as that for 1.12.2 does.
        return required > ((TileEntityElectricBlock) tile).getMaxEnergy();
    }

}
