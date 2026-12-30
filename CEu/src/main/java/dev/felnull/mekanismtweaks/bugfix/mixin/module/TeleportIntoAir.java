package dev.felnull.mekanismtweaks.bugfix.mixin.module;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import mekanism.common.item.ItemMekaTool;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.Mixin;

/** Newer Minecraft gives where a ray that hits nothing ends, which Mekanism teleports to, and 1.12.2 gives null. */
@Mixin(ItemMekaTool.class)
public class TeleportIntoAir {

    @WrapOperation(method = "onItemRightClick", at = @At(value = "INVOKE", target = "Lmekanism/common/util/MekanismUtils;rayTrace(Lnet/minecraft/world/World;Lnet/minecraft/entity/player/EntityPlayer;D)Lnet/minecraft/util/math/RayTraceResult;", remap = false))
    private RayTraceResult missAtEnd(World world, EntityPlayer player, double reach, Operation<RayTraceResult> original) {
        RayTraceResult result = original.call(world, player, reach);
        if (result != null) return result;
        Vec3d look = player.getLook(1), end = player.getPositionEyes(1).add(look.scale(reach));
        return new RayTraceResult(RayTraceResult.Type.MISS, end, EnumFacing.getFacingFromVector((float) look.x, (float) look.y, (float) look.z).getOpposite(), new BlockPos(end));
    }

}
