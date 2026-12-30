package dev.felnull.mekanismtweaks.bugfix.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import mekanism.client.sound.SoundHandler;
import net.minecraft.client.audio.ITickableSound;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = SoundHandler.class, remap = false)
public class SoundEquipment {

    /** Also restarts the sound of a Jetpack, Gas Mask or Flamethrower that the sound system dropped while Mekanism takes it to be playing, as when the sounds of many machines take its channel. */
    @ModifyReturnValue(method = "canRestartSound", at = @At("RETURN"))
    private static boolean restartDropped(boolean original, ITickableSound sound) {
        return original || !SoundHandler.getSoundMap().containsKey(sound);
    }

}
