package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding.tile;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.RequiresMod;
import dev.felnull.mekanismtweaks.enchant.Holding;
import dev.felnull.mekanismtweaks.enchant.MultiblockHolding;
import dev.felnull.mekanismtweaks.misc.FusionReactorState;
import dev.felnull.mekanismtweaks.misc.MultiblockRooms;
import dev.felnull.mekanismtweaks.misc.TurbineBlades;
import io.netty.buffer.ByteBuf;
import mekanism.api.TileNetworkList;
import mekanism.client.gui.GuiDynamicTank;
import mekanism.client.gui.GuiMekanismTile;
import mekanism.common.base.MultiblockFluidTank;
import mekanism.common.block.BlockBasic;
import mekanism.common.content.boiler.BoilerSteamTank;
import mekanism.common.content.boiler.BoilerTank;
import mekanism.common.content.boiler.BoilerUpdateProtocol;
import mekanism.common.content.boiler.BoilerWaterTank;
import mekanism.common.content.boiler.SynchronizedBoilerData;
import mekanism.common.content.tank.DynamicFluidTank;
import mekanism.common.content.tank.SynchronizedTankData;
import mekanism.common.content.tank.TankUpdateProtocol;
import mekanism.common.multiblock.SynchronizedData;
import mekanism.common.multiblock.UpdateProtocol;
import mekanism.common.tile.TileEntityBoilerCasing;
import mekanism.common.tile.TileEntityDynamicTank;
import mekanism.common.tile.TileEntityMultiblock;
import mekanism.common.tile.TileEntityPressureDisperser;
import mekanism.common.tile.TileEntitySuperheatingElement;
import mekanism.common.tile.TileEntityThermalEvaporationBlock;
import mekanism.common.tile.TileEntityThermalEvaporationController;
import mekanism.generators.common.FusionReactor;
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
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Collections;

@Mixin(value = SynchronizedData.class, remap = false)
public class MultiblockContents implements MultiblockHolding.Structure {

