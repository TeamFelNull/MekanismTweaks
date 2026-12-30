package dev.felnull.mekanismtweaks.misc.mixin.multiblock;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.RequiresMod;
import dev.felnull.mekanismtweaks.misc.SPSShape;
import dev.felnull.mekanismtweaks.misc.UnlimitedSize;
import mekanism.nuclear.client.render.RenderSPS;
import mekanism.nuclear.common.content.sps.SPSPosition;
import mekanism.nuclear.common.content.sps.SPSValidator;
import mekanism.nuclear.common.tile.TileEntitySPSPort;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.Random;

@RequiresMod("mekanismnuclear")
@Mixin(value = TileEntitySPSPort.class, remap = false)
class AnyShapeSPS implements UnlimitedSize {

    @Override
    public boolean nin$isUnlimited() {
        return MekanismTweaks.unlimitSPS;
    }

}

@RequiresMod("mekanismnuclear")
@Mixin(value = RenderSPS.class, remap = false)
class AnyShapeSPSCore {

    @Unique private SPSShape nin$shape;

    @WrapOperation(method = "getStructure", at = @At(value = "INVOKE", target = "Lmekanism/nuclear/common/content/sps/SPSValidator;validateAtMin(Lnet/minecraft/world/World;Lmekanism/nuclear/common/content/sps/SPSPosition;)Lmekanism/nuclear/common/content/sps/SPSValidator$Result;"))
    private SPSValidator.Result findRoom(World world, SPSPosition min, Operation<SPSValidator.Result> original, @Local(argsOnly = true) TileEntitySPSPort tile) {
        return MekanismTweaks.unlimitSPS ? SPSValidator.validate(world, new SPSPosition(tile.xCoord, tile.yCoord, tile.zCoord)) : original.call(world, min);
    }

    @ModifyReturnValue(method = "getStructure", at = @At("RETURN"))
    private SPSValidator.Result keepShape(SPSValidator.Result structure) {
        nin$shape = ((SPSShape.Owner) (Object) structure).nin$getShape();
        return structure;
    }

    @ModifyVariable(method = "renderTileEntityAt", at = @At("STORE"), ordinal = 3, remap = true)
    private double placeCoreX(double centerX) {
        return nin$shape == null ? centerX : nin$shape.getX() + 0.5;
    }

    @ModifyVariable(method = "renderTileEntityAt", at = @At("STORE"), ordinal = 4, remap = true)
    private double placeCoreY(double centerY) {
        return nin$shape == null ? centerY : nin$shape.getY() + 0.5;
    }

    @ModifyVariable(method = "renderTileEntityAt", at = @At("STORE"), ordinal = 5, remap = true)
    private double placeCoreZ(double centerZ) {
        return nin$shape == null ? centerZ : nin$shape.getZ() + 0.5;
    }

    @ModifyArg(method = "renderElectricEffects", at = @At(value = "INVOKE", target = "Lmekanism/nuclear/client/render/RenderSPS;renderOrbits(DDDDF)V"), index = 3)
    private double sizeOrbits(double radius) {
        return nin$shape == null ? radius : radius * nin$shape.getScale();
    }

    @ModifyVariable(method = "renderCore", at = @At("STORE"), ordinal = 3)
    private float sizeCore(float scale) {
        return nin$shape == null ? scale : (float) (scale * nin$shape.getScale());
    }

    /** The box's sides may be away from the walls. */
    @WrapOperation(method = "renderElectricEffects", at = @At(value = "INVOKE", target = "Lmekanism/nuclear/client/render/RenderSPS;randomInnerWall(Lmekanism/nuclear/common/content/sps/SPSValidator$Result;Lmekanism/nuclear/common/content/sps/SPSPosition;Ljava/util/Random;)[D"))
    private double[] arcToWall(SPSValidator.Result structure, SPSPosition origin, Random random, Operation<double[]> original) {
        if (nin$shape == null || nin$shape.sealed == null) return original.call(structure, origin, random);
        int[] wall = nin$shape.sealed.walls.get(random.nextInt(nin$shape.sealed.walls.size()));
        return new double[]{wall[0] + 0.5 - origin.getX(), wall[1] + 0.5 - origin.getY(), wall[2] + 0.5 - origin.getZ()};
    }

}
