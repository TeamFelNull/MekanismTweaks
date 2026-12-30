package dev.felnull.mekanismtweaks.misc.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import dev.felnull.mekanismtweaks.misc.Bulk;
import mekanism.client.gui.GuiUpgradeManagement;
import mekanism.common.PacketHandler;
import mekanism.common.Upgrade;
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
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.Slice;

import javax.annotation.Nullable;

/** Clicking a machine with upgrades in hand is Bulk's, through BulkUpgradeClick. */
@Mixin(value = mekanism.common.item.ItemUpgrade.class, remap = false)
class BulkUpgrade {

    /** Allows all upgrades to stack up to 64. */
    @ModifyArg(method = "<init>", at = @At(value = "INVOKE", target = "Lmekanism/common/item/ItemUpgrade;setMaxStackSize(I)Lnet/minecraft/item/Item;", remap = true))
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

    @Shadow public abstract int getUpgrades(Upgrade upgrade);

    @Shadow public abstract void addUpgrade(Upgrade upgrade);

    // The 1 of stackSize-- after the upgrade is added, which Mekanism takes from the slot.
    @ModifyConstant(method = "tick", constant = @Constant(intValue = 1, ordinal = 0), slice = @Slice(from = @At(value = "INVOKE", target = "Lmekanism/common/tile/component/TileComponentUpgrade;addUpgrade(Lmekanism/common/Upgrade;)V")))
    private int installAllUpgradesInSlot(int quantity, @Local Upgrade type) {
        int amount = Math.min(tileEntity.inventory[upgradeSlot].stackSize, quantity + type.getMax() - getUpgrades(type));
        while (quantity++ < amount) addUpgrade(type);
        return amount;
    }

}

@Mixin(value = GuiUpgradeManagement.class, remap = false)
class BulkRemoveGui {

    @Shadow @Nullable public Upgrade selectedType;

    @ModifyArg(method = "drawGuiContainerForegroundLayer", at = @At(value = "INVOKE", target = "Lmekanism/client/gui/GuiUpgradeManagement;renderText(Ljava/lang/String;IIFZ)V", ordinal = 2, remap = false), index = 0, remap = true)
    private String unlimit(String text) {
        return selectedType != null && selectedType.getMax() == Integer.MAX_VALUE ? text.split("/")[0] : text;
    }

    /** The remove button removes all with Shift, one without. */
    @WrapOperation(method = "mouseClicked", at = @At(value = "INVOKE", target = "Lmekanism/common/PacketHandler;sendToServer(Lcpw/mods/fml/common/network/simpleimpl/IMessage;)V", remap = false), slice = @Slice(from = @At(value = "NEW", target = "Lmekanism/common/network/PacketRemoveUpgrade$RemoveUpgradeMessage;", remap = false)), remap = true)
    private void removeByCount(PacketHandler instance, IMessage message, Operation<Void> original, @Local TileEntity tile) {
        Bulk.send(tile.xCoord, tile.yCoord, tile.zCoord, selectedType, GuiScreen.isShiftKeyDown() ? -Integer.MAX_VALUE : -1);
    }

}
