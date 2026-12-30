package dev.felnull.mekanismtweaks.bugfix.mixin.multiblock;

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
import mekanism.common.tile.TileEntitySolarEvaporationBlock;
import mekanism.common.tile.TileEntitySolarEvaporationController;
import net.minecraftforge.fluids.FluidTank;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.Set;
import java.util.stream.Collectors;

/** What a plant holds and how fast it works, by the size of its floor and what its blocks hold. Around what builds one of any size. */
@Mixin(value = TileEntitySolarEvaporationController.class, remap = false, priority = 1100)
public abstract class EvaporationPlantContents extends TileEntitySolarEvaporationBlock implements OpenTower.Sized {

    @Shadow public FluidTank inputTank, outputTank;
    @Shadow public Set<TileEntitySolarEvaporationBlock> tankParts;

    @Unique private int nin$length = 2, nin$width = 2;
    @Unique private double nin$walls = 1;

    @Shadow public abstract int getMaxFluid();

    @WrapMethod(method = "buildStructure")
    private boolean holdByBlocks(Operation<Boolean> original) {
        nin$setSize(2, 2);
        if (!original.call()) return false;
        nin$walls = MultiblockHolding.openWalls(worldObj, Coord4D.get(this), tankParts.stream().map(Coord4D::get).collect(Collectors.toSet()));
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
        outputTank.setCapacity(MultiblockHolding.multiply(TileEntitySolarEvaporationController.MAX_OUTPUT, nin$floors() * Holding.factor(this, MekanismTweaks.allowHoldingSalinationController)));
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

    @ModifyExpressionValue(method = "onUpdate", at = @At(value = "INVOKE", target = "Lmekanism/common/tile/TileEntitySolarEvaporationController;getTemperature()F"))
    private float evaporateFloor(float temperature) {
        return (float) (temperature * nin$floors() * nin$walls);
    }

    @ModifyConstant(method = "updateTemperature", constant = {@Constant(floatValue = 10000), @Constant(floatValue = 160000)})
    private float warmFloor(float ticks) {
        return (float) (ticks * nin$floors() * nin$walls);
    }

    @Inject(method = "getNetworkedData", at = @At(value = "INVOKE", target = "Lmekanism/common/tile/TileEntitySolarEvaporationBlock;getNetworkedData(Ljava/util/ArrayList;)Ljava/util/ArrayList;", shift = At.Shift.AFTER))
    private void sendFloor(ArrayList data, CallbackInfoReturnable<ArrayList> cir) {
        data.add(nin$length);
        data.add(nin$width);
        data.add(nin$walls);
    }

    @Inject(method = "handlePacketData", at = @At(value = "INVOKE", target = "Lmekanism/common/tile/TileEntitySolarEvaporationBlock;handlePacketData(Lio/netty/buffer/ByteBuf;)V", shift = At.Shift.AFTER))
    private void receiveFloor(ByteBuf dataStream, CallbackInfo ci) {
        if (!worldObj.isRemote) return;
        nin$length = dataStream.readInt();
        nin$width = dataStream.readInt();
        nin$walls = dataStream.readDouble();
    }

    @Inject(method = "handlePacketData", at = @At("TAIL"))
    private void sizeTanks(ByteBuf dataStream, CallbackInfo ci) {
        if (!worldObj.isRemote) return;
        inputTank.setCapacity(getMaxFluid());
        nin$sizeOutput();
    }

}
