package dev.felnull.mekanismtweaks.bugfix.mixin.multiblock;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.enchant.Holding;
import dev.felnull.mekanismtweaks.enchant.MultiblockHolding;
import dev.felnull.mekanismtweaks.misc.OpenTower;
import io.netty.buffer.ByteBuf;
import mekanism.api.Coord4D;
import mekanism.api.TileNetworkList;
import mekanism.common.tile.TileEntityThermalEvaporationBlock;
import mekanism.common.tile.TileEntityThermalEvaporationController;
import net.minecraftforge.fluids.FluidTank;
import net.minecraftforge.fml.common.FMLCommonHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Set;

/** What a plant holds and how fast it works, by the size of its floor and what its blocks hold. Around what builds one of any size. */
@Mixin(value = TileEntityThermalEvaporationController.class, remap = false, priority = 1100)
public abstract class EvaporationPlantContents extends TileEntityThermalEvaporationBlock implements OpenTower.Sized {

    @Shadow public FluidTank inputTank, outputTank;
    @Shadow public Set<Coord4D> tankParts;

    @Unique private int nin$length = 2, nin$width = 2;
    @Unique private double nin$walls = 1;

    @Shadow public abstract int getMaxFluid();

    @WrapMethod(method = "buildStructure")
    private boolean holdByBlocks(Operation<Boolean> original) {
        nin$setSize(2, 2);
        if (!original.call()) return false;
        nin$walls = MultiblockHolding.openWalls(world, Coord4D.get(this), tankParts);
        nin$sizeOutput();
        return true;
    }

    @Override
    public void nin$setSize(int length, int width) {
        nin$length = length;
        nin$width = width;
    }

    /** How many floors of Mekanism's plant there would be in its. */
    @Unique
    private double nin$floors() {
        return nin$length * nin$width / 4.0;
    }

    @Unique
    private void nin$sizeOutput() {
        outputTank.setCapacity(MultiblockHolding.multiply(TileEntityThermalEvaporationController.MAX_OUTPUT, nin$floors() * Holding.factor(this, MekanismTweaks.allowHoldingSalinationController)));
    }

    @Override
    public int nin$getLength() {
        return nin$length;
    }

    @Override
    public int nin$getWidth() {
        return nin$width;
    }

    @ModifyReturnValue(method = "getMaxFluid", at = @At("RETURN"))
    private int holdByFloor(int capacity) {
        return MultiblockHolding.multiply(capacity, nin$floors() * nin$walls);
    }

    @Definition(id = "height", field = "Lmekanism/common/tile/TileEntityThermalEvaporationController;height:I")
    @Expression("(float) this.height / 18.0")
    @ModifyExpressionValue(method = "onUpdate", at = @At("MIXINEXTRAS:EXPRESSION"))
    private float evaporateFloor(float rate) {
        return (float) (rate * nin$floors() * nin$walls);
    }

    @Definition(id = "height", field = "Lmekanism/common/tile/TileEntityThermalEvaporationController;height:I")
    @Expression("(float) this.height")
    @ModifyExpressionValue(method = "updateTemperature", at = @At("MIXINEXTRAS:EXPRESSION"))
    private float warmFloor(float heatCapacity) {
        return (float) (heatCapacity * nin$floors() * nin$walls);
    }

    @Inject(method = "getNetworkedData", at = @At(value = "INVOKE", target = "Lmekanism/common/tile/TileEntityThermalEvaporationBlock;getNetworkedData(Lmekanism/api/TileNetworkList;)Lmekanism/api/TileNetworkList;", shift = At.Shift.AFTER))
    private void sendFloor(TileNetworkList data, CallbackInfoReturnable<TileNetworkList> cir) {
        data.add(nin$length);
        data.add(nin$width);
        data.add(nin$walls);
    }

    @Inject(method = "handlePacketData", at = @At(value = "INVOKE", target = "Lmekanism/common/tile/TileEntityThermalEvaporationBlock;handlePacketData(Lio/netty/buffer/ByteBuf;)V", shift = At.Shift.AFTER))
    private void receiveFloor(ByteBuf dataStream, CallbackInfo ci) {
        if (!FMLCommonHandler.instance().getEffectiveSide().isClient()) return;
        nin$length = dataStream.readInt();
        nin$width = dataStream.readInt();
        nin$walls = dataStream.readDouble();
    }

    @Inject(method = "handlePacketData", at = @At("TAIL"))
    private void sizeTanks(ByteBuf dataStream, CallbackInfo ci) {
        if (!FMLCommonHandler.instance().getEffectiveSide().isClient()) return;
        inputTank.setCapacity(getMaxFluid());
        nin$sizeOutput();
    }

}
