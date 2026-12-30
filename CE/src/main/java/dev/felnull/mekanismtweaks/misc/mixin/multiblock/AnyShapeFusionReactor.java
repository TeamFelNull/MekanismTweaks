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
import dev.felnull.mekanismtweaks.bugfix.mixin.GuiTile;
import dev.felnull.mekanismtweaks.misc.BurnRateGauge;
import dev.felnull.mekanismtweaks.misc.FusionReactorState;
import dev.felnull.mekanismtweaks.misc.PlasmaHeat;
import dev.felnull.mekanismtweaks.misc.ReactorController;
import dev.felnull.mekanismtweaks.misc.ReactorShape;
import io.netty.buffer.ByteBuf;
import mekanism.api.TileNetworkList;
import mekanism.client.SparkleAnimation;
import mekanism.client.gui.IGuiWrapper;
import mekanism.client.gui.element.gauge.GuiFluidGauge;
import mekanism.client.gui.element.gauge.GuiGauge;
import mekanism.common.CommonProxy;
import mekanism.common.Mekanism;
import mekanism.common.util.MekanismUtils;
import mekanism.common.util.UnitDisplayUtils.TemperatureUnit;
import mekanism.generators.client.gui.GuiReactorHeat;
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
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.FMLCommonHandler;
import org.spongepowered.asm.mixin.Final;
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
import java.util.List;

/** Any sealed room with one controller in its walls makes a reactor, whose plasma and walls count what it holds and how it warms. */
@RequiresMod("mekanismgenerators")
@Mixin(value = FusionReactor.class, remap = false)
abstract class AnyShapeFusionReactor implements FusionReactorState {

    @Shadow public TileEntityReactorController controller;
    @Shadow public double plasmaTemperature, lastPlasmaTemperature, lastCaseTemperature;
    @Shadow public int injectionRate;
    @Shadow public boolean burning;
    @Shadow public static double burnTemperature, plasmaHeatCapacity, caseHeatCapacity, plasmaCaseConductivity;

    @Unique private int nin$lastBurned, nin$burnedBefore, nin$lastInjected;
    @Unique private int nin$injectionBefore = -1;
    @Unique private int nin$injectionLast = -1;

    @Unique
    private ReactorShape nin$shape() {
        return controller == null ? null : ((ReactorShape.Owner) controller).nin$getShape();
    }

    /** The plasma keeps the heat it had over its surroundings'. */
    @Override
    public void nin$reshape(ReactorShape shape, double walls) {
        if (controller.getWorld().isRemote && nin$shape() != null) return; // The server's.
        double heat = nin$heat().heat(plasmaTemperature);
        nin$take(shape, walls);
        if (heat > 0) plasmaTemperature = lastPlasmaTemperature = nin$heat().temperature(heat);
    }

    // What the reactor burns, and by how much.

    @Unique
    private PlasmaHeat nin$heat() {
        return new PlasmaHeat(burnTemperature, plasmaHeatCapacity, nin$shape() == null ? 1 : nin$shape().getVolume());
    }

    /** What Mekanism's burning plasma would warm by, as this one does. */
    @Unique
    private double nin$warm(double kelvins) {
        PlasmaHeat plasma = nin$heat();
        return plasma.temperature(plasma.heat(plasmaTemperature) + kelvins * plasmaHeatCapacity) - plasmaTemperature;
    }

    @WrapMethod(method = "addTemperatureFromEnergyInput")
    private void warmByLaser(double energyAdded, Operation<Void> original) {
        if (!MekanismTweaks.unlimitFusionReactor) original.call(energyAdded);
        else if (Double.isFinite(energyAdded) && energyAdded > 0) plasmaTemperature = nin$heat().laser(plasmaTemperature, energyAdded);
    }

    @Definition(id = "plasmaHeatCapacity", field = "Lmekanism/generators/common/FusionReactor;plasmaHeatCapacity:D")
    @Expression("? / plasmaHeatCapacity")
    @ModifyExpressionValue(method = "burnFuel", at = @At("MIXINEXTRAS:EXPRESSION"))
    private double warmByFuel(double kelvins) {
        return MekanismTweaks.unlimitFusionReactor ? nin$warm(kelvins) : kelvins;
    }

    @Definition(id = "plasmaHeatCapacity", field = "Lmekanism/generators/common/FusionReactor;plasmaHeatCapacity:D")
    @Expression("? / plasmaHeatCapacity")
    @ModifyExpressionValue(method = "transferHeat", at = @At("MIXINEXTRAS:EXPRESSION"))
    private double coolByCasing(double kelvins) {
        return MekanismTweaks.unlimitFusionReactor ? -nin$warm(-kelvins) : kelvins;
    }

