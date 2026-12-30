package dev.felnull.mekanismtweaks.module.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.RequiresMod;
import dev.felnull.mekanismtweaks.misc.MekaGearLevels;
import dev.felnull.mekanismtweaks.module.ModuleStackLimits;
import mekanism.mekasuit.api.gear.ModuleType;
import net.minecraft.util.ResourceLocation;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.Arrays;

@RequiresMod("mekanismmekasuit")
@Mixin(value = ModuleType.Builder.class, remap = false)
class ModuleLimits {

    @Shadow @Final private ResourceLocation id;

    @ModifyVariable(method = "maxInstallCount", at = @At("HEAD"), argsOnly = true)
    private int extendTieredModules(int maxInstallCount) {
        switch (id.toString()) {
            case "mekanismmekasuit:excavation_escalation_unit":
            case "mekanismmekasuit:attack_amplification_unit":
            case "mekanismmekasuit:blasting_unit":
            case "mekanismmekasuit:vein_mining_unit":
            case "mekanismmekasuit:farming_unit":
            case "mekanismmekasuit:electrolytic_breathing_unit":
            case "mekanismmekasuit:vision_enhancement_unit":
            case "mekanismmekasuit:jetpack_unit":
            case "mekanismmekasuit:locomotive_boosting_unit":
            case "mekanismmekasuit:hydraulic_propulsion_unit":
            case "mekanismmekasuit:magnetic_attraction_unit":
            case "mekanismmekasuit:hydrostatic_repulsor_unit":
                return Math.max(8, maxInstallCount);
            default:
                return maxInstallCount;
        }
    }

    @ModifyVariable(method = "modes", at = @At("HEAD"), argsOnly = true)
    private String[] appendModes(String[] modes) {
        switch (id.toString()) {
            case "mekanismmekasuit:excavation_escalation_unit":
                return nin$append(modes, "ultimate", "overclocked", "supreme", "lunatic");
            case "mekanismmekasuit:blasting_unit":
                return nin$append(modes, "insane", "ludicrous", "zpm", "ultimate");
            case "mekanismmekasuit:vein_mining_unit":
                return MekaGearLevels.withStages(9, MekanismTweaks.maxVein, nin$append(modes, "insane", "ludicrous", "zpm", "ultimate"));
            case "mekanismmekasuit:attack_amplification_unit":
                return MekaGearLevels.withStages(5, MekanismTweaks.maxAttack, modes);
            case "mekanismmekasuit:farming_unit":
                return MekaGearLevels.withStages(5, MekanismTweaks.maxFarming, modes);
            case "mekanismmekasuit:locomotive_boosting_unit":
                return MekaGearLevels.withStages(5, MekanismTweaks.maxSprint, modes);
            default:
                return modes;
        }
    }

    @ModifyVariable(method = "enumConfig", at = @At("HEAD"), argsOnly = true)
    private String[] appendSettings(String[] values, @Local(argsOnly = true, ordinal = 0) String key) {
        switch (key) {
            case "jetpack_mult":
            case "jetpack_mult.hover":
                return id.toString().equals("mekanismmekasuit:jetpack_unit") ? MekaGearLevels.withStages(5, MekanismTweaks.maxJetpack, values) : values;
            case "jump_boost":
            case "step_assist":
                return id.toString().equals("mekanismmekasuit:hydraulic_propulsion_unit") ? MekaGearLevels.withStages(5, MekanismTweaks.maxJump, values) : values;
            case "range":
                return id.toString().equals("mekanismmekasuit:magnetic_attraction_unit") ? MekaGearLevels.withStages(5, MekanismTweaks.maxMagnet, values) : values;
            default:
                return values;
        }
    }

    @Unique
    private static String[] nin$append(String[] original, String... added) {
        String[] expanded = Arrays.copyOf(original, original.length + added.length);
        System.arraycopy(added, 0, expanded, original.length, added.length);
        return expanded;
    }

}

@RequiresMod("mekanismmekasuit")
@Mixin(value = ModuleType.class, remap = false)
class ModuleTypeStackLimit {

    @ModifyReturnValue(method = "getMaxInstallCount", at = @At("RETURN"))
    private int configuredMaximum(int original) {
        String id = ((ModuleType) (Object) this).getId().toString();
        return id.startsWith("mekanismmekasuit:") || id.startsWith("mekanismgenerators:") ? ModuleStackLimits.maximum(id.substring(id.indexOf(':') + 1), original) : original;
    }

}
