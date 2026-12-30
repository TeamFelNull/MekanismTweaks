package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import dev.felnull.mekanismtweaks.enchant.Holding;
import mekanism.common.item.ItemBlockBasic;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ItemBlockBasic.class, remap = false)
public class InductionMatrix {

    /** Before the cell's energy is put in, since its capacity limits it. */
    @Inject(method = "placeBlockAt", at = {@At(value = "FIELD", target = "Lmekanism/common/tile/TileEntityInductionCell;tier:Lmekanism/common/tier/InductionCellTier;", opcode = Opcodes.PUTFIELD, shift = At.Shift.AFTER),
            @At(value = "FIELD", target = "Lmekanism/common/tile/TileEntityInductionProvider;tier:Lmekanism/common/tier/InductionProviderTier;", opcode = Opcodes.PUTFIELD, shift = At.Shift.AFTER)})
    private void placeHolding(CallbackInfoReturnable<Boolean> cir, @Local(argsOnly = true) ItemStack stack, @Local(argsOnly = true) World world, @Local(argsOnly = true) BlockPos pos) {
        ((Holding.Tile) world.getTileEntity(pos)).nin$setHoldingLevel(stack);
    }

    @SideOnly(Side.CLIENT)
    @ModifyExpressionValue(method = "addInformation", at = {@At(value = "INVOKE", target = "Lmekanism/common/tier/InductionCellTier;getMaxEnergy()D", remap = false),
            @At(value = "INVOKE", target = "Lmekanism/common/tier/InductionProviderTier;getOutput()D", remap = false)}, remap = true)
    private double showHoldingCapacity(double original, @Local(argsOnly = true) ItemStack itemstack) {
        return Holding.isPlacedTile(itemstack) ? EnchantmentEffect.holdingCapacity(original, itemstack) : original;
    }

}
