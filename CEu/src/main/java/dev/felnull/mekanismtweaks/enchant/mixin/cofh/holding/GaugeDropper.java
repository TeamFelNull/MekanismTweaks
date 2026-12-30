package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import dev.felnull.mekanismtweaks.enchant.Holding;
import mekanism.api.IContentsListener;
import mekanism.common.item.ItemGaugeDropper;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import java.util.function.IntSupplier;

@Mixin(value = ItemGaugeDropper.class, remap = false)
public class GaugeDropper {

    @ModifyExpressionValue(method = "getDurabilityForDisplay", at = @At(value = "FIELD", target = "Lmekanism/common/item/ItemGaugeDropper;CAPACITY:I"))
    private int holdingDisplayCapacity(int CAPACITY, @Local(argsOnly = true) ItemStack stack) {
        return EnchantmentEffect.holdingCapacity(CAPACITY, stack);
    }

    @ModifyExpressionValue(method = "onItemRightClick", at = @At(value = "FIELD", target = "Lmekanism/common/item/ItemGaugeDropper;CAPACITY:I", remap = false), remap = true)
    private int holdingDrainCapacity(int CAPACITY, @Local ItemStack stack) {
        return EnchantmentEffect.holdingCapacity(CAPACITY, stack);
    }

    /** Where the fluid handler saves its fluid. */
    @ModifyExpressionValue(method = "setLegacyFluid", at = @At(value = "FIELD", target = "Lmekanism/common/item/ItemGaugeDropper;CAPACITY:I"))
    private static int holdingStoredCapacity(int CAPACITY, @Local(argsOnly = true) ItemStack stack) {
        return EnchantmentEffect.holdingCapacity(CAPACITY, stack);
    }

}

@Mixin(targets = "mekanism.common.item.ItemGaugeDropper$GaugeDropperFluidHandler", remap = false)
class GaugeDropperFluid {

    @ModifyArg(method = "<init>", at = @At(value = "INVOKE", target = "Lmekanism/common/capabilities/fluid/VariableCapacityFluidTank;create(Ljava/util/function/IntSupplier;Ljava/util/function/BiPredicate;Ljava/util/function/BiPredicate;Ljava/util/function/Predicate;Lmekanism/api/IContentsListener;)Lmekanism/common/capabilities/fluid/VariableCapacityFluidTank;"), index = 0)
    private IntSupplier holdingCapacity(IntSupplier capacity) {
        IContentsListener handler = (IContentsListener) this;
        return () -> Holding.holdingCapacity(capacity.getAsInt(), handler);
    }

}
