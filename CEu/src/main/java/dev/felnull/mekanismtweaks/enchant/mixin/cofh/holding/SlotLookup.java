package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.felnull.mekanismtweaks.enchant.Holding;
import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;
import mekanism.api.inventory.IInventorySlot;
import mekanism.common.tile.component.config.slot.InventorySlotInfo;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;
import java.util.Set;

/** Looks each slot up at once, as going through the list for every slot an item is put in takes long with Holding's pages. */
@Mixin(value = InventorySlotInfo.class, remap = false)
public class SlotLookup {

    @Shadow @Final private List<IInventorySlot> inputSlots;
    @Shadow @Final private List<IInventorySlot> outputSlots;
    @Unique private Set<IInventorySlot> nin$inputs;
    @Unique private Set<IInventorySlot> nin$outputs;

    @Inject(method = "<init>(ZZLjava/util/List;Ljava/util/List;Ljava/util/List;)V", at = @At("TAIL"))
    private void collectSlots(CallbackInfo ci) {
        nin$inputs = new ReferenceOpenHashSet<>(inputSlots);
        nin$outputs = new ReferenceOpenHashSet<>(outputSlots);
    }

    @WrapOperation(method = "canInput(Lmekanism/api/inventory/IInventorySlot;)Z", at = @At(value = "INVOKE", target = "Ljava/util/List;contains(Ljava/lang/Object;)Z"))
    private boolean lookUpInput(List<IInventorySlot> slots, Object slot, Operation<Boolean> original) {
        return !slots.isEmpty() && nin$inputs.contains(slot);
    }

    @WrapOperation(method = "canOutput(Lmekanism/api/inventory/IInventorySlot;)Z", at = @At(value = "INVOKE", target = "Ljava/util/List;contains(Ljava/lang/Object;)Z"))
    private boolean lookUpOutput(List<IInventorySlot> slots, Object slot, Operation<Boolean> original) {
        return !slots.isEmpty() && nin$outputs.contains(slot);
    }

}
