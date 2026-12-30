package dev.felnull.mekanismtweaks.bugfix.mixin.multiblock;

import com.jerry.mekextras.client.gui.GuiExtraReactorFuel;
import com.jerry.mekextras.client.gui.GuiExtraReactorInfo;
import com.jerry.mekextras.common.content.reactor.ExtraReactorCache;
import com.jerry.mekextras.common.content.reactor.ExtraReactorUpdateProtocol;
import com.jerry.mekextras.common.content.reactor.SynchronizedExtraReactorData;
import com.jerry.mekextras.common.tile.multiblock.TileEntityExtraReactorCasing;
import com.jerry.mekextras.common.tile.multiblock.TileEntityExtraReactorController;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.RequiresMod;
import dev.felnull.mekanismtweaks.enchant.Holding;
import dev.felnull.mekanismtweaks.enchant.MultiblockHolding;
import dev.felnull.mekanismtweaks.misc.NaquadahBlocks;
import dev.felnull.mekanismtweaks.misc.NaquadahReactorState;
import dev.felnull.mekanismtweaks.misc.ReactorShape;
import dev.felnull.mekanismtweaks.misc.RoomBlocks;
import dev.felnull.mekanismtweaks.misc.SealedRoom;
import io.netty.buffer.ByteBuf;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import mekanism.api.Coord4D;
import mekanism.api.IContentsListener;
import mekanism.api.TileNetworkList;
import mekanism.common.capabilities.fluid.BasicFluidTank;
import mekanism.common.capabilities.fluid.VariableCapacityFluidTank;
import mekanism.common.capabilities.heat.VariableHeatCapacitor;
import mekanism.common.capabilities.tank.ValidatingGasTank;
import mekanism.common.multiblock.MultiblockCache;
import mekanism.common.multiblock.UpdateProtocol;
import mekanism.generators.common.tile.reactor.TileEntityReactorBlock;
import mekanism.generators.common.tile.reactor.TileEntityReactorGlass;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fluids.FluidStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.io.IOException;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

/** Any sealed room with one controller in its walls makes a reactor, looked at as a block of it changes and not every 5 ticks. */
@RequiresMod("mekanism_extras")
@Mixin(value = ExtraReactorUpdateProtocol.class, remap = false)
abstract class NaquadahReactorRoom extends UpdateProtocol<SynchronizedExtraReactorData> implements NaquadahReactorState.Protocol {

    NaquadahReactorRoom() {
        super(null);
    }

    @WrapMethod(method = "doUpdate")
    private void findControllers(Operation<Void> original) {
        if (RoomBlocks.isRefused(pointer)) return;
        SynchronizedExtraReactorData before = pointer.structure;
        NaquadahBlocks blocks = new NaquadahBlocks(pointer);
        if (before != null && blocks.controllers.stream().noneMatch(controller -> controller.structure == before)) nin$fallApart(before);
        blocks.controllers.sort(Comparator.comparing(controller -> blocks.roomOf(controller) != null)); // Those that fall apart first, for the others to take the walls between.
        for (TileEntityExtraReactorController controller : blocks.controllers) (controller == (Object) pointer ? this : (NaquadahReactorState.Protocol) new ExtraReactorUpdateProtocol(controller)).nin$form(blocks);
        if (pointer.structure == null) blocks.refuse(pointer);
    }

    @Unique
    private void nin$fallApart(SynchronizedExtraReactorData structure) {
        structureFound = structure;
        pauseSourceStructures(structure);
        structureFound = null;
    }