    @Definition(id = "lastPlasmaTemperature", field = "Lmekanism/generators/common/FusionReactor;lastPlasmaTemperature:D")
    @Definition(id = "lastCaseTemperature", field = "Lmekanism/generators/common/FusionReactor;lastCaseTemperature:D")
    @Expression("? * (this.lastPlasmaTemperature - this.lastCaseTemperature)")
    @ModifyExpressionValue(method = "transferHeat", at = @At("MIXINEXTRAS:EXPRESSION"))
    private double conductByCurve(double plasmaCaseHeat) {
        return MekanismTweaks.unlimitFusionReactor ? nin$heat().conduct(lastPlasmaTemperature, lastCaseTemperature, caseHeatCapacity * ReactorShape.contents(nin$shape()), plasmaCaseConductivity, nin$surface()) : plasmaCaseHeat;
    }

    /** For as much as the rate can be set to, as fuel put in by hand burns at any. */
    @ModifyExpressionValue(method = "setInjectionRate", at = @At(value = "INVOKE", target = "Ljava/lang/Math;max(II)I"))
    private int holdForAnyRate(int rate) {
        return MekanismTweaks.unlimitFusionReactor ? FusionReactor.MAX_INJECTION : rate;
    }

    @Override
    public int nin$getBurnRate() {
        int configured = nin$injectionBefore < 0 ? injectionRate : (int) (((long) nin$injectionBefore + nin$injectionLast + 1) / 2);
        return Math.max(configured, (int) (((long) nin$burnedBefore + nin$lastBurned + 1) / 2));
    }

    @Override
    public void nin$setBurnRate(int rate) {
        nin$burnedBefore = nin$lastBurned = rate;
        nin$injectionBefore = nin$injectionLast = 0;
    }

    @Override
    public int nin$getLastBurned() {
        return nin$lastBurned;
    }

    @Override
    public int nin$getLastInjected() {
        return nin$lastInjected;
    }

    @WrapMethod(method = "injectFuel")
    private void countInjected(Operation<Void> original) {
        int stored = controller.deuteriumTank.getStored();
        original.call();
        nin$lastInjected = stored - controller.deuteriumTank.getStored();
    }

    @Inject(method = "simulate", at = @At("HEAD"))
    private void countAnew(CallbackInfo ci) {
        if (controller.getWorld().isRemote) return;
        nin$injectionBefore = nin$injectionLast < 0 ? injectionRate : nin$injectionLast;
        nin$injectionLast = injectionRate;
        nin$burnedBefore = nin$lastBurned;
        nin$lastBurned = nin$lastInjected = 0;
    }

    @ModifyReturnValue(method = "burnFuel", at = @At("RETURN"))
    private int countBurned(int fuelBurned) {
        return nin$lastBurned = fuelBurned;
    }

    @ModifyExpressionValue(method = {"getMaxPlasmaTemperature", "getMaxCasingTemperature"}, at = @At(value = "FIELD", target = "Lmekanism/generators/common/FusionReactor;injectionRate:I"))
    private int warmByBurned(int rate) {
        return MekanismTweaks.unlimitFusionReactor ? nin$getBurnRate() : rate;
    }

    // The heat goes through the room's sides.

    /** No more of them than cool the walls by a tick's 0.6 of their heat, past which it would swing. */
    @Unique
    private double nin$surface() {
        return nin$shape() == null ? 1 : Math.min(nin$shape().getSurface(), ReactorShape.contents(nin$shape()) / 0.6);
    }

    @ModifyExpressionValue(method = {"getMinInjectionRate", "getMaxPlasmaTemperature", "getIgnitionTemperature"}, at = @At(value = "FIELD", target = "Lmekanism/generators/common/FusionReactor;plasmaCaseConductivity:D"))
    private double conductPlasma(double conductivity) {
        return conductivity * nin$surface();
    }

    @ModifyExpressionValue(method = {"transferHeat", "getMinInjectionRate", "getMaxPlasmaTemperature", "getMaxCasingTemperature", "getIgnitionTemperature", "getSteamPerTick"}, at = @At(value = "FIELD", target = "Lmekanism/generators/common/FusionReactor;caseWaterConductivity:D"))
    private double conductWater(double conductivity) {
        return conductivity * nin$surface();
    }

