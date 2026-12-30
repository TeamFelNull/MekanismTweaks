package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding.tile;

import com.jerry.mekextras.common.tile.multiblock.TileEntityExtraReactorCasing;
import com.jerry.mekextras.common.tile.multiblock.TileEntityExtraReactorController;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.RequiresMod;
import dev.felnull.mekanismtweaks.enchant.Holding;
import mekanism.common.tile.TileEntityPressureDisperser;
import mekanism.common.tile.TileEntityStructuralGlass;
import mekanism.common.tile.TileEntitySuperchargedCoil;
import mekanism.common.tile.TileEntitySuperheatingElement;
import mekanism.common.tile.multiblock.TileEntityBoilerCasing;
import mekanism.common.tile.multiblock.TileEntityDynamicTank;
import mekanism.common.tile.multiblock.TileEntitySPSCasing;
import mekanism.common.tile.multiblock.TileEntityThermalEvaporationBlock;
import mekanism.common.tile.multiblock.TileEntityThermalEvaporationController;
import mekanism.generators.common.tile.fission.TileEntityControlRodAssembly;
import mekanism.generators.common.tile.fission.TileEntityFissionFuelAssembly;
import mekanism.generators.common.tile.fission.TileEntityFissionReactorCasing;
import mekanism.generators.common.tile.reactor.TileEntityReactorBlock;
import mekanism.generators.common.tile.reactor.TileEntityReactorController;
import mekanism.generators.common.tile.turbine.TileEntityElectromagneticCoil;
import mekanism.generators.common.tile.turbine.TileEntityRotationalComplex;
import mekanism.generators.common.tile.turbine.TileEntitySaturatingCondenser;
import mekanism.generators.common.tile.turbine.TileEntityTurbineCasing;
import mekanism.generators.common.tile.turbine.TileEntityTurbineRotor;
import mekanism.generators.common.tile.turbine.TileEntityTurbineVent;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** Every block a multiblock's walls can be of keeps Holding, for what is in it. */
@Mixin(value = {TileEntityBoilerCasing.class, TileEntityDynamicTank.class, TileEntitySPSCasing.class, TileEntityThermalEvaporationBlock.class}, remap = false)
public class MultiblockTile implements Holding.Tile {

    @Unique private int nin$holding;

    @Override
    public int nin$getHoldingLevel() {
        return nin$holding;
    }

    @Override
    public void nin$setHoldingLevel(int level) {
        nin$holding = level;
    }

    @Override
    public boolean nin$allowsHolding() {
        return MekanismTweaks.allowHoldingMultiblockHousing;
    }

}

@RequiresMod("mekanismgenerators")
@Mixin(value = {TileEntityFissionReactorCasing.class, TileEntityReactorBlock.class, TileEntityRotationalComplex.class, TileEntityTurbineCasing.class}, remap = false)
class GeneratorsMultiblockTile implements Holding.Tile {

    @Unique private int nin$holding;

    @Override
    public int nin$getHoldingLevel() {
        return nin$holding;
    }

    @Override
    public void nin$setHoldingLevel(int level) {
        nin$holding = level;
    }

    @Override
    public boolean nin$allowsHolding() {
        return MekanismTweaks.allowHoldingMultiblockHousing;
    }

}

@RequiresMod("mekanism_extras")
@Mixin(value = TileEntityExtraReactorCasing.class, remap = false)
class ExtraMultiblockTile implements Holding.PlacedTile {

    @Unique private int nin$holding;

    @Override
    public int nin$getHoldingLevel() {
        return nin$holding;
    }

    @Override
    public void nin$setHoldingLevel(int level) {
        nin$holding = level;
    }

    @Override
    public boolean nin$allowsHolding() {
        return MekanismTweaks.allowHoldingMultiblockHousing;
    }

}

/** Not one of Mekanism's own tiles, whose data keeps the level. */
@Mixin(TileEntityStructuralGlass.class)
class StructuralGlassTile extends TileEntity implements Holding.Tile {

    @Unique private int nin$holding;

    @Override
    public int nin$getHoldingLevel() {
        return nin$holding;
    }

    @Override
    public void nin$setHoldingLevel(int level) {
        nin$holding = level;
    }

    @Override
    public boolean nin$allowsHolding() {
        return MekanismTweaks.allowHoldingMultiblockHousing;
    }

