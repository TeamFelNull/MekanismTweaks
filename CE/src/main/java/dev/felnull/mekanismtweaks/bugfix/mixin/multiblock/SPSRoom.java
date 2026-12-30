package dev.felnull.mekanismtweaks.bugfix.mixin.multiblock;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.felnull.mekanismtweaks.RequiresMod;
import dev.felnull.mekanismtweaks.misc.NuclearPort;
import dev.felnull.mekanismtweaks.misc.NuclearRoom;
import dev.felnull.mekanismtweaks.misc.RoomPlace;
import dev.felnull.mekanismtweaks.misc.SPSShape;
import dev.felnull.mekanismtweaks.misc.SealedRoom;
import mekanism.common.tile.prefab.TileEntityBasicBlock;
import mekanism.nuclear.common.content.sps.SPSComponent;
import mekanism.nuclear.common.content.sps.SPSFormationManager;
import mekanism.nuclear.common.content.sps.SPSState;
import mekanism.nuclear.common.content.sps.SPSStatus;
import mekanism.nuclear.common.content.sps.SPSValidator;
import mekanism.nuclear.common.tile.TileEntitySPSPort;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/** Any sealed room whose coils are each at a port, with a cell for the light, makes one, or only one as Mekanism's without UnlimitSPS. */
@RequiresMod("mekanismnuclear")
@Mixin(value = SPSValidator.class, remap = false)
abstract class SPSRoom {

    @Shadow @Final private static Comparator<BlockPos> POSITION_ORDER;

    @WrapMethod(method = "validate(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;)Lmekanism/nuclear/common/content/sps/SPSValidator$Result;")
    private static SPSValidator.Result validateRooms(World world, BlockPos port, Operation<SPSValidator.Result> original) {
        NuclearPort self = NuclearPort.at(world, port);
        if (self == null) return original.call(world, port);

        List<SealedRoom> rooms = SPSShape.findRooms(world, port, self.nin$isUnlimited());
        RoomPlace last = self.nin$getPlace();
        rooms.removeIf(room -> !room.isWall(port.getX(), port.getY(), port.getZ()));
        rooms.sort(Comparator.comparing(room -> last == null || !new RoomPlace(room.min, room.max, 0).equals(new RoomPlace(last.min, last.max, 0))));
        SPSValidator.Result failure = null;
        for (SealedRoom sealed : rooms) {
            SPSValidator.Result result = nin$validate(world, port, new NuclearRoom(world, new RoomPlace(sealed.min, sealed.max, sealed.getShape()), sealed), sealed);
            if (result.isFormed()) return result;
            if (failure == null) failure = result;
        }
        return failure == null ? SPSResult.nin$failure(SPSValidator.Failure.NO_MATCHING_STRUCTURE, port, 0) : failure;
    }

    @Unique
    private static SPSValidator.Result nin$validate(World world, BlockPos port, NuclearRoom room, SealedRoom sealed) {
        if (!sealed.isHeld) return SPSResult.nin$failure(SPSValidator.Failure.INVALID_FACE, null, 0);
        List<BlockPos> ports = new ArrayList<>(), coils = new ArrayList<>();
        for (int[] cell : sealed.cells) {
            BlockPos pos = new BlockPos(cell[0], cell[1], cell[2]);
            SPSComponent block = SPSComponent.fromState(world.getBlockState(pos));
            if (block == SPSComponent.COIL) coils.add(pos);
        }
        for (List<int[]> walls : Arrays.asList(sealed.walls, sealed.added)) for (int[] wall : walls) {
            BlockPos pos = new BlockPos(wall[0], wall[1], wall[2]);
            if (SPSComponent.fromState(world.getBlockState(pos)) == SPSComponent.PORT && !room.isOthers(pos)) ports.add(pos);
        }
        if (!ports.contains(port)) return SPSResult.nin$failure(SPSValidator.Failure.MISSING_PORT, null, 0);
        for (BlockPos coil : coils) {
            boolean isConnected = false;
            for (EnumFacing side : EnumFacing.VALUES) isConnected |= ports.contains(coil.offset(side));
            if (!isConnected) return SPSResult.nin$failure(SPSValidator.Failure.DISCONNECTED_COIL, coil, 0);
        }
        SPSShape shape = SPSShape.of(world, room.place, sealed, coils);
        if (shape == null) return SPSResult.nin$failure(SPSValidator.Failure.INVALID_INNER, coils.get(0), 0);

        room.take(ports);
        ports.sort(POSITION_ORDER);
        coils.sort(POSITION_ORDER);
        SPSValidator.Result result = SPSResult.nin$success(new BlockPos(sealed.min[0], sealed.min[1], sealed.min[2]), new BlockPos(sealed.max[0], sealed.max[1], sealed.max[2]), ports, coils, sealed.walls.size());
        ((SPSShape.Owner) (Object) result).nin$setShape(shape);
        return result;
    }

}

