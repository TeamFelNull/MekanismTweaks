package dev.felnull.mekanismtweaks.upgrade.mixin.machine;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.upgrade.IExcessOperations;
import dev.felnull.mekanismtweaks.upgrade.Temp;
import mekanism.api.Action;
import mekanism.common.tile.machine.TileEntityFormulaicAssemblicator;
import mekanism.common.util.MekanismUtils;
import net.minecraft.item.ItemStack;
import net.minecraft.util.NonNullList;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = TileEntityFormulaicAssemblicator.class, remap = false)
public abstract class FormulaicAssemblicator implements IExcessOperations.Operator {

    @Shadow protected abstract void onUpdateServer();

    @ModifyExpressionValue(method = "onUpdateServer", at = @At(value = "INVOKE", target = "Lmekanism/common/tile/machine/TileEntityFormulaicAssemblicator;doSingleCraft()Z"))
    private boolean confirmOperated(boolean operated) {
        Temp.hasOperated.set(operated);
        return operated;
    }

    @Inject(method = "onUpdateServer", at = @At(value = "TAIL"))
    public void handleExcessOperations(CallbackInfo ci) {
        IExcessOperations.Laps.operate(this);
    }

    /** Keeps the excess progress through a lack of items, which the laps bring. */
    @WrapWithCondition(method = "onUpdateServer", at = {
            @At(value = "FIELD", target = "Lmekanism/common/tile/machine/TileEntityFormulaicAssemblicator;operatingTicks:I", opcode = Opcodes.PUTFIELD, ordinal = 2),
            @At(value = "FIELD", target = "Lmekanism/common/tile/machine/TileEntityFormulaicAssemblicator;operatingTicks:I", opcode = Opcodes.PUTFIELD, ordinal = 3)
    })
    private boolean keepExcessProgress(TileEntityFormulaicAssemblicator instance, int value) {
        return ticksRequired >= 0;
    }

    @Override
    public void nin$operate() {
        onUpdateServer();
    }

    @Override
    public boolean nin$outputFull() {
        TileEntityFormulaicAssemblicator machine = (TileEntityFormulaicAssemblicator) (Object) this;
        return machine.autoMode && machine.isRecipe && !machine.lastOutputStack.isEmpty() && MekanismUtils.canFunction(machine)
                && (!tryMoveToOutput(machine.lastOutputStack, Action.SIMULATE) || lastRemainingItems.stream().anyMatch(item -> !item.isEmpty() && !tryMoveToOutput(item, Action.SIMULATE)));
    }

    @Shadow private NonNullList<ItemStack> lastRemainingItems;

    @Shadow private boolean tryMoveToOutput(ItemStack stack, Action action) { throw new AssertionError(); }

    @Redirect(method = "onUpdateServer", at = @At(value = "FIELD", target = "Lmekanism/common/tile/machine/TileEntityFormulaicAssemblicator;operatingTicks:I", opcode = Opcodes.PUTFIELD, ordinal = 0))
    private void modifyOperatingTicksLater(TileEntityFormulaicAssemblicator instance, int value) {
        Temp.modifyOperatingTicksLater(this, value);
    }

    @Redirect(method = "onUpdateServer", at = @At(value = "FIELD", target = "Lmekanism/common/tile/machine/TileEntityFormulaicAssemblicator;energyPerTick:D", opcode = Opcodes.GETFIELD))
    private double correctEnergyPerTick(TileEntityFormulaicAssemblicator instance) {
        return Temp.isInjecting.get() ? 0 : instance.energyPerTick;
    }

    @Shadow public int ticksRequired;

    @Shadow public int operatingTicks;

    @Override
    public int nin$ticksRequired() {
        return Temp.limitTicksRequired(ticksRequired, MekanismTweaks.maxOperationsFormulaicAssemblicator);
    }

    @Override
    public int nin$progress() {
        return operatingTicks;
    }

    @Override
    public void nin$setProgress(int operatingTicks) {
        this.operatingTicks = operatingTicks;
    }

}
