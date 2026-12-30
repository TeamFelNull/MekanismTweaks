package dev.felnull.mekanismtweaks.upgrade.mixin.machine;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.RequiresMod;
import dev.felnull.mekanismtweaks.upgrade.IExcessOperations;
import dev.felnull.mekanismtweaks.upgrade.Temp;
import mekanism.api.Action;
import mekanism.api.AutomationType;
import mekanism.api.inventory.IInventorySlot;
import mekanism.common.util.MekanismUtils;
import mekanism.common.util.StackUtils;
import mekceumoremachine.common.tile.machine.TileEntityVoidMineralGenerator;
import net.minecraft.item.ItemStack;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RequiresMod("mekceumoremachine")
@Mixin(value = TileEntityVoidMineralGenerator.class, remap = false)
abstract class VoidMineralExcavator implements IExcessOperations.Operator {

    @Unique private List<ItemStack> nin$available = Collections.emptyList(); // The ores of the tick.
    @Unique private final Map<ItemStack, Integer> nin$made = new LinkedHashMap<>(); // By ore, in the order drawn, what the tick's operations made and the outputs have not taken yet.

    @Shadow private boolean canFitAnyOutput(List<ItemStack> available) {
        throw new AssertionError();
    }

    @Shadow private List<IInventorySlot> outputSlots;

    /** Adds up the ores of the tick, as putting out each operation's alone goes over the outputs thousands of times. */
    @WrapWithCondition(method = "GenerateItem", at = @At(value = "INVOKE", target = "Lmekceumoremachine/common/tile/machine/TileEntityVoidMineralGenerator;addInventory(Ljava/util/List;)V"))
    private boolean outputAtOnce(TileEntityVoidMineralGenerator instance, List<ItemStack> stacks, @Local ItemStack template) {
        if (nin$ticksRequired() >= 0) return true;
        nin$made.merge(template, stacks.stream().mapToInt(ItemStack::getCount).sum(), Integer::sum);
        return false;
    }

    @Override
    public void nin$output() {
        nin$made.replaceAll((ore, count) -> {
            ItemStack left = StackUtils.size(ore, count);
            for (IInventorySlot slot : outputSlots) {
                if (left.isEmpty()) break;
                left = slot.insertItem(left, Action.EXECUTE, AutomationType.INTERNAL);
            }
            return left.getCount();
        });
        nin$made.values().removeIf(count -> count == 0);
    }

    /** What had no room goes to the outputs once they are ejected, by now, and is lost as in Mekanism MoreMachine if they are not. */
    @Override
    public boolean nin$eject() {
        Map<ItemStack, Integer> left = new HashMap<>(nin$made);
        nin$output();
        if (!nin$made.equals(left)) return true;
        nin$made.clear();
        return false;
    }

    @Override
    public boolean nin$unfinished() {
        return !nin$made.isEmpty() || nin$progress() >= 20;
    }

    @WrapOperation(method = "onAsyncUpdateServer", at = @At(value = "FIELD", target = "Lmekceumoremachine/common/tile/machine/TileEntityVoidMineralGenerator;operatingTicks:I", opcode = Opcodes.PUTFIELD, ordinal = 1))
    private void confirmOperated(TileEntityVoidMineralGenerator instance, int operatingTicks, Operation<Void> original) {
        Temp.hasOperated.set(true);
        original.call(instance, nin$ticksRequired() < 0 ? instance.operatingTicks - 1 : operatingTicks); // Excess progress is kept, without the tick just counted.
    }

    @Inject(method = "onAsyncUpdateServer", at = @At("RETURN"))
    private void handleExcessOperations(CallbackInfo ci, @Local List<ItemStack> available) {
        nin$available = available;
        IExcessOperations.Laps.operate(this);
    }

    @Override
    public void nin$operate() {
        TileEntityVoidMineralGenerator machine = (TileEntityVoidMineralGenerator) (Object) this;
        if (!Temp.isInjecting.get()) {
            machine.onAsyncUpdateServer();
        } else {
            machine.GenerateItem(nin$available);
            Temp.hasOperated.set(true);
        }
    }

    @Override
    public boolean nin$outputFull() {
        return !nin$available.isEmpty() && MekanismUtils.canFunction((TileEntityVoidMineralGenerator) (Object) this) && !canFitAnyOutput(nin$available);
    }

    @Override
    public int nin$ticksRequired() {
        return Temp.limitTicksRequired(((TileEntityVoidMineralGenerator) (Object) this).ticksRequired, MekanismTweaks.maxOperationsVoidMineralExcavator);
    }

    @Override
    public int nin$progress() {
        return ((TileEntityVoidMineralGenerator) (Object) this).operatingTicks;
    }

    @Override
    public void nin$setProgress(int operatingTicks) {
        ((TileEntityVoidMineralGenerator) (Object) this).operatingTicks = operatingTicks;
    }

}
