package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import dev.felnull.mekanismtweaks.enchant.Holding;
import mekanism.api.energy.IEnergizedItem;
import mekanism.api.gas.GasStack;
import mekanism.api.gas.IGasItem;
import mekanism.api.gear.IModule;
import mekanism.api.IContentsListener;
import mekanism.common.capabilities.gas.item.RateLimitGasHandler;
import mekanism.common.content.gear.mekasuit.ModuleJetpackUnit;
import mekanism.common.content.gear.mekasuit.ModuleNutritionalInjectionUnit;
import mekanism.common.inventory.slot.gas.GasInventorySlot;
import net.minecraft.client.renderer.RenderItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.MathHelper;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

import java.util.function.IntSupplier;

/** The tank of every item of gas. */
@Mixin(value = RateLimitGasHandler.RateLimitGasTank.class, remap = false)
public class GasItem {

    @ModifyArg(method = "<init>(Ljava/util/function/IntSupplier;Ljava/util/function/IntSupplier;Ljava/util/function/BiPredicate;Ljava/util/function/BiPredicate;Ljava/util/function/Predicate;Lmekanism/api/IContentsListener;)V", at = @At(value = "INVOKE", target = "Lmekanism/common/capabilities/gas/VariableCapacityGasTank;<init>(Ljava/util/function/IntSupplier;Ljava/util/function/BiPredicate;Ljava/util/function/BiPredicate;Ljava/util/function/Predicate;Lmekanism/api/IContentsListener;Ljava/lang/Void;)V"), index = 0)
    private static IntSupplier holdingCapacity(IntSupplier capacity, @Local(argsOnly = true) IContentsListener listener) {
        return () -> Holding.holdingCapacity(capacity.getAsInt(), listener);
    }

    @ModifyVariable(method = "<init>(Ljava/util/function/IntSupplier;Ljava/util/function/IntSupplier;Ljava/util/function/BiPredicate;Ljava/util/function/BiPredicate;Ljava/util/function/Predicate;Lmekanism/api/IContentsListener;)V", at = @At(value = "INVOKE", target = "Lmekanism/common/capabilities/gas/VariableCapacityGasTank;<init>(Ljava/util/function/IntSupplier;Ljava/util/function/BiPredicate;Ljava/util/function/BiPredicate;Ljava/util/function/Predicate;Lmekanism/api/IContentsListener;Ljava/lang/Void;)V", shift = At.Shift.AFTER), argsOnly = true, ordinal = 0)
    private IntSupplier holdingRate(IntSupplier rate, @Local(argsOnly = true) IContentsListener listener) {
        return () -> Holding.holdingCapacity(rate.getAsInt(), listener);
    }

}

/** Items draw their bars by the capacity they gave their tanks. */
@Mixin(RenderItem.class)
class GasItemBar {

    @WrapOperation(method = "renderItemOverlayIntoGUI", at = @At(value = "INVOKE", target = "Lnet/minecraft/item/Item;getDurabilityForDisplay(Lnet/minecraft/item/ItemStack;)D", remap = false))
    private double showHolding(Item item, ItemStack stack, Operation<Double> original) {
        return nin$holdsGas(stack) ? nin$emptiness(stack) : original.call(item, stack);
    }

    /** Of those colored by how full they are, rather than by their gas. */
    @WrapOperation(method = "renderItemOverlayIntoGUI", at = @At(value = "INVOKE", target = "Lnet/minecraft/item/Item;getRGBDurabilityForDisplay(Lnet/minecraft/item/ItemStack;)I", remap = false))
    private int colorHolding(Item item, ItemStack stack, Operation<Integer> original) {
        int color = original.call(item, stack);
        return nin$holdsGas(stack) && color == nin$color(item.getDurabilityForDisplay(stack)) ? nin$color(nin$emptiness(stack)) : color;
    }

    @Unique
    private static boolean nin$holdsGas(ItemStack stack) {
        return stack.getItem() instanceof IGasItem && !(stack.getItem() instanceof IEnergizedItem) && EnchantmentEffect.holdingCapacity(1, stack) > 1 && GasInventorySlot.getStoredGas(stack, null) != null;
    }

    @Unique
    private static double nin$emptiness(ItemStack stack) {
        GasStack gas = GasInventorySlot.getStoredGas(stack, null);
        return 1 - (double) gas.amount / GasInventorySlot.getTankCapacity(stack, 0);
    }

    @Unique
    private static int nin$color(double emptiness) {
        return MathHelper.hsvToRGB(Math.max(0, (float) (1 - emptiness)) / 3, 1, 1);
    }

}

@Mixin(value = {ModuleJetpackUnit.class, ModuleNutritionalInjectionUnit.class}, remap = false)
class GasItemHUD {

    @ModifyArg(method = "addHUDElements", at = @At(value = "INVOKE", target = "Lmekanism/common/util/StorageUtils;getRatio(II)D"), index = 1)
    private int showHolding(int capacity, @Local(argsOnly = true) IModule<?> module) {
        return EnchantmentEffect.holdingCapacity(capacity, module.getContainer());
    }

}
