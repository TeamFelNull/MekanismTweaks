package dev.felnull.mekanismtweaks.misc.mixin.multiblock;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import cpw.mods.fml.common.FMLCommonHandler;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.RequiresMod;
import dev.felnull.mekanismtweaks.misc.BurnRateGauge;
import dev.felnull.mekanismtweaks.misc.FusionReactorState;
import dev.felnull.mekanismtweaks.misc.PlasmaHeat;
import dev.felnull.mekanismtweaks.misc.ReactorController;
import dev.felnull.mekanismtweaks.misc.ReactorShape;
import io.netty.buffer.ByteBuf;
import mekanism.api.Coord4D;
import mekanism.api.util.UnitDisplayUtils.TemperatureUnit;
import mekanism.client.gui.IGuiWrapper;
import mekanism.client.gui.element.GuiFluidGauge;
import mekanism.client.gui.element.GuiGauge;
import mekanism.common.CTMData;
import mekanism.common.CTMTextureData;
import mekanism.common.Mekanism;
import mekanism.common.network.PacketTileEntity.TileEntityMessage;
import mekanism.common.util.MekanismUtils;
import mekanism.generators.client.gui.GuiReactorHeat;
import mekanism.generators.client.render.RenderReactor;
import mekanism.generators.common.FusionReactor;
import mekanism.generators.common.block.BlockReactor;
import mekanism.generators.common.tile.reactor.TileEntityReactorBlock;
import mekanism.generators.common.tile.reactor.TileEntityReactorController;
import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MathHelper;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;
import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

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
        if (controller.getWorldObj().isRemote && nin$shape() != null) return; // The server's.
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
        return MekanismTweaks.unlimitFusionReactor ? ReactorController.MAX_INJECTION : rate;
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
        if (controller.getWorldObj().isRemote) return;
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

    @WrapOperation(method = "kill", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;getEntitiesWithinAABB(Ljava/lang/Class;Lnet/minecraft/util/AxisAlignedBB;)Ljava/util/List;", remap = true))
    private List<Entity> killInRoom(World world, Class<Entity> classEntity, AxisAlignedBB bb, Operation<List<Entity>> original) {
        ReactorShape shape = nin$shape();
        if (shape == null) return original.call(world, classEntity, bb);
        List<Entity> inside = original.call(world, classEntity, ReactorController.bounds(shape, true));
        inside.removeIf(entity -> !shape.contains(MathHelper.floor_double(entity.posX), MathHelper.floor_double(entity.posY + entity.height / 2), MathHelper.floor_double(entity.posZ)));
        return inside;
    }

}

@RequiresMod("mekanismgenerators")
@Mixin(value = TileEntityReactorController.class, remap = false)
abstract class AnyShapeReactorController extends TileEntityReactorBlock implements FusionReactorState.Controller {

    @Unique private ForgeDirection nin$outward; // Up as Mekanism's, which have none, or not told yet: its first packet goes before it is placed.

    @Shadow public abstract void formMultiblock(boolean keepBurning);

    @Override
    public ForgeDirection nin$getOutward() {
        return MekanismTweaks.unlimitFusionReactor && nin$outward != null ? nin$outward : ForgeDirection.UP;
    }

    @Override
    public void nin$setOutward(ForgeDirection outward) {
        nin$outward = outward;
        formMultiblock(true);
        if (worldObj.isRemote) worldObj.markBlockRangeForRenderUpdate(xCoord, yCoord, zCoord, xCoord, yCoord, zCoord);
        else {
            markDirty();
            Coord4D location = Coord4D.get(this);
            Mekanism.packetHandler.sendToAllAround(new TileEntityMessage(location, getNetworkedData(new ArrayList())), location.getTargetPoint(50D));
        }
    }

    @Inject(method = "readFromNBT", at = @At("HEAD"), remap = true)
    private void readOutward(NBTTagCompound tag, CallbackInfo ci) {
        nin$outward = tag.hasKey(NBT_KEY) ? ForgeDirection.getOrientation(tag.getInteger(NBT_KEY)) : ForgeDirection.UP;
    }

    @Inject(method = "writeToNBT", at = @At("HEAD"), remap = true)
    private void writeOutward(NBTTagCompound tag, CallbackInfo ci) {
        if (nin$outward != null) tag.setInteger(NBT_KEY, nin$outward.ordinal());
    }

    @Inject(method = "getNetworkedData", at = @At(value = "INVOKE", target = "Lmekanism/generators/common/tile/reactor/TileEntityReactorBlock;getNetworkedData(Ljava/util/ArrayList;)Ljava/util/ArrayList;", shift = At.Shift.AFTER))
    private void sendOutward(ArrayList data, CallbackInfoReturnable<ArrayList> cir) {
        data.add(nin$outward == null ? -1 : nin$outward.ordinal());
        data.add(getReactor() == null ? 0 : ((FusionReactorState) getReactor()).nin$getBurnRate());
    }

