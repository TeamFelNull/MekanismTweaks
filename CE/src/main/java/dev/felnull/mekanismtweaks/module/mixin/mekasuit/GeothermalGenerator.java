package dev.felnull.mekanismtweaks.module.mixin.mekasuit;

import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.RequiresMod;
import dev.felnull.mekanismtweaks.module.ModuleEffect;
import mekanism.generators.common.integration.GeneratorsMekaSuitIntegration;
import net.minecraft.entity.player.EntityPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Generates from the hottest there is: any hot fluid, not only lava, fire, and the Nether as Heat Generator does. */
@RequiresMod("mekanismmekasuit")
@Mixin(value = GeneratorsMekaSuitIntegration.class, remap = false)
class GeothermalGenerator {

    @ModifyVariable(method = "tickGeothermal", at = @At("STORE"), ordinal = 0)
    private static double heatAround(double degreesAboveAmbient, @Local(argsOnly = true) EntityPlayer player) {
        return Math.max(degreesAboveAmbient, ModuleEffect.degreesAround(player));
    }

}
