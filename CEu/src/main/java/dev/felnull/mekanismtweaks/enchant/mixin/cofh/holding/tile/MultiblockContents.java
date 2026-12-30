package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding.tile;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.RequiresMod;
import dev.felnull.mekanismtweaks.enchant.Holding;
import dev.felnull.mekanismtweaks.enchant.MultiblockHolding;
import dev.felnull.mekanismtweaks.misc.FusionReactorState;
import dev.felnull.mekanismtweaks.misc.MultiblockRooms;
import dev.felnull.mekanismtweaks.misc.TurbineBlades;
import io.netty.buffer.ByteBuf;
import mekanism.api.TileNetworkList;
import mekanism.api.heat.HeatAPI;
import mekanism.common.base.MultiblockFluidTank;
import mekanism.common.base.MultiblockGasTank;
import mekanism.common.config.MekanismConfig;
import mekanism.common.content.boiler.BoilerUpdateProtocol;
import mekanism.common.content.boiler.SynchronizedBoilerData;
import mekanism.common.content.tank.DynamicFluidTank;
import mekanism.common.content.tank.DynamicGasTank;
import mekanism.common.content.tank.SynchronizedTankData;
import mekanism.common.content.tank.TankUpdateProtocol;
import mekanism.common.multiblock.SynchronizedData;
import mekanism.common.multiblock.UpdateProtocol;
import mekanism.common.tile.TileEntityPressureDisperser;
import mekanism.common.tile.TileEntitySuperheatingElement;
import mekanism.common.tile.multiblock.TileEntityDynamicTank;
import mekanism.common.tile.multiblock.TileEntityMultiblock;
import mekanism.common.tile.multiblock.TileEntityThermalEvaporationBlock;
import mekanism.common.tile.multiblock.TileEntityThermalEvaporationController;
import mekanism.generators.common.FusionReactor;
import mekanism.generators.common.content.fission.FissionReactorUpdateProtocol;
import mekanism.generators.common.content.fission.SynchronizedFissionData;
import mekanism.generators.common.content.turbine.SynchronizedTurbineData;
import mekanism.generators.common.content.turbine.TurbineUpdateProtocol;
import mekanism.generators.common.tile.reactor.TileEntityReactorBlock;
import mekanism.generators.common.tile.turbine.TileEntityElectromagneticCoil;
import mekanism.generators.common.tile.turbine.TileEntitySaturatingCondenser;
import mekanism.generators.common.tile.turbine.TileEntityTurbineRotor;
import mekanism.generators.common.tile.turbine.TileEntityTurbineVent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.FMLCommonHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Collections;

@Mixin(value = SynchronizedData.class, remap = false)
public class MultiblockContents implements MultiblockHolding.Structure {

    @Unique private double[] nin$factors = {1, 1, 1, 1, 1, 1};

    @Override
    public double[] nin$getFactors() {
        return nin$factors;
    }

    @Override
    public void nin$setFactors(double[] factors) {
        nin$factors = factors;
    }

}

@Mixin(value = TileEntityMultiblock.class, remap = false)
abstract class MultiblockContentsSync implements MultiblockHolding.Member {

    @Shadow public SynchronizedData<?> structure;
    @Shadow public boolean clientHasStructure;

    @Shadow public abstract void doUpdate();

    @Override
    public void nin$formAgain() {
        if (MultiblockRooms.update((TileEntityMultiblock<?>) (Object) this, true)) return;
        if (structure != null) structure.didTick = false;
        doUpdate();
    }

    @Inject(method = "getNetworkedData", at = @At("RETURN"))
    private void sendFactors(TileNetworkList data, CallbackInfoReturnable<TileNetworkList> cir) {
        if (structure != null) for (double factor : ((MultiblockHolding.Structure) structure).nin$getFactors()) data.add(factor);
    }

    @Inject(method = "handlePacketData", at = @At("TAIL"))
    private void receiveFactors(ByteBuf dataStream, CallbackInfo ci) {
        if (!FMLCommonHandler.instance().getEffectiveSide().isClient() || !clientHasStructure) return;
        double[] factors = ((MultiblockHolding.Structure) structure).nin$getFactors();
        for (int of = 0; of < factors.length; of++) factors[of] = dataStream.readDouble();
    }

}

