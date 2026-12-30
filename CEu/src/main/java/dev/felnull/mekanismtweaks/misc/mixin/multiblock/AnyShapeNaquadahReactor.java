package dev.felnull.mekanismtweaks.misc.mixin.multiblock;

import com.jerry.mekextras.client.ClientProxy;
import com.jerry.mekextras.client.gui.GuiExtraReactorHeat;
import com.jerry.mekextras.client.render.tileentity.RenderExtraNaquadahReactor;
import com.jerry.mekextras.common.block.BlockExtraMachine;
import com.jerry.mekextras.common.block.BlockExtraReactor;
import com.jerry.mekextras.common.content.reactor.SynchronizedExtraReactorData;
import com.jerry.mekextras.common.registries.ExtraBlocks;
import com.jerry.mekextras.common.tile.multiblock.TileEntityExtraReactorCasing;
import com.jerry.mekextras.common.tile.multiblock.TileEntityExtraReactorController;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.RequiresMod;
import dev.felnull.mekanismtweaks.misc.NaquadahBlocks;
import dev.felnull.mekanismtweaks.misc.NaquadahReactorState;
import dev.felnull.mekanismtweaks.misc.ReactorController;
import dev.felnull.mekanismtweaks.misc.ReactorShape;
import io.netty.buffer.ByteBuf;
import mekanism.api.Action;
import mekanism.api.AutomationType;
import mekanism.api.TileNetworkList;
import mekanism.api.gas.GasStack;
import mekanism.api.gas.GasTank;
import mekanism.common.Mekanism;
import mekanism.common.block.states.BlockStateFacing;
import mekanism.common.capabilities.tank.ValidatingGasTank;
import mekanism.common.util.MekanismUtils;
import mekanism.common.util.TileUtils;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.client.renderer.block.statemap.StateMapperBase;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.fml.common.FMLCommonHandler;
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

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.DoubleSupplier;

@RequiresMod("mekanism_extras")
@Mixin(value = SynchronizedExtraReactorData.class, remap = false)
abstract class NaquadahReactorHeat {

    @Shadow public double plasmaTemperature;
    @Shadow public int laserCharges;

    @Unique
    private ReactorShape nin$shape() {
        return ((NaquadahReactorState) this).nin$getShape();
    }

    // A laser warms the plasma by its volume, and with every charge taken, too.

    @Expression("? * 50000000.0")
    @ModifyExpressionValue(method = {"addLaserEnergy", "restoreLaserChargeTemperature"}, at = @At("MIXINEXTRAS:EXPRESSION"))
    private double warmByVolume(double temperature) {
        return nin$shape() == null ? temperature : temperature / nin$shape().getVolume();
    }

    @WrapMethod(method = "addLaserEnergy")
    private void warmCharged(double amount, Operation<Void> original) {
        int charges = laserCharges;
        original.call(amount);
        double rest = amount - (laserCharges - charges) * SynchronizedExtraReactorData.LASER_PER_CHARGE;
        if (nin$shape() != null && laserCharges >= 64 && rest > 0) plasmaTemperature = Math.min(SynchronizedExtraReactorData.MAX_PLASMA_TEMPERATURE, plasmaTemperature + rest / nin$shape().getVolume());
    }

    @ModifyConstant(method = "tick", constant = @Constant(doubleValue = 1E6))
    private double coolBySurface(double cooling) {
        return nin$shape() == null ? cooling : cooling * nin$shape().getSurface() / nin$shape().getVolume();
    }

    // The heat goes through the room's sides.

    @ModifyConstant(method = {"getMinInjectionRate", "getMaxPlasmaTemperature", "getMaxCasingTemperature", "getLastEnvironmentLoss"}, constant = @Constant(doubleValue = 0.1))
    private double conductAir(double conductivity) {
        return conductivity * nin$surface();
    }

    @ModifyConstant(method = {"getMinInjectionRate", "getMaxPlasmaTemperature", "getLastTransferLoss"}, constant = @Constant(doubleValue = 0.2))
    private double conductPlasma(double conductivity) {
        return conductivity * nin$surface();
    }

    @ModifyReturnValue(method = "getCoolingConductivity", at = @At("RETURN"))
    private double conductWater(double conductivity) {
        return conductivity * nin$surface();
    }

    /** Folded of the ignition temperature and the plasma's conductivity, the air's and the thermocouples' efficiency, and the water's and what steam is made of. */
    @ModifyConstant(method = "getMinInjectionRate", constant = @Constant(doubleValue = 8E7))
    private double conductIgnition(double conductivity) {
        return conductivity * nin$surface();
    }

    @ModifyConstant(method = "getPassiveGeneration", constant = @Constant(doubleValue = 0.1 * 0.1))
    private double conductThermocouples(double conductivity) {
        return conductivity * nin$surface();
    }

    @ModifyConstant(method = "getSteamPerTick", constant = @Constant(doubleValue = 0.24))
    private double conductSteam(double conductivity) {
        return conductivity * nin$surface();
    }

