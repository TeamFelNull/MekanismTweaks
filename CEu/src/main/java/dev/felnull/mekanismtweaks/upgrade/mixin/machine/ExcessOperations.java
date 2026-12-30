package dev.felnull.mekanismtweaks.upgrade.mixin.machine;

import com.jerry.mekextras.common.registries.ExtraUpgrades;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.felnull.mekanismtweaks.MixinPlugin;
import dev.felnull.mekanismtweaks.upgrade.IExcessOperations;
import dev.felnull.mekanismtweaks.upgrade.Temp;
import mekanism.common.base.IUpgradeTile;
import mekanism.common.recipe.cache.CachedRecipe;
import mekanism.common.recipe.cache.CachedRecipe.OperationTracker.RecipeError;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Set;
import java.util.function.Consumer;
import java.util.function.DoubleSupplier;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

/** Machines give CachedRecipe the ticks below 0 for operating faster than once a tick, which it counts as 1: excess progress adds batches instead, as Temp.injectProgress, and the laps do those the slots stop. */
@Mixin(value = CachedRecipe.class, remap = false)
public abstract class ExcessOperations implements IExcessOperations {

    @Shadow private IntSupplier requiredTicks;
    @Shadow private IntConsumer operatingTicksChanged;
    @Shadow private Consumer<Boolean> setActive;
    @Shadow private Set<RecipeError> errors;
    @Shadow private DoubleSupplier perTickEnergy;
    @Shadow private DoubleSupplier storedEnergy;

    @Unique private IUpgradeTile nin$machine;
    @Unique private Counts nin$counts = new Counts(); // Its own, without a machine's recipe slot.
    @Unique private int nin$batches; // This run's batches.
    @Unique private boolean nin$charged; // Whether this run uses resources.
    @Unique private boolean nin$operated;

    @Override
    public void nin$setMachine(IUpgradeTile machine) {
        nin$machine = machine;
    }

    @Override
    public IUpgradeTile nin$machine() {
        return nin$machine;
    }

    @Override
    public void nin$setCounts(Counts counts) {
        nin$counts = counts;
    }

    @Override
    public int nin$batches() {
        return nin$batches;
    }

    @Override
    public boolean nin$charged() {
        return nin$charged;
    }

    @Override
    public int nin$usedOperations(int operations) {
        return nin$batches == 0 ? operations : nin$charged ? (operations + nin$batches - 1) / nin$batches : 0;
    }

    @Unique
    private boolean nin$creative() {
        return MixinPlugin.extras && nin$machine != null && ExtraUpgrades.isCreativeInstalled(nin$machine);
    }

    @Unique
    private boolean nin$excessive() {
        return requiredTicks.getAsInt() < 0 || nin$creative();
    }

    /** In a lap, runs only with batches left this tick. Then leaves the batches its slots stopped to the next lap, as the first lap does when the outputs stop the tick's run, and laps next tick after operating in a lap. */
    @WrapMethod(method = "process")
    private void lap(Operation<Void> original) {
        Counts counts = nin$counts;
        if (IExcessOperations.Laps.running && !(counts.tick == IExcessOperations.Laps.tick ? counts.done < counts.total : nin$excessive())) return;

        nin$operated = false;
        original.call();
        if (nin$operated && counts.total > 0) operatingTicksChanged.accept(counts.progress); // After the machine resets its progress on finishing.

        boolean stopped = !IExcessOperations.Laps.running && errors.contains(RecipeError.NOT_ENOUGH_OUTPUT_SPACE) && nin$excessive();
        if (nin$operated && counts.done < counts.total || stopped) IExcessOperations.Laps.add(nin$machine);
        if (nin$operated && IExcessOperations.Laps.running) IExcessOperations.Laps.carry(nin$machine);
    }

    /** Batches for the excess progress kept under 20 plus this tick's, one per 20, as many in a run as an int counts. */
    @WrapOperation(method = "process", at = @At(value = "INVOKE", target = "Ljava/util/function/IntSupplier;getAsInt()I"))
    private int requestBatches(IntSupplier instance, Operation<Integer> original) {
        Counts counts = nin$counts;
        if (counts.tick != IExcessOperations.Laps.tick) {
            counts.tick = IExcessOperations.Laps.tick;
            counts.batch = Math.max(1, original.call(instance));
            counts.excess = -Math.min(0, Temp.limitTicksRequired(nin$creative() ? Integer.MIN_VALUE : requiredTicks.getAsInt(), Integer.MAX_VALUE / 20));
            counts.total = counts.excess > 0 ? 1 + (counts.progress % 20 + counts.excess) / 20 : 0;
            counts.done = 0;
            counts.used = false;
        }
        nin$charged = !counts.used;
        nin$batches = Math.min(counts.total - counts.done, Integer.MAX_VALUE / counts.batch);
        return counts.total > 0 ? counts.batch * nin$batches : counts.batch;
    }

    @ModifyExpressionValue(method = "calculateOperationsThisTick", at = @At(value = "INVOKE", target = "Ljava/util/function/DoubleSupplier;getAsDouble()D", ordinal = 0))
    private double shareEnergy(double energyPerTick) {
        return nin$charged ? energyPerTick / Math.max(1, nin$batches) : 0;
    }

    /** Consumes 20 progress per batch done beyond the first. */
    @WrapOperation(method = "process", at = @At(value = "INVOKE", target = "Lmekanism/common/recipe/cache/CachedRecipe;useEnergy(I)V"))
    private void useExcess(CachedRecipe<?> instance, int operations, Operation<Void> original) {
        Counts counts = nin$counts;
        nin$operated = true;
        if (counts.total > 0) {
            int done = (operations + counts.batch - 1) / counts.batch;
            counts.progress = counts.done == 0 ? counts.progress % 20 + counts.excess - 20 * (done - 1) : counts.progress - 20 * done;
            counts.done += done;
        }
        int used = nin$machine instanceof ExpScaled && nin$charged ? (int) Math.min(counts.batch, storedEnergy.getAsDouble() / perTickEnergy.getAsDouble()) : nin$usedOperations(operations);
        original.call(instance, used);
        counts.used = true;
    }

    /** Keeps the machine active through a lap that does nothing, as it was this tick. */
    @WrapWithCondition(method = "process", at = @At(value = "INVOKE", target = "Ljava/util/function/Consumer;accept(Ljava/lang/Object;)V"))
    private boolean keepActive(Consumer<?> instance, Object t) {
        return !(IExcessOperations.Laps.running && instance == setActive && t == Boolean.FALSE);
    }

}
