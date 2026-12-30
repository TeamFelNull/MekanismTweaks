package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding;

import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.enchant.Holding;
import mekanism.common.item.ItemBlockMachine;
import mekanism.common.tile.TileEntityPersonalChest;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ItemBlockMachine.class, remap = false)
public class PersonalChest {

    /** Before the items are copied, since the chest's size limits them. */
    @Inject(method = "restorePlacementData", at = @At(value = "INVOKE", target = "Lmekanism/common/util/MekanismPlacementData;restoreCommon(Lnet/minecraft/item/ItemStack;Lnet/minecraft/entity/EntityLivingBase;Lnet/minecraft/tileentity/TileEntity;)V"))
    private void placeHolding(CallbackInfo ci, @Local(argsOnly = true) ItemStack stack, @Local(argsOnly = true) TileEntity tileEntity) {
        if (tileEntity instanceof TileEntityPersonalChest) ((Holding.Tile) tileEntity).nin$setHoldingLevel(stack);
    }

}
