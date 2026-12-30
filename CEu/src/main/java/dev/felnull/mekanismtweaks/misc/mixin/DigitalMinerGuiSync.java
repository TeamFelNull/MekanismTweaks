package dev.felnull.mekanismtweaks.misc.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.felnull.mekanismtweaks.upgrade.Temp;
import mekanism.api.TileNetworkList;
import mekanism.common.Mekanism;
import mekanism.common.network.PacketTileEntity.TileEntityMessage;
import mekanism.common.tile.machine.TileEntityDigitalMiner;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = TileEntityDigitalMiner.class, remap = false)
class DigitalMinerGuiSync {

    @Unique private static final long NIN_GUI_INTERVAL = 10_000_000L;
    @Unique private long nin$lastGuiSync;
    @Unique private boolean nin$guiSyncPending;

    @ModifyExpressionValue(method = "onUpdateServer", at = @At(value = "INVOKE", target = "Ljava/util/Set;isEmpty()Z"))
    private boolean throttleGuiUpdates(boolean noViewers) {
        return noViewers || !nin$canSyncGui();
    }

    @Unique
    private boolean nin$canSyncGui() {
        long now = System.nanoTime();
        nin$guiSyncPending = Temp.isInjecting.get() && now - nin$lastGuiSync < NIN_GUI_INTERVAL;
        if (nin$guiSyncPending) return false;
        nin$lastGuiSync = now;
        return true;
    }

    /** Send the final state after excess operations, even if the last intermediate update was still throttled. */
    @WrapMethod(method = "onUpdateServer")
    private void finishGuiUpdates(Operation<Void> original) {
        original.call();
        if (!nin$guiSyncPending || Temp.isInjecting.get()) return;
        nin$guiSyncPending = false;
        TileEntityDigitalMiner miner = (TileEntityDigitalMiner) (Object) this;
        for (EntityPlayer player : miner.playersUsing) {
            Mekanism.packetHandler.sendTo(new TileEntityMessage(miner, miner.getSmallPacket(new TileNetworkList())), (EntityPlayerMP) player);
        }
    }

}
