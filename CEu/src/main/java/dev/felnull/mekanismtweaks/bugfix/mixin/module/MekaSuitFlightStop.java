package dev.felnull.mekanismtweaks.bugfix.mixin.module;

import dev.felnull.mekanismtweaks.RequiresMod;
import mekanism.api.gear.IModule;
import moremekasuitmodules.common.content.gear.mekanism.mekasuit.gmut.ModuleGravitationalModulatingAdditionalUnit;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@RequiresMod("moremekasuitmodules")
@Mixin(value = ModuleGravitationalModulatingAdditionalUnit.class, remap = false)
class MekaSuitFlightStop {

    @SideOnly(Side.CLIENT)
    @Inject(method = "tickClient", at = @At(value = "FIELD", target = "Lnet/minecraft/entity/player/EntityPlayer;motionY:D",
            opcode = Opcodes.PUTFIELD, shift = At.Shift.AFTER, remap = true))
    private void stopOnReleasedInput(IModule<?> module, EntityPlayer player, CallbackInfo ci) {
        player.motionX = 0;
        player.motionZ = 0;
        if (player instanceof EntityPlayerSP) {
            EntityPlayerSP local = (EntityPlayerSP) player;
            if (!local.movementInput.jump && !local.movementInput.sneak) local.motionY = 0;
        }
    }

}
