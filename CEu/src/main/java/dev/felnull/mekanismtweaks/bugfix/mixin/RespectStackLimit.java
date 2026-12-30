package dev.felnull.mekanismtweaks.bugfix.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import mekanism.common.inventory.slot.BasicInventorySlot;
import mekanism.common.item.ItemUpgrade;
import net.minecraftforge.items.ItemStackHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = BasicInventorySlot.class, remap = false)
abstract class RespectStackLimit {

    @Unique private static final int nin$FORGE_SLOT_LIMIT = new ItemStackHandler(1).getSlotLimit(0); // 64, or as StackUp and the like set it.

    @Shadow protected boolean obeyStackLimit;

    /** CEu's default slot limit is a fixed 64, which StackUp and the like do not raise: Forge's default slot limit instead. */
    @ModifyExpressionValue(method = {"getLimit", "getResourceCapacity", "mayHaveSpaceForInsertion"}, at = @At(value = "FIELD", target = "Lmekanism/common/inventory/slot/BasicInventorySlot;limit:I"))
    private int forgeSlotLimit(int limit) {
        return obeyStackLimit && limit == BasicInventorySlot.DEFAULT_LIMIT ? nin$FORGE_SLOT_LIMIT : limit;
    }

}

@Mixin(value = ItemUpgrade.class, remap = false)
abstract class RespectUpgradeStackLimit {

    /** Uses the item limit set by the upgrade tweaks and subsequently raised by StackUp. */
    @ModifyReturnValue(method = "getItemStackLimit", at = @At("RETURN"))
    private int itemStackLimit(int original) {
        if (!MekanismTweaks.enableExtendedUpgrade && !MekanismTweaks.enableMiscFeatures) return original;
        return ((ItemUpgrade) (Object) this).getItemStackLimit();
    }

}