    @Override
    public void readFromNBT(NBTTagCompound compound) {
        super.readFromNBT(compound);
        nin$holding = compound.getInteger(NBT_KEY);
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound compound) {
        compound.setInteger(NBT_KEY, nin$holding);
        return super.writeToNBT(compound);
    }

}

/** In a boiler, or in a turbine, whose steam it passes. */
@Mixin(value = TileEntityPressureDisperser.class, remap = false)
class PressureDisperserTile implements Holding.Tile {

    @Unique private int nin$holding;

    @Override
    public int nin$getHoldingLevel() {
        return nin$holding;
    }

    @Override
    public void nin$setHoldingLevel(int level) {
        nin$holding = level;
    }

    @Override
    public boolean nin$allowsHolding() {
        return MekanismTweaks.allowHoldingMultiblockHousing || MekanismTweaks.allowHoldingSteamParts;
    }

}

@Mixin(value = TileEntitySuperheatingElement.class, remap = false)
class SuperheatingElementTile implements Holding.Tile {

    @Unique private int nin$holding;

    @Override
    public int nin$getHoldingLevel() {
        return nin$holding;
    }

    @Override
    public void nin$setHoldingLevel(int level) {
        nin$holding = level;
    }

    @Override
    public boolean nin$allowsHolding() {
        return MekanismTweaks.allowHoldingSteamParts;
    }

}

@RequiresMod("mekanismgenerators")
@Mixin(value = {TileEntityElectromagneticCoil.class, TileEntitySaturatingCondenser.class, TileEntityTurbineRotor.class}, remap = false)
class TurbinePartTile implements Holding.Tile {

    @Unique private int nin$holding;

    @Override
    public int nin$getHoldingLevel() {
        return nin$holding;
    }

    @Override
    public void nin$setHoldingLevel(int level) {
        nin$holding = level;
    }

    @Override
    public boolean nin$allowsHolding() {
        return MekanismTweaks.allowHoldingSteamParts;
    }

}

@RequiresMod("mekanismgenerators")
@Mixin(value = TileEntityTurbineVent.class, remap = false)
abstract class TurbineVentTile implements Holding.Tile {

    @Override
    public boolean nin$allowsHolding() {
        return MekanismTweaks.allowHoldingMultiblockHousing || MekanismTweaks.allowHoldingSteamParts;
    }

}

@RequiresMod("mekanismgenerators")
@Mixin(value = {TileEntityControlRodAssembly.class, TileEntityFissionFuelAssembly.class}, remap = false)
class FissionFuelTile implements Holding.Tile {

    @Unique private int nin$holding;

    @Override
    public int nin$getHoldingLevel() {
        return nin$holding;
    }

    @Override
    public void nin$setHoldingLevel(int level) {
        nin$holding = level;
    }

    @Override
    public boolean nin$allowsHolding() {
        return MekanismTweaks.allowHoldingFissionFuel;
    }

}

@Mixin(value = TileEntityThermalEvaporationController.class, remap = false)
abstract class EvaporationControllerTile implements Holding.Tile {

    @Override
    public boolean nin$allowsHolding() {
        return MekanismTweaks.allowHoldingMultiblockHousing || MekanismTweaks.allowHoldingSalinationController;
    }

}

@RequiresMod("mekanismgenerators")
@Mixin(value = TileEntityReactorController.class, remap = false)
abstract class ReactorControllerTile implements Holding.Tile {

    @Override
    public boolean nin$allowsHolding() {
        return MekanismTweaks.allowHoldingMultiblockHousing || MekanismTweaks.allowHoldingReactorController;
    }

}

@RequiresMod("mekanism_extras")
@Mixin(value = TileEntityExtraReactorController.class, remap = false)
abstract class ExtraReactorControllerTile implements Holding.PlacedTile {

    @Override
    public boolean nin$allowsHolding() {
        return MekanismTweaks.allowHoldingMultiblockHousing || MekanismTweaks.allowHoldingReactorController;
    }

}

@Mixin(value = TileEntitySuperchargedCoil.class, remap = false)
class SuperchargedCoilTile implements Holding.Tile {

    @Unique private int nin$holding;

    @Override
    public int nin$getHoldingLevel() {
        return nin$holding;
    }

    @Override
    public void nin$setHoldingLevel(int level) {
        nin$holding = level;
    }

    @Override
    public boolean nin$allowsHolding() {
        return MekanismTweaks.allowHoldingSuperchargedCoil;
    }

}
