package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.felnull.mekanismtweaks.enchant.Holding;
import mekanism.api.energy.EnergizedItemManager;
import mekanism.api.gas.GasStack;
import mekanism.api.gas.GasTransmission;
import mekanism.api.gas.IGasItem;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** An item takes and gives energy at its own rate each time, so a Holding storage block charges and discharges it that many times over, until it moves no more. */
@Mixin(value = EnergizedItemManager.class, remap = false)
class SlotEnergy {

    @WrapMethod(method = {"charge", "discharge"})
    private static double holdingTransfer(ItemStack itemStack, double amount, Operation<Double> original) {
        double moved = original.call(itemStack, amount);
        for (int i = Holding.slotSpeed.get(); i > 1 && moved > 0 && moved < amount; i--) {
            double more = original.call(itemStack, amount - moved);
            if (more <= 0) break;
            moved += more;
        }
        return moved;
    }

}

/** An item takes and gives gas at its own rate each time, so a Holding storage block fills and empties it that many times over, until it moves no more. */
@Mixin(value = GasTransmission.class, remap = false)
class SlotGas {

    @WrapOperation(method = "addGas", at = @At(value = "INVOKE", target = "Lmekanism/api/gas/IGasItem;addGas(Lnet/minecraft/item/ItemStack;Lmekanism/api/gas/GasStack;)I"))
    private static int holdingFill(IGasItem instance, ItemStack itemstack, GasStack stack, Operation<Integer> original) {
        int added = original.call(instance, itemstack, stack);
        for (int i = Holding.slotSpeed.get(); i > 1 && added > 0 && added < stack.amount; i--) {
            int more = original.call(instance, itemstack, new GasStack(stack.getGas(), stack.amount - added));
            if (more <= 0) break;
            added += more;
        }
        return added;
    }

    @WrapOperation(method = "removeGas", at = @At(value = "INVOKE", target = "Lmekanism/api/gas/IGasItem;removeGas(Lnet/minecraft/item/ItemStack;I)Lmekanism/api/gas/GasStack;"))
    private static GasStack holdingEmpty(IGasItem instance, ItemStack itemstack, int amount, Operation<GasStack> original) {
        GasStack removed = original.call(instance, itemstack, amount);
        for (int i = Holding.slotSpeed.get(); i > 1 && removed != null && removed.amount > 0 && removed.amount < amount; i--) {
            GasStack more = original.call(instance, itemstack, amount - removed.amount);
            if (more == null || more.amount <= 0) break;
            removed.amount += more.amount;
        }
        return removed;
    }

}
