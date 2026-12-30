package dev.felnull.mekanismtweaks.bugfix.mixin.multiblock;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.felnull.mekanismtweaks.RequiresMod;
import dev.felnull.mekanismtweaks.misc.BoxSearch;
import dev.felnull.mekanismtweaks.misc.NuclearPort;
import dev.felnull.mekanismtweaks.misc.NuclearRoom;
import dev.felnull.mekanismtweaks.misc.RoomPlace;
import mekanism.common.tile.TileEntityBasicBlock;
import mekanism.nuclear.common.content.fission.FissionReactorComponent;
import mekanism.nuclear.common.content.fission.FissionReactorFormationManager;
import mekanism.nuclear.common.content.fission.FissionReactorPosition;
import mekanism.nuclear.common.content.fission.FissionReactorState;
import mekanism.nuclear.common.content.fission.FissionReactorValidator;
import mekanism.nuclear.common.tile.TileEntityFissionReactorPort;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.injection.At;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

/** Looks at each of the rooms the port is in the walls of by itself, which may share the rest of their walls. */
@RequiresMod("mekanismnuclear")
@Mixin(value = FissionReactorValidator.class, remap = false)
class FissionReactorRooms {

    @WrapMethod(method = "validate(Lnet/minecraft/world/World;Lmekanism/nuclear/common/content/fission/FissionReactorPosition;)Lmekanism/nuclear/common/content/fission/FissionReactorValidator$Result;")
    private static FissionReactorValidator.Result validateRooms(World world, FissionReactorPosition port, Operation<FissionReactorValidator.Result> original) {
        NuclearPort self = NuclearPort.at(world, port.getX(), port.getY(), port.getZ());
        if (self == null) return original.call(world, port);
        FissionReactorValidator.ComponentLookup blocks = pos -> world.blockExists(pos.getX(), pos.getY(), pos.getZ()) ? FissionReactorComponent.fromWorld(world, pos) : FissionReactorComponent.INVALID;
        List<RoomPlace> places = new ArrayList<>(BoxSearch.find(new BoxSearch.Blocks() {
            @Override
            public boolean isWall(int x, int y, int z) {
                return blocks.get(new FissionReactorPosition(x, y, z)).isExterior();
            }

            @Override
            public boolean isInside(int x, int y, int z) {
                FissionReactorComponent block = blocks.get(new FissionReactorPosition(x, y, z));
                return !block.isExterior() && block != FissionReactorComponent.INVALID;
            }
        }, port.getX(), port.getY(), port.getZ()));
        places.sort(Comparator.comparing(place -> !place.equals(self.nin$getPlace())));

        FissionReactorValidator.Result failure = null;
        for (RoomPlace place : places) {
            NuclearRoom room = new NuclearRoom(world, place, null);
            FissionReactorValidator.Result result = FissionReactorValidator.validate(port, pos -> {
                if (pos.getX() < place.min[0] || pos.getY() < place.min[1] || pos.getZ() < place.min[2] || pos.getX() > place.max[0] || pos.getY() > place.max[1] || pos.getZ() > place.max[2]) return FissionReactorComponent.INVALID;
                FissionReactorComponent block = blocks.get(pos);
                return (block == FissionReactorComponent.PORT || block == FissionReactorComponent.LOGIC_ADAPTER) && room.isOthers(pos.getX(), pos.getY(), pos.getZ()) ? FissionReactorComponent.GLASS : block; // Which goes where they do.
            });
            if (result.isFormed()) {
                for (FissionReactorPosition taken : result.getPorts()) room.take(taken.getX(), taken.getY(), taken.getZ());
                return result;
            }
            if (failure == null) failure = result;
        }
        return failure == null ? original.call(world, port) : failure;
    }

}

@RequiresMod("mekanismnuclear")
@Mixin(value = TileEntityFissionReactorPort.class, remap = false)
abstract class FissionReactorPortShare extends TileEntityBasicBlock implements NuclearPort {

    @Shadow @Final private FissionReactorState reactorState;

