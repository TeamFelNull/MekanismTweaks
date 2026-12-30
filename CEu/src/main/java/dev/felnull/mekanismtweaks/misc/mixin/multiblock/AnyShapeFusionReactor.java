package dev.felnull.mekanismtweaks.misc.mixin.multiblock;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.RequiresMod;
import dev.felnull.mekanismtweaks.misc.BurnRateGauge;
import dev.felnull.mekanismtweaks.misc.FusionReactorState;
import dev.felnull.mekanismtweaks.misc.PlasmaHeat;
import dev.felnull.mekanismtweaks.misc.ReactorController;
import dev.felnull.mekanismtweaks.misc.ReactorShape;
import io.netty.buffer.ByteBuf;
import mekanism.api.TileNetworkList;
import mekanism.api.fluid.IExtendedFluidTank;
import mekanism.api.heat.HeatAPI;
import mekanism.common.Mekanism;
import mekanism.client.SparkleAnimation;
import mekanism.client.gui.IGuiWrapper;
import mekanism.client.gui.element.gauge.GuiFluidGauge;
import mekanism.common.CommonProxy;
import mekanism.common.capabilities.heat.VariableHeatCapacitor;
import mekanism.common.util.MekanismUtils;
import mekanism.generators.client.gui.GuiFusionReactorHeat;
import mekanism.generators.client.gui.GuiFusionReactorInfo;
import mekanism.generators.client.render.RenderReactor;
import mekanism.generators.common.FusionReactor;
import mekanism.generators.common.block.BlockReactor;
import mekanism.generators.common.block.states.BlockStateReactor;
import mekanism.generators.common.tile.reactor.TileEntityReactorBlock;
import mekanism.generators.common.tile.reactor.TileEntityReactorController;
import net.minecraft.block.Block;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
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

import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleSupplier;

/** Any sealed room with one controller in its walls makes a reactor, whose plasma and walls count what it holds and how it warms. */
@RequiresMod("mekanismgenerators")
@Mixin(value = FusionReactor.class, remap = false)
abstract class AnyShapeFusionReactor implements FusionReactorState {

    @Shadow public TileEntityReactorController controller;
    @Shadow public double plasmaTemperature;
    @Shadow private double biomeAmbientTemp;
    @Shadow @Final private VariableHeatCapacitor heatCapacitor;
    @Shadow private int lastBurned;
    @Unique private int nin$burnedBefore, nin$lastInjected;
    @Unique private int nin$injectionBefore = -1;
    @Unique private int nin$injectionLast = -1;
    @Shadow public int injectionRate;
    @Shadow public static double burnTemperature, plasmaHeatCapacity, plasmaCaseConductivity;

    @Shadow public abstract void setPlasmaTemp(double temp);

    @Shadow private double getBurnTemperature() { throw new AssertionError(); }

    @Unique
    private ReactorShape nin$shape() {
        return controller == null ? null : ((ReactorShape.Owner) controller).nin$getShape();
    }

    /** The plasma keeps the heat it had over its surroundings'. */
    @Override
    public void nin$reshape(ReactorShape shape, double walls) {
        if (controller.getWorld().isRemote && nin$shape() != null) return; // The server's.
        PlasmaHeat before = nin$heat();
        double heat = before.heat(plasmaTemperature) - before.heat(biomeAmbientTemp);
        nin$take(shape, walls);
        PlasmaHeat after = nin$heat();
        if (heat > 0) setPlasmaTemp(after.temperature(after.heat(biomeAmbientTemp) + heat));
    }

    // What the reactor burns, and by how much.

    @Unique
    private PlasmaHeat nin$heat() {
        return new PlasmaHeat(burnTemperature, plasmaHeatCapacity, nin$shape() == null ? 1 : nin$shape().getVolume());
    }

    @Unique
    private double nin$warmed(double heat) {
        PlasmaHeat plasma = nin$heat();
        return plasma.temperature(plasma.heat(plasmaTemperature) + heat);
    }

    @WrapMethod(method = "addTemperatureFromEnergyInput")
    private void warmByLaser(double energyAdded, Operation<Void> original) {
        if (!MekanismTweaks.unlimitFusionReactor) original.call(energyAdded);
        else if (HeatAPI.isFinite(energyAdded) && energyAdded > 0) setPlasmaTemp(nin$heat().laser(plasmaTemperature, energyAdded));
    }

    @ModifyArg(method = "burnFuel", at = @At(value = "INVOKE", target = "Lmekanism/generators/common/FusionReactor;setPlasmaTemp(D)V"))
    private double warmByFuel(double temperature, @Local(name = "energyAdded") double energyAdded) {
        return MekanismTweaks.unlimitFusionReactor ? nin$warmed(energyAdded) : temperature;
    }