@Mixin(value = TileEntityThermalEvaporationBlock.class, remap = false)
abstract class EvaporationPlantMember implements MultiblockHolding.Member {

    @Shadow public abstract TileEntityThermalEvaporationController getController();

    @Shadow public abstract void updateController();

    @Override
    public void nin$formAgain() {
        TileEntityThermalEvaporationController controller = getController();
        if (controller == null) updateController();
        else {
            controller.updatedThisTick = false;
            controller.onNeighborChange(null);
        }
    }

}

@RequiresMod("mekanismgenerators")
@Mixin(value = TileEntityReactorBlock.class, remap = false)
abstract class FusionReactorMember implements MultiblockHolding.Member {

    @Shadow public abstract FusionReactor getReactor();

    @Shadow public abstract void updateController();

    @Override
    public void nin$formAgain() {
        if (getReactor() == null) updateController();
        else for (FusionReactor reactor : (Object) this instanceof FusionReactorState.Wall ? ((FusionReactorState.Wall) this).nin$getReactors() : Collections.singletonList(getReactor())) reactor.formMultiblock(true);
    }

}

@Mixin(value = SynchronizedTankData.class, remap = false)
abstract class DynamicTankContents extends SynchronizedData<SynchronizedTankData> {

    @Definition(id = "volume", field = "Lmekanism/common/content/tank/SynchronizedTankData;volume:I")
    @Expression("this.volume * ?")
    @ModifyExpressionValue(method = {"getFluidCapacity", "getGasCapacity", "needsRenderUpdate"}, at = @At("MIXINEXTRAS:EXPRESSION"))
    private int holdingTank(int capacity) {
        return MultiblockHolding.multiply((double) volume * TankUpdateProtocol.FLUID_PER_TANK, MultiblockHolding.factor(this, MultiblockHolding.WALLS));
    }

}

@Mixin(value = TileEntityDynamicTank.class, remap = false)
abstract class DynamicTankCapacity extends TileEntityMultiblock<SynchronizedTankData> {

    DynamicTankCapacity() {
        super(null);
    }

    @Definition(id = "volume", field = "Lmekanism/common/content/tank/SynchronizedTankData;volume:I")
    @Expression("?.volume * ?")
    @ModifyExpressionValue(method = {"getNetworkedData", "invoke"}, at = @At("MIXINEXTRAS:EXPRESSION"))
    private int holdingTank(int capacity) {
        return structure.getFluidCapacity();
    }

}

@Mixin(value = DynamicFluidTank.class, remap = false)
abstract class DynamicTankFluid extends MultiblockFluidTank<TileEntityDynamicTank> {

    DynamicTankFluid() {
        super(null);
    }

    @ModifyReturnValue(method = "getCapacity", at = @At("RETURN"))
    private int holdingTank(int capacity) {
        return multiblock.structure == null ? 0 : multiblock.structure.getFluidCapacity();
    }

}

@Mixin(value = DynamicGasTank.class, remap = false)
abstract class DynamicTankGas extends MultiblockGasTank<TileEntityDynamicTank> {

    DynamicTankGas() {
        super(null);
    }

    @ModifyReturnValue(method = "getMaxGas", at = @At("RETURN"))
    private int holdingTank(int capacity) {
        return multiblock.structure == null ? 0 : multiblock.structure.getGasCapacity();
    }

}

@Mixin(value = BoilerUpdateProtocol.class, remap = false)
abstract class BoilerHolding extends UpdateProtocol<SynchronizedBoilerData> {

    BoilerHolding() {
        super(null);
    }

    /** The dispersers are the floor of the steam's room and the ceiling of the water's. */
    @ModifyReturnValue(method = "canForm", at = @At("RETURN"))
    private boolean countHolding(boolean formed, SynchronizedBoilerData structure) {
        if (!formed) return false;
        World world = pointer.getWorld();
        MultiblockHolding.averageRooms(world, structure, structure.upperRenderLocation.y - 1);
        structure.superheatingElements = MultiblockHolding.multiply(MultiblockHolding.count(world, structure.internalLocations, TileEntitySuperheatingElement.class, MekanismTweaks.allowHoldingSteamParts), 1);
        return true;
    }

}

