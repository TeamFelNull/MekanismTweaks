package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.enchant.Holding;
import mekanism.api.energy.IEnergizedItem;
import mekanism.common.item.ItemBlockEnergyCube;
import mekanism.common.tile.TileEntityEnergyCube;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ItemBlockEnergyCube.class, remap = false)
public class EnergyCube {

    @Inject(method = "placeBlockAt", at = @At(value = "FIELD", target = "Lmekanism/common/tile/TileEntityEnergyCube;tier:Lmekanism/common/tier/EnergyCubeTier;", opcode = Opcodes.PUTFIELD, shift = At.Shift.AFTER))
    private void placeHolding(CallbackInfoReturnable<Boolean> cir, @Local(argsOnly = true) ItemStack stack, @Local TileEntityEnergyCube tileEntity) {
        ((Holding.Tile) tileEntity).nin$setHoldingLevel(stack);
    }

    @SideOnly(Side.CLIENT)
    @ModifyExpressionValue(method = "addInformation", at = @At(value = "INVOKE", target = "Lmekanism/common/tier/EnergyCubeTier;getMaxEnergy()D", remap = false), remap = true)
    private double showHoldingCapacity(double original, @Local(argsOnly = true) ItemStack itemstack) {
        return ((IEnergizedItem) this).getMaxEnergy(itemstack);
    }

}
