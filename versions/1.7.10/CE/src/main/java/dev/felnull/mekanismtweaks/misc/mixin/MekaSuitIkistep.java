package dev.felnull.mekanismtweaks.misc.mixin;

import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.RequiresMod;
import mekanism.mekasuit.common.content.gear.MekaSuitMobilityHandler;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@RequiresMod("mekanismmekasuit")
@Mixin(value = MekaSuitMobilityHandler.class, remap = false)
class MekaSuitIkistep {

    @Shadow
    private void releaseStepAssist(EntityPlayer player) {
        throw new AssertionError();
    }

    @Inject(method = "tickStepAssist", at = @At("HEAD"), cancellable = true)
    private void useIkistep(EntityPlayer player, ItemStack boots, CallbackInfo ci) {
        if (!MekanismTweaks.enableIkistep) return;
        releaseStepAssist(player);
        ci.cancel();
    }

}
