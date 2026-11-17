package dev.felnull.mekanismtweaks.mixin.enchant.cofh.holding;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.EnchantmentEffect;
import dev.felnull.mekanismtweaks.HoldingFluidHandler;
import mekanism.common.item.ItemGaugeDropper;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.capability.templates.FluidHandlerItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = ItemGaugeDropper.class, remap = false)
public class GaugeDropper {

    @WrapOperation(method = "initCapabilities", at = @At(value = "NEW", target = "(Lnet/minecraft/item/ItemStack;I)Lnet/minecraftforge/fluids/capability/templates/FluidHandlerItemStack;"))
    private FluidHandlerItemStack holdingFluidHandler(ItemStack container, int capacity, Operation<FluidHandlerItemStack> original) {
        return new HoldingFluidHandler(container, capacity);
    }

    @ModifyExpressionValue(method = "getDurabilityForDisplay", at = @At(value = "FIELD", target = "Lmekanism/common/item/ItemGaugeDropper;CAPACITY:I"))
    private int holdingDisplayCapacity(int original, @Local(argsOnly = true) ItemStack stack) {
        return EnchantmentEffect.holdingCapacity(original, stack);
    }

    @ModifyExpressionValue(method = "onItemRightClick", at = @At(value = "FIELD", target = "Lmekanism/common/item/ItemGaugeDropper;CAPACITY:I", remap = false), remap = true)
    private int holdingDrainCapacity(int original, @Local ItemStack stack) {
        return EnchantmentEffect.holdingCapacity(original, stack);
    }

}
