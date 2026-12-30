package dev.felnull.mekanismtweaks.bugfix.mixin;

import mekanism.common.config.BaseConfig;
import mekanism.common.config.GeneratorsConfig;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.Mixin;

/** Heat Generator's defaults of Mekanism v10 for 1.21, as those for 26.4 it was given go with that version's own heat and leave next to nothing here. */
@Mixin(value = GeneratorsConfig.class, remap = false)
class HeatGeneratorDefaults {

    @ModifyArg(method = "<init>", at = @At(value = "INVOKE", target = "Lmekanism/common/config/options/DoubleOption;<init>(Lmekanism/common/config/BaseConfig;Ljava/lang/String;DLjava/lang/String;DD)V"), index = 2)
    private double heat(BaseConfig owner, String key, double defaultValue, String comment, double min, double max) {
        switch (key) {
            case "HeatGeneration": return 200;
            case "HeatGenerationLava": return 30;
            case "HeatGenerationNether": return 100;
            default: return defaultValue;
        }
    }

    @ModifyArg(method = "<init>", at = @At(value = "INVOKE", target = "Lmekanism/common/config/options/DoubleOption;<init>(Lmekanism/common/config/BaseConfig;Ljava/lang/String;DLjava/lang/String;)V"), index = 2)
    private double storage(BaseConfig owner, String key, double defaultValue, String comment) {
        return key.equals("HeatGeneratorStorage") ? 160000 : defaultValue;
    }

    @ModifyArg(method = "<init>", at = @At(value = "INVOKE", target = "Lmekanism/common/config/options/IntOption;<init>(Lmekanism/common/config/BaseConfig;Ljava/lang/String;ILjava/lang/String;II)V"), index = 2)
    private int lava(BaseConfig owner, String key, int defaultValue, String comment, int min, int max) {
        switch (key) {
            case "HeatGeneratorTankCapacity": return 24000;
            case "HeatGenerationFluidRate": return 10;
            default: return defaultValue;
        }
    }

}
