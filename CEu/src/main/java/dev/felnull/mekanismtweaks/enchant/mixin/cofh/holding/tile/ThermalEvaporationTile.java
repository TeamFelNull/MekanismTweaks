package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding.tile;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.enchant.Holding;
import dev.felnull.mekanismtweaks.enchant.MultiblockHolding;
import io.netty.buffer.ByteBuf;
import mekanism.api.Coord4D;
import mekanism.api.TileNetworkList;
import mekanism.common.tile.multiblock.TileEntityThermalEvaporationBlock;
import mekanism.common.tile.multiblock.TileEntityThermalEvaporationController;
import net.minecraftforge.fml.common.FMLCommonHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Set;
import java.util.function.IntSupplier;

/** The Holding of a Thermal Evaporation Plant's walls multiplies what its height raises: the input tank, the production and the heat capacity. The controller's own multiplies the output tank, which is of a size. */
@Mixin(value = TileEntityThermalEvaporationController.class, remap = false)
public abstract class ThermalEvaporationTile extends TileEntityThermalEvaporationBlock implements MultiblockHolding.Plant {

    @Shadow public Set<Coord4D> tankParts;
    @Unique private double nin$walls = 1;

    @Override
    public double nin$averageWalls() {
        return nin$walls = MultiblockHolding.openWalls(world, Coord4D.get(this), tankParts);
    }

    @ModifyExpressionValue(method = "buildStructure", at = @At(value = "INVOKE", target = "Lmekanism/common/tile/multiblock/TileEntityThermalEvaporationController;getEvaporationHeatCapacity(I)D"))
    private double holdingHeatCapacity(double original) {
        return original * nin$averageWalls();
    }

    @ModifyReturnValue(method = "getMaxFluid", at = @At("RETURN"))
    private int holdingInputTank(int original) {
        return MultiblockHolding.multiply(original, nin$walls);
    }

    @ModifyArg(method = "<init>", at = @At(value = "INVOKE", target = "Lmekanism/common/capabilities/fluid/VariableCapacityFluidTank;output(Ljava/util/function/IntSupplier;Ljava/util/function/Predicate;Lmekanism/api/IContentsListener;)Lmekanism/common/capabilities/fluid/VariableCapacityFluidTank;"))
    private IntSupplier holdingOutputTank(IntSupplier capacity) {
        return () -> MultiblockHolding.multiply(capacity.getAsInt(), Holding.factor(this, MekanismTweaks.allowHoldingSalinationController));
    }

    @ModifyReturnValue(method = "getProductionRate", at = @At("RETURN"))
    private double holdingProduction(double original) {
        return original * nin$walls;
    }

    @Inject(method = "getNetworkedData", at = @At(value = "INVOKE", target = "Lmekanism/common/tile/multiblock/TileEntityThermalEvaporationBlock;getNetworkedData(Lmekanism/api/TileNetworkList;)Lmekanism/api/TileNetworkList;", shift = At.Shift.AFTER))
    private void sendWalls(TileNetworkList data, CallbackInfoReturnable<TileNetworkList> cir) {
        data.add(nin$walls);
    }

    @Inject(method = "handlePacketData", at = @At(value = "INVOKE", target = "Lmekanism/common/tile/multiblock/TileEntityThermalEvaporationBlock;handlePacketData(Lio/netty/buffer/ByteBuf;)V", shift = At.Shift.AFTER))
    private void receiveWalls(ByteBuf dataStream, CallbackInfo ci) {
        if (FMLCommonHandler.instance().getEffectiveSide().isClient()) nin$walls = dataStream.readDouble();
    }

}