/** More water and steam take as much more heat, or the boiler would come to a boil as soon as ever. */
@Mixin(value = SynchronizedBoilerData.class, remap = false)
class BoilerContents {

    @ModifyReturnValue(method = {"getWaterCapacity", "getInputGasCapacity"}, at = @At("RETURN"))
    private int holdingWater(int capacity) {
        return MultiblockHolding.multiply(capacity, MultiblockHolding.factor(this, MultiblockHolding.LOWER));
    }

    @ModifyReturnValue(method = {"getSteamCapacity", "getOutputGasCapacity"}, at = @At("RETURN"))
    private int holdingSteam(int capacity) {
        return MultiblockHolding.multiply(capacity, MultiblockHolding.factor(this, MultiblockHolding.UPPER));
    }

    @ModifyExpressionValue(method = "updateHeatCapacity", at = @At(value = "INVOKE", target = "Lmekanism/api/heat/HeatAPI;multiplyHeat(DD)D"))
    private double holdingHeat(double capacity) {
        return HeatAPI.multiplyHeat(capacity, MultiblockHolding.factor(this, MultiblockHolding.WALLS));
    }

}

@RequiresMod("mekanismgenerators")
@Mixin(value = TurbineUpdateProtocol.class, remap = false)
abstract class TurbineHolding extends UpdateProtocol<SynchronizedTurbineData> {

    TurbineHolding() {
        super(null);
    }

    @ModifyReturnValue(method = "canForm", at = @At("RETURN"))
    private boolean countHolding(boolean formed, SynchronizedTurbineData structure) {
        if (!formed) return false;
        World world = pointer.getWorld();
        MultiblockHolding.averageRooms(world, structure, structure.complex.y);
        ((MultiblockHolding.Structure) structure).nin$getFactors()[MultiblockHolding.DISPERSERS] = MultiblockHolding.count(world, innerNodes, TileEntityPressureDisperser.class, MekanismTweaks.allowHoldingSteamParts) / structure.getDispersers();
        structure.vents = MultiblockHolding.multiply(MultiblockHolding.count(world, structure.locations, TileEntityTurbineVent.class, MekanismTweaks.allowHoldingSteamParts), 1);
        structure.coils = MultiblockHolding.multiply(MultiblockHolding.count(world, innerNodes, TileEntityElectromagneticCoil.class, MekanismTweaks.allowHoldingSteamParts), 1);
        structure.condensers = MultiblockHolding.multiply(MultiblockHolding.count(world, innerNodes, TileEntitySaturatingCondenser.class, MekanismTweaks.allowHoldingSteamParts), 1);
        return true;
    }

    /** Longer blades need the room, and with Mekanism's formula count as more. */
    @ModifyReturnValue(method = "canForm", at = @At("RETURN"))
    private boolean fitBlades(boolean formed, SynchronizedTurbineData structure) {
        if (!formed) return false;
        int floor = structure.minLocation.y + 1;
        double blades = 0;
        for (int y = floor; y < structure.complex.y; y++) {
            TileEntityTurbineRotor rotor = (TileEntityTurbineRotor) pointer.getWorld().getTileEntity(new BlockPos(structure.complex.x, y, structure.complex.z));
            double times = Math.sqrt(Holding.factor(rotor, MekanismTweaks.allowHoldingSteamParts));
            if (times > 1 && rotor.getHousedBlades() > 0 && TurbineBlades.length((y - floor) * 2 + rotor.getHousedBlades() - 1, times) > Math.min(structure.volLength - 2, structure.volWidth - 2) / 2F) return false;
            blades += rotor.getHousedBlades() * times * times;
        }
        if (!TurbineBlades.isSwept(structure)) structure.blades = MultiblockHolding.multiply(blades, 1);
        return true;
    }

}

@RequiresMod("mekanismgenerators")
@Mixin(value = SynchronizedTurbineData.class, remap = false)
class TurbineContents {

