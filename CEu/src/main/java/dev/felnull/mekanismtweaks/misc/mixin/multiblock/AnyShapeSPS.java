package dev.felnull.mekanismtweaks.misc.mixin.multiblock;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.misc.SPSShape;
import dev.felnull.mekanismtweaks.misc.UnlimitedSize;
import mekanism.api.Coord4D;
import mekanism.client.render.tileentity.RenderSPS;
import mekanism.common.content.sps.SPSUpdateProtocol;
import mekanism.common.content.sps.SynchronizedSPSData;
import mekanism.common.lib.effect.CustomEffect;
import mekanism.common.particle.SPSOrbitEffect;
import mekanism.common.tile.multiblock.TileEntitySPSCasing;
import net.minecraft.entity.Entity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.AbstractMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Mixin(value = SPSUpdateProtocol.class, remap = false)
class AnyShapeSPS implements UnlimitedSize {

    @Override
    public boolean nin$isUnlimited() {
        return MekanismTweaks.unlimitSPS;
    }

}

@Mixin(value = SynchronizedSPSData.class, remap = false)
abstract class AnyShapeSPSRoom {

    @WrapOperation(method = "kill", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;getEntitiesWithinAABB(Ljava/lang/Class;Lnet/minecraft/util/math/AxisAlignedBB;)Ljava/util/List;", remap = true))
    private List<Entity> killInRoom(World world, Class<Entity> classEntity, AxisAlignedBB bb, Operation<List<Entity>> original) {
        SPSShape shape = ((SPSShape.Owner) this).nin$getShape();
        if (shape == null || !shape.hasRoom()) return original.call(world, classEntity, bb);
        List<Entity> inside = original.call(world, classEntity, new AxisAlignedBB(bb.minX - 1, bb.minY - 1, bb.minZ - 1, bb.maxX, bb.maxY, bb.maxZ));
        inside.removeIf(entity -> !shape.contains(MathHelper.floor(entity.posX), MathHelper.floor(entity.posY + entity.height / 2), MathHelper.floor(entity.posZ)));
        return inside;
    }

    @ModifyReturnValue(method = "shouldPlaySoundAt", at = @At("RETURN"))
    private boolean soundAtWalls(boolean sounds, BlockPos pos) {
        SPSShape shape = ((SPSShape.Owner) this).nin$getShape();
        return shape == null || !shape.hasRoom() ? sounds : pos != null && shape.sounds(pos);
    }

}

@Mixin(value = RenderSPS.class, remap = false)
class AnyShapeSPSCore {

    /** From each of a port's coils, whose far end is away from the port. */
    @ModifyExpressionValue(method = "getCoilArcStarts", at = @At(value = "INVOKE", target = "Ljava/util/Map;entrySet()Ljava/util/Set;"))
    private static Set<Map.Entry<Coord4D, Coord4D>> arcFromCoils(Set<Map.Entry<Coord4D, Coord4D>> ports, @Local(argsOnly = true) SynchronizedSPSData multiblock) {
        SPSShape shape = ((SPSShape.Owner) multiblock).nin$getShape();
        if (shape == null) return ports;
        Set<Map.Entry<Coord4D, Coord4D>> arcs = new LinkedHashSet<>();
        shape.getCoils().forEach((port, coils) -> coils.forEach(coil -> arcs.add(new AbstractMap.SimpleEntry<>(port, coil))));
        return arcs;
    }

    @ModifyExpressionValue(method = "getCoilArcStarts", at = @At(value = "INVOKE", target = "Lmekanism/common/content/sps/SynchronizedSPSData;getPortInnerSide(Lmekanism/api/Coord4D;)Lnet/minecraft/util/EnumFacing;"))
    private static EnumFacing arcFromPort(EnumFacing side, @Local(ordinal = 0) Coord4D portPos, @Local(ordinal = 1) Coord4D coilPos) {
        return EnumFacing.getFacingFromVector(coilPos.x - portPos.x, coilPos.y - portPos.y, coilPos.z - portPos.z);
    }

    @ModifyVariable(method = "render(Lmekanism/common/tile/multiblock/TileEntitySPSCasing;DDDFIF)V", at = @At("STORE"), ordinal = 0) // The middle of the box.
    private Vec3d placeCore(Vec3d center, @Local(argsOnly = true) TileEntitySPSCasing tile) {
        SPSShape shape = ((SPSShape.Owner) tile.structure).nin$getShape();
        return shape == null ? center : new Vec3d(shape.getX() + 0.5, shape.getY() + 0.5, shape.getZ() + 0.5);
    }

    @ModifyArg(method = "render(Lmekanism/common/tile/multiblock/TileEntitySPSCasing;DDDFIF)V", at = @At(value = "INVOKE", target = "Lmekanism/common/lib/effect/CustomEffect;setScale(F)V"))
    private float sizeCore(float scale, @Local(argsOnly = true) TileEntitySPSCasing tile) {
        SPSShape shape = ((SPSShape.Owner) tile.structure).nin$getShape();
        return shape == null ? scale : (float) (scale * shape.getScale());
    }

}

@Mixin(value = SPSOrbitEffect.class, remap = false)
abstract class AnyShapeSPSOrbit extends CustomEffect {

    AnyShapeSPSOrbit() {
        super(null);
    }

    @ModifyExpressionValue(method = "<init>", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/math/Vec3d;scale(D)Lnet/minecraft/util/math/Vec3d;", remap = true))
    private Vec3d orbitLight(Vec3d start, @Local(argsOnly = true) SynchronizedSPSData multiblock) {
        SPSShape shape = ((SPSShape.Owner) multiblock).nin$getShape();
        return shape == null ? start : start.scale(shape.getScale());
    }

    @Inject(method = "<init>", at = @At("TAIL"))
    private void sizeOrbit(SynchronizedSPSData multiblock, Vec3d center, CallbackInfo ci) {
        SPSShape shape = ((SPSShape.Owner) multiblock).nin$getShape();
        if (shape != null) scale *= (float) shape.getScale();
    }

}
