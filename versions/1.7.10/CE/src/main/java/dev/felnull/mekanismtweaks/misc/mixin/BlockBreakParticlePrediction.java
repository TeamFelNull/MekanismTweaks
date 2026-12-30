package dev.felnull.mekanismtweaks.misc.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.misc.MiningTool;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerControllerMP;
import net.minecraft.client.multiplayer.WorldClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(PlayerControllerMP.class)
abstract class BlockBreakParticlePrediction {

    @WrapWithCondition(method = "onPlayerDestroyBlock", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/WorldClient;playAuxSFX(IIIII)V"))
    private boolean predictBreak(WorldClient world, int event, int x, int y, int z, int data) {
        return event != 2001 || !MekanismTweaks.enableGabaAna || MekanismTweaks.gabaAnaParticleLimit > 0
                || Minecraft.getMinecraft().thePlayer.getCurrentEquippedItem() == null
                || !(Minecraft.getMinecraft().thePlayer.getCurrentEquippedItem().getItem() instanceof MiningTool);
    }

}
