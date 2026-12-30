package dev.felnull.mekanismtweaks.misc.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.misc.Bulk;
import mekanism.client.gui.GuiUpgradeManagement;
import mekanism.common.PacketHandler;
import mekanism.common.Upgrade;
import mekanism.common.tile.component.TileComponentUpgrade;
import mekanism.common.tile.prefab.TileEntityContainerBlock;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.multiplayer.PlayerControllerMP;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Slice;

import javax.annotation.Nullable;

/** Clicking a machine with upgrades in hand is Bulk's, through BulkUpgradeClick. */
@Mixin(value = mekanism.common.item.ItemUpgrade.class, remap = false)
class BulkUpgrade {

    /** Allows all upgrades to stack up to 64. */
    @ModifyArg(method = "<init>", at = @At(value = "INVOKE", target = "Lmekanism/common/item/ItemUpgrade;setMaxStackSize(I)Lnet/minecraft/item/Item;", remap = true))
    private int injected(int maxStackSize) {
        return 64;
    }

}

@Mixin(PlayerControllerMP.class)
class BulkUpgradeClick {

    @Shadow @Final private Minecraft mc;

    /** Sneak-left-clicking a machine with upgrades in hand or bare-handed removes them instead of hitting it. */
    @WrapMethod(method = "clickBlock")
    private boolean removeByClick(BlockPos loc, EnumFacing face, Operation<Boolean> original) {
        return Bulk.click(mc.player, loc, mc.player.getHeldItemMainhand(), false, true) || original.call(loc, face);
    }

    /** Holding the click on, which hits on, or breaks in creative mode, every few ticks. */
    @WrapMethod(method = "onPlayerDamageBlock")
    private boolean keepRemovingByClick(BlockPos posBlock, EnumFacing directionFacing, Operation<Boolean> original) {
        return Bulk.click(mc.player, posBlock, mc.player.getHeldItemMainhand(), false, false) || original.call(posBlock, directionFacing);
    }

    /** Sneak-right-clicking a machine with upgrades in hand installs them instead of using it. */
    @WrapMethod(method = "processRightClickBlock")
    private EnumActionResult installByClick(EntityPlayerSP player, WorldClient worldIn, BlockPos pos, EnumFacing direction, Vec3d vec, EnumHand hand, Operation<EnumActionResult> original) {
        return Bulk.click(player, pos, player.getHeldItem(hand), true, Bulk.pressing) ? EnumActionResult.SUCCESS : original.call(player, worldIn, pos, direction, vec, hand);
    }

}

@Mixin(Minecraft.class)
class BulkUpgradeClickPress {

    /** Marks a right click as a new press, which the first call takes; the second repeats it while the button is held on. */
    @WrapOperation(method = "processKeyBinds", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;rightClickMouse()V", ordinal = 0))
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

    @ModifyArg(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/item/ItemStack;shrink(I)V", remap = true))
    private int installAllUpgradesInSlot(int quantity, @Local Upgrade type) {
        int amount = Math.min(tileEntity.inventory.get(upgradeSlot).getCount(), quantity + type.getMax() - getUpgrades(type));
        while (quantity++ < amount) addUpgrade(type);
        return amount;
    }

}

@Mixin(value = GuiUpgradeManagement.class, remap = false)
class BulkRemoveGui {

    @Shadow @Nullable private Upgrade selectedType;

    @ModifyArg(method = "drawGuiContainerForegroundLayer", at = @At(value = "INVOKE", target = "Lmekanism/client/gui/GuiUpgradeManagement;renderText(Ljava/lang/String;IIFZ)V", ordinal = 2, remap = false), index = 0, remap = true)
    private String unlimit(String text) {
        return selectedType != null && selectedType.getMax() == Integer.MAX_VALUE ? text.split("/")[0] : text;
    }

    /** The remove button removes all with Shift, one without. */
    @WrapOperation(method = "actionPerformed", at = @At(value = "INVOKE", target = "Lmekanism/common/PacketHandler;sendToServer(Lnet/minecraftforge/fml/common/network/simpleimpl/IMessage;)V", remap = false), slice = @Slice(from = @At(value = "NEW", target = "Lmekanism/common/network/PacketRemoveUpgrade$RemoveUpgradeMessage;", remap = false)), remap = true)
    private void removeByCount(PacketHandler instance, IMessage message, Operation<Void> original, @Local TileEntity tile) {
        Bulk.send(tile.getPos(), selectedType, GuiScreen.isShiftKeyDown() ? -Integer.MAX_VALUE : -1);
    }

}
