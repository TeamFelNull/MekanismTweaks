package dev.felnull.mekanismtweaks.misc.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import mekanism.api.Coord4D;
import mekanism.common.entity.EntityFlame;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.world.BlockEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = EntityFlame.class, remap = false)
public class PlayerActionFlamethrower {

    @Shadow public Entity owner;

    /** Smelts a block only where its shooter may break it, as protection mods and Twilight Forest decide by the break event. */
    @ModifyExpressionValue(method = "smeltBlock", at = @At(value = "FIELD", target = "Lnet/minecraft/world/World;isRemote:Z", remap = true))
    private boolean smeltOnlyWhereOwnerBreaks(boolean isRemote, @Local(argsOnly = true) Coord4D block) {
        return isRemote || !nin$canBreak(((Entity) (Object) this).world, block.getPos());
    }

    @WrapOperation(method = "calculateVector", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;setBlockState(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/state/IBlockState;)Z", remap = true))
    private boolean setFireOnlyWhereOwnerBreaks(World instance, BlockPos pos, IBlockState newState, Operation<Boolean> original) {
        return nin$canBreak(instance, pos) && original.call(instance, pos, newState);
    }

    @Unique
    private boolean nin$canBreak(World world, BlockPos pos) {
        if (!MekanismTweaks.playerActionFlamethrower || !(owner instanceof EntityPlayer)) return true;
        return !MinecraftForge.EVENT_BUS.post(new BlockEvent.BreakEvent(world, pos, world.getBlockState(pos), (EntityPlayer) owner));
    }

}
