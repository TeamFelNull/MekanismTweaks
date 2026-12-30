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
            case "automatic_attack_unit": return MekanismTweaks.maxKillAura;
            case "ore_visual_enhancement_unit": return MekanismTweaks.maxXray;
            case "impact_wave_unit": return MekanismTweaks.maxImpactWave;
            case "fishing_speed_unit": return MekanismTweaks.maxLure;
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
            case "looting_amplification_unit": return MekanismTweaks.maxLooting;
            case "knockback_control_unit": return MekanismTweaks.maxKnockback;
            case "frost_walker_unit": return MekanismTweaks.maxFrostWalker;
            case "fishing_collecting_unit": return MekanismTweaks.maxLuck;
            case "execution_unit": return MekanismTweaks.maxExecution;
            case "counterattack_unit": return MekanismTweaks.maxCounterattack;
            case "energy_shield_unit": return MekanismTweaks.maxEnergyShield;
            case "emergency_rescue_unit": return MekanismTweaks.maxEmergencyRescue;
            case "high_speed_cooling_unit": return MekanismTweaks.maxCooling;
            case "chaos_vortex_stabilization_unit": return MekanismTweaks.maxChaosVortex;
            case "power_enhancement_unit": return MekanismTweaks.maxPower;
            case "hp_boots_unit": return MekanismTweaks.maxHP;
            case "fishing_multiple_unit": return MekanismTweaks.maxMultipleCatching;
            default: return original;
        }
    }

}
