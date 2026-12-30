package dev.felnull.mekanismtweaks.misc.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.misc.IOwned;
import mekanism.common.item.ItemBlockMachine;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.tileentity.TileEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = ItemBlockMachine.class, remap = false)
public class PlayerActionDigitalMinerPlace {

    @ModifyExpressionValue(method = "placeBlockAt", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;getTileEntity(III)Lnet/minecraft/tileentity/TileEntity;", remap = true))
    private TileEntity recordOwner(TileEntity tile, @Local(argsOnly = true) EntityPlayer player) {
        if (tile instanceof IOwned) ((IOwned) tile).nin$setOwner(player.getGameProfile());
        return tile;
    }

}
