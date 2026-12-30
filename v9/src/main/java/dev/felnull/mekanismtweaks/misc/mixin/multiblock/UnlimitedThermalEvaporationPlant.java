package dev.felnull.mekanismtweaks.misc.mixin.multiblock;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.misc.EvaporationBlocks;
import dev.felnull.mekanismtweaks.misc.OpenTower;
import io.netty.buffer.ByteBuf;
import mekanism.api.Coord4D;
import mekanism.api.IEvaporationSolar;
import mekanism.api.TileNetworkList;
import mekanism.client.render.tileentity.RenderThermalEvaporationController;
import mekanism.common.capabilities.Capabilities;
import mekanism.common.tile.TileEntityThermalEvaporationBlock;
import mekanism.common.tile.TileEntityThermalEvaporationController;
import mekanism.common.util.CapabilityUtils;
import mekanism.common.util.MekanismUtils;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.common.FMLCommonHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Mekanism's plant is 4x4 and 3 to 18 high. Here what it holds, makes and warms goes by the floor inside too, 4 blocks of it in Mekanism's, and by the Holding of its walls. */
@Mixin(value = TileEntityThermalEvaporationController.class, remap = false)
public abstract class UnlimitedThermalEvaporationPlant extends TileEntityThermalEvaporationBlock implements OpenTower.Plant {

    @Shadow public int height, renderY;
    @Shadow public boolean structured, controllerConflict, updatedThisTick;
    @Shadow public IEvaporationSolar[] solars;

    @Unique private int nin$minX, nin$minZ;

    @Shadow public abstract boolean addTankPart(TileEntity tile);

    @WrapMethod(method = "buildStructure")
    private boolean buildAnySize(Operation<Boolean> original) {
        return MekanismTweaks.unlimitThermalEvaporationPlant ? nin$build() : original.call();
    }

    @Unique
    private boolean nin$build() {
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
        ((OpenTower.Sized) this).nin$setSize(tower.maxX - tower.minX + 1, tower.maxZ - tower.minZ + 1);
        for (int[] wall : tower.walls) addTankPart(world.getTileEntity(new BlockPos(wall[0], wall[1], wall[2])));
        solars = tower.solars.stream().map(panel -> CapabilityUtils.getCapability(world.getTileEntity(new BlockPos(panel[0], panel[1], panel[2])), Capabilities.EVAPORATION_SOLAR_CAPABILITY, EnumFacing.DOWN)).toArray(IEvaporationSolar[]::new);
        structured = true;
        markDirty();
        return true;
    }

    /** Mekanism draws it to a block under the top. */
    @Override
    public int nin$getWaterHeight() {
        return MekanismTweaks.unlimitThermalEvaporationPlant ? height - 1 : height - 2;
    }

    @ModifyConstant(method = "canOperate", constant = @Constant(intValue = 18))
    private int unlimitHeight(int maxHeight) {
        return MekanismTweaks.unlimitThermalEvaporationPlant ? Integer.MAX_VALUE : maxHeight;
    }

    @ModifyConstant(method = "canOperate", constant = @Constant(intValue = 3))
    private int allowTwoLayers(int minHeight) {
        return MekanismTweaks.unlimitThermalEvaporationPlant ? 2 : minHeight;
    }

    @Inject(method = "getNetworkedData", at = @At(value = "INVOKE", target = "Lmekanism/common/tile/TileEntityThermalEvaporationBlock;getNetworkedData(Lmekanism/api/TileNetworkList;)Lmekanism/api/TileNetworkList;", shift = At.Shift.AFTER))
    private void sendPlace(TileNetworkList data, CallbackInfoReturnable<TileNetworkList> cir) {
        data.add(nin$minX);
        data.add(nin$minZ);
    }

    @Inject(method = "handlePacketData", at = @At(value = "INVOKE", target = "Lmekanism/common/tile/TileEntityThermalEvaporationBlock;handlePacketData(Lio/netty/buffer/ByteBuf;)V", shift = At.Shift.AFTER))
    private void receivePlace(ByteBuf dataStream, CallbackInfo ci) {
        if (!FMLCommonHandler.instance().getEffectiveSide().isClient()) return;
        nin$minX = dataStream.readInt();
        nin$minZ = dataStream.readInt();
    }

    @ModifyReturnValue(method = "getRenderLocation", at = @At("RETURN"))
    private Coord4D findFloor(Coord4D location) {
        return location == null || !MekanismTweaks.unlimitThermalEvaporationPlant ? location : new Coord4D(nin$minX, renderY, nin$minZ, location.dimensionId);
    }

    @ModifyConstant(method = "handlePacketData", constant = @Constant(intValue = 3, ordinal = 0))
    private int sparkleLength(int length) {
        return nin$getLength() + 1;
    }

    @ModifyConstant(method = "handlePacketData", constant = @Constant(intValue = 3, ordinal = 1))
    private int sparkleWidth(int width) {
        return nin$getWidth() + 1;
    }

}

@Mixin(value = RenderThermalEvaporationController.class, remap = false)
class UnlimitedEvaporationWater {

    @ModifyExpressionValue(method = "render(Lmekanism/common/tile/TileEntityThermalEvaporationController;DDDFIF)V", at = @At(value = "FIELD", target = "Lmekanism/common/tile/TileEntityThermalEvaporationController;height:I"))
    private int raiseWater(int height, @Local(argsOnly = true) TileEntityThermalEvaporationController tileEntity) {
        return ((OpenTower.Plant) tileEntity).nin$getWaterHeight() + 2;
    }

    @ModifyConstant(method = "render(Lmekanism/common/tile/TileEntityThermalEvaporationController;DDDFIF)V", constant = @Constant(intValue = 2, ordinal = 2))
    private int coverLength(int length, @Local(argsOnly = true) TileEntityThermalEvaporationController tileEntity) {
        return ((OpenTower.Plant) tileEntity).nin$getLength();
    }

    @ModifyConstant(method = "render(Lmekanism/common/tile/TileEntityThermalEvaporationController;DDDFIF)V", constant = @Constant(intValue = 2, ordinal = 3))
    private int coverWidth(int width, @Local(argsOnly = true) TileEntityThermalEvaporationController tileEntity) {
        return ((OpenTower.Plant) tileEntity).nin$getWidth();
    }

}