    @Shadow public int lowerVolume, condensers;

    @ModifyReturnValue(method = "getDispersers", at = @At("RETURN"))
    private int holdingDispersers(int dispersers) {
        return MultiblockHolding.multiply(dispersers, MultiblockHolding.factor(this, MultiblockHolding.DISPERSERS));
    }

    @ModifyReturnValue(method = "getFluidCapacity", at = @At("RETURN"))
    private int holdingSteam(int capacity) {
        return MultiblockHolding.multiply((double) lowerVolume * TurbineUpdateProtocol.FLUID_PER_TANK, MultiblockHolding.factor(this, MultiblockHolding.LOWER));
    }

    @ModifyReturnValue(method = "getVentWaterCapacity", at = @At("RETURN"))
    private int holdingWater(int capacity) {
        return MultiblockHolding.multiply(condensers, MekanismConfig.current().generators.condenserRate.val());
    }

    @ModifyReturnValue(method = "getEnergyCapacity", at = @At("RETURN"))
    private double holdingEnergy(double capacity) {
        return capacity * MultiblockHolding.factor(this, MultiblockHolding.WALLS);
    }

}

@RequiresMod("mekanismgenerators")
@Mixin(value = FissionReactorUpdateProtocol.class, remap = false)
abstract class FissionReactorHolding extends UpdateProtocol<SynchronizedFissionData> {

    FissionReactorHolding() {
        super(null);
    }

    /** A column burns what its rods release, up to what its control rod can hold back of each. */
    @ModifyReturnValue(method = "canForm", at = @At("RETURN"))
    private boolean countHolding(boolean formed, SynchronizedFissionData structure) {
        if (!formed) return false;
        World world = pointer.getWorld();
        double fuel = 0, burn = 0;
        for (SynchronizedFissionData.FormedAssembly column : structure.assemblies) {
            double rods = 0;
            for (int y = 0; y < column.height; y++) rods += Holding.factor(column.start.translate(0, y, 0).getTileEntity(world), MekanismTweaks.allowHoldingFissionFuel);
            fuel += rods;
            burn += Math.min(rods, column.height * Holding.factor(column.start.translate(0, column.height, 0).getTileEntity(world), MekanismTweaks.allowHoldingFissionFuel));
        }
        double[] factors = ((MultiblockHolding.Structure) structure).nin$getFactors();
        factors[MultiblockHolding.FUEL] = fuel / structure.fuelAssemblies;
        factors[MultiblockHolding.BURN] = burn / structure.fuelAssemblies;
        return true;
    }

}

@RequiresMod("mekanismgenerators")
@Mixin(value = SynchronizedFissionData.class, remap = false)
class FissionReactorContents {

    @ModifyExpressionValue(method = {"getCoolantCapacity", "getSteamCapacity", "updateCapacities"}, at = @At(value = "INVOKE", target = "Lmekanism/generators/common/content/fission/SynchronizedFissionData;scaledCapacity(II)I"))
    private int holdingCoolant(int capacity) {
        return MultiblockHolding.multiply(capacity, MultiblockHolding.factor(this, MultiblockHolding.WALLS));
    }

    @ModifyArg(method = "updateCapacities", at = @At(value = "INVOKE", target = "Ljava/lang/Math;min(JJ)J"), index = 1)
    private long holdingFuel(long rawFuelCapacity) {
        return (long) (rawFuelCapacity * MultiblockHolding.factor(this, MultiblockHolding.FUEL));
    }

    @ModifyExpressionValue(method = "updateHeatCapacity", at = @At(value = "INVOKE", target = "Lmekanism/api/heat/HeatAPI;multiplyHeat(DD)D"))
    private double holdingHeat(double capacity) {
        return HeatAPI.multiplyHeat(capacity, MultiblockHolding.factor(this, MultiblockHolding.WALLS));
    }

    @ModifyReturnValue(method = "getMaxBurnRate", at = @At("RETURN"))
    private double holdingBurn(double rate) {
        return HeatAPI.multiplyHeat(rate, MultiblockHolding.factor(this, MultiblockHolding.BURN));
    }

}