    @Shadow protected abstract TileEntityFissionReactorPort findSuccessor(boolean loadedOnly);

    @Shadow protected abstract TileEntity tileAt(FissionReactorPosition position);

    @Override
    public RoomPlace nin$getPlace() {
        FissionReactorPosition min = reactorState.getMin(), max = reactorState.getMax();
        return min == null || max == null ? null : new RoomPlace(new int[]{min.getX(), min.getY(), min.getZ()}, new int[]{max.getX(), max.getY(), max.getZ()}, 0);
    }

    @Override
    public boolean nin$isFormed() {
        return reactorState.isFormed();
    }

    @Override
    public boolean nin$hasSuccessor() {
        return findSuccessor(false) != null;
    }

    /** Not the ports another took since. */
    @ModifyExpressionValue(method = "invalidateKnownStructure", at = @At(value = "INVOKE", target = "Lmekanism/nuclear/common/tile/TileEntityFissionReactorPort;tileAt(Lmekanism/nuclear/common/content/fission/FissionReactorPosition;)Lnet/minecraft/tileentity/TileEntity;"))
    private TileEntity leaveOthers(TileEntity tile) {
        RoomPlace place = tile instanceof NuclearPort ? ((NuclearPort) tile).nin$getPlace() : null;
        return place != null && place.equals(nin$getPlace()) ? tile : null;
    }

    /** Those that are one now each had a controller, of which Mekanism keeps the first one's contents. */
    @ModifyExpressionValue(method = "validateStructure", at = @At(value = "INVOKE", target = "Lmekanism/nuclear/common/tile/TileEntityFissionReactorPort;snapshotExistingController(Lmekanism/nuclear/common/content/fission/FissionReactorValidator$Result;)Lmekanism/nuclear/common/content/fission/FissionReactorState;"))
    private FissionReactorState findMerged(FissionReactorState preserved, @Local FissionReactorValidator.Result result, @Share("merged") LocalRef<List<FissionReactorState>> merged) {
        List<FissionReactorState> states = new ArrayList<>();
        for (FissionReactorPosition port : result.getPorts()) {
            TileEntity tile = tileAt(port);
            if (tile instanceof TileEntityFissionReactorPort && ((TileEntityFissionReactorPort) tile).isController()) states.add(((TileEntityFissionReactorPort) tile).getReactorState());
        }
        merged.set(states);
        return preserved;
    }

    @WrapOperation(method = "validateStructure", at = @At(value = "INVOKE", target = "Lmekanism/nuclear/common/content/fission/FissionReactorState;copyOperationalFrom(Lmekanism/nuclear/common/content/fission/FissionReactorState;)V"))
    private void merge(FissionReactorState state, FissionReactorState preserved, Operation<Void> original, @Share("merged") LocalRef<List<FissionReactorState>> merged) {
        original.call(state, preserved);
        List<FissionReactorState> states = merged.get();
        for (FissionReactorState other : states.subList(Math.min(1, states.size()), states.size())) {
            state.insertFissileFuel(other.getFissileFuel(), true);
            state.insertCoolant(other.getCoolantType(), other.getCoolant(), true);
            state.insertHeatedCoolant(other.getHeatedCoolantType(), other.getHeatedCoolant(), true);
            state.insertNuclearWaste(other.getNuclearWaste(), true);
            state.addHeat(other.getHeat());
            state.setDamage(Math.max(state.getDamage(), other.getDamage()));
        }
    }

    @WrapMethod(method = "invalidateKnownStructure")
    private void passOn(Operation<Void> original) {
        boolean wasFormed = reactorState.isFormed();
        original.call();
        if (wasFormed) NuclearRoom.passOn(worldObj, nin$getPlace(), ((FissionReactorPorts) (Object) FissionReactorFormationManager.INSTANCE).nin$getLoadedPorts());
    }

}

@RequiresMod("mekanismnuclear")
@Mixin(value = FissionReactorFormationManager.class, remap = false)
interface FissionReactorPorts {

    @Accessor("loadedPorts")
    Set<TileEntityFissionReactorPort> nin$getLoadedPorts();

}
