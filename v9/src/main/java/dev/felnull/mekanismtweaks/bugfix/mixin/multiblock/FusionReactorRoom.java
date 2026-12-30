package dev.felnull.mekanismtweaks.bugfix.mixin.multiblock;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.RequiresMod;
import dev.felnull.mekanismtweaks.enchant.Holding;
import dev.felnull.mekanismtweaks.enchant.MultiblockHolding;
import dev.felnull.mekanismtweaks.misc.FusionBlocks;
import dev.felnull.mekanismtweaks.misc.FusionReactorState;
import dev.felnull.mekanismtweaks.misc.ReactorShape;
import dev.felnull.mekanismtweaks.misc.SealedRoom;
import io.netty.buffer.ByteBuf;
import mekanism.api.IHeatTransfer;
import mekanism.api.TileNetworkList;
import mekanism.api.gas.GasTank;
import mekanism.common.Mekanism;
import mekanism.common.network.PacketTileEntity.TileEntityMessage;
import mekanism.common.tile.prefab.TileEntityElectricBlock;
import mekanism.generators.client.gui.GuiReactorFuel;
import mekanism.generators.common.FusionReactor;
import mekanism.generators.common.tile.reactor.TileEntityReactorBlock;
import mekanism.generators.common.tile.reactor.TileEntityReactorController;
import mekanism.generators.common.tile.reactor.TileEntityReactorPort;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fluids.FluidTank;
import net.minecraftforge.fml.common.FMLCommonHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Any sealed room with one controller in its walls makes a reactor, or only one as Mekanism's without UnlimitFusionReactor. Rooms may share walls. */
@RequiresMod("mekanismgenerators")
@Mixin(value = FusionReactor.class, remap = false)
abstract class FusionReactorRoom implements FusionReactorState {

    @Shadow public TileEntityReactorController controller;
    @Shadow public Set<TileEntityReactorBlock> reactorBlocks;
    @Shadow public Set<IHeatTransfer> heatTransfers;
    @Shadow public int injectionRate;
    @Shadow public boolean updatedThisTick, formed;

    @Shadow public abstract void unformMultiblock(boolean keepBurning);

    @Shadow public abstract void setInjectionRate(int rate);

    @Unique
    private ReactorShape nin$shape() {
        return controller == null ? null : ((ReactorShape.Owner) controller).nin$getShape();
    }

    @WrapMethod(method = "formMultiblock")
    private void findRoom(boolean keepBurning, Operation<Void> original) {
        if (controller != null && controller.getWorld() != null) nin$form(new FusionBlocks(controller), keepBurning);
    }

    @Override
    public void nin$form(FusionBlocks blocks, boolean keepBurning) {
        World world = controller.getWorld();
        updatedThisTick = true;
        SealedRoom room = blocks.roomOf(controller);
        if (room == null) {
            unformMultiblock(keepBurning);
            return;
        }

        Set<TileEntityReactorBlock> found = new LinkedHashSet<>();
        double walls = 0;
        for (int[] wall : room.walls) {
            TileEntityReactorBlock block = (TileEntityReactorBlock) world.getTileEntity(new BlockPos(wall[0], wall[1], wall[2]));
            found.add(block);
            walls += MultiblockHolding.wall(block);
        }
        for (int[] wall : room.added) {
            TileEntityReactorBlock block = (TileEntityReactorBlock) world.getTileEntity(new BlockPos(wall[0], wall[1], wall[2]));
            if (block.getReactor() == null || block.getReactor() == (Object) this || !block.getReactor().isFormed()) found.add(block);
        }
        for (TileEntityReactorBlock block : reactorBlocks) if (!found.contains(block)) ((FusionReactorState.Wall) block).nin$leave((FusionReactor) (Object) this);
        reactorBlocks.clear();
        heatTransfers.clear();
        reactorBlocks.addAll(found);
        for (TileEntityReactorBlock block : found) if (((FusionReactorState.Wall) block).nin$join((FusionReactor) (Object) this) && block instanceof TileEntityReactorPort) heatTransfers.add((TileEntityReactorPort) block);

        nin$reshape(ReactorShape.of(ReactorShape.Base.FUSION, room), walls / room.walls.size());
        formed = true;
        if (!world.isRemote) Mekanism.packetHandler.sendToDimension(new TileEntityMessage(controller), world.provider.getDimension());
    }