@RequiresMod("mekanismnuclear")
@Mixin(value = SPSValidator.Result.class, remap = false)
interface SPSResult {

    @Invoker("success")
    static SPSValidator.Result nin$success(BlockPos min, BlockPos max, List<BlockPos> ports, List<BlockPos> coils, int matchedBlocks) {
        throw new AssertionError();
    }

    @Invoker("failure")
    static SPSValidator.Result nin$failure(SPSValidator.Failure failure, BlockPos pos, int matchedBlocks) {
        throw new AssertionError();
    }

}

@RequiresMod("mekanismnuclear")
@Mixin(value = TileEntitySPSPort.class, remap = false)
abstract class SPSPortShare extends TileEntityBasicBlock implements NuclearPort {

    @Shadow @Final private SPSState spsState;
    @Shadow private SPSStatus clientStatus;

    @Shadow protected abstract TileEntitySPSPort findSuccessor(boolean loadedOnly);

    @Shadow public abstract TileEntitySPSPort getControllerTile();

    @Unique
    private SPSShape nin$getShape() {
        return ((SPSShape.Owner) (Object) spsState).nin$getShape();
    }

    /** On a client only its box. */
    @Override
    public RoomPlace nin$getPlace() {
        SPSShape shape = nin$getShape();
        if (shape != null && shape.place != null) return shape.place;
        BlockPos min = world.isRemote ? clientStatus.getMin() : spsState.getMin(), max = world.isRemote ? clientStatus.getMax() : spsState.getMax();
        return min == null || max == null ? null : new RoomPlace(new int[]{min.getX(), min.getY(), min.getZ()}, new int[]{max.getX(), max.getY(), max.getZ()}, 0);
    }

    @Override
    public BlockPos nin$getCell() {
        SPSShape shape = nin$getShape();
        return shape == null ? null : new BlockPos(shape.getX(), shape.getY(), shape.getZ());
    }

    @Override
    public boolean nin$isFormed() {
        return spsState.isFormed();
    }

    @Override
    public boolean nin$hasSuccessor() {
        return findSuccessor(false) != null;
    }

    /** By the port, as its room's box may be another's too. */
    @WrapOperation(method = "validateKnownStructure", at = @At(value = "INVOKE", target = "Lmekanism/nuclear/common/content/sps/SPSValidator;validateAtMin(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;)Lmekanism/nuclear/common/content/sps/SPSValidator$Result;"))
    private SPSValidator.Result validateKnownRoom(World world, BlockPos min, Operation<SPSValidator.Result> original) {
        return SPSValidator.validate(world, pos);
    }

