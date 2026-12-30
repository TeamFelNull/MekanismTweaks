package dev.felnull.mekanismtweaks.upgrade.mixin.machine;

import com.jerry.mekextras.common.tile.factory.TileEntityExtraFactory;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.felnull.mekanismtweaks.RequiresMod;
import dev.felnull.mekanismtweaks.upgrade.IExcessOperations;
import mekanism.common.Mekanism;
import mekanism.common.concurrent.TaskExecutor;
import mekanism.common.tile.component.TileComponentEjector;
import mekanism.common.tile.factory.TileEntityFactory;
import mekanism.common.tile.prefab.TileEntityBasicBlock;
import mekanism.common.tile.prefab.TileEntityContainerBlock;
import mekanism.common.tile.prefab.TileEntityElectricBlock;
import mekanism.common.util.concurrent.Action;
import net.minecraft.tileentity.TileEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** Runs the laps at the end of the server tick, each once the workers have finished the last, before the work they leave to the server thread. */
@Mixin(value = TaskExecutor.class, remap = false)
public abstract class ExcessOperationsLaps {

    @Shadow private volatile boolean inTick;

    @ModifyExpressionValue(method = "executeActions", at = @At(value = "INVOKE", target = "Lmekanism/common/concurrent/TaskExecutor;hasPendingExecuteGroupTasks()Z"))
    private boolean runLaps(boolean pending) {
        return pending || !inTick && IExcessOperations.Laps.next();
    }

}

@Mixin(value = TileEntityBasicBlock.class, remap = false)
abstract class ExcessOperationsLapsMachine extends TileEntity implements IExcessOperations.Machine {

    @Shadow abstract void beginServerTick();

    @Shadow abstract void tickServerPreComponents();

    @Shadow protected abstract void tickServerEjector();

    @Shadow
    private void runAsyncUpdateServer() {
        throw new AssertionError();
    }

    @Shadow public abstract boolean supportsAsync();

    @Override
    public void nin$lap() {
        if (isInvalid() || !world.isBlockLoaded(pos)) return;

        beginServerTick();
        tickServerPreComponents();
        tickServerEjector();
        if (!(this instanceof IExcessOperations.Operator)) Mekanism.EXECUTE_MANAGER.addMachineTask(() -> runAsyncUpdateServer());
        else if (!supportsAsync()) IExcessOperations.Laps.lap((IExcessOperations.Operator) this);
        else Mekanism.EXECUTE_MANAGER.addMachineTask(() -> ((TileEntityBasicBlock) (Object) this).runContainerTransaction(() -> IExcessOperations.Laps.lap((IExcessOperations.Operator) this)));
    }

}

/** In a lap, moves items as without the delay, leaving the count to the ticks, and ejects before pulling, which waits for room in the output. */
@Mixin(value = TileComponentEjector.class, remap = false)
abstract class ExcessOperationsLapsEjector {

    @Shadow
    private void inputItemsByConfig() {
        throw new AssertionError();
    }

    @ModifyExpressionValue(method = "tickServer", at = @At(value = "INVOKE", target = "Lmekanism/common/config/options/BooleanOption;val()Z"))
    private boolean ejectWithoutDelay(boolean withoutDelay) {
        return withoutDelay || IExcessOperations.Laps.running;
    }

    @WrapWithCondition(method = "tickServer", at = @At(value = "INVOKE", target = "Lmekanism/common/tile/component/TileComponentEjector;inputItemsByConfig()V"))
    private boolean pullAfterEjecting(TileComponentEjector instance) {
        return !IExcessOperations.Laps.running;
    }

    @WrapOperation(method = "tickServer", at = @At(value = "INVOKE", target = "Lmekanism/common/tile/component/TileComponentEjector;outputItemsByConfig()Z"))
    private boolean ejectBeforePulling(TileComponentEjector instance, Operation<Boolean> original) {
        boolean ejected = original.call(instance);
        if (IExcessOperations.Laps.running) inputItemsByConfig();
        return ejected;
    }

    @Shadow private TileEntityContainerBlock tileEntity;

    @ModifyReturnValue(method = "inputFromExternal", at = @At("RETURN"))
    private boolean tellPulled(boolean pulled) {
        if (pulled) IExcessOperations.Laps.pull(tileEntity);
        return pulled;
    }

}

/** Leaves the sync to the tick's work, which runs it after the laps. */
@Mixin(value = TileEntityElectricBlock.class, remap = false)
abstract class ExcessOperationsLapsSync {

    @WrapWithCondition(method = "onAsyncUpdateServer", at = @At(value = "INVOKE", target = "Lmekanism/common/concurrent/TaskExecutor;addSyncTask(Lmekanism/common/util/concurrent/Action;)V"))
    private boolean syncOnce(TaskExecutor instance, Action action) {
        return !IExcessOperations.Laps.running;
    }

}

/** Keeps the usage shown, as the laps use no energy. */
@Mixin(value = TileEntityFactory.class, remap = false)
abstract class ExcessOperationsLapsFactory {

    @WrapWithCondition(method = "updateActiveStateAndLastUsage", at = @At(value = "INVOKE", target = "Lmekanism/common/tile/factory/TileEntityFactory;setLastUsage(D)V"))
    private boolean keepUsage(TileEntityFactory instance, double lastUsage) {
        return !IExcessOperations.Laps.running;
    }

}

@RequiresMod("mekanism_extras")
@Mixin(value = TileEntityExtraFactory.class, remap = false)
abstract class ExcessOperationsLapsExtraFactory {

    @WrapWithCondition(method = "updateActiveStateAndLastUsage", at = @At(value = "INVOKE", target = "Lcom/jerry/mekextras/common/tile/factory/TileEntityExtraFactory;setLastUsage(D)V"))
    private boolean keepUsage(TileEntityExtraFactory instance, double lastUsage) {
        return !IExcessOperations.Laps.running;
    }

}