    @WrapOperation(method = "unformMultiblock", at = @At(value = "INVOKE", target = "Lmekanism/generators/common/tile/reactor/TileEntityReactorBlock;setReactor(Lmekanism/generators/common/FusionReactor;)V"))
    private void leave(TileEntityReactorBlock block, FusionReactor none, Operation<Void> original) {
        ((FusionReactorState.Wall) block).nin$leave((FusionReactor) (Object) this);
    }

    @Override
    public void nin$take(ReactorShape shape, double walls) {
        if (controller.getWorld().isRemote && nin$shape() != null) return; // The server's.
        ((ReactorShape.Owner) controller).nin$setShape(shape.holding(walls, Holding.factor(controller, MekanismTweaks.allowHoldingReactorController)));
        if (!controller.getWorld().isRemote) setInjectionRate(injectionRate);
    }

    /** The casing's heat capacity is 1 in Mekanism's, and its heat no more than what it has. */
    @ModifyExpressionValue(method = {"transferHeat", "applyTemperatureChange"}, at = @At(value = "FIELD", target = "Lmekanism/generators/common/FusionReactor;caseHeatCapacity:D"))
    private double heatWalls(double heatCapacity) {
        return heatCapacity * ReactorShape.contents(nin$shape());
    }

    @ModifyVariable(method = "setInjectionRate", at = @At("HEAD"), argsOnly = true)
    private int limitToFuel(int rate) {
        return Math.min(rate, nin$getMaxInjection());
    }

    @WrapOperation(method = "setInjectionRate", at = @At(value = "INVOKE", target = "Lnet/minecraftforge/fluids/FluidTank;setCapacity(I)V"))
    private void holdByWalls(FluidTank tank, int capacity, Operation<Void> original) {
        original.call(tank, MultiblockHolding.multiply(capacity, ReactorShape.contents(nin$shape())));
    }

    @Override
    public int nin$getMaxInjection() {
        return nin$shape() == null ? FusionReactor.MAX_INJECTION : Math.max(2, MultiblockHolding.multiply(FusionReactor.MAX_INJECTION, nin$shape().getFuel()) & ~1);
    }

}

@RequiresMod("mekanismgenerators")
@Mixin(value = TileEntityReactorBlock.class, remap = false)
abstract class FusionReactorWall extends TileEntityElectricBlock implements FusionReactorState.Wall {

    @Unique private final Set<FusionReactor> nin$reactors = new LinkedHashSet<>();

    FusionReactorWall() {
        super(null, 0);
    }

    @Shadow public abstract FusionReactor getReactor();

    @Shadow public abstract void setReactor(FusionReactor reactor);

    @Shadow public abstract void updateController();

    @Override
    public boolean nin$join(FusionReactor reactor) {
        nin$reactors.add(reactor);
        if (getReactor() != reactor && (getReactor() == null || !getReactor().isFormed())) setReactor(reactor);
        return getReactor() == reactor;
    }

    @Override
    public void nin$leave(FusionReactor reactor) {
        nin$reactors.remove(reactor);
        if (getReactor() != reactor) return;
        FusionReactor next = nin$reactors.isEmpty() ? null : nin$reactors.iterator().next();
        setReactor(next);
        if (next != null && (Object) this instanceof TileEntityReactorPort) next.heatTransfers.add((TileEntityReactorPort) (Object) this);
    }

    @Override
    public List<FusionReactor> nin$getReactors() {
        return nin$reactors.isEmpty() ? Collections.singletonList(getReactor()) : new ArrayList<>(nin$reactors);
    }

    @WrapOperation(method = "invalidate", at = @At(value = "INVOKE", target = "Lmekanism/generators/common/FusionReactor;formMultiblock(Z)V", remap = false), remap = true)
    private void breakShared(FusionReactor reactor, boolean keepBurning, Operation<Void> original) {
        nin$formAll(keepBurning);
    }

    @WrapOperation(method = {"onChunkUnload", "onAdded"}, at = @At(value = "INVOKE", target = "Lmekanism/generators/common/FusionReactor;formMultiblock(Z)V"))
    private void formShared(FusionReactor reactor, boolean keepBurning, Operation<Void> original) {
        nin$formAll(keepBurning);
    }

