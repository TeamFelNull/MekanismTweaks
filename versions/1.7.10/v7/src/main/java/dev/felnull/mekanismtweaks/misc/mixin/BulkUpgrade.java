package dev.felnull.mekanismtweaks.misc.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import dev.felnull.mekanismtweaks.misc.Bulk;
import mekanism.client.gui.GuiUpgradeManagement;
import mekanism.common.PacketHandler;
import mekanism.common.item.ItemMachineUpgrade;
import mekanism.common.network.PacketRemoveUpgrade.RemoveUpgradeMessage;
import mekanism.common.tile.TileEntityContainerBlock;
import mekanism.common.tile.component.TileComponentUpgrade;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.multiplayer.PlayerControllerMP;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.Slice;

/** Clicking a machine with upgrades in hand is Bulk's, through BulkUpgradeClick. */
@Mixin(value = ItemMachineUpgrade.class, remap = false)
class BulkUpgrade {

    /** Allows all upgrades to stack up to 64. */
    @ModifyArg(method = "<init>", at = @At(value = "INVOKE", target = "Lmekanism/common/item/ItemMachineUpgrade;setMaxStackSize(I)Lnet/minecraft/item/Item;", remap = true))
    private int injected(int p_77625_1_) {
        return 64;
    }

}

@Mixin(PlayerControllerMP.class)
class BulkUpgradeClick {

    @Shadow @Final private Minecraft mc;

    /** Sneak-left-clicking a machine with upgrades in hand or bare-handed removes them instead of hitting it. */
    @WrapMethod(method = "clickBlock")
    private void removeByClick(int x, int y, int z, int side, Operation<Void> original) {
        if (!Bulk.click(mc.thePlayer, x, y, z, mc.thePlayer.getCurrentEquippedItem(), false, true)) original.call(x, y, z, side);
    }

    /** Holding the click on, which hits on, or breaks in creative mode, every few ticks. */
    @WrapMethod(method = "onPlayerDamageBlock")
    private void keepRemovingByClick(int x, int y, int z, int side, Operation<Void> original) {
        if (!Bulk.click(mc.thePlayer, x, y, z, mc.thePlayer.getCurrentEquippedItem(), false, false)) original.call(x, y, z, side);
    }

    /** Sneak-right-clicking a machine with upgrades in hand installs them instead of using it. */
    @WrapMethod(method = "onPlayerRightClick")
    private boolean installByClick(EntityPlayer player, World worldIn, ItemStack itemStackIn, int x, int y, int z, int side, Vec3 hitVector, Operation<Boolean> original) {
        return Bulk.click(player, x, y, z, itemStackIn, true, Bulk.pressing) || original.call(player, worldIn, itemStackIn, x, y, z, side, hitVector);
    }

}

@Mixin(Minecraft.class)
class BulkUpgradeClickPress {

    /** Marks a right click as a new press, which the first call takes; the second repeats it while the button is held on. */
    @WrapOperation(method = "runTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;rightClickMouse()V", ordinal = 0))
    private void markPress(Minecraft instance, Operation<Void> original) {
        Bulk.pressing = true;
        try {
            original.call(instance);
        } finally {
            Bulk.pressing = false;
        }
    }

}

@Mixin(value = TileComponentUpgrade.class, remap = false)
abstract class BulkInstall {

    @Shadow private int upgradeSlot;

    @Shadow public TileEntityContainerBlock tileEntity;

    @Shadow public int speedMultiplier;

    @Shadow public int energyMultiplier;

    // The 1 of stackSize-- after the upgrade is added, which Mekanism takes from the slot.
    @ModifyConstant(method = "tick", constant = @Constant(intValue = 1, ordinal = 0), slice = @Slice(from = @At(value = "FIELD", target = "Lmekanism/common/tile/component/TileComponentUpgrade;energyMultiplier:I", opcode = Opcodes.PUTFIELD)))
    private int installAllEnergyUpgradesInSlot(int quantity) {
        int amount = Math.min(tileEntity.inventory[upgradeSlot].stackSize, quantity + Bulk.max(1) - energyMultiplier);
        energyMultiplier += amount - quantity;
        return amount;
    }

    @ModifyConstant(method = "tick", constant = @Constant(intValue = 1, ordinal = 0), slice = @Slice(from = @At(value = "FIELD", target = "Lmekanism/common/tile/component/TileComponentUpgrade;speedMultiplier:I", opcode = Opcodes.PUTFIELD)))
    private int installAllSpeedUpgradesInSlot(int quantity) {
        int amount = Math.min(tileEntity.inventory[upgradeSlot].stackSize, quantity + Bulk.max(0) - speedMultiplier);
        speedMultiplier += amount - quantity;
        return amount;
    }

}

@Mixin(value = GuiUpgradeManagement.class, remap = false)
class BulkRemoveGui {

    @Shadow TileEntity tileEntity;

    /** The remove buttons remove all with Shift, one without. */
    @WrapOperation(method = "mouseClicked", at = @At(value = "INVOKE", target = "Lmekanism/common/PacketHandler;sendToServer(Lcpw/mods/fml/common/network/simpleimpl/IMessage;)V"))
    private void removeByCount(PacketHandler instance, IMessage message, Operation<Void> original) {
        Bulk.send(tileEntity.xCoord, tileEntity.yCoord, tileEntity.zCoord, ((RemoveUpgradeMessage) message).upgradeType, GuiScreen.isShiftKeyDown() ? -Integer.MAX_VALUE : -1);
    }

}