    @ModifyExpressionValue(method = {"transferHeat", "getMinInjectionRate", "getMaxPlasmaTemperature", "getMaxCasingTemperature", "getIgnitionTemperature", "getPassiveGeneration", "getInverseConductionCoefficient"}, at = @At(value = "FIELD", target = "Lmekanism/generators/common/FusionReactor;caseAirConductivity:D"))
    private double conductAir(double conductivity) {
        return conductivity * nin$surface();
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

    @Inject(method = "readFromNBT", at = @At("HEAD"), remap = true)
    private void readOutward(NBTTagCompound tag, CallbackInfo ci) {
        nin$outward = tag.hasKey(NBT_KEY) ? EnumFacing.byIndex(tag.getInteger(NBT_KEY)) : EnumFacing.UP;
    }

    @Inject(method = "writeToNBT", at = @At("HEAD"), remap = true)
    private void writeOutward(NBTTagCompound tag, CallbackInfoReturnable<NBTTagCompound> cir) {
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

    @Definition(id = "fuelTank", field = "Lmekanism/generators/common/tile/reactor/TileEntityReactorController;fuelTank:Lmekanism/api/gas/GasTank;")
    @Definition(id = "getStored", method = "Lmekanism/api/gas/GasTank;getStored()I")
    @Expression("this.fuelTank.getStored()")
    @ModifyExpressionValue(method = "getNetworkedData", at = @At("MIXINEXTRAS:EXPRESSION"))
    private int showBurned(int stored) {
        return stored + ((FusionReactorState) getReactor()).nin$getLastBurned();
    }

    @Definition(id = "deuteriumTank", field = "Lmekanism/generators/common/tile/reactor/TileEntityReactorController;deuteriumTank:Lmekanism/api/gas/GasTank;")
    @Definition(id = "tritiumTank", field = "Lmekanism/generators/common/tile/reactor/TileEntityReactorController;tritiumTank:Lmekanism/api/gas/GasTank;")
    @Definition(id = "getStored", method = "Lmekanism/api/gas/GasTank;getStored()I")
    @Expression("this.deuteriumTank.getStored()")
    @Expression("this.tritiumTank.getStored()")
    @ModifyExpressionValue(method = "getNetworkedData", at = @At("MIXINEXTRAS:EXPRESSION"))
    private int showInjected(int stored) {
        return stored + ((FusionReactorState) getReactor()).nin$getLastInjected();
    }

    @Override
    public double nin$getTankFor(int capacity, int rate) {
        return (double) capacity / FusionReactor.MAX_INJECTION * Math.max(1, rate);
    }

    // Where its plasma is.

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
@Mixin(value = GuiReactorHeat.class, remap = false)
class AnyRateFusionTanks {

    @WrapOperation(method = "<init>", at = @At(value = "NEW", target = "(Lmekanism/client/gui/element/gauge/GuiFluidGauge$IFluidInfoHandler;Lmekanism/client/gui/element/gauge/GuiGauge$Type;Lmekanism/client/gui/IGuiWrapper;Lnet/minecraft/util/ResourceLocation;II)Lmekanism/client/gui/element/gauge/GuiFluidGauge;"))
    private GuiFluidGauge gaugeByRate(GuiFluidGauge.IFluidInfoHandler handler, GuiGauge.Type type, IGuiWrapper gui, ResourceLocation def, int x, int y, Operation<GuiFluidGauge> original, @Local(argsOnly = true) TileEntityReactorController tile) {
        return MekanismTweaks.unlimitFusionReactor ? new BurnRateGauge(handler, type, gui, def, x, y, tile) : original.call(handler, type, gui, def, x, y);
    }

}

@RequiresMod("mekanismgenerators")
@Mixin(targets = "mekanism.generators.client.gui.GuiReactorHeat$1", remap = false)
class AnyRateFusionPlasma {

    @Shadow @Final GuiReactorHeat this$0;

    @ModifyConstant(method = "getMaxLevel", constant = @Constant(doubleValue = 5E8))
    private double gaugeByRate(double most) {
        TileEntityReactorController controller = (TileEntityReactorController) ((GuiTile) this$0).nin$getTile();
        if (!MekanismTweaks.unlimitFusionReactor || controller.getReactor() == null || ((FusionReactorState) controller.getReactor()).nin$getBurnRate() == 0) return most;
        return TemperatureUnit.AMBIENT.convertToK(controller.getReactor().getMaxPlasmaTemperature(controller.waterTank.getFluidAmount() > 0), true);
    }

}

@RequiresMod("mekanismgenerators")
@Mixin(targets = "mekanism.generators.client.gui.GuiReactorHeat$3", remap = false)
class AnyRateFusionCasing {

    @Shadow @Final GuiReactorHeat this$0;

    @ModifyConstant(method = "getMaxLevel", constant = @Constant(doubleValue = 5E8))
    private double gaugeByRate(double most) {
        TileEntityReactorController controller = (TileEntityReactorController) ((GuiTile) this$0).nin$getTile();
        if (!MekanismTweaks.unlimitFusionReactor || controller.getReactor() == null || ((FusionReactorState) controller.getReactor()).nin$getBurnRate() == 0) return most;
        return TemperatureUnit.AMBIENT.convertToK(controller.getReactor().getMaxCasingTemperature(controller.waterTank.getFluidAmount() > 0), true);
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
