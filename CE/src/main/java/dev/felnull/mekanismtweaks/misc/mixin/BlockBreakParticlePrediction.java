package dev.felnull.mekanismtweaks.misc.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.misc.MiningTool;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerControllerMP;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(PlayerControllerMP.class)
abstract class BlockBreakParticlePrediction {

    @WrapWithCondition(method = "onPlayerDestroyBlock", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;playEvent(ILnet/minecraft/util/math/BlockPos;I)V"))
    private boolean predictBreak(World world, int event, BlockPos pos, int data) {
        return event != 2001 || !MekanismTweaks.enableGabaAna || MekanismTweaks.gabaAnaParticleLimit > 0
                || !(Minecraft.getMinecraft().player.getHeldItemMainhand().getItem() instanceof MiningTool);
    }

}