    /** Every reactor it is in the walls of. */
    @Unique
    private void nin$formAll(boolean keepBurning) {
        for (FusionReactor reactor : nin$getReactors()) reactor.formMultiblock(keepBurning);
    }

    /** The reactors it touches or now hangs on form, those that have again. */
    @WrapMethod(method = "updateController")
    private void findControllers(Operation<Void> original) {
        FusionBlocks blocks = new FusionBlocks((TileEntityReactorBlock) (Object) this);
        for (TileEntityReactorController controller : blocks.controllers) {
            if (controller.isFormed()) {
                SealedRoom room = blocks.roomOf(controller);
                if (room != null && room.added.stream().noneMatch(block -> pos.equals(new BlockPos(block[0], block[1], block[2])))) continue;
            }
            if (controller.getReactor() == null) controller.setReactor(new FusionReactor(controller));
            ((FusionReactorState) controller.getReactor()).nin$form(blocks, true);
        }
    }

}

@RequiresMod("mekanismgenerators")
@Mixin(value = TileEntityReactorController.class, remap = false)
abstract class FusionReactorContents extends TileEntityReactorBlock implements ReactorShape.Owner {

    @Shadow public AxisAlignedBB box;
    @Shadow public GasTank deuteriumTank, tritiumTank, fuelTank;
    @Unique private ReactorShape nin$shape;

    @Override
    public ReactorShape nin$getShape() {
        return nin$shape;
    }

    @Override
    public void nin$setShape(ReactorShape shape) {
        nin$shape = shape;
        box = null;
        int fuel = shape == null ? TileEntityReactorController.MAX_FUEL : MultiblockHolding.multiply(TileEntityReactorController.MAX_FUEL, shape.getFuel());
        for (GasTank tank : new GasTank[]{deuteriumTank, tritiumTank, fuelTank}) tank.setMaxGas(fuel);
    }

    /** Before the contents, which its capacities limit. */
    @Inject(method = "readFromNBT", at = @At("HEAD"), remap = true)
    private void readShape(NBTTagCompound tag, CallbackInfo ci) {
        nin$setShape(ReactorShape.read(ReactorShape.Base.FUSION, tag));
    }

    @Inject(method = "writeToNBT", at = @At("HEAD"), remap = true)
    private void writeShape(NBTTagCompound tag, CallbackInfoReturnable<NBTTagCompound> cir) {
        if (nin$shape != null) nin$shape.write(tag);
    }

    @Inject(method = "getNetworkedData", at = @At(value = "INVOKE", target = "Lmekanism/generators/common/tile/reactor/TileEntityReactorBlock;getNetworkedData(Lmekanism/api/TileNetworkList;)Lmekanism/api/TileNetworkList;", shift = At.Shift.AFTER))
    private void sendShape(TileNetworkList data, CallbackInfoReturnable<TileNetworkList> cir) {
        data.add(nin$shape != null);
        if (nin$shape != null) for (double value : nin$shape.toValues()) data.add(value);
    }

    @Inject(method = "handlePacketData", at = @At(value = "INVOKE", target = "Lmekanism/generators/common/tile/reactor/TileEntityReactorBlock;handlePacketData(Lio/netty/buffer/ByteBuf;)V", shift = At.Shift.AFTER))
    private void receiveShape(ByteBuf dataStream, CallbackInfo ci) {
        if (!FMLCommonHandler.instance().getEffectiveSide().isClient()) return;
        nin$setShape(dataStream.readBoolean() ? ReactorShape.read(ReactorShape.Base.FUSION, dataStream::readDouble) : null);
    }

    @Override
    public double getMaxEnergy() {
        return super.getMaxEnergy() * ReactorShape.contents(nin$shape);
    }

}

@RequiresMod("mekanismgenerators")
@Mixin(value = GuiReactorFuel.class, remap = false)
class FusionReactorRate {

    @ModifyArg(method = "initGui", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiTextField;setMaxStringLength(I)V"), remap = true)
    private int typeAnyRate(int length) {
        return 32;
    }

    @WrapOperation(method = "setInjection", at = @At(value = "INVOKE", target = "Ljava/lang/Integer;parseInt(Ljava/lang/String;)I"))
    private int readAnyRate(String text, Operation<Integer> original) {
        return new BigInteger(text).min(BigInteger.valueOf(Integer.MAX_VALUE)).intValue();
    }

}
