package dev.felnull.mekanismtweaks.bugfix.mixin.multiblock;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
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
import mekanism.api.IContentsListener;
import mekanism.api.TileNetworkList;
import mekanism.api.gas.Gas;
import mekanism.api.heat.HeatAPI;
import mekanism.common.Mekanism;
import mekanism.common.capabilities.gas.BasicGasTank;
import mekanism.common.capabilities.gas.VariableCapacityGasTank;
import mekanism.common.capabilities.heat.VariableHeatCapacitor;
import mekanism.common.config.MekanismConfig;
import mekanism.common.network.PacketTileEntity.TileEntityMessage;
import mekanism.common.tile.prefab.TileEntityElectricBlock;
import mekanism.generators.client.gui.GuiFusionReactorFuel;
import mekanism.generators.client.gui.GuiFusionReactorInfo;
import mekanism.generators.common.FusionReactor;
import mekanism.generators.common.tile.reactor.TileEntityReactorBlock;
import mekanism.generators.common.tile.reactor.TileEntityReactorController;
import mekanism.generators.common.tile.reactor.TileEntityReactorPort;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.FMLCommonHandler;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

/** Any sealed room with one controller in its walls makes a reactor, or only one as Mekanism's without UnlimitFusionReactor. Rooms may share walls. */
@RequiresMod("mekanismgenerators")
@Mixin(value = FusionReactor.class, remap = false)
abstract class FusionReactorRoom implements FusionReactorState {

    @Shadow public TileEntityReactorController controller;
    @Shadow public Set<TileEntityReactorBlock> reactorBlocks;
    @Shadow public Set<TileEntityReactorPort> heatHandlers;
    @Shadow private double biomeAmbientTemp;
    @Shadow @Final private VariableHeatCapacitor heatCapacitor;
    @Shadow public boolean updatedThisTick, formed;
    @Shadow public static double caseHeatCapacity;

    @Shadow public abstract void unformMultiblock(boolean keepBurning);