    @ModifyConstant(method = "vaporizeWater", constant = @Constant(doubleValue = 0.3))
    private double conductBoiling(double conductivity) {
        return conductivity * nin$surface();
    }

    @ModifyArg(method = "<init>", at = @At(value = "INVOKE", target = "Lmekanism/common/capabilities/heat/VariableHeatCapacitor;create(DLjava/util/function/DoubleSupplier;Ljava/util/function/DoubleSupplier;Ljava/util/function/DoubleSupplier;Lmekanism/api/IContentsListener;)Lmekanism/common/capabilities/heat/VariableHeatCapacitor;"), index = 1)
    private DoubleSupplier conductAround(DoubleSupplier inverseConduction) {
        return () -> inverseConduction.getAsDouble() / nin$surface();
    }

    @Unique
    private double nin$surface() {
        return nin$shape() == null ? 1 : nin$shape().getSurface();
    }

    @ModifyExpressionValue(method = "killEntitiesInside", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;getEntitiesWithinAABB(Ljava/lang/Class;Lnet/minecraft/util/math/AxisAlignedBB;)Ljava/util/List;", remap = true))
    private List<Entity> killInRoom(List<Entity> inside) {
        if (nin$shape() != null) inside.removeIf(entity -> !nin$shape().contains(MathHelper.floor(entity.posX), MathHelper.floor(entity.posY + entity.height / 2), MathHelper.floor(entity.posZ)));
        return inside;
    }

    // Fuel burns in the tick it comes in, and would not be seen: its tanks are shown with what went through them.

    @Unique private final Map<GasTank, GasStack> nin$passed = new IdentityHashMap<>();

    @Inject(method = "tick", at = @At("HEAD"))
    private void countAnew(World world, CallbackInfo ci) {
        nin$passed.clear();
    }

    @WrapOperation(method = {"injectFuel", "burnFromFuel"}, at = @At(value = "INVOKE", target = "Lmekanism/common/capabilities/tank/ValidatingGasTank;extract(ILmekanism/api/Action;Lmekanism/api/AutomationType;)Lmekanism/api/gas/GasStack;"))
    private GasStack countPassed(ValidatingGasTank instance, int amount, Action action, AutomationType automationType, Operation<GasStack> original) {
        GasStack passed = original.call(instance, amount, action, automationType);
        if (passed != null) nin$passed.put(instance, passed.copy());
        return passed;
    }

    @WrapOperation(method = "addStructureData", at = @At(value = "INVOKE", target = "Lmekanism/common/util/TileUtils;addTankData(Lmekanism/api/TileNetworkList;Lmekanism/api/gas/GasTank;)V"))
    private void showPassed(TileNetworkList data, GasTank tank, Operation<Void> original) {
        GasStack passed = nin$passed.get(tank);
        if (passed == null) original.call(data, tank);
        else TileUtils.addGasStack(data, passed.copy().withAmount(tank.getStored() + passed.amount));
    }

}

@RequiresMod("mekanism_extras")
@Mixin(value = TileEntityExtraReactorController.class, remap = false)
abstract class AnySideNaquadahReactor extends TileEntityExtraReactorCasing implements ReactorController {

    @Unique private EnumFacing nin$outward; // Up as Mekanism's, which have none, or not told yet: its first packet goes before it is placed.

    @Override
    public ReactorShape nin$getShape() {
        return structure == null ? null : ((NaquadahReactorState) structure).nin$getShape();
    }

    @Override
    public EnumFacing nin$getOutward() {
        return MekanismTweaks.unlimitFusionReactor && nin$outward != null ? nin$outward : EnumFacing.UP;
    }

    @Override
    public void nin$setOutward(EnumFacing outward) {
        nin$outward = outward;
        if (world.isRemote) {
            world.markBlockRangeForRenderUpdate(pos, pos);
            return;
        }
        NaquadahBlocks.formAgain((TileEntityExtraReactorController) (Object) this);
        markDirty();
        Mekanism.packetHandler.sendUpdatePacket(this);
    }

    @Override
    public void readCustomNBT(NBTTagCompound nbtTags) {
        super.readCustomNBT(nbtTags);
        nin$outward = nbtTags.hasKey(NBT_KEY) ? EnumFacing.byIndex(nbtTags.getInteger(NBT_KEY)) : EnumFacing.UP;
    }

    @Override
    public void writeCustomNBT(NBTTagCompound nbtTags) {
        super.writeCustomNBT(nbtTags);
        if (nin$outward != null) nbtTags.setInteger(NBT_KEY, nin$outward.getIndex());
    }

    @Inject(method = "getNetworkedData", at = @At("RETURN"))
    private void sendOutward(TileNetworkList data, CallbackInfoReturnable<TileNetworkList> cir) {
        data.add(nin$outward == null ? -1 : nin$outward.getIndex());
    }

    @Inject(method = "handlePacketData", at = @At("TAIL"))
    private void receiveOutward(ByteBuf dataStream, CallbackInfo ci) {
        if (!FMLCommonHandler.instance().getEffectiveSide().isClient()) return;
        int outward = dataStream.readInt();
        if (outward < 0 || EnumFacing.byIndex(outward) == nin$outward) return;
        nin$outward = EnumFacing.byIndex(outward);
        MekanismUtils.updateBlock(world, pos);
    }

