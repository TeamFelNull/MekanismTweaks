package dev.felnull.mekanismtweaks.mixin.enchant.cofh.holding;

import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.IHoldingTile;
import mekanism.common.item.ItemBlockMachine;
import mekanism.common.tile.TileEntityPersonalChest;
import mekanism.common.tile.prefab.TileEntityBasicBlock;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ItemBlockMachine.class, remap = false)
public class PersonalChest {

    /**
     * Before the items are copied, since the chest's size limits them.
     */
    @Inject(method = "placeBlockAt", at = @At(value = "INVOKE", target = "Lmekanism/common/base/ISustainedInventory;setInventory(Lnet/minecraft/nbt/NBTTagList;[Ljava/lang/Object;)V"))
    private void placeHolding(CallbackInfoReturnable<Boolean> cir, @Local(argsOnly = true) ItemStack stack, @Local TileEntityBasicBlock tileEntity) {
        if (tileEntity instanceof TileEntityPersonalChest) ((IHoldingTile) tileEntity).setHoldingLevel(stack);
    }

}
