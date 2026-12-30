package dev.felnull.mekanismtweaks.bugfix.mixin;

import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.misc.PickBlockMessage;
import net.minecraft.client.Minecraft;
import net.minecraft.util.MovingObjectPosition;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public class PickBlockContents {

    /** Has the server put a Mekanism block picked in creative mode in the hand with its contents, as its upgrades and inventory, which the client makes the item without; after the client sends its item, which it does after Forge's onPickBlock here. */
    @Inject(method = "middleClickMouse", at = @At("TAIL"))
    private void pickWithContents(CallbackInfo ci) {
        Minecraft mc = (Minecraft) (Object) this;
        MovingObjectPosition target = mc.objectMouseOver;
        if (target != null && mc.thePlayer.capabilities.isCreativeMode && target.typeOfHit == MovingObjectPosition.MovingObjectType.BLOCK && PickBlockMessage.isMekanism(mc.theWorld.getBlock(target.blockX, target.blockY, target.blockZ))) MekanismTweaks.network.sendToServer(new PickBlockMessage(target.blockX, target.blockY, target.blockZ, mc.thePlayer.inventory.currentItem));
    }

}
