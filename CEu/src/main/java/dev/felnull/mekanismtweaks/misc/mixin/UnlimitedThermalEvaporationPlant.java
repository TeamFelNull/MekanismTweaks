package dev.felnull.mekanismtweaks.misc.mixin;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.enchant.MultiblockHolding;
import dev.felnull.mekanismtweaks.misc.EvaporationBlocks;
import dev.felnull.mekanismtweaks.misc.OpenTower;
import io.netty.buffer.ByteBuf;
import mekanism.api.Coord4D;
import mekanism.api.IEvaporationSolar;
import mekanism.api.TileNetworkList;
import mekanism.client.render.tileentity.RenderThermalEvaporationController;
import mekanism.common.capabilities.Capabilities;
import mekanism.common.capabilities.heat.VariableHeatCapacitor;
import mekanism.common.tile.multiblock.TileEntityThermalEvaporationBlock;
import mekanism.common.tile.multiblock.TileEntityThermalEvaporationController;
import mekanism.common.util.CapabilityUtils;
import mekanism.common.util.MekanismUtils;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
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

import java.util.function.IntSupplier;

/** Mekanism's plant is 4x4 and 3 to 18 high. Here what it holds, makes and warms goes by the floor inside too, 4 blocks of it in Mekanism's. */
@Mixin(value = TileEntityThermalEvaporationController.class, remap = false)
public abstract class UnlimitedThermalEvaporationPlant extends TileEntityThermalEvaporationBlock implements OpenTower.Plant {

    @Shadow public int height, renderY;
    @Shadow public boolean structured, controllerConflict, updatedThisTick;
    @Shadow public IEvaporationSolar[] solars;
    @Shadow @Final private VariableHeatCapacitor structureHeatCapacitor;

    @Unique private int nin$minX, nin$minZ, nin$length = 2, nin$width = 2;

    @Shadow public abstract boolean addTankPart(TileEntity tile);

    @Shadow private void updateAmbientTemperature(BlockPos min, BlockPos max) { throw new AssertionError(); }

    @Shadow private static double getEvaporationHeatCapacity(int layers) { throw new AssertionError(); }

    @WrapMethod(method = "buildStructure")
    private boolean buildAnySize(Operation<Boolean> original) {
        nin$length = nin$width = 2;
        if (!MekanismTweaks.unlimitThermalEvaporationPlant) return original.call();

        height = 0;
        controllerConflict = false;
        updatedThisTick = true;
        EnumFacing back = MekanismUtils.getBack(facing);
        OpenTower tower = OpenTower.find(new EvaporationBlocks((TileEntityThermalEvaporationController) (Object) this), pos.getX(), pos.getY(), pos.getZ(), back.getXOffset(), back.getZOffset());
        if (tower == null) return false;

        height = tower.height();
        renderY = tower.floor + 1;
        nin$minX = tower.minX;
        nin$minZ = tower.minZ;
        nin$length = tower.maxX - tower.minX + 1;
        nin$width = tower.maxZ - tower.minZ + 1;
        for (int[] wall : tower.walls) addTankPart(world.getTileEntity(new BlockPos(wall[0], wall[1], wall[2])));
        solars = tower.solars.stream().map(panel -> CapabilityUtils.getCapability(world.getTileEntity(new BlockPos(panel[0], panel[1], panel[2])), Capabilities.EVAPORATION_SOLAR_CAPABILITY, EnumFacing.DOWN)).toArray(IEvaporationSolar[]::new);

        updateAmbientTemperature(new BlockPos(tower.minX - 1, tower.floor, tower.minZ - 1), new BlockPos(tower.maxX + 1, tower.top, tower.maxZ + 1));
        double walls = this instanceof MultiblockHolding.Plant ? ((MultiblockHolding.Plant) this).nin$averageWalls() : 1;
        structureHeatCapacitor.updateHeatAndCapacity(getEvaporationHeatCapacity(height) * nin$floors() * walls);
        structured = true;
        markNoUpdateSync();
        return true;
    }