    @Inject(method = "handlePacketData", at = @At(value = "INVOKE", target = "Lmekanism/generators/common/tile/reactor/TileEntityReactorBlock;handlePacketData(Lio/netty/buffer/ByteBuf;)V", shift = At.Shift.AFTER))
    private void receiveOutward(ByteBuf dataStream, CallbackInfo ci) {
        if (!FMLCommonHandler.instance().getEffectiveSide().isClient()) return;
        int outward = dataStream.readInt();
        int burnRate = dataStream.readInt();
        if (getReactor() != null) ((FusionReactorState) getReactor()).nin$setBurnRate(burnRate);
        if (outward < 0 || ForgeDirection.getOrientation(outward) == nin$outward) return;
        nin$outward = ForgeDirection.getOrientation(outward);
        MekanismUtils.updateBlock(worldObj, xCoord, yCoord, zCoord);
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
        return (double) capacity / ReactorController.MAX_INJECTION * Math.max(1, rate);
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

    @WrapOperation(method = "renderAModelAt", at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/GL11;glTranslated(DDD)V"))
    private void placePlasma(double x, double y, double z, Operation<Void> original, @Local(argsOnly = true) TileEntityReactorController tileEntity) {
        ReactorShape shape = ((ReactorController) tileEntity).nin$getShape();
        if (shape == null || !MekanismTweaks.unlimitFusionReactor) {
            original.call(x, y, z);
            return;
        }
        original.call(x + shape.getX() - tileEntity.xCoord, y + 2 + shape.getY() - tileEntity.yCoord, z + shape.getZ() - tileEntity.zCoord);
        double scale = shape.getPlasmaScale();
        GL11.glScaled(scale, scale, scale);
    }

}

/** Full at what it comes to at the present rate. */
@RequiresMod("mekanismgenerators")
@Mixin(value = GuiReactorHeat.class, remap = false)
class AnyRateFusionTanks {

    @WrapOperation(method = "<init>", at = @At(value = "NEW", target = "(Lmekanism/client/gui/element/GuiFluidGauge$IFluidInfoHandler;Lmekanism/client/gui/element/GuiGauge$Type;Lmekanism/client/gui/IGuiWrapper;Lnet/minecraft/util/ResourceLocation;II)Lmekanism/client/gui/element/GuiFluidGauge;"))
    private GuiFluidGauge gaugeByRate(GuiFluidGauge.IFluidInfoHandler handler, GuiGauge.Type type, IGuiWrapper gui, ResourceLocation def, int x, int y, Operation<GuiFluidGauge> original, @Local(argsOnly = true) TileEntityReactorController tile) {
        return MekanismTweaks.unlimitFusionReactor ? new BurnRateGauge(handler, type, gui, def, x, y, tile) : original.call(handler, type, gui, def, x, y);
    }

}

@RequiresMod("mekanismgenerators")
@Mixin(targets = "mekanism.generators.client.gui.GuiReactorHeat$2", remap = false)
class AnyRateFusionPlasma {

    @Shadow @Final GuiReactorHeat this$0;

    @ModifyConstant(method = "getMaxLevel", constant = @Constant(doubleValue = 5E8))
    private double gaugeByRate(double most) {
        TileEntityReactorController controller = this$0.tileEntity;
        if (!MekanismTweaks.unlimitFusionReactor || controller.getReactor() == null || ((FusionReactorState) controller.getReactor()).nin$getBurnRate() == 0) return most;
        return TemperatureUnit.AMBIENT.convertToK(controller.getReactor().getMaxPlasmaTemperature(controller.waterTank.getFluidAmount() > 0), true);
    }

}

@RequiresMod("mekanismgenerators")
@Mixin(targets = "mekanism.generators.client.gui.GuiReactorHeat$4", remap = false)
class AnyRateFusionCasing {

    @Shadow @Final GuiReactorHeat this$0;

    @ModifyConstant(method = "getMaxLevel", constant = @Constant(doubleValue = 5E8))
    private double gaugeByRate(double most) {
        TileEntityReactorController controller = this$0.tileEntity;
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

    @ModifyVariable(method = "getIcon(Lnet/minecraft/world/IBlockAccess;IIII)Lnet/minecraft/util/IIcon;", at = @At("HEAD"), argsOnly = true, ordinal = 3, remap = true)
    private int showFace(int side, IBlockAccess world, int x, int y, int z) {
        if (!(world.getTileEntity(x, y, z) instanceof ReactorController)) return side;
        return side == ReactorController.getOutward(world, x, y, z).ordinal() ? 1 : 0;
    }

    /** Its texture goes to the side for each block drawn, as Mekanism sets the facing of others. */
    @ModifyReturnValue(method = "getCTMData", at = @At("RETURN"))
    private CTMData turnFace(CTMData ctm, IBlockAccess world, int x, int y, int z, int meta) {
        if (!(world.getTileEntity(x, y, z) instanceof ReactorController)) return ctm;
        CTMTextureData[] sides = ctm.sideOverrides;
        CTMTextureData face = Arrays.stream(sides).filter(Objects::nonNull).findFirst().orElse(null);
        Arrays.fill(sides, null);
        sides[ReactorController.getOutward(world, x, y, z).ordinal()] = face;
        return ctm;
    }

    @Override
    public void onBlockPlacedBy(World worldIn, int x, int y, int z, EntityLivingBase placer, ItemStack itemIn) {
        super.onBlockPlacedBy(worldIn, x, y, z, placer, itemIn);
        ReactorController.place(worldIn, x, y, z, placer);
    }

    @Override
    public ForgeDirection[] getValidRotations(World worldObj, int x, int y, int z) {
        return ReactorController.getRotations(worldObj, x, y, z);
    }

    @Override
    public boolean rotateBlock(World worldObj, int x, int y, int z, ForgeDirection axis) {
        return ReactorController.rotate(worldObj, x, y, z, axis);
    }

}
