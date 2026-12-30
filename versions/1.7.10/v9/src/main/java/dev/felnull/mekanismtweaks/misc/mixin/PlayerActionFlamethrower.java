package dev.felnull.mekanismtweaks.misc.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import mekanism.api.Coord4D;
import mekanism.common.entity.EntityFlame;
import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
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
        return isRemote || !nin$canBreak(((Entity) (Object) this).worldObj, block.xCoord, block.yCoord, block.zCoord);
    }

    @WrapOperation(method = "calculateVector", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;setBlock(IIILnet/minecraft/block/Block;)Z", remap = true))
    private boolean setFireOnlyWhereOwnerBreaks(World instance, int x, int y, int z, Block block, Operation<Boolean> original) {
        return nin$canBreak(instance, x, y, z) && original.call(instance, x, y, z, block);
    }

    @Unique
    private boolean nin$canBreak(World world, int x, int y, int z) {
        if (!MekanismTweaks.playerActionFlamethrower || !(owner instanceof EntityPlayer)) return true;
        BlockEvent.BreakEvent event = new BlockEvent.BreakEvent(x, y, z, world, world.getBlock(x, y, z), world.getBlockMetadata(x, y, z), (EntityPlayer) owner);
        return !MinecraftForge.EVENT_BUS.post(event);
    }

}
