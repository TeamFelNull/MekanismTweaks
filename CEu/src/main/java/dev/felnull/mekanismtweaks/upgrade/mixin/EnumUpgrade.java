package dev.felnull.mekanismtweaks.upgrade.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.upgrade.UpgradeEffect;
import mekanism.common.Upgrade;
import mekanism.common.base.IUpgradeTile;
import mekanism.qioprocessing.common.QIOProcessingUpgrades;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(value = Upgrade.class, remap = false)
public abstract class EnumUpgrade {

    /** Wrap MaxStackSize and MaxUpgradesInstalled, over CEu's settings of them. */
    @ModifyReturnValue(method = "getMaxInstalled", at = @At("RETURN"))
    public int getMax(int original) {
        Upgrade upgrade = (Upgrade) (Object) this;
        return upgrade == Upgrade.SPEED ? MekanismTweaks.maxSpeed :
               upgrade == Upgrade.ENERGY ? MekanismTweaks.maxEnergy :
               upgrade == Upgrade.GAS ? MekanismTweaks.maxGas :
               upgrade == Upgrade.MUFFLING ? MekanismTweaks.maxMuffling :
               upgrade == QIOProcessingUpgrades.QIO_STACKING ? Integer.MAX_VALUE : // Doubling a batch each, bounded by the items.
               original;
    }

    @ModifyReturnValue(method = "getMaxItemStackSize", at = @At("RETURN"))
    private int stackSize(int original) {
        return getMax(original);
    }

    /** Display effect cleanly, exponentially. As to saving-effect Upgrade, display saving-effect value. */
    @ModifyArg(method = "getMultScaledInfo", at = @At(value = "INVOKE", target = "Ljava/util/List;add(Ljava/lang/Object;)Z"))
    public Object fixEffectInfo(Object e, @Local(argsOnly = true) IUpgradeTile tile) {
        Upgrade upgrade = (Upgrade) (Object) this;
        if (upgrade == Upgrade.MUFFLING) return UpgradeEffect.percentage((String) e, UpgradeEffect.fraction(tile, upgrade));
        double effect = UpgradeEffect.effect(
                upgrade == Upgrade.ENERGY || upgrade == Upgrade.GAS ? UpgradeEffect.decayedFraction(tile, upgrade) :
                UpgradeEffect.fraction(tile, upgrade));
        return ((String) e).replaceFirst("(?<=: ).*(?=x)", UpgradeEffect.exponential(effect));
    }

    /** Display the operations per tick of exponentially scaling machines likewise. */
    @ModifyArg(method = "getExpScaledInfo", at = @At(value = "INVOKE", target = "Ljava/util/List;add(Ljava/lang/Object;)Z"))
    public Object fixExpScaledEffectInfo(Object e, @Local(argsOnly = true) IUpgradeTile tile) {
        Upgrade upgrade = (Upgrade) (Object) this;
        if (upgrade == Upgrade.MUFFLING) return UpgradeEffect.percentage((String) e, UpgradeEffect.fraction(tile, upgrade));
        double effect = Math.pow(2, tile.getComponent().getUpgrades(upgrade));
        return ((String) e).replaceFirst("(?<=: ).*(?=x)", UpgradeEffect.exponential(effect));
    }

}
