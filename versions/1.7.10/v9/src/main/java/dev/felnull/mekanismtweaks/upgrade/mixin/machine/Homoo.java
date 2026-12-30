package dev.felnull.mekanismtweaks.upgrade.mixin.machine;

import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.upgrade.IProgressData;
import dev.felnull.mekanismtweaks.upgrade.MufflerEffect;
import dev.felnull.mekanismtweaks.upgrade.Temp;
import mekanism.common.Upgrade;
import mekanism.common.base.ITransporterTile;
import mekanism.common.content.transporter.TransporterManager;
import mekanism.common.tile.TileEntityDigitalMiner;
import mekanism.common.tile.component.TileComponentUpgrade;
import mekanism.common.util.InventoryUtils;
import mekanism.common.util.TransporterUtils;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = TileEntityDigitalMiner.class, remap = false)
public abstract class Homoo implements IProgressData {

    @Shadow public abstract void onUpdate();

    @Shadow public abstract int getDelay();

    @Shadow public int delay;

    @Shadow public TileComponentUpgrade upgradeComponent;

    @Shadow public abstract TileComponentUpgrade getComponent();

    @Inject(method = "onUpdate", at = @At("TAIL"))
    public void handleExcessOperations(CallbackInfo ci) {
        Temp.injectProgress(this, this::onUpdate);
    }

    @Inject(method = "onUpdate", at = @At(value = "INVOKE", target = "Lmekanism/common/tile/TileEntityDigitalMiner;add(Ljava/util/List;)V"))
    private void confirmOperated(CallbackInfo ci) {
        Temp.hasOperated.set(true);
    }

    @Redirect(method = "onUpdate", at = @At(value = "FIELD", target = "Lmekanism/common/tile/TileEntityDigitalMiner;delay:I", opcode = Opcodes.PUTFIELD, ordinal = 1))
    private void modifyOperatingTicksLater(TileEntityDigitalMiner instance, int value) {
        Temp.modifyOperatingTicksLater((IProgressData) instance, value);
    }

    @Inject(method = "getPerTick", at = @At("HEAD"), cancellable = true)
    private void correctEnergyPerTick(CallbackInfoReturnable<Double> cir) {
        if (Temp.isInjecting.get()) cir.setReturnValue(0.);
    }

    @Override
    public int nin$ticksRequired() {
        return Temp.limitTicksRequired(getDelay(), MekanismTweaks.maxOperationsDigitalMiner);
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

    /** A stack, as Mekanism ejects every 10 ticks. */
    @Override
    public boolean nin$ejectOutputs() {
        TileEntityDigitalMiner miner = (TileEntityDigitalMiner) (Object) this;
        ItemStack top = miner.getTopEject(false, null);
        TileEntity ejectInv = miner.getEjectInv(), ejectTile = miner.getEjectTile();
        if (!miner.doEject || top == null || ejectTile == null) return false;

        ItemStack remains;
        if (ejectInv instanceof IInventory) remains = InventoryUtils.putStackInInventory((IInventory) ejectInv, top, ForgeDirection.getOrientation(miner.facing).getOpposite().ordinal(), false);
        else if (ejectInv instanceof ITransporterTile) remains = TransporterUtils.insert(ejectTile, ((ITransporterTile) ejectInv).getTransmitter(), top, null, true, 0);
        else return false;
        if (!TransporterManager.didEmit(top, remains)) return false;
        miner.getTopEject(true, remains);
        return true;
    }

    @Redirect(method = "onUpdate", at = @At(value = "FIELD", target = "Lmekanism/common/tile/TileEntityDigitalMiner;delay:I", opcode = Opcodes.GETFIELD, ordinal = 2))
    private int operateWithNegativeDelay(TileEntityDigitalMiner instance) {
        return Math.max(instance.delay, 0);
    }

    @Inject(method = "<init>", at = @At("RETURN"))
    private void mufflingUpgrade(CallbackInfo ci) {
        upgradeComponent.setSupported(Upgrade.MUFFLING);
    }

    @Redirect(method = "onUpdate", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;playAuxSFXAtEntity(Lnet/minecraft/entity/player/EntityPlayer;IIIII)V", remap = true))
    private void mufflerBreakBlockEffects(World instance, EntityPlayer player, int type, int x, int y, int z, int data) {
        int muffling = getComponent().getUpgrades(Upgrade.MUFFLING);
        if (muffling < Upgrade.MUFFLING.getMax())
            instance.playAuxSFXAtEntity(player, type, x, y, z, MufflerEffect.encode(data, muffling));
    }

}