    /** Not the ports another took since. */
    @ModifyExpressionValue(method = "invalidateKnownStructure", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;getTileEntity(Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/tileentity/TileEntity;", remap = true))
    private TileEntity leaveOthers(TileEntity tile) {
        RoomPlace place = tile instanceof NuclearPort ? ((NuclearPort) tile).nin$getPlace() : null;
        return place != null && place.equals(nin$getPlace()) ? tile : null;
    }

    @WrapMethod(method = "invalidateKnownStructure")
    private void passOn(Operation<Void> original) {
        boolean wasFormed = spsState.isFormed();
        original.call();
        if (wasFormed) NuclearRoom.passOn(world, nin$getPlace(), ((SPSPorts) (Object) SPSFormationManager.INSTANCE).nin$getLoadedPorts());
    }

    /** Those that are one now each had a controller, of which Mekanism keeps the first one's contents. */
    @ModifyExpressionValue(method = "applyValidation", at = @At(value = "INVOKE", target = "Lmekanism/nuclear/common/tile/TileEntitySPSPort;snapshotExistingController(Lmekanism/nuclear/common/content/sps/SPSValidator$Result;)Lmekanism/nuclear/common/content/sps/SPSState;"))
    private SPSState findMerged(SPSState preserved, @Local(argsOnly = true) SPSValidator.Result result, @Share("merged") LocalRef<List<SPSState>> merged) {
        List<SPSState> states = new ArrayList<>();
        for (BlockPos port : result.getPorts()) {
            TileEntity tile = world.getTileEntity(port);
            if (tile instanceof TileEntitySPSPort && ((TileEntitySPSPort) tile).isController()) states.add(((TileEntitySPSPort) tile).getSPSState());
        }
        merged.set(states);
        return preserved;
    }

    @WrapOperation(method = "applyValidation", at = @At(value = "INVOKE", target = "Lmekanism/nuclear/common/content/sps/SPSState;copyOperationalFrom(Lmekanism/nuclear/common/content/sps/SPSState;)V"))
    private void merge(SPSState state, SPSState preserved, Operation<Void> original, @Share("merged") LocalRef<List<SPSState>> merged) {
        original.call(state, preserved);
        List<SPSState> states = merged.get();
        for (SPSState other : states.subList(Math.min(1, states.size()), states.size())) {
            state.insertPolonium(other.getPolonium(), true);
            state.insertAntimatter(other.getAntimatter(), true);
        }
    }

    /** One on a slope faces more than one way out. */
    @ModifyReturnValue(method = "getOutwardSide", at = @At("RETURN"))
    private EnumFacing findOutward(EnumFacing side) {
        return side == null && nin$getShape() != null ? EnumFacing.UP : side;
    }

    @ModifyArg(method = "ejectAntimatter", at = @At(value = "INVOKE", target = "Lmekanism/common/util/GasUtils;emit(Lmekanism/api/gas/GasStack;Lnet/minecraft/tileentity/TileEntity;Ljava/util/Set;)I"))
    private Set<EnumFacing> emitOutward(Set<EnumFacing> sides) {
        return EnumSet.allOf(EnumFacing.class);
    }

}

@RequiresMod("mekanismnuclear")
@Mixin(value = SPSFormationManager.class, remap = false)
interface SPSPorts {

    @Accessor("loadedPorts")
    Set<TileEntitySPSPort> nin$getLoadedPorts();

}

@RequiresMod("mekanismnuclear")
@Mixin(value = SPSValidator.Result.class, remap = false)
class SPSResultShape implements SPSShape.Owner {

    @Unique private SPSShape nin$shape;

    @Override
    public SPSShape nin$getShape() {
        return nin$shape;
    }

    @Override
    public void nin$setShape(SPSShape shape) {
        nin$shape = shape;
    }

}

@RequiresMod("mekanismnuclear")
@Mixin(value = SPSState.class, remap = false)
class SPSContents implements SPSShape.Owner {

    @Unique private SPSShape nin$shape;

    @Override
    public SPSShape nin$getShape() {
        return nin$shape;
    }

    @Override
    public void nin$setShape(SPSShape shape) {
        nin$shape = shape;
    }

    /** Before the contents, which its tanks limit. */
    @Inject(method = "applyStructure", at = @At("HEAD"))
    private void takeShape(SPSValidator.Result result, CallbackInfo ci) {
        nin$shape = ((SPSShape.Owner) (Object) result).nin$getShape();
    }

    @Inject(method = "writeToNBT", at = @At("HEAD"))
    private void writeShape(NBTTagCompound tag, CallbackInfoReturnable<NBTTagCompound> cir) {
        if (nin$shape != null) nin$shape.write(tag);
    }

    @Inject(method = "readFromNBT", at = @At("HEAD"))
    private void readShape(NBTTagCompound tag, CallbackInfo ci) {
        nin$shape = SPSShape.read(tag);
    }

    @ModifyReturnValue(method = "getPoloniumCapacity", at = @At("RETURN"))
    private long holdByVolume(long capacity) {
        return nin$shape == null ? capacity : Math.max(1, (long) (capacity * nin$shape.getVolume()));
    }

    @ModifyReturnValue(method = "getAntimatterCapacity", at = @At("RETURN"))
    private long holdByWalls(long capacity) {
        return nin$shape == null ? capacity : Math.max(1, (long) (capacity * nin$shape.getWalls()));
    }

    @ModifyReturnValue(method = "hasCoilForPort", at = @At("RETURN"))
    private boolean findCoil(boolean hasCoil, BlockPos port) {
        return nin$shape == null || port == null ? hasCoil : nin$shape.hasCoil(port);
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void letThroughAgain(CallbackInfoReturnable<SPSState.TickResult> cir) {
        if (nin$shape != null) nin$shape.endTick();
    }

}

@RequiresMod("mekanismnuclear")
@Mixin(value = TileEntitySPSPort.class, remap = false)
abstract class SPSPortHolding extends TileEntityBasicBlock {

    @Shadow @Final private SPSState spsState;

    @Unique
    private SPSShape nin$getShape() {
        return ((SPSShape.Owner) (Object) spsState).nin$getShape();
    }

    @WrapOperation(method = "supplyCoilEnergy", at = @At(value = "INVOKE", target = "Lmekanism/nuclear/common/content/sps/SPSState;addPendingEnergy(J)J"))
    private long giveCoils(SPSState state, long energy, Operation<Long> original) {
        SPSShape shape = ((SPSShape.Owner) (Object) state).nin$getShape();
        return original.call(state, shape == null ? energy : shape.letThrough(pos, energy));
    }

    @ModifyReturnValue(method = "getPortEnergyCapacity", at = @At("RETURN"))
    private long holdByCoils(long capacity) {
        SPSShape shape = nin$getShape();
        return shape == null ? capacity : (long) (capacity * shape.getFactor(pos));
    }

}
