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
import dev.felnull.mekanismtweaks.bugfix.FluidBox;
import dev.felnull.mekanismtweaks.misc.EvaporationBlocks;
import dev.felnull.mekanismtweaks.misc.OpenTower;
import io.netty.buffer.ByteBuf;
import mekanism.api.Coord4D;
import mekanism.api.ISalinationSolar;
import mekanism.client.render.MekanismRenderer.DisplayInteger;
import mekanism.client.render.tileentity.RenderSalinationController;
import mekanism.client.render.tileentity.RenderSalinationController.SalinationRenderData;
import mekanism.common.tile.TileEntitySalinationController;
import mekanism.common.tile.TileEntitySalinationTank;
import mekanism.common.util.MekanismUtils;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.Fluid;
import org.lwjgl.opengl.GL11;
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

/** Mekanism's plant is 4x4 and 3 to 18 high. Here what it holds, makes and warms goes by the floor inside too, 4 blocks of it in Mekanism's, and by the Holding of its walls. */
@Mixin(value = TileEntitySalinationController.class, remap = false)
public abstract class UnlimitedThermalEvaporationPlant extends TileEntitySalinationTank implements OpenTower.Plant {

    @Shadow public int height;
    @Shadow public boolean structured, controllerConflict, updatedThisTick;
    @Shadow public ISalinationSolar[] solars;

    @Unique private int nin$minX, nin$floorY, nin$minZ;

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
        ForgeDirection back = MekanismUtils.getBack(facing);
        OpenTower tower = OpenTower.find(new EvaporationBlocks((TileEntitySalinationController) (Object) this), xCoord, yCoord, zCoord, back.offsetX, back.offsetZ);
        if (tower == null) return false;

        height = tower.height();
        nin$floorY = tower.floor + 1;
        nin$minX = tower.minX;
        nin$minZ = tower.minZ;
        ((OpenTower.Sized) this).nin$setSize(tower.maxX - tower.minX + 1, tower.maxZ - tower.minZ + 1);
        for (int[] wall : tower.walls) addTankPart(worldObj.getTileEntity(wall[0], wall[1], wall[2]));
        solars = tower.solars.stream().map(panel -> (ISalinationSolar) worldObj.getTileEntity(panel[0], panel[1], panel[2])).toArray(ISalinationSolar[]::new);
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

    @Inject(method = "getNetworkedData", at = @At(value = "INVOKE", target = "Lmekanism/common/tile/TileEntitySalinationTank;getNetworkedData(Ljava/util/ArrayList;)Ljava/util/ArrayList;", shift = At.Shift.AFTER))
    private void sendPlace(ArrayList data, CallbackInfoReturnable<ArrayList> cir) {
        data.add(nin$minX);
        data.add(nin$floorY);
        data.add(nin$minZ);
    }

    @Inject(method = "handlePacketData", at = @At(value = "INVOKE", target = "Lmekanism/common/tile/TileEntitySalinationTank;handlePacketData(Lio/netty/buffer/ByteBuf;)V", shift = At.Shift.AFTER))
    private void receivePlace(ByteBuf dataStream, CallbackInfo ci) {
        if (!worldObj.isRemote) return;
        nin$minX = dataStream.readInt();
        nin$floorY = dataStream.readInt();
        nin$minZ = dataStream.readInt();
    }

    @ModifyReturnValue(method = "getRenderLocation", at = @At("RETURN"))
    private Coord4D findFloor(Coord4D location) {
        return location == null || !MekanismTweaks.unlimitThermalEvaporationPlant ? location : new Coord4D(nin$minX, nin$floorY, nin$minZ, location.dimensionId);
    }

}

/** The water of any floor, from the corner Mekanism draws it from by the way the controller faces. */
@Mixin(value = RenderSalinationController.class, remap = false)
abstract class UnlimitedEvaporationWater {

    @Shadow protected abstract int getStages(int height);

    @ModifyExpressionValue(method = "renderAModelAt", at = @At(value = "FIELD", target = "Lmekanism/common/tile/TileEntitySalinationController;height:I"))
    private int raiseWater(int height, @Local(argsOnly = true) TileEntitySalinationController tileEntity) {
        return ((OpenTower.Plant) tileEntity).nin$getWaterHeight() + 2;
    }

    /** Mekanism draws none in a plant of 3 layers. */
    @Definition(id = "height", field = "Lmekanism/client/render/tileentity/RenderSalinationController$SalinationRenderData;height:I")
    @Expression("?.height >= 2")
    @ModifyExpressionValue(method = "renderAModelAt", at = @At("MIXINEXTRAS:EXPRESSION"))
    private boolean drawShallow(boolean isDeep, @Local SalinationRenderData data) {
        return data.height > 0;
    }

    @WrapOperation(method = "renderAModelAt", at = @At(value = "INVOKE", target = "Lmekanism/client/render/tileentity/RenderSalinationController;getListAndRender(Lmekanism/client/render/tileentity/RenderSalinationController$SalinationRenderData;Lnet/minecraftforge/fluids/Fluid;)[Lmekanism/client/render/MekanismRenderer$DisplayInteger;"))
    private DisplayInteger[] listNone(RenderSalinationController renderer, SalinationRenderData data, Fluid fluid, Operation<DisplayInteger[]> original) {
        return null;
    }

    @Expression("?[?]")
    @WrapOperation(method = "renderAModelAt", at = @At("MIXINEXTRAS:EXPRESSION"))
    private DisplayInteger listLevel(DisplayInteger[] lists, int stage, Operation<DisplayInteger> original, @Local(argsOnly = true) TileEntitySalinationController tileEntity, @Local SalinationRenderData data) {
        OpenTower.Plant plant = (OpenTower.Plant) tileEntity;
        if (!MekanismTweaks.unlimitThermalEvaporationPlant) {
            if (data.side == ForgeDirection.SOUTH || data.side == ForgeDirection.EAST) GL11.glTranslatef(-1, 0, 0);
            if (data.side == ForgeDirection.SOUTH || data.side == ForgeDirection.WEST) GL11.glTranslatef(0, 0, -1);
        }
        return FluidBox.get(tileEntity.waterTank.getFluid().getFluid(), plant.nin$getLength(), data.height, plant.nin$getWidth(), stage, getStages(data.height));
    }

}