    @ModifyArg(method = "transferHeat", at = @At(value = "INVOKE", target = "Lmekanism/generators/common/FusionReactor;transferPlasmaAndCasing(D)D"))
    private double conductByCurve(double plasmaCaseHeat) {
        return MekanismTweaks.unlimitFusionReactor ? nin$heat().conduct(plasmaTemperature, heatCapacitor.getTemperature(), heatCapacitor.getHeatCapacity(), plasmaCaseConductivity, nin$surface()) : plasmaCaseHeat;
    }

    @ModifyArg(method = "transferPlasmaAndCasing", at = @At(value = "INVOKE", target = "Lmekanism/generators/common/FusionReactor;setPlasmaTemp(D)V"))
    private double coolByCasing(double temperature, @Local(name = "actual") double actual) {
        return MekanismTweaks.unlimitFusionReactor ? nin$warmed(-actual) : temperature;
    }

    @ModifyExpressionValue(method = "transferPlasmaAndCasing", at = @At(value = "INVOKE", target = "Lmekanism/api/heat/HeatAPI;multiplyHeat(DD)D", ordinal = 0))
    private double coolToNothing(double available) {
        return MekanismTweaks.unlimitFusionReactor ? nin$heat().heat(plasmaTemperature) : available;
    }

    @Override
    public int nin$getBurnRate() {
        int configured = nin$injectionBefore < 0 ? injectionRate : (int) (((long) nin$injectionBefore + nin$injectionLast + 1) / 2);
        return Math.max(configured, (int) (((long) nin$burnedBefore + lastBurned + 1) / 2));
    }

    @Override
    public void nin$setBurnRate(int rate) {
        nin$burnedBefore = lastBurned = rate;
        nin$injectionBefore = nin$injectionLast = 0;
    }

    @Override
    public int nin$getLastBurned() {
        return lastBurned;
    }

    @Override
    public int nin$getLastInjected() {
        return nin$lastInjected;
    }

    @Inject(method = "simulate", at = @At("HEAD"))
    private void countAnew(CallbackInfo ci) {
        if (controller.getWorld().isRemote) return;
        nin$injectionBefore = nin$injectionLast < 0 ? injectionRate : nin$injectionLast;
        nin$injectionLast = injectionRate;
        nin$burnedBefore = lastBurned;
        nin$lastInjected = 0;
    }

    @WrapMethod(method = "injectFuel")
    private void countInjected(Operation<Void> original) {
        int stored = controller.deuteriumTank.getStored();
        original.call();
        nin$lastInjected = stored - controller.deuteriumTank.getStored();
    }

    // The heat goes through the room's sides.

    @Unique
    private double nin$surface() {
        return nin$shape() == null ? 1 : nin$shape().getSurface();
    }

    @ModifyExpressionValue(method = {"getMinInjectionRate", "getMaxPlasmaTemperature", "getIgnitionTemperature"}, at = @At(value = "FIELD", target = "Lmekanism/generators/common/FusionReactor;plasmaCaseConductivity:D"))
    private double conductPlasma(double conductivity) {
        return conductivity * nin$surface();
    }

    @ModifyExpressionValue(method = {"transferCasingToWater", "getMinInjectionRate", "getMaxPlasmaTemperature", "getMaxCasingTemperature", "getIgnitionTemperature", "getSteamPerTick"}, at = @At(value = "INVOKE", target = "Lmekanism/generators/common/FusionReactor;getCaseWaterConductivity()D"))
    private double conductWater(double conductivity) {
        return conductivity * nin$surface();
    }

    @ModifyExpressionValue(method = {"transferHeat", "getMinInjectionRate", "getMaxPlasmaTemperature", "getMaxCasingTemperature", "getIgnitionTemperature", "getPassiveGeneration"}, at = @At(value = "INVOKE", target = "Lmekanism/generators/common/FusionReactor;getCaseAirConductivity()D"))
    private double conductAir(double conductivity) {
        return conductivity * nin$surface();
    }

    @ModifyArg(method = "<init>", at = @At(value = "INVOKE", target = "Lmekanism/common/capabilities/heat/VariableHeatCapacitor;create(DLjava/util/function/DoubleSupplier;Ljava/util/function/DoubleSupplier;Ljava/util/function/DoubleSupplier;Lmekanism/api/IContentsListener;)Lmekanism/common/capabilities/heat/VariableHeatCapacitor;"), index = 1)
    private DoubleSupplier conductAround(DoubleSupplier inverseConduction) {
        return () -> inverseConduction.getAsDouble() / nin$surface();
    }

