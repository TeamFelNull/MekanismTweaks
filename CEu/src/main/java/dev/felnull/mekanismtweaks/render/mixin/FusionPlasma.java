package dev.felnull.mekanismtweaks.render.mixin;

import com.jerry.mekextras.client.render.tileentity.RenderExtraNaquadahReactor;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.RequiresMod;
import dev.felnull.mekanismtweaks.render.FusionPlasmaEffect;
import mekanism.generators.client.render.RenderReactor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@RequiresMod("mekanismgenerators")
@Mixin(value = RenderReactor.class, remap = false)
public class FusionPlasma {

    /** CEu sizes each part by scaledTemp alone, to which this adds the pulsing at Mekanism 1.7.10's speeds of the parts. */
    @ModifyArg(method = "render", at = @At(value = "INVOKE", target = "Ljava/lang/Math;toRadians(D)D", ordinal = 0))
    private double plasmaPulseAqua(double angdeg, @Local(ordinal = 2) float ticks, @Local long scaledTemp) {
        return angdeg + 3.14 * FusionPlasmaEffect.pulse(ticks, scaledTemp);
    }

    @ModifyArg(method = "render", at = @At(value = "INVOKE", target = "Ljava/lang/Math;toRadians(D)D", ordinal = 1))
    private double plasmaPulseRed(double angdeg, @Local(ordinal = 2) float ticks, @Local long scaledTemp) {
        return angdeg + 3 * FusionPlasmaEffect.pulse(ticks, scaledTemp);
    }

    @ModifyArg(method = "render", at = @At(value = "INVOKE", target = "Ljava/lang/Math;toRadians(D)D", ordinal = 2))
    private double plasmaPulseOrange(double angdeg, @Local(ordinal = 2) float ticks, @Local long scaledTemp) {
        return angdeg + 4 * FusionPlasmaEffect.pulse(ticks, scaledTemp);
    }

    /** CEu turns by ticks alone. */
    @ModifyArg(method = "render", at = @At(value = "INVOKE", target = "Lmekanism/generators/client/render/RenderReactor;renderPart(Lmekanism/api/EnumColor;DFIIII)V"), index = 2)
    private float plasmaTurn(float ticks, @Local long scaledTemp) {
        return FusionPlasmaEffect.turn(ticks, scaledTemp);
    }

    @ModifyVariable(method = "render", at = @At("STORE"), ordinal = 3) // Each part's pulsing size, after x, y and z.
    private double plasmaSize(double scale) {
        return scale * MekanismTweaks.plasmaSize;
    }

}

/** Mekanism Extras' reactor draws the same parts in other colors, in floats, which the angles are kept small for. */
@RequiresMod("mekanism_extras")
@Mixin(value = RenderExtraNaquadahReactor.class, remap = false)
class NaquadahPlasma {

    @ModifyArg(method = "render", at = @At(value = "INVOKE", target = "Lcom/jerry/mekextras/client/render/tileentity/RenderExtraNaquadahReactor;sinDegrees(F)F", ordinal = 0))
    private float plasmaPulseGreen(float degrees, @Local(ordinal = 2) float ticks, @Local long scaledTemperature) {
        return (float) ((degrees + 3.14 * FusionPlasmaEffect.pulse(ticks, scaledTemperature)) % 360);
    }

    @ModifyArg(method = "render", at = @At(value = "INVOKE", target = "Lcom/jerry/mekextras/client/render/tileentity/RenderExtraNaquadahReactor;sinDegrees(F)F", ordinal = 1))
    private float plasmaPulseYellow(float degrees, @Local(ordinal = 2) float ticks, @Local long scaledTemperature) {
        return (float) ((degrees + 3 * FusionPlasmaEffect.pulse(ticks, scaledTemperature)) % 360);
    }

    @ModifyArg(method = "render", at = @At(value = "INVOKE", target = "Lcom/jerry/mekextras/client/render/tileentity/RenderExtraNaquadahReactor;sinDegrees(F)F", ordinal = 2))
    private float plasmaPulseWhite(float degrees, @Local(ordinal = 2) float ticks, @Local long scaledTemperature) {
        return (float) ((degrees + 4 * FusionPlasmaEffect.pulse(ticks, scaledTemperature)) % 360);
    }

    @ModifyArg(method = "render", at = @At(value = "INVOKE", target = "Lcom/jerry/mekextras/client/render/tileentity/RenderExtraNaquadahReactor;renderPart(Lmekanism/api/EnumColor;FFIIII)V"), index = 2)
    private float plasmaTurn(float ticks, @Local long scaledTemperature) {
        return FusionPlasmaEffect.turn(ticks, scaledTemperature);
    }

    @ModifyArg(method = "render", at = @At(value = "INVOKE", target = "Lcom/jerry/mekextras/client/render/tileentity/RenderExtraNaquadahReactor;renderPart(Lmekanism/api/EnumColor;FFIIII)V"), index = 1)
    private float plasmaSize(float scale) {
        return scale * MekanismTweaks.plasmaSize;
    }

}