    @Unique private double[] nin$factors = {1, 1, 1, 1};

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
        if (structure == null) return;
        data.add(structure.volume);
        for (double factor : ((MultiblockHolding.Structure) structure).nin$getFactors()) data.add(factor);
    }

    @Inject(method = "handlePacketData", at = @At("TAIL"))
    private void receiveFactors(ByteBuf dataStream, CallbackInfo ci) {
        if (!FMLCommonHandler.instance().getEffectiveSide().isClient() || !clientHasStructure) return;
        structure.volume = dataStream.readInt();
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
class DynamicTankContents {

    @Definition(id = "volume", field = "Lmekanism/common/content/tank/SynchronizedTankData;volume:I")
    @Expression("this.volume * ?")
    @ModifyExpressionValue(method = "needsRenderUpdate", at = @At("MIXINEXTRAS:EXPRESSION"))
    private int holdingTank(int capacity) {
        return MultiblockHolding.tank((SynchronizedTankData) (Object) this);
    }

}

@Mixin(value = TankUpdateProtocol.class, remap = false)
abstract class DynamicTankHolding extends UpdateProtocol<SynchronizedTankData> {

    DynamicTankHolding() {
        super(null);
    }

    @Definition(id = "volume", field = "Lmekanism/common/content/tank/SynchronizedTankData;volume:I")
    @Expression("?.volume * ?")
    @ModifyExpressionValue(method = "onFormed", at = @At("MIXINEXTRAS:EXPRESSION"))
    private int holdingTank(int capacity) {
        return MultiblockHolding.tank(structureFound);
    }

}

@Mixin(value = TileEntityDynamicTank.class, remap = false)
abstract class DynamicTankCapacity extends TileEntityMultiblock<SynchronizedTankData> {

    DynamicTankCapacity() {
        super(null);
    }

    @Definition(id = "volume", field = "Lmekanism/common/content/tank/SynchronizedTankData;volume:I")
    @Expression("?.volume * ?")
    @ModifyExpressionValue(method = {"getNetworkedData", "manageInventory"}, at = @At("MIXINEXTRAS:EXPRESSION"))
    private int holdingTank(int capacity) {
        return MultiblockHolding.tank(structure);
    }

}

@Mixin(value = DynamicFluidTank.class, remap = false)
abstract class DynamicTankFluid extends MultiblockFluidTank<TileEntityDynamicTank> {

    DynamicTankFluid() {
        super(null);
    }

    @ModifyReturnValue(method = "getCapacity", at = @At("RETURN"))
    private int holdingTank(int capacity) {
        return multiblock.structure == null ? 0 : MultiblockHolding.tank(multiblock.structure);
    }

}

/** Filled by hand. */
@Mixin(value = BlockBasic.class, remap = false)
class DynamicTankBlock {

    @Definition(id = "volume", field = "Lmekanism/common/content/tank/SynchronizedTankData;volume:I")
    @Expression("?.volume * ?")
    @ModifyExpressionValue(method = "manageInventory", at = @At("MIXINEXTRAS:EXPRESSION"))
    private static int holdingTank(int capacity, @Local(argsOnly = true) TileEntityDynamicTank tileEntity) {
        return MultiblockHolding.tank(tileEntity.structure);
    }

}

@Mixin(value = GuiDynamicTank.class, remap = false)
abstract class DynamicTankScreen extends GuiMekanismTile<TileEntityDynamicTank> {

    DynamicTankScreen() {
        super(null, null);
    }

    @Definition(id = "clientCapacity", field = "Lmekanism/common/tile/TileEntityDynamicTank;clientCapacity:I")
    @Expression("?.clientCapacity / ?")
    @ModifyExpressionValue(method = "drawGuiContainerForegroundLayer", at = @At("MIXINEXTRAS:EXPRESSION"), remap = true)
    private int showVolume(int volume) {
        return tileEntity.structure == null ? volume : tileEntity.structure.volume;
    }

}

@Mixin(value = BoilerUpdateProtocol.class, remap = false)
abstract class BoilerHolding extends UpdateProtocol<SynchronizedBoilerData> {

    BoilerHolding() {
        super(null);
    }

    @Definition(id = "waterVolume", field = "Lmekanism/common/content/boiler/SynchronizedBoilerData;waterVolume:I")
    @Expression("?.waterVolume * ?")
    @ModifyExpressionValue(method = "onFormed", at = @At("MIXINEXTRAS:EXPRESSION"))
    private int holdingWater(int capacity) {
        return MultiblockHolding.water(structureFound);
    }

    @Definition(id = "steamVolume", field = "Lmekanism/common/content/boiler/SynchronizedBoilerData;steamVolume:I")
    @Expression("?.steamVolume * ?")
    @ModifyExpressionValue(method = "onFormed", at = @At("MIXINEXTRAS:EXPRESSION"))
    private int holdingSteam(int capacity) {
        return MultiblockHolding.steam(structureFound);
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
abstract class BoilerContents extends SynchronizedData<SynchronizedBoilerData> {

    @Definition(id = "temperature", field = "Lmekanism/common/content/boiler/SynchronizedBoilerData;temperature:D")
    @Expression("this.temperature - ?")
    @ModifyExpressionValue(method = "getHeatAvailable", at = @At("MIXINEXTRAS:EXPRESSION"))
    private double holdingHeat(double temperature) {
        return temperature * MultiblockHolding.factor(this, MultiblockHolding.WALLS);
    }

    @ModifyExpressionValue(method = "applyTemperatureChange", at = @At(value = "FIELD", target = "Lmekanism/common/content/boiler/SynchronizedBoilerData;heatToAbsorb:D", opcode = Opcodes.GETFIELD))
    private double warmHolding(double heat) {
        return heat / MultiblockHolding.factor(this, MultiblockHolding.WALLS);
    }

}

@Mixin(value = {BoilerWaterTank.class, BoilerSteamTank.class}, remap = false)
abstract class BoilerTankCapacity extends BoilerTank {

    BoilerTankCapacity() {
        super(null);
    }

    @ModifyReturnValue(method = "getCapacity", at = @At("RETURN"))
    private int holdingTank(int capacity) {
        return multiblock.structure == null ? 0 : (Object) this instanceof BoilerWaterTank ? MultiblockHolding.water(multiblock.structure) : MultiblockHolding.steam(multiblock.structure);
    }

}

@Mixin(value = TileEntityBoilerCasing.class, remap = false)
abstract class BoilerCapacity extends TileEntityMultiblock<SynchronizedBoilerData> {

    BoilerCapacity() {
        super(null);
    }

    @Definition(id = "waterVolume", field = "Lmekanism/common/content/boiler/SynchronizedBoilerData;waterVolume:I")
    @Expression("?.waterVolume * ?")
    @ModifyExpressionValue(method = "getNetworkedData", at = @At("MIXINEXTRAS:EXPRESSION"))
    private int holdingWater(int capacity) {
        return MultiblockHolding.water(structure);
    }

    @Definition(id = "steamVolume", field = "Lmekanism/common/content/boiler/SynchronizedBoilerData;steamVolume:I")
    @Expression("?.steamVolume * ?")
    @ModifyExpressionValue(method = {"getNetworkedData", "onUpdate"}, at = @At("MIXINEXTRAS:EXPRESSION"))
    private int holdingSteam(int capacity) {
        return MultiblockHolding.steam(structure);
    }

    /** Boiling cools the water by its heat. */
    @Definition(id = "getHeatEnthalpy", method = "Lmekanism/common/content/boiler/SynchronizedBoilerData;getHeatEnthalpy()D")
    @Expression("? * getHeatEnthalpy()")
    @ModifyExpressionValue(method = "onUpdate", at = @At("MIXINEXTRAS:EXPRESSION"))
    private double coolHolding(double heat) {
        return heat / MultiblockHolding.factor(structure, MultiblockHolding.WALLS);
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

    @ModifyReturnValue(method = "getEnergyCapacity", at = @At("RETURN"))
    private double holdingEnergy(double capacity) {
        return capacity * MultiblockHolding.factor(this, MultiblockHolding.WALLS);
    }

}