    @WrapOperation(method = "kill", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;getEntitiesWithinAABB(Ljava/lang/Class;Lnet/minecraft/util/math/AxisAlignedBB;)Ljava/util/List;", remap = true))
    private List<Entity> killInRoom(World world, Class<Entity> classEntity, AxisAlignedBB bb, Operation<List<Entity>> original) {
        ReactorShape shape = nin$shape();
        if (shape == null) return original.call(world, classEntity, bb);
        List<Entity> inside = original.call(world, classEntity, ReactorController.bounds(shape, true));
        inside.removeIf(entity -> !shape.contains(MathHelper.floor(entity.posX), MathHelper.floor(entity.posY + entity.height / 2), MathHelper.floor(entity.posZ)));
        return inside;
    }

}

@RequiresMod("mekanismgenerators")
@Mixin(value = TileEntityReactorController.class, remap = false)
abstract class AnyShapeReactorController extends TileEntityReactorBlock implements FusionReactorState.Controller {

    @Unique private EnumFacing nin$outward; // Up as Mekanism's, which have none, or not told yet: its first packet goes before it is placed.

    @Shadow public abstract void formMultiblock(boolean keepBurning);

    @Override
    public EnumFacing nin$getOutward() {
        return MekanismTweaks.unlimitFusionReactor && nin$outward != null ? nin$outward : EnumFacing.UP;
    }

    @Override
    public void nin$setOutward(EnumFacing outward) {
        nin$outward = outward;
        formMultiblock(true);
        if (world.isRemote) world.markBlockRangeForRenderUpdate(pos, pos);
        else {
            markDirty();
            Mekanism.packetHandler.sendUpdatePacket((TileEntityReactorController) (Object) this);
        }
    }

    @Inject(method = "readCustomNBT", at = @At("HEAD"))
    private void readOutward(NBTTagCompound tag, CallbackInfo ci) {
        nin$outward = tag.hasKey(NBT_KEY) ? EnumFacing.byIndex(tag.getInteger(NBT_KEY)) : EnumFacing.UP;
    }

    @Inject(method = "writeCustomNBT", at = @At("HEAD"))
    private void writeOutward(NBTTagCompound tag, CallbackInfo ci) {
        if (nin$outward != null) tag.setInteger(NBT_KEY, nin$outward.getIndex());
    }

    @Inject(method = "getNetworkedData", at = @At(value = "INVOKE", target = "Lmekanism/generators/common/tile/reactor/TileEntityReactorBlock;getNetworkedData(Lmekanism/api/TileNetworkList;)Lmekanism/api/TileNetworkList;", shift = At.Shift.AFTER))
    private void sendOutward(TileNetworkList data, CallbackInfoReturnable<TileNetworkList> cir) {
        data.add(nin$outward == null ? -1 : nin$outward.getIndex());
        data.add(getReactor() == null ? 0 : ((FusionReactorState) getReactor()).nin$getBurnRate());
    }

    @Inject(method = "handlePacketData", at = @At(value = "INVOKE", target = "Lmekanism/generators/common/tile/reactor/TileEntityReactorBlock;handlePacketData(Lio/netty/buffer/ByteBuf;)V", shift = At.Shift.AFTER))
    private void receiveOutward(ByteBuf dataStream, CallbackInfo ci) {
        if (!FMLCommonHandler.instance().getEffectiveSide().isClient()) return;
        int outward = dataStream.readInt();
        int burnRate = dataStream.readInt();
        if (getReactor() != null) ((FusionReactorState) getReactor()).nin$setBurnRate(burnRate);
        if (outward < 0 || EnumFacing.byIndex(outward) == nin$outward) return;
        nin$outward = EnumFacing.byIndex(outward);
        MekanismUtils.updateBlock(world, pos);
    }

    @WrapOperation(method = "handlePacketData", at = @At(value = "INVOKE", target = "Lmekanism/common/CommonProxy;doMultiblockSparkle(Lnet/minecraft/tileentity/TileEntity;Lnet/minecraft/util/math/BlockPos;IIILmekanism/client/SparkleAnimation$INodeChecker;)V"))
    private void sparkleShape(CommonProxy proxy, TileEntity tileEntity, BlockPos renderLoc, int length, int width, int height, SparkleAnimation.INodeChecker checker, Operation<Void> original) {
        ReactorShape shape = nin$getShape();
        if (shape == null) original.call(proxy, tileEntity, renderLoc, length, width, height, checker);
        else proxy.doMultiblockSparkle(tileEntity, new BlockPos(shape.getMin(0), shape.getMin(1), shape.getMin(2)), new BlockPos(shape.getMax(0), shape.getMax(1), shape.getMax(2)), checker);
    }

