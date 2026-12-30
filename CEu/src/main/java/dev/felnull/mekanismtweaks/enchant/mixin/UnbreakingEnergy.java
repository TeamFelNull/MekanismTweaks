package dev.felnull.mekanismtweaks.enchant.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import dev.felnull.mekanismtweaks.enchant.Holding;
import mekanism.api.Action;
import mekanism.api.AutomationType;
import mekanism.api.IContentsListener;
import mekanism.common.capabilities.energy.BasicEnergyContainer;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Unbreaking spares the energy a Mekanism item spends through its own container, which takes it out manually only for the item's own use, its modules' too.
 * Other storages take it out otherwise, but the MekaSuit's Charge Distribution, which ModularGearCharge keeps out.
 */
@Mixin(value = BasicEnergyContainer.class, remap = false)
class UnbreakingEnergy {

    @Shadow @Final private IContentsListener listener;

    @ModifyVariable(method = "extract(DLmekanism/api/Action;Lmekanism/api/AutomationType;)D", at = @At("HEAD"), argsOnly = true)
    private Action spareEnergy(Action action, @Local(argsOnly = true) AutomationType automationType) {
        if (!action.execute() || automationType != AutomationType.MANUAL) return action;
        ItemStack stack = Holding.stackOf(listener);
        return stack != null && EnchantmentEffect.negateDamage(stack) ? Action.SIMULATE : action;
    }

}