    /** How many floors of Mekanism's plant there would be in its. */
    @Unique
    private double nin$floors() {
        return nin$length * nin$width / 4.0;
    }

    @Override
    public int nin$getLength() {
        return nin$length;
    }

    @Override
    public int nin$getWidth() {
        return nin$width;
    }

    /** Mekanism draws it to a block under the top. */
    @Override
    public int nin$getWaterHeight() {
        return MekanismTweaks.unlimitThermalEvaporationPlant ? height - 1 : height - 2;
    }

    @ModifyReturnValue(method = "getMaxFluid", at = @At("RETURN"))
    private int fillFloor(int capacity) {
        return MekanismTweaks.unlimitThermalEvaporationPlant ? MultiblockHolding.multiply(capacity, nin$floors()) : capacity;
    }

    @ModifyArg(method = "<init>", at = @At(value = "INVOKE", target = "Lmekanism/common/capabilities/fluid/VariableCapacityFluidTank;output(Ljava/util/function/IntSupplier;Ljava/util/function/Predicate;Lmekanism/api/IContentsListener;)Lmekanism/common/capabilities/fluid/VariableCapacityFluidTank;"))
    private IntSupplier fillOutputFloor(IntSupplier capacity) {
        return () -> MultiblockHolding.multiply(capacity.getAsInt(), nin$floors());
    }

    @ModifyReturnValue(method = "getProductionRate", at = @At("RETURN"))
    private double evaporateFloor(double rate) {
        return rate * nin$floors();
    }

    @ModifyConstant(method = {"canOperate", "getMaxFluid", "handlePacketData", "/^lambda\\$createNewCachedRecipe\\$/"}, constant = @Constant(intValue = 18))
    private int unlimitHeight(int maxHeight) {
        return MekanismTweaks.unlimitThermalEvaporationPlant ? Integer.MAX_VALUE : maxHeight;
    }

    @ModifyConstant(method = "getEvaporationHeatCapacity", constant = @Constant(intValue = 18))
    private static int unlimitHeatHeight(int maxHeight) {
        return MekanismTweaks.unlimitThermalEvaporationPlant ? Integer.MAX_VALUE : maxHeight;
    }

    /** Which still divides it. */
    @ModifyConstant(method = "getProductionRate", constant = @Constant(intValue = 18, ordinal = 0))
    private int unlimitProductionHeight(int maxHeight) {
        return MekanismTweaks.unlimitThermalEvaporationPlant ? Integer.MAX_VALUE : maxHeight;
    }

    @ModifyConstant(method = {"canOperate", "/^lambda\\$createNewCachedRecipe\\$/", "getRenderBoundingBox()Lnet/minecraft/util/math/AxisAlignedBB;"}, constant = @Constant(intValue = 3))
    private int allowTwoLayers(int minHeight) {
        return MekanismTweaks.unlimitThermalEvaporationPlant ? 2 : minHeight;
    }

    @Inject(method = "getNetworkedData", at = @At(value = "INVOKE", target = "Lmekanism/common/tile/multiblock/TileEntityThermalEvaporationBlock;getNetworkedData(Lmekanism/api/TileNetworkList;)Lmekanism/api/TileNetworkList;", shift = At.Shift.AFTER))
    private void sendFloor(TileNetworkList data, CallbackInfoReturnable<TileNetworkList> cir) {
        data.add(nin$minX);
        data.add(nin$minZ);
        data.add(nin$length);
        data.add(nin$width);
    }

    @Inject(method = "handlePacketData", at = @At(value = "INVOKE", target = "Lmekanism/common/tile/multiblock/TileEntityThermalEvaporationBlock;handlePacketData(Lio/netty/buffer/ByteBuf;)V", shift = At.Shift.AFTER))
    private void receiveFloor(ByteBuf dataStream, CallbackInfo ci) {
        if (!FMLCommonHandler.instance().getEffectiveSide().isClient()) return;
        nin$minX = dataStream.readInt();
        nin$minZ = dataStream.readInt();
        nin$length = dataStream.readInt();
        nin$width = dataStream.readInt();
    }

