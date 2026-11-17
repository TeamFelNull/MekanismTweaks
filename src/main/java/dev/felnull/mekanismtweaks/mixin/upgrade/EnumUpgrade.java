package dev.felnull.mekanismtweaks.mixin.upgrade;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.UpgradeEffect;
import mekanism.common.Upgrade;
import mekanism.common.base.IUpgradeTile;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(value = Upgrade.class, remap = false)
public abstract class EnumUpgrade {

    /**
     * Wrap MaxStackSize and MaxUpgradesInstalled.
     */
    @ModifyReturnValue(method = "getMax", at = @At("RETURN"))
    public int getMax(int original) {
        Upgrade upgrade = (Upgrade) (Object) this;
        return upgrade == Upgrade.SPEED ? MekanismTweaks.maxSpeed :
               upgrade == Upgrade.ENERGY ? MekanismTweaks.maxEnergy :
               upgrade == Upgrade.GAS ? MekanismTweaks.maxGas :
               upgrade == Upgrade.MUFFLING ? MekanismTweaks.maxMuffling:
               original;
    }

    /**
     * Display effect cleanly, exponentially. As to saving-effect Upgrade, display saving-effect value.
     */
    @ModifyArg(method = "getMultScaledInfo", at = @At(value = "INVOKE", target = "Ljava/util/List;add(Ljava/lang/Object;)Z"))
    public Object fixEffectInfo(Object value, @Local(argsOnly = true) IUpgradeTile tile) {
        Upgrade upgrade = (Upgrade) (Object) this;
        double effect = UpgradeEffect.effect(
                upgrade == Upgrade.ENERGY || upgrade == Upgrade.GAS ? UpgradeEffect.decayedFraction(tile, upgrade) :
                UpgradeEffect.fraction(tile, upgrade));
        return ((String) value).replaceFirst("(?<=: ).*(?=x)", UpgradeEffect.exponential(effect));
    }

}
