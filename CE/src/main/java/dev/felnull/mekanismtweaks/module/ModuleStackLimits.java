package dev.felnull.mekanismtweaks.module;

import dev.felnull.mekanismtweaks.MekanismTweaks;

public final class ModuleStackLimits {

    public static int maximum(String module, int original) {
        switch (module) {
            case "excavation_escalation_unit": return MekanismTweaks.maxMiningSpeed;
            case "blasting_unit": return MekanismTweaks.maxBlasting;
            case "vein_mining_unit": return MekanismTweaks.maxVein;
            case "vision_enhancement_unit": return MekanismTweaks.maxVision;
            case "hydrostatic_repulsor_unit": return MekanismTweaks.maxSwim;
            case "magnetic_attraction_unit": return MekanismTweaks.maxMagnet;
            case "energy_unit": return MekanismTweaks.maxEnergyUnit;
            case "attack_amplification_unit": return MekanismTweaks.maxAttack;
            case "farming_unit": return MekanismTweaks.maxFarming;
            case "electrolytic_breathing_unit": return MekanismTweaks.maxElectrolytic;
            case "solar_recharging_unit": return MekanismTweaks.maxSolar;
            case "jetpack_unit": return MekanismTweaks.maxJetpack;
            case "locomotive_boosting_unit": return MekanismTweaks.maxSprint;
            case "motorized_servo_unit": return MekanismTweaks.maxSneaking;
            case "geothermal_generator_unit": return MekanismTweaks.maxGeothermal;
            case "hydraulic_propulsion_unit": return MekanismTweaks.maxJump;
            case "fortune_unit": return MekanismTweaks.maxFortune;
            case "frost_walker_unit": return MekanismTweaks.maxFrostWalker;
            case "soul_surfer_unit": return MekanismTweaks.maxSoulSurfer;
            default: return original;
        }
    }

}