    // Fuel burns in the tick it comes in, and would not be seen: its tanks are shown with what went through them.

    @Definition(id = "fuelTank", field = "Lmekanism/generators/common/tile/reactor/TileEntityReactorController;fuelTank:Lmekanism/common/capabilities/gas/BasicGasTank;")
    @Definition(id = "getStored", method = "Lmekanism/common/capabilities/gas/BasicGasTank;getStored()I")
    @Expression("this.fuelTank.getStored()")
    @ModifyExpressionValue(method = "getNetworkedData", at = @At("MIXINEXTRAS:EXPRESSION"))
    private int showBurned(int stored) {
        return stored + ((FusionReactorState) getReactor()).nin$getLastBurned();
    }

    @Definition(id = "deuteriumTank", field = "Lmekanism/generators/common/tile/reactor/TileEntityReactorController;deuteriumTank:Lmekanism/common/capabilities/gas/BasicGasTank;")
    @Definition(id = "tritiumTank", field = "Lmekanism/generators/common/tile/reactor/TileEntityReactorController;tritiumTank:Lmekanism/common/capabilities/gas/BasicGasTank;")
    @Definition(id = "getStored", method = "Lmekanism/common/capabilities/gas/BasicGasTank;getStored()I")
    @Expression("this.deuteriumTank.getStored()")
    @Expression("this.tritiumTank.getStored()")
    @ModifyExpressionValue(method = "getNetworkedData", at = @At("MIXINEXTRAS:EXPRESSION"))
    private int showInjected(int stored) {
        return stored + ((FusionReactorState) getReactor()).nin$getLastInjected();
    }

    @Shadow private int getFusionTankCapacityMultiplier() { throw new AssertionError(); }

    @Override
    public double nin$getTankFor(int capacity, int rate) {
        return capacity / (double) Math.max(1, getFusionTankCapacityMultiplier()) * Math.max(1, rate);
    }

    // Where its plasma is.

    @SideOnly(Side.CLIENT)
    @ModifyReturnValue(method = "buildCoreProbePoints", at = @At("RETURN"))
    private List<Vec3d> lookAtPlasma(List<Vec3d> probes) {
        ReactorShape shape = nin$getShape();
        if (shape != null) probes.replaceAll(probe -> new Vec3d(shape.getX() + 0.5 + (probe.x - pos.getX() - 0.5) * shape.getScale(), shape.getY() + 0.5 + (probe.y - pos.getY() + 1.5) * shape.getScale(), shape.getZ() + 0.5 + (probe.z - pos.getZ() - 0.5) * shape.getScale()));
        return probes;
    }

    @ModifyReturnValue(method = "getRenderBoundingBox", at = @At("RETURN"))
    private AxisAlignedBB boundPlasma(AxisAlignedBB bounds) {
        ReactorShape shape = nin$getShape();
        return shape == null ? bounds : ReactorController.bounds(shape, false);
    }

}

@RequiresMod("mekanismgenerators")
@Mixin(value = RenderReactor.class, remap = false)
class AnyShapePlasma {

    @WrapOperation(method = "render(Lmekanism/generators/common/tile/reactor/TileEntityReactorController;DDDFIF)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GlStateManager;translate(FFF)V", remap = true))
    private void placePlasma(float x, float y, float z, Operation<Void> original, @Local(argsOnly = true) TileEntityReactorController tileEntity) {
        ReactorShape shape = ((ReactorController) tileEntity).nin$getShape();
        if (shape == null || !MekanismTweaks.unlimitFusionReactor) {
            original.call(x, y, z);
            return;
        }
        BlockPos pos = tileEntity.getPos();
        original.call((float) (x + shape.getX() - pos.getX()), (float) (y + 2 + shape.getY() - pos.getY()), (float) (z + shape.getZ() - pos.getZ()));
        float scale = (float) shape.getPlasmaScale();
        GlStateManager.scale(scale, scale, scale);
    }

}

/** Full at what it comes to at the present rate. */
@RequiresMod("mekanismgenerators")
@Mixin(value = GuiFusionReactorHeat.class, remap = false)
abstract class AnyRateFusionTanks extends GuiFusionReactorInfo {

    AnyRateFusionTanks() {
        super(null, null);
    }