    @Override
    public void nin$form(NaquadahBlocks blocks) {
        World world = pointer.getWorld();
        SynchronizedExtraReactorData before = pointer.structure;
        TileEntityExtraReactorController controller = (TileEntityExtraReactorController) (Object) pointer;
        SealedRoom room = blocks.roomOf(controller);
        Set<Coord4D> locations = new ObjectOpenHashSet<>();
        List<NaquadahReactorState.Glass> glasses = new ArrayList<>();
        double walls = 0;
        if (room == null) {
            if (before != null) nin$fallApart(before);
            blocks.refuse(pointer);
            return;
        }

        for (int[] wall : room.walls) {
            TileEntity tile = world.getTileEntity(new BlockPos(wall[0], wall[1], wall[2]));
            walls += MultiblockHolding.wall(tile);
            if (!nin$isFree(tile, before)) continue; // Shared, and the other's.
            locations.add(Coord4D.get(tile));
            if (tile instanceof NaquadahReactorState.Glass) glasses.add((NaquadahReactorState.Glass) tile);
        }
        for (int[] wall : room.added) {
            TileEntity tile = world.getTileEntity(new BlockPos(wall[0], wall[1], wall[2]));
            if (nin$isFree(tile, before)) locations.add(Coord4D.get(tile));
        }
        BlockPos pos = pointer.getPos();
        ReactorShape shape = ReactorShape.of(ReactorShape.Base.NAQUADAH, room).holding(walls / room.walls.size(), Holding.factor(pointer, MekanismTweaks.allowHoldingReactorController));
        if (before != null && before.isFormed() && !before.destroyed && locations.equals(before.locations)) {
            ((NaquadahReactorState) before).nin$setShape(shape);
            return;
        }

        if (before != null) nin$fallApart(before);
        blocks.leaveOthers(controller, locations);
        int dimension = world.provider.getDimension();
        SynchronizedExtraReactorData structure = getNewStructure();
        structure.locations = locations;
        structure.volLength = room.max[0] - room.min[0] + 1;
        structure.volHeight = room.max[1] - room.min[1] + 1;
        structure.volWidth = room.max[2] - room.min[2] + 1;
        structure.volume = structure.volLength * structure.volHeight * structure.volWidth;
        structure.minLocation = new Coord4D(room.min[0], room.min[1], room.min[2], dimension);
        structure.maxLocation = new Coord4D(room.max[0], room.max[1], room.max[2], dimension);
        structure.renderLocation = structure.minLocation.translate(0, 1, 0);
        ((NaquadahReactorState) structure).nin$setShape(shape);
        structureFound = structure;
        iteratedNodes.clear();
        iteratedNodes.addAll(locations);
        innerNodes.clear();
        for (NaquadahReactorState.Glass glass : glasses) glass.nin$setController(controller);
        formFoundStructure(null, null, Collections.emptySet());
    }

    /** Not a wall of another that is formed. */
    @Unique
    private boolean nin$isFree(TileEntity tile, SynchronizedExtraReactorData own) {
        TileEntity member = tile instanceof NaquadahReactorState.Glass ? ((NaquadahReactorState.Glass) tile).nin$getController() : tile;
        SynchronizedExtraReactorData structure = member instanceof TileEntityExtraReactorCasing && !member.isInvalid() ? ((TileEntityExtraReactorCasing) member).structure : null;
        return structure == null || structure == own || !structure.isFormed();
    }

    @ModifyExpressionValue(method = "mergeCaches", at = @At(value = "CONSTANT", args = "doubleValue=2.0E9", ordinal = 0))
    private double mergeEnergy(double most) {
        return Double.MAX_VALUE;
    }

}

@RequiresMod("mekanism_extras")
@Mixin(value = TileEntityExtraReactorCasing.class, remap = false)
class NaquadahReactorTick {

    @WrapWithCondition(method = "onUpdateServer", at = @At(value = "INVOKE", target = "Lcom/jerry/mekextras/common/tile/multiblock/TileEntityExtraReactorCasing;doUpdate()V"))
    private boolean lookAtChange(TileEntityExtraReactorCasing casing) {
        return false;
    }

}

/** Tells the reactor as it comes and goes, which its other blocks may not touch. */
@RequiresMod("mekanism_extras")
@Mixin(value = TileEntityReactorGlass.class, remap = false)
abstract class NaquadahReactorGlass extends TileEntityReactorBlock implements NaquadahReactorState.Glass {

    @Unique private TileEntityExtraReactorController nin$controller;

    @Override
    public TileEntityExtraReactorController nin$getController() {
        return nin$controller;
    }

    @Override
    public void nin$setController(TileEntityExtraReactorController controller) {
        nin$controller = controller;
    }

    @Override
    public void updateController() {
        super.updateController();
        for (TileEntityExtraReactorController controller : new NaquadahBlocks(this).controllers) NaquadahBlocks.formAgain(controller);
    }

    @Override
    public void invalidate() {
        super.invalidate();
        nin$leave();
    }

    @Override
    public void onChunkUnload() {
        super.onChunkUnload();
        nin$leave();
    }

    @Unique
    private void nin$leave() {
        TileEntityExtraReactorController controller = nin$controller;
        nin$controller = null;
        if (controller != null && !controller.isInvalid() && !world.isRemote) NaquadahBlocks.formAgain(controller);
    }

}

@RequiresMod("mekanism_extras")
@Mixin(value = SynchronizedExtraReactorData.class, remap = false)
abstract class NaquadahReactorContents implements NaquadahReactorState {

    @Shadow @Final public ValidatingGasTank richNaquadahTank, fuelTank, richUraniumTank, steamTank;
    @Shadow @Final private VariableHeatCapacitor casingHeatCapacitor;
    @Unique private ReactorShape nin$shape;

    @Override
    public ReactorShape nin$getShape() {
        return nin$shape;
    }

