package dev.felnull.mekanismtweaks.mixin.enchant.cofh.holding;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.IHoldingTile;
import mekanism.api.energy.IEnergizedItem;
import mekanism.common.item.ItemBlockEnergyCube;
import mekanism.common.tile.TileEntityEnergyCube;
import net.minecraft.item.ItemStack;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ItemBlockEnergyCube.class, remap = false)
public class EnergyCube {

    @Inject(method = "placeBlockAt", at = @At(value = "FIELD", target = "Lmekanism/common/tile/TileEntityEnergyCube;tier:Lmekanism/common/tier/EnergyCubeTier;", opcode = Opcodes.PUTFIELD, shift = At.Shift.AFTER))
    private void placeHolding(CallbackInfoReturnable<Boolean> cir, @Local(argsOnly = true) ItemStack stack, @Local TileEntityEnergyCube tileEntity) {
        ((IHoldingTile) tileEntity).setHoldingLevel(stack);
    }

    @ModifyExpressionValue(method = "addInformation", at = @At(value = "INVOKE", target = "Lmekanism/common/tier/EnergyCubeTier;getMaxEnergy()D", remap = false), remap = true, require = 0) // addInformation is client only.
    private double showHoldingCapacity(double original, @Local(argsOnly = true) ItemStack itemstack) {
        return ((IEnergizedItem) this).getMaxEnergy(itemstack);
    }

}
