package dev.felnull.mekanismtweaks.upgrade.mixin.machine;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.misc.DigitalMinerOverflow;
import dev.felnull.mekanismtweaks.upgrade.IExcessOperations;
import dev.felnull.mekanismtweaks.upgrade.IProgressData;
import dev.felnull.mekanismtweaks.upgrade.MufflerEffect;
import dev.felnull.mekanismtweaks.upgrade.Temp;
import mekanism.api.Action;
import mekanism.api.AutomationType;
import mekanism.api.inventory.IInventorySlot;
import mekanism.common.Upgrade;
import mekanism.common.content.miner.ThreadMinerSearch;
import mekanism.common.tile.machine.TileEntityDigitalMiner;
import mekanism.common.tile.component.TileComponentUpgrade;
import mekanism.common.util.MekanismUtils;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = TileEntityDigitalMiner.class, remap = false)
public abstract class Homoo implements IExcessOperations.Operator {

    @Shadow private void tryMineBlock() { throw new AssertionError(); }

    @Shadow public abstract int getDelay();

    @Shadow public int delay;

    @Shadow public int delayLength;

    @Shadow public TileComponentUpgrade upgradeComponent;

    @Shadow public abstract TileComponentUpgrade getComponent();

    @Inject(method = "onUpdateServer", at = @At(value = "FIELD", target = "Lmekanism/common/tile/machine/TileEntityDigitalMiner;doEject:Z", opcode = Opcodes.GETFIELD))
    public void handleExcessOperations(CallbackInfo ci) {
        IExcessOperations.Laps.operate(this);
    }

    @Unique private boolean nin$noRoom; // For the drops of the block last tried this tick, which used the tick's energy.

    @Inject(method = "onUpdateServer", at = @At("HEAD"))
    private void startTick(CallbackInfo ci) {
        nin$noRoom = false;
    }

    @ModifyExpressionValue(method = "tryMineBlock", at = @At(value = "INVOKE", target = "Lmekanism/common/tile/machine/TileEntityDigitalMiner;canInsert(Ljava/util/List;)Z"))
    private boolean findRoom(boolean room) {
        nin$noRoom = !room;
        return room;
    }

    @Unique
    private boolean nin$mines() {
        TileEntityDigitalMiner miner = (TileEntityDigitalMiner) (Object) this;
        return miner.running && !miner.isInvalid() && miner.searcher.state == ThreadMinerSearch.State.FINISHED && !miner.oresToMine.isEmpty() && MekanismUtils.canFunction(miner);
    }

    @Override
    public void nin$operate() {
        if (!nin$mines() || !((DigitalMinerOverflow.Holder) this).nin$getOverflow().isEmpty()) return;

        if (!Temp.isInjecting.get() && !nin$noRoom) {
            TileEntityDigitalMiner miner = (TileEntityDigitalMiner) (Object) this;
            double energy = miner.getPerTick();
            if (miner.getMainEnergyContainer().extract(energy, Action.SIMULATE, AutomationType.INTERNAL) != energy) return;
            miner.getMainEnergyContainer().extract(energy, Action.EXECUTE, AutomationType.INTERNAL);
            miner.setActive(true);
        }
        tryMineBlock();
    }

    @Override
    public boolean nin$outputFull() {
        return nin$noRoom || nin$mines() && !((DigitalMinerOverflow.Holder) this).nin$getOverflow().isEmpty();
    }

    /** Ejects a kind of item, leaving the delay to the ticks. */
    @Override
    public boolean nin$eject() {
        TileEntityDigitalMiner miner = (TileEntityDigitalMiner) (Object) this;
        if (!miner.doEject) return false;

        int items = nin$items(), delayTicks = miner.delayTicks;
        ejectOutputsAtomically();
        miner.delayTicks = delayTicks;
        boolean ejected = nin$items() < items;
        ((DigitalMinerOverflow.Holder) this).nin$drainOverflow();
        return ejected;
    }

    @Unique
    private int nin$items() {
        return ((TileEntityDigitalMiner) (Object) this).getMiningOutputSlots().stream().mapToInt(IInventorySlot::getCount).sum();
    }

    @Shadow abstract void ejectOutputsAtomically();

    @Inject(method = "tryMineBlock", at = @At(value = "INVOKE", target = "Lmekanism/common/tile/machine/TileEntityDigitalMiner;add(Ljava/util/List;)V"))
    private void confirmOperated(CallbackInfo ci) {
        Temp.hasOperated.set(true);
    }

    @Redirect(method = "onUpdateServer", at = @At(value = "FIELD", target = "Lmekanism/common/tile/machine/TileEntityDigitalMiner;delay:I", opcode = Opcodes.PUTFIELD, ordinal = 1))
    private void modifyOperatingTicksLater(TileEntityDigitalMiner instance, int value) {
        Temp.modifyOperatingTicksLater((IProgressData) instance, value);
    }

    @Override
    public int nin$ticksRequired() {
        return Temp.limitTicksRequired(delayLength, MekanismTweaks.maxOperationsDigitalMiner); // CEu's getDelay() is at least 0.
    }

    @Override
    public int nin$progress() {
        return Math.max(0, getDelay() - delay);
    }

    @Override
    public void nin$setProgress(int operatingTicks) {
        delay = getDelay() - operatingTicks;
    }

    @Override
    public int nin$toProgress(int value) {
        return getDelay() - value;
    }

    @Redirect(method = "onUpdateServer", at = @At(value = "FIELD", target = "Lmekanism/common/tile/machine/TileEntityDigitalMiner;delay:I", opcode = Opcodes.GETFIELD, ordinal = 2))
    private int operateWithNegativeDelay(TileEntityDigitalMiner instance) {
        return Math.max(instance.delay, 0);
    }

    @Inject(method = "<init>", at = @At("RETURN"))
    private void mufflingUpgrade(CallbackInfo ci) {
        upgradeComponent.setSupported(Upgrade.MUFFLING);
    }

    @Redirect(method = "tryMineBlock", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;playEvent(ILnet/minecraft/util/math/BlockPos;I)V", remap = true))
    private void mufflerBreakBlockEffects(World instance, int type, BlockPos pos, int data) {
        int muffling = getComponent().getUpgrades(Upgrade.MUFFLING);
        if (muffling < Upgrade.MUFFLING.getMaxInstalled())
            instance.playEvent(type, pos, MufflerEffect.encode(data, muffling));
    }

}