    @Override
    public void nin$setShape(ReactorShape shape) {
        nin$shape = shape;
        for (ValidatingGasTank tank : new ValidatingGasTank[]{richNaquadahTank, fuelTank, richUraniumTank}) tank.setMaxGas(MultiblockHolding.multiply(SynchronizedExtraReactorData.FUEL_CAPACITY, shape.getFuel()));
        steamTank.setMaxGas(MultiblockHolding.multiply(SynchronizedExtraReactorData.STEAM_CAPACITY, shape.getContents()));
        casingHeatCapacitor.updateHeatAndCapacity(shape.getContents());
    }

    @WrapOperation(method = "<init>", at = @At(value = "INVOKE", target = "Lmekanism/common/capabilities/fluid/BasicFluidTank;input(ILjava/util/function/Predicate;Lmekanism/api/IContentsListener;)Lmekanism/common/capabilities/fluid/BasicFluidTank;"))
    private BasicFluidTank holdByWalls(int capacity, Predicate<FluidStack> validator, IContentsListener listener, Operation<BasicFluidTank> original) {
        return VariableCapacityFluidTank.input(() -> nin$shape == null ? capacity : MultiblockHolding.multiply(capacity, nin$shape.getContents()), validator, listener);
    }

    @ModifyConstant(method = {"burnFromFuel", "setEnergy", "getMaxEnergy"}, constant = @Constant(doubleValue = 2E9))
    private double holdEnergyByWalls(double capacity) {
        return nin$shape == null ? capacity : capacity * nin$shape.getContents();
    }

    @Override
    public int nin$getMaxInjection() {
        return nin$shape == null ? 98 : Math.max(2, MultiblockHolding.multiply(98, nin$shape.getFuel()) & ~1);
    }

    @WrapOperation(method = {"setInjectionRate", "readStructureData"}, at = @At(value = "INVOKE", target = "Lcom/jerry/mekextras/common/content/reactor/SynchronizedExtraReactorData;sanitizeInjectionRate(I)I"))
    private int injectByVolume(int rate, Operation<Integer> original) {
        return Math.max(2, Math.min(nin$getMaxInjection(), (int) Math.min(Integer.MAX_VALUE - 1, (rate + 1L) & ~1)));
    }

    /** Before the contents, which the capacities limit. */
    @Inject(method = "addStructureData", at = @At("HEAD"))
    private void sendShape(TileNetworkList data, CallbackInfoReturnable<TileNetworkList> cir) {
        data.add(nin$shape != null);
        if (nin$shape != null) for (double value : nin$shape.toValues()) data.add(value);
    }

    @Inject(method = "readStructureData", at = @At("HEAD"))
    private void receiveShape(ByteBuf dataStream, CallbackInfo ci) {
        if (dataStream.readBoolean()) nin$setShape(ReactorShape.read(ReactorShape.Base.NAQUADAH, dataStream::readDouble));
    }

}

/** What it keeps is as much as the reactor holds, and one that holds less does not form. */
@RequiresMod("mekanism_extras")
@Mixin(value = ExtraReactorCache.class, remap = false)
abstract class NaquadahReactorStorage extends MultiblockCache<SynchronizedExtraReactorData> {

    @Shadow public double energy;

    @ModifyExpressionValue(method = {"validateMerge", "save"}, at = @At(value = "CONSTANT", args = "doubleValue=2.0E9", ordinal = 0))
    private double keepEnergy(double capacity) {
        return Double.MAX_VALUE;
    }

    @ModifyExpressionValue(method = "apply", at = @At(value = "CONSTANT", args = "doubleValue=2.0E9", ordinal = 0))
    private double holdEnergy(double capacity, SynchronizedExtraReactorData data) {
        return data.getMaxEnergy();
    }

    @ModifyConstant(method = "load", constant = @Constant(intValue = 1000))
    private int keepFuel(int capacity) {
        return Integer.MAX_VALUE;
    }

    @Inject(method = "validateCapacity", at = @At("TAIL"))
    private void validateEnergy(SynchronizedExtraReactorData target, CallbackInfo ci) throws IOException {
        requireMerge(energy <= target.getMaxEnergy(), "Reactor energy exceeds target capacity");
    }

}

@RequiresMod("mekanism_extras")
@Mixin(value = GuiExtraReactorFuel.class, remap = false)
abstract class NaquadahReactorRate extends GuiExtraReactorInfo {

    NaquadahReactorRate() {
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

    /** The reactor limits it. */
    @WrapOperation(method = "setInjection", at = @At(value = "INVOKE", target = "Lcom/jerry/mekextras/common/content/reactor/SynchronizedExtraReactorData;sanitizeInjectionRate(I)I"))
    private int sendAnyRate(int rate, Operation<Integer> original) {
        return rate;
    }

}
