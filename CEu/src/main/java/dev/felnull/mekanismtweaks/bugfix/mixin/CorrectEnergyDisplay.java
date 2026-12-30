package dev.felnull.mekanismtweaks.bugfix.mixin;

import com.jerry.mekextras.common.tile.factory.TileEntityExtraFactory;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.felnull.mekanismtweaks.RequiresMod;
import dev.felnull.mekanismtweaks.bugfix.IDrawnEnergy;
import mekanism.common.recipe.cache.CachedRecipe;
import mekanism.common.recipe.cache.FactoryRecipeCacheLookupMonitor;
import mekanism.common.recipe.cache.NucleosynthesizerRecipeCacheLookupMonitor;
import mekanism.common.recipe.cache.RecipeCacheLookupMonitor;
import mekanism.common.tile.factory.TileEntityFactory;
import mekanism.common.util.UnitDisplayUtils;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/**
 * Mekanism cuts the decimals it shows, 2 for energy: 2.048 MRF shows as 2.04, a little short of 800 GRF as 799.99, and 200 n with a floating-point error under it as 199.99 n.
 */
@Mixin(value = UnitDisplayUtils.class, remap = false)
abstract class RoundEnergyDisplay {

    @Expression("? * ?")
    @ModifyExpressionValue(method = "roundDecimals(DI)D", at = @At("MIXINEXTRAS:EXPRESSION"))
    private static double roundToNearest(double scaled) {
        return Math.rint(scaled);
    }

    @ModifyConstant(method = "getDisplayShort(DLmekanism/common/util/UnitDisplayUtils$ElectricUnit;)Ljava/lang/String;", constant = @Constant(intValue = 2))
    private static int showThreeDecimals(int decimalPlaces) {
        return 3;
    }

}

/** Mekanism CEu shows the energy a machine used as the difference of its stored energy, which a large store loses in rounding: the energy its recipes draw instead. */
@Mixin(value = CachedRecipe.class, remap = false)
abstract class DrawnEnergyUsage implements IDrawnEnergy {

    @Unique private double nin$drawn;

    @ModifyArg(method = "useEnergy", at = @At(value = "INVOKE", target = "Ljava/util/function/Consumer;accept(Ljava/lang/Object;)V"))
    private Object countDrawnEnergy(Object t) {
        nin$drawn += (Double) t;
        return t;
    }

    @Override
    public double nin$takeDrawn() {
        double drawn = nin$drawn;
        nin$drawn = 0;
        return drawn;
    }

}

@Mixin(value = RecipeCacheLookupMonitor.class, remap = false)
abstract class DrawnEnergyUsageMonitor implements IDrawnEnergy {

    @Shadow protected CachedRecipe<?> cachedRecipe;

    @Override
    public double nin$takeDrawn() {
        return cachedRecipe == null ? 0 : ((IDrawnEnergy) cachedRecipe).nin$takeDrawn();
    }

    @ModifyExpressionValue(method = "updateAndProcess(Lmekanism/api/energy/IEnergyContainer;)D", at = @At(value = "INVOKE", target = "Ljava/lang/Math;max(DD)D"))
    private double drawnEnergy(double used) {
        return nin$takeDrawn();
    }

}

/** As DrawnEnergyUsageMonitor, for the Antiprotonic Nucleosynthesizer, which processes its recipe again for its stored energy. */
@Mixin(value = NucleosynthesizerRecipeCacheLookupMonitor.class, remap = false)
abstract class DrawnEnergyUsageNucleosynthesizer {

    @ModifyExpressionValue(method = "updateAndProcess(Lmekanism/api/energy/IEnergyContainer;)D", at = @At(value = "INVOKE", target = "Ljava/lang/Math;max(DD)D"))
    private double drawnEnergy(double used) {
        return ((IDrawnEnergy) this).nin$takeDrawn();
    }

}

/** As DrawnEnergyUsage, for the Factory, of its processes. */
@Mixin(value = TileEntityFactory.class, remap = false)
abstract class DrawnEnergyUsageFactory {

    @Unique private double nin$drawn; // This tick's.

    @WrapOperation(method = "processFactoryRecipe", at = @At(value = "INVOKE", target = "Lmekanism/common/recipe/cache/FactoryRecipeCacheLookupMonitor;updateAndProcess()Z"))
    private boolean countDrawnEnergy(FactoryRecipeCacheLookupMonitor<?> instance, Operation<Boolean> original) {
        boolean processed = original.call(instance);
        nin$drawn += ((IDrawnEnergy) instance).nin$takeDrawn();
        return processed;
    }

    @Expression("? - ?")
    @ModifyExpressionValue(method = "updateActiveStateAndLastUsage", at = @At("MIXINEXTRAS:EXPRESSION"))
    private double drawnEnergy(double lastUsage) {
        double drawn = nin$drawn;
        nin$drawn = 0;
        return drawn;
    }

}

@RequiresMod("mekanism_extras")
@Mixin(value = TileEntityExtraFactory.class, remap = false)
abstract class DrawnEnergyUsageExtraFactory {

    @Unique private double nin$drawn; // This tick's.

    @WrapOperation(method = "processFactoryRecipe", at = @At(value = "INVOKE", target = "Lmekanism/common/recipe/cache/FactoryRecipeCacheLookupMonitor;updateAndProcess()Z"))
    private boolean countDrawnEnergy(FactoryRecipeCacheLookupMonitor<?> instance, Operation<Boolean> original) {
        boolean processed = original.call(instance);
        nin$drawn += ((IDrawnEnergy) instance).nin$takeDrawn();
        return processed;
    }

    @Expression("? - ?")
    @ModifyExpressionValue(method = "updateActiveStateAndLastUsage", at = @At("MIXINEXTRAS:EXPRESSION"))
    private double drawnEnergy(double lastUsage) {
        double drawn = nin$drawn;
        nin$drawn = 0;
        return drawn;
    }

}