    @ModifyReturnValue(method = "getRenderBoundingBox", at = @At("RETURN"))
    private AxisAlignedBB boundPlasma(AxisAlignedBB bounds) {
        ReactorShape shape = nin$getShape();
        return shape == null ? bounds : ReactorController.bounds(shape, false);
    }

}

@RequiresMod("mekanism_extras")
@Mixin(value = BlockExtraReactor.class, remap = false)
abstract class AnySideNaquadahController extends BlockExtraMachine {

    AnySideNaquadahController() {
        super(null);
    }

    @Shadow public abstract BlockExtraReactor.Kind getKind();

    @Override
    public IBlockState getActualState(IBlockState state, IBlockAccess world, BlockPos pos) {
        IBlockState actual = super.getActualState(state, world, pos);
        return getKind() == BlockExtraReactor.Kind.CONTROLLER ? actual.withProperty(BlockStateFacing.facingProperty, ReactorController.getOutward(MekanismUtils.getTileEntitySafe(world, pos))) : actual;
    }

    @Inject(method = "onBlockPlacedBy", at = @At("HEAD"), remap = true)
    private void placeController(World world, BlockPos pos, IBlockState state, EntityLivingBase placer, ItemStack stack, CallbackInfo ci) {
        ReactorController.place(world, pos, placer);
    }

    @Override
    public EnumFacing[] getValidRotations(World world, BlockPos pos) {
        return getKind() == BlockExtraReactor.Kind.CONTROLLER ? ReactorController.getRotations(world, pos) : super.getValidRotations(world, pos);
    }

    @Override
    public boolean rotateBlock(World world, BlockPos pos, EnumFacing axis) {
        return getKind() == BlockExtraReactor.Kind.CONTROLLER ? ReactorController.rotate(world, pos, axis) : super.rotateBlock(world, pos, axis);
    }

}

@RequiresMod("mekanism_extras")
@Mixin(value = ClientProxy.class, remap = false)
class AnySideNaquadahModel {

    @Inject(method = "registerRenders", at = @At("TAIL"))
    private void turnController(CallbackInfo ci) {
        ModelLoader.setCustomStateMapper(ExtraBlocks.NAQUADAH_REACTOR_CONTROLLER, new StateMapperBase() {
            @Override
            protected ModelResourceLocation getModelResourceLocation(IBlockState state) {
                return new ModelResourceLocation(new ResourceLocation("mekanismtweaks", "naquadah_reactor_controller"), getPropertyString(state.getProperties()));
            }
        });
    }

}

@RequiresMod("mekanism_extras")
@Mixin(value = RenderExtraNaquadahReactor.class, remap = false)
class AnyShapeNaquadahPlasma {

    @WrapOperation(method = "render(Lcom/jerry/mekextras/common/tile/multiblock/TileEntityExtraReactorController;DDDFIF)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GlStateManager;translate(FFF)V", remap = true))
    private void placePlasma(float x, float y, float z, Operation<Void> original, @Local(argsOnly = true) TileEntityExtraReactorController tile) {
        ReactorShape shape = ((ReactorController) tile).nin$getShape();
        if (shape == null || !MekanismTweaks.unlimitFusionReactor) {
            original.call(x, y, z);
            return;
        }
        BlockPos pos = tile.getPos();
        original.call((float) (x + shape.getX() - pos.getX()), (float) (y + 4 + shape.getY() - pos.getY()), (float) (z + shape.getZ() - pos.getZ()));
        float scale = (float) shape.getPlasmaScale() / 2; // Of parts drawn twice as large.
        GlStateManager.scale(scale, scale, scale);
    }

}

/** Full at what it comes to at the present rate. */
@RequiresMod("mekanism_extras")
@Mixin(targets = "com.jerry.mekextras.client.gui.GuiExtraReactorHeat$1", remap = false)
class AnyRateNaquadahPlasma {

    @Shadow @Final GuiExtraReactorHeat this$0;

    @ModifyConstant(method = "getScaledLevel", constant = @Constant(doubleValue = 5E8))
    private double gaugeByRate(double most) {
        TileEntityExtraReactorController controller = this$0.getTileEntity();
        return MekanismTweaks.unlimitFusionReactor && controller.structure != null ? controller.getMaxPlasmaTemperature(controller.getStoredWater() > 0) : most;
    }

}

@RequiresMod("mekanism_extras")
@Mixin(targets = "com.jerry.mekextras.client.gui.GuiExtraReactorHeat$2", remap = false)
class AnyRateNaquadahCasing {

    @Shadow @Final GuiExtraReactorHeat this$0;

    @ModifyConstant(method = "getScaledLevel", constant = @Constant(doubleValue = 5E8))
    private double gaugeByRate(double most) {
        TileEntityExtraReactorController controller = this$0.getTileEntity();
        return MekanismTweaks.unlimitFusionReactor && controller.structure != null ? controller.getMaxCasingTemperature(controller.getStoredWater() > 0) : most;
    }

}