    @Shadow abstract boolean canClaimReactorBlock(TileEntityReactorBlock block);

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
            if (canClaimReactorBlock(block)) found.add(block);
        }
        for (TileEntityReactorBlock block : reactorBlocks) if (!found.contains(block)) ((FusionReactorState.Wall) block).nin$leave((FusionReactor) (Object) this);
        reactorBlocks.clear();
        heatHandlers.clear();
        reactorBlocks.addAll(found);
        for (TileEntityReactorBlock block : found) if (((FusionReactorState.Wall) block).nin$join((FusionReactor) (Object) this) && block instanceof TileEntityReactorPort) heatHandlers.add((TileEntityReactorPort) block);

        double biomeTemperature = 0;
        for (int corner = 0; corner < 8; corner++) {
            BlockPos pos = new BlockPos((corner & 1) == 0 ? room.min[0] : room.max[0], (corner & 2) == 0 ? room.min[1] : room.max[1], (corner & 4) == 0 ? room.min[2] : room.max[2]);
            biomeTemperature += world.getBiomeForCoordsBody(pos).getTemperature(pos) / 8;
        }
        biomeAmbientTemp = HeatAPI.getAmbientTemp(biomeTemperature);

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
        heatCapacitor.updateHeatAndCapacity(caseHeatCapacity * shape.getContents());
        if (!controller.getWorld().isRemote) controller.clampTanksToCapacity();
    }

    @ModifyExpressionValue(method = "setInjectionRate", at = @At(value = "INVOKE", target = "Ljava/lang/Math;max(II)I", ordinal = 0))
    private int injectByVolume(int configured) {
        return nin$shape() == null ? configured : Math.max(2, MultiblockHolding.multiply(configured, nin$shape().getFuel()) & ~1);
    }

    @Override
    public int nin$getMaxInjection() {
        return injectByVolume(Math.max(2, MekanismConfig.current().generators.reactorGeneratorInjectionRate.val()));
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
        if (next != null && (Object) this instanceof TileEntityReactorPort) next.heatHandlers.add((TileEntityReactorPort) (Object) this);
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
    @Unique private ReactorShape nin$shape;

    @Override
    public ReactorShape nin$getShape() {
        return nin$shape;
    }

    @Override
    public void nin$setShape(ReactorShape shape) {
        nin$shape = shape;
        box = null;
    }

    /** Before the contents, which its capacities limit. */
    @Inject(method = "readCustomNBT", at = @At("HEAD"))
    private void readShape(NBTTagCompound tag, CallbackInfo ci) {
        nin$setShape(ReactorShape.read(ReactorShape.Base.FUSION, tag));
    }

    @Inject(method = "writeCustomNBT", at = @At("HEAD"))
    private void writeShape(NBTTagCompound tag, CallbackInfo ci) {
        if (nin$shape != null) nin$shape.write(tag);
    }

    @Inject(method = "getNetworkedData", at = @At(value = "INVOKE", target = "Lmekanism/generators/common/tile/reactor/TileEntityReactorBlock;getNetworkedData(Lmekanism/api/TileNetworkList;)Lmekanism/api/TileNetworkList;", shift = At.Shift.AFTER))
    private void sendShape(TileNetworkList data, CallbackInfoReturnable<TileNetworkList> cir) {
        data.add(nin$shape != null);
        if (nin$shape != null) for (double value : nin$shape.toValues()) data.add(value);
    }

    @Inject(method = "handlePacketData", at = @At(value = "INVOKE", target = "Lmekanism/generators/common/tile/reactor/TileEntityReactorBlock;handlePacketData(Lio/netty/buffer/ByteBuf;)V", shift = At.Shift.AFTER))
    private void receiveShape(ByteBuf dataStream, CallbackInfo ci) {
        if (FMLCommonHandler.instance().getEffectiveSide().isClient()) nin$setShape(dataStream.readBoolean() ? ReactorShape.read(ReactorShape.Base.FUSION, dataStream::readDouble) : null);
    }

    @WrapOperation(method = "<init>", at = @At(value = "INVOKE", target = "Lmekanism/common/capabilities/gas/BasicGasTank;input(ILjava/util/function/Predicate;Lmekanism/api/IContentsListener;)Lmekanism/common/capabilities/gas/BasicGasTank;"))
    private BasicGasTank holdByVolume(int capacity, Predicate<Gas> validator, IContentsListener listener, Operation<BasicGasTank> original) {
        return VariableCapacityGasTank.input(() -> nin$shape == null ? capacity : MultiblockHolding.multiply(capacity, nin$shape.getFuel()), validator, listener);
    }

    @ModifyReturnValue(method = "getScaledTankCapacity", at = @At("RETURN"))
    private int holdByWalls(int capacity) {
        return nin$shape == null ? capacity : MultiblockHolding.multiply(capacity, nin$shape.getContents());
    }

    @Override
    public double getMaxEnergy() {
        return super.getMaxEnergy() * ReactorShape.contents(nin$shape);
    }

}

@RequiresMod("mekanismgenerators")
@Mixin(value = GuiFusionReactorFuel.class, remap = false)
abstract class FusionReactorRate extends GuiFusionReactorInfo {

    FusionReactorRate() {
        super(null, null);
    }

    @ModifyArg(method = "addGuiElements", at = @At(value = "INVOKE", target = "Lmekanism/client/gui/element/text/GuiTextField;setMaxLength(I)Lmekanism/client/gui/element/text/GuiTextField;"))
    private int typeAnyRate(int length) {
        return 32;
    }

    @WrapOperation(method = "setInjection", at = @At(value = "INVOKE", target = "Ljava/lang/Integer;parseInt(Ljava/lang/String;)I"))
    private int readAnyRate(String text, Operation<Integer> original) {
        return new BigInteger(text).min(BigInteger.valueOf(Integer.MAX_VALUE)).intValue();
    }

    @ModifyArg(method = "setInjection", at = @At(value = "INVOKE", target = "Ljava/lang/Math;min(II)I"), index = 1)
    private int limitToReactor(int configured) {
        return tileEntity.getReactor() == null ? configured : ((ReactorShape.Reactor) tileEntity.getReactor()).nin$getMaxInjection();
    }

}
