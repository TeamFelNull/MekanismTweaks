package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding.tile;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.felnull.mekanismtweaks.RequiresMod;
import dev.felnull.mekanismtweaks.enchant.MultiblockHolding;
import dev.felnull.mekanismtweaks.misc.MultiblockRooms;
import mekanism.common.content.boiler.BoilerUpdateProtocol;
import mekanism.common.content.boiler.SynchronizedBoilerData;
import mekanism.common.content.tank.SynchronizedTankData;
import mekanism.common.content.tank.TankUpdateProtocol;
import mekanism.common.multiblock.UpdateProtocol;
import mekanism.common.tile.TileEntityBoilerCasing;
import mekanism.common.tile.TileEntityDynamicTank;
import mekanism.common.tile.TileEntityDynamicValve;
import mekanism.common.tile.TileEntityMultiblock;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** What Mekanism CE lets the Dynamic Tank and the Boiler hold, besides. */
@Mixin(value = SynchronizedTankData.class, remap = false)
class DynamicTankChemicals {

    @ModifyExpressionValue(method = "needsRenderUpdate", at = @At(value = "INVOKE", target = "Lmekanism/common/content/tank/DynamicTankChemicalHooks;getCapacity(I)J"))
    private long holdingChemicals(long capacity) {
        return (long) (capacity * MultiblockHolding.factor(this, MultiblockHolding.WALLS));
    }

}

@Mixin(value = TankUpdateProtocol.class, remap = false)
abstract class DynamicTankChemicalsForm extends UpdateProtocol<SynchronizedTankData> {

    DynamicTankChemicalsForm() {
        super(null);
    }

    @ModifyExpressionValue(method = "onFormed", at = @At(value = "INVOKE", target = "Lmekanism/common/content/tank/DynamicTankChemicalHooks;getCapacity(I)J"))
    private long holdingChemicals(long capacity) {
        return (long) (capacity * MultiblockHolding.factor(structureFound, MultiblockHolding.WALLS));
    }

}

@Mixin(value = {TileEntityDynamicTank.class, TileEntityDynamicValve.class}, remap = false)
abstract class DynamicTankChemicalsTile extends TileEntityMultiblock<SynchronizedTankData> {

    DynamicTankChemicalsTile() {
        super(null);
    }

    @ModifyExpressionValue(method = "*", at = @At(value = "INVOKE", target = "Lmekanism/common/content/tank/DynamicTankChemicalHooks;getCapacity(I)J"))
    private long holdingChemicals(long capacity) {
        return (long) (capacity * MultiblockHolding.factor(structure, MultiblockHolding.WALLS));
    }

}

@Mixin(value = TileEntityDynamicTank.class, remap = false)
abstract class DynamicTankScale extends TileEntityMultiblock<SynchronizedTankData> {

    DynamicTankScale() {
        super(null);
    }

    @Definition(id = "volume", field = "Lmekanism/common/content/tank/SynchronizedTankData;volume:I")
    @Expression("?.volume * ?")
    @ModifyExpressionValue(method = "getActiveScale", at = @At("MIXINEXTRAS:EXPRESSION"))
    private int holdingTank(int capacity) {
        return MultiblockHolding.tank(structure);
    }

    @Definition(id = "volume", field = "Lmekanism/common/content/tank/SynchronizedTankData;volume:I")
    @Expression("(long) ?.volume * ?")
    @ModifyExpressionValue(method = "invoke", at = @At("MIXINEXTRAS:EXPRESSION"))
    private long tellHolding(long capacity) {
        return MultiblockHolding.tank(structure);
    }

}

@RequiresMod("mekanismultimate")
@Mixin(targets = "mekanism.ultimate.common.integration.mekanism.DynamicTankChemicalIntegration$DynamicTankTankView", remap = false)
class DynamicTankChemicalTank {

    @Shadow @Final private SynchronizedTankData data;

    @ModifyExpressionValue(method = "getCapacity", at = @At(value = "INVOKE", target = "Lmekanism/common/content/tank/DynamicTankChemicalHooks;getCapacity(I)J"))
    private long holdingChemicals(long capacity) {
        return (long) (capacity * MultiblockHolding.factor(data, MultiblockHolding.WALLS));
    }

}

@Mixin(value = BoilerUpdateProtocol.class, remap = false)
abstract class BoilerCoolants extends UpdateProtocol<SynchronizedBoilerData> {

    BoilerCoolants() {
        super(null);
    }

    @Definition(id = "capacityForVolume", method = "Lmekanism/common/content/boiler/BoilerCoolantSimulation;capacityForVolume(II)I")
    @Definition(id = "waterVolume", field = "Lmekanism/common/content/boiler/SynchronizedBoilerData;waterVolume:I")
    @Expression("capacityForVolume(?.waterVolume, ?)")
    @ModifyExpressionValue(method = "onFormed", at = @At("MIXINEXTRAS:EXPRESSION"))
    private int holdingHeated(int capacity) {
        return MultiblockHolding.multiply(capacity, MultiblockHolding.factor(structureFound, MultiblockHolding.LOWER));
    }

    @Definition(id = "capacityForVolume", method = "Lmekanism/common/content/boiler/BoilerCoolantSimulation;capacityForVolume(II)I")
    @Definition(id = "steamVolume", field = "Lmekanism/common/content/boiler/SynchronizedBoilerData;steamVolume:I")
    @Expression("capacityForVolume(?.steamVolume, ?)")
    @ModifyExpressionValue(method = "onFormed", at = @At("MIXINEXTRAS:EXPRESSION"))
    private int holdingCooled(int capacity) {
        return MultiblockHolding.multiply(capacity, MultiblockHolding.factor(structureFound, MultiblockHolding.UPPER));
    }

}

@Mixin(value = TileEntityBoilerCasing.class, remap = false)
abstract class BoilerCoolantHeat extends TileEntityMultiblock<SynchronizedBoilerData> {

    BoilerCoolantHeat() {
        super(null);
    }

    /** By all the walls, whosever they are. */
    @ModifyExpressionValue(method = "coolHeatedCoolant", at = @At(value = "INVOKE", target = "Lmekanism/common/content/boiler/BoilerCoolantSimulation;getTemperatureIncrease(Lmekanism/api/gas/GasCoolantRegistry$Coolant;IDI)D"))
    private double warmHolding(double temperature) {
        return temperature * structure.locations.size() / MultiblockRooms.countWalls(structure) / MultiblockHolding.factor(structure, MultiblockHolding.WALLS);
    }

}
