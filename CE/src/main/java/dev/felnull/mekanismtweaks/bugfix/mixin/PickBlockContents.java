package dev.felnull.mekanismtweaks.bugfix.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.misc.PickBlockMessage;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.world.World;
import net.minecraftforge.common.ForgeHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = ForgeHooks.class, remap = false)
public class PickBlockContents {

    /** Has the server put a Mekanism block picked in creative mode in the hand with its contents, as its upgrades and inventory, which the client makes the item without. */
    @ModifyReturnValue(method = "onPickBlock", at = @At("RETURN"))
    private static boolean pickWithContents(boolean picked, RayTraceResult target, EntityPlayer player, World world) {
        if (picked && world.isRemote && player.capabilities.isCreativeMode && target.typeOfHit == RayTraceResult.Type.BLOCK && PickBlockMessage.isMekanism(world.getBlockState(target.getBlockPos()).getBlock())) MekanismTweaks.network.sendToServer(new PickBlockMessage(target.getBlockPos(), player.inventory.currentItem));
        return picked;
    }

}