    /** Of the panels sent, the client has an array of four. */
    @Definition(id = "solars", field = "Lmekanism/common/tile/multiblock/TileEntityThermalEvaporationController;solars:[Lmekanism/api/IEvaporationSolar;")
    @Expression("this.solars.length")
    @ModifyExpressionValue(method = "handlePacketData", at = @At("MIXINEXTRAS:EXPRESSION"))
    private int countAllPanels(int panels) {
        return MekanismTweaks.unlimitThermalEvaporationPlant ? Integer.MAX_VALUE : panels;
    }

    @ModifyReturnValue(method = "getRenderLocation", at = @At("RETURN"))
    private Coord4D findFloor(Coord4D location) {
        return location == null || !MekanismTweaks.unlimitThermalEvaporationPlant ? location : new Coord4D(nin$minX, renderY, nin$minZ, location.dimensionId);
    }

    @ModifyConstant(method = "handlePacketData", constant = @Constant(intValue = 3, ordinal = 0))
    private int sparkleLength(int length) {
        return nin$length + 1;
    }

    @ModifyConstant(method = "handlePacketData", constant = @Constant(intValue = 3, ordinal = 1))
    private int sparkleWidth(int width) {
        return nin$width + 1;
    }

    @SideOnly(Side.CLIENT)
    @ModifyExpressionValue(method = "getRenderBoundingBox()Lnet/minecraft/util/math/AxisAlignedBB;", at = @At(value = "INVOKE", target = "Lmekanism/common/tile/multiblock/TileEntityThermalEvaporationController;getRenderBoundingBox(Lnet/minecraft/util/math/BlockPos;I)Lnet/minecraft/util/math/AxisAlignedBB;"))
    private AxisAlignedBB boundFloor(AxisAlignedBB bounds) {
        return bounds.expand(nin$length - 2, 0, nin$width - 2);
    }

    @SideOnly(Side.CLIENT)
    @ModifyConstant(method = {"shouldRenderInternalFluid", "getClientFluidBounds"}, constant = @Constant(intValue = 2))
    private int raiseWater(int top) {
        return height - nin$getWaterHeight();
    }

    @SideOnly(Side.CLIENT)
    @ModifyConstant(method = "getClientFluidBounds", constant = @Constant(doubleValue = 2, ordinal = 0))
    private double lookAlong(double length) {
        return nin$length;
    }

    @SideOnly(Side.CLIENT)
    @ModifyConstant(method = "getClientFluidBounds", constant = @Constant(doubleValue = 2, ordinal = 1))
    private double lookAcross(double width) {
        return nin$width;
    }

}

@Mixin(value = RenderThermalEvaporationController.class, remap = false)
class UnlimitedEvaporationWater {

    @ModifyExpressionValue(method = "render(Lmekanism/common/tile/multiblock/TileEntityThermalEvaporationController;DDDFIF)V", at = @At(value = "FIELD", target = "Lmekanism/common/tile/multiblock/TileEntityThermalEvaporationController;height:I"))
    private int raiseWater(int height, @Local(argsOnly = true) TileEntityThermalEvaporationController tileEntity) {
        return ((OpenTower.Plant) tileEntity).nin$getWaterHeight() + 2;
    }

    @ModifyConstant(method = "render(Lmekanism/common/tile/multiblock/TileEntityThermalEvaporationController;DDDFIF)V", constant = @Constant(intValue = 2, ordinal = 2))
    private int coverLength(int length, @Local(argsOnly = true) TileEntityThermalEvaporationController tileEntity) {
        return ((OpenTower.Plant) tileEntity).nin$getLength();
    }

    @ModifyConstant(method = "render(Lmekanism/common/tile/multiblock/TileEntityThermalEvaporationController;DDDFIF)V", constant = @Constant(intValue = 2, ordinal = 3))
    private int coverWidth(int width, @Local(argsOnly = true) TileEntityThermalEvaporationController tileEntity) {
        return ((OpenTower.Plant) tileEntity).nin$getWidth();
    }

}
