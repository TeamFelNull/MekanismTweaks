package dev.felnull.mekanismtweaks.misc.mixin.multiblock;

import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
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
import mekanism.api.IEvaporationSolar;
import mekanism.client.render.MekanismRenderer.DisplayInteger;
import mekanism.client.render.tileentity.RenderThermalEvaporationController;
import mekanism.client.render.tileentity.RenderThermalEvaporationController.SalinationRenderData;
import mekanism.common.tile.TileEntityThermalEvaporationBlock;
import mekanism.common.tile.TileEntityThermalEvaporationController;
import mekanism.common.util.MekanismUtils;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.Fluid;
import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Queue;
import java.util.Set;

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
        ForgeDirection back = MekanismUtils.getBack(facing);
        OpenTower tower = OpenTower.find(new EvaporationBlocks((TileEntityThermalEvaporationController) (Object) this), xCoord, yCoord, zCoord, back.offsetX, back.offsetZ);
        if (tower == null) return false;

        height = tower.height();
        renderY = tower.floor + 1;
        nin$minX = tower.minX;
        nin$minZ = tower.minZ;
        ((OpenTower.Sized) this).nin$setSize(tower.maxX - tower.minX + 1, tower.maxZ - tower.minZ + 1);
        for (int[] wall : tower.walls) addTankPart(worldObj.getTileEntity(wall[0], wall[1], wall[2]));
        solars = tower.solars.stream().map(panel -> (IEvaporationSolar) worldObj.getTileEntity(panel[0], panel[1], panel[2])).toArray(IEvaporationSolar[]::new);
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

    @Inject(method = "getNetworkedData", at = @At(value = "INVOKE", target = "Lmekanism/common/tile/TileEntityThermalEvaporationBlock;getNetworkedData(Ljava/util/ArrayList;)Ljava/util/ArrayList;", shift = At.Shift.AFTER))
    private void sendPlace(ArrayList data, CallbackInfoReturnable<ArrayList> cir) {
        data.add(nin$minX);
        data.add(nin$minZ);
    }

    @Inject(method = "handlePacketData", at = @At(value = "INVOKE", target = "Lmekanism/common/tile/TileEntityThermalEvaporationBlock;handlePacketData(Lio/netty/buffer/ByteBuf;)V", shift = At.Shift.AFTER))
    private void receivePlace(ByteBuf dataStream, CallbackInfo ci) {
        if (!worldObj.isRemote) return;
        nin$minX = dataStream.readInt();
        nin$minZ = dataStream.readInt();
    }

    @ModifyReturnValue(method = "getRenderLocation", at = @At("RETURN"))
    private Coord4D findFloor(Coord4D location) {
        return location == null || !MekanismTweaks.unlimitThermalEvaporationPlant ? location : new Coord4D(nin$minX, renderY, nin$minZ, location.dimensionId);
    }

}

/** Those Mekanism finds the controller from call each other as deep as the plant has blocks. */
@Mixin(value = TileEntityThermalEvaporationBlock.ControllerFinder.class, remap = false)
abstract class UnlimitedControllerFinder {

    @Shadow public TileEntityThermalEvaporationController found;
    @Shadow public Set<Coord4D> iterated;
    @Unique private final Queue<Coord4D> nin$next = new ArrayDeque<>();

    @Shadow public abstract void loop(Coord4D pos);

    @WrapWithCondition(method = "loop", at = @At(value = "INVOKE", target = "Lmekanism/common/tile/TileEntityThermalEvaporationBlock$ControllerFinder;loop(Lmekanism/api/Coord4D;)V"))
    private boolean lookLater(@Coerce Object finder, Coord4D pos) {
        if (iterated.add(pos)) nin$next.add(pos);
        return false;
    }

    @Inject(method = "find", at = @At(value = "INVOKE", target = "Lmekanism/common/tile/TileEntityThermalEvaporationBlock$ControllerFinder;loop(Lmekanism/api/Coord4D;)V", shift = At.Shift.AFTER))
    private void lookFurther(CallbackInfoReturnable<TileEntityThermalEvaporationController> cir) {
        while (found == null && !nin$next.isEmpty()) loop(nin$next.remove());
    }

    @ModifyConstant(method = "loop", constant = @Constant(intValue = 512))
    private int lookAnywhere(int most) {
        return MekanismTweaks.unlimitThermalEvaporationPlant ? Integer.MAX_VALUE : most;
    }

}

/** The water of any floor, from the corner Mekanism draws it from by the way the controller faces. */
@Mixin(value = RenderThermalEvaporationController.class, remap = false)
abstract class UnlimitedEvaporationWater {

    @Shadow protected abstract int getStages(int height);

    @ModifyExpressionValue(method = "renderAModelAt", at = @At(value = "FIELD", target = "Lmekanism/common/tile/TileEntityThermalEvaporationController;height:I"))
    private int raiseWater(int height, @Local(argsOnly = true) TileEntityThermalEvaporationController tileEntity) {
        return ((OpenTower.Plant) tileEntity).nin$getWaterHeight() + 2;
    }

    @WrapOperation(method = "renderAModelAt", at = @At(value = "INVOKE", target = "Lmekanism/client/render/tileentity/RenderThermalEvaporationController;getListAndRender(Lmekanism/client/render/tileentity/RenderThermalEvaporationController$SalinationRenderData;Lnet/minecraftforge/fluids/Fluid;)[Lmekanism/client/render/MekanismRenderer$DisplayInteger;"))
    private DisplayInteger[] listNone(RenderThermalEvaporationController renderer, SalinationRenderData data, Fluid fluid, Operation<DisplayInteger[]> original) {
        return null;
    }

    @Expression("?[?]")
    @WrapOperation(method = "renderAModelAt", at = @At("MIXINEXTRAS:EXPRESSION"))
    private DisplayInteger listLevel(DisplayInteger[] lists, int stage, Operation<DisplayInteger> original, @Local(argsOnly = true) TileEntityThermalEvaporationController tileEntity, @Local SalinationRenderData data) {
        OpenTower.Plant plant = (OpenTower.Plant) tileEntity;
        if (!MekanismTweaks.unlimitThermalEvaporationPlant) {
            if (data.side == ForgeDirection.SOUTH || data.side == ForgeDirection.EAST) GL11.glTranslatef(-1, 0, 0);
            if (data.side == ForgeDirection.SOUTH || data.side == ForgeDirection.WEST) GL11.glTranslatef(0, 0, -1);
        }
        return FluidBox.get(tileEntity.inputTank.getFluid().getFluid(), plant.nin$getLength(), data.height, plant.nin$getWidth(), stage, getStages(data.height));
    }

}
