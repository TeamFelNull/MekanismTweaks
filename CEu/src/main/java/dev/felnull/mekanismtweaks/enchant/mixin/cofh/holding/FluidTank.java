package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import dev.felnull.mekanismtweaks.enchant.Holding;
import mekanism.api.IContentsListener;
import mekanism.common.item.ItemBlockMachine;
import mekanism.common.tile.TileEntityFluidTank;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.IntSupplier;

@Mixin(value = ItemBlockMachine.class, remap = false)
public class FluidTank {

    @ModifyReturnValue(method = "getCapacity", at = @At("RETURN"))
    private int holdingCapacity(int original, ItemStack container) {
        return EnchantmentEffect.holdingCapacity(original, container);
    }

    @Inject(method = "restorePlacementData", at = @At(value = "FIELD", target = "Lmekanism/common/tile/TileEntityFluidTank;tier:Lmekanism/common/tier/FluidTankTier;", opcode = Opcodes.PUTFIELD, shift = At.Shift.AFTER))
    private void placeHolding(CallbackInfo ci, @Local(argsOnly = true) ItemStack stack, @Local TileEntityFluidTank tile) {
        ((Holding.Tile) tile).nin$setHoldingLevel(stack);
    }

    @SideOnly(Side.CLIENT)
    @ModifyExpressionValue(method = "addInformation", at = @At(value = "INVOKE", target = "Lmekanism/common/tier/FluidTankTier;getStorage()I", remap = false), remap = true)
    private int showHoldingCapacity(int original, @Local(argsOnly = true) ItemStack itemstack) {
        return EnchantmentEffect.holdingCapacity(original, itemstack);
    }

}

/** The item's tank reads the tier alone; its handler is the item's. */
@Mixin(targets = "mekanism.common.capabilities.fluid.item.RateLimitFluidHandler$FluidTankRateLimitFluidTank", remap = false)
class FluidTankHandler {

    @ModifyArg(method = "<init>", at = @At(value = "INVOKE", target = "Lmekanism/common/capabilities/fluid/item/RateLimitFluidHandler$RateLimitFluidTank;<init>(Ljava/util/function/IntSupplier;Ljava/util/function/IntSupplier;Ljava/util/function/BiPredicate;Ljava/util/function/BiPredicate;Ljava/util/function/Predicate;Lmekanism/api/IContentsListener;)V"), index = 0)
    private static IntSupplier holdingRate(IntSupplier rate, @Local(argsOnly = true) IContentsListener listener) {
        return () -> Holding.holdingCapacity(rate.getAsInt(), listener);
    }

    @ModifyArg(method = "<init>", at = @At(value = "INVOKE", target = "Lmekanism/common/capabilities/fluid/item/RateLimitFluidHandler$RateLimitFluidTank;<init>(Ljava/util/function/IntSupplier;Ljava/util/function/IntSupplier;Ljava/util/function/BiPredicate;Ljava/util/function/BiPredicate;Ljava/util/function/Predicate;Lmekanism/api/IContentsListener;)V"), index = 1)
    private static IntSupplier holdingCapacity(IntSupplier capacity, @Local(argsOnly = true) IContentsListener listener) {
        return () -> Holding.holdingCapacity(capacity.getAsInt(), listener);
    }

}