    @WrapOperation(method = "addGuiElements", at = @At(value = "NEW", target = "(Lmekanism/client/gui/IGuiWrapper;Lmekanism/api/fluid/IExtendedFluidTank;Lmekanism/client/gui/element/gauge/GuiFluidGauge$Type;II)Lmekanism/client/gui/element/gauge/GuiFluidGauge;"))
    private GuiFluidGauge gaugeByRate(IGuiWrapper gui, IExtendedFluidTank tank, GuiFluidGauge.Type type, int x, int y, Operation<GuiFluidGauge> original) {
        return MekanismTweaks.unlimitFusionReactor ? new BurnRateGauge(gui, tank, type, x, y, tileEntity) : original.call(gui, tank, type, x, y);
    }

}

@RequiresMod("mekanismgenerators")
@Mixin(targets = "mekanism.generators.client.gui.GuiFusionReactorHeat$1", remap = false)
class AnyRateFusionPlasma {

    @Shadow @Final GuiFusionReactorHeat this$0;

    @ModifyConstant(method = "getScaledLevel", constant = @Constant(doubleValue = 5E8))
    private double gaugeByRate(double most) {
        TileEntityReactorController controller = this$0.getTileEntity();
        return MekanismTweaks.unlimitFusionReactor && ((FusionReactorState) controller.getReactor()).nin$getBurnRate() > 0 ? controller.getReactor().getMaxPlasmaTemperature(controller.waterTank.getFluidAmount() > 0 && controller.getactivelyCooled()) : most;
    }

}

@RequiresMod("mekanismgenerators")
@Mixin(targets = "mekanism.generators.client.gui.GuiFusionReactorHeat$2", remap = false)
class AnyRateFusionCasing {

    @Shadow @Final GuiFusionReactorHeat this$0;

    @ModifyConstant(method = "getScaledLevel", constant = @Constant(doubleValue = 5E8))
    private double gaugeByRate(double most) {
        TileEntityReactorController controller = this$0.getTileEntity();
        return MekanismTweaks.unlimitFusionReactor && ((FusionReactorState) controller.getReactor()).nin$getBurnRate() > 0 ? controller.getReactor().getMaxCasingTemperature(controller.waterTank.getFluidAmount() > 0 && controller.getactivelyCooled()) : most;
    }

}

/** The controller's face goes outward of any side, as it is placed or turned. */
@RequiresMod("mekanismgenerators")
@Mixin(value = BlockReactor.class, remap = false)
abstract class AnySideReactorController extends Block {

    AnySideReactorController() {
        super(null);
    }

    @ModifyReturnValue(method = "createBlockState", at = @At("RETURN"), remap = true)
    private BlockStateContainer addOutward(BlockStateContainer states) {
        List<IProperty<?>> properties = new ArrayList<>(states.getProperties());
        properties.add(ReactorController.OUTWARD);
        return new BlockStateContainer(this, properties.toArray(new IProperty[0]));
    }

    @ModifyReturnValue(method = "getActualState", at = @At("RETURN"), remap = true)
    private IBlockState showOutward(IBlockState state, IBlockState original, IBlockAccess worldIn, BlockPos pos) {
        return state.withProperty(ReactorController.OUTWARD, ReactorController.getOutward(MekanismUtils.getTileEntitySafe(worldIn, pos)));
    }

    @Override
    public void onBlockPlacedBy(World worldIn, BlockPos pos, IBlockState state, EntityLivingBase placer, ItemStack stack) {
        super.onBlockPlacedBy(worldIn, pos, state, placer, stack);
        ReactorController.place(worldIn, pos, placer);
    }

    @Override
    public EnumFacing[] getValidRotations(World world, BlockPos pos) {
        return ReactorController.getRotations(world, pos);
    }

    @Override
    public boolean rotateBlock(World world, BlockPos pos, EnumFacing axis) {
        return ReactorController.rotate(world, pos, axis);
    }

}

@RequiresMod("mekanismgenerators")
@Mixin(value = BlockStateReactor.ReactorBlockStateMapper.class, remap = false)
class AnySideReactorModel {

    @ModifyReturnValue(method = "getModelResourceLocation", at = @At("RETURN"), remap = true)
    private ModelResourceLocation turnController(ModelResourceLocation location, IBlockState state) {
        return state.getValue(((BlockReactor) state.getBlock()).getTypeProperty()) != BlockStateReactor.ReactorBlockType.REACTOR_CONTROLLER ? location :
                new ModelResourceLocation(new ResourceLocation("mekanismtweaks", "reactor_controller"), "active=" + state.getValue(BlockStateReactor.activeProperty) + ",facing=" + state.getValue(ReactorController.OUTWARD));
    }

}
