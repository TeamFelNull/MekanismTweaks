package dev.felnull.mekanismtweaks.upgrade.mixin;

import dev.felnull.mekanismtweaks.MekanismTweaks;
import mekanism.common.tile.component.TileComponentUpgrade;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/** Mekanism 7 has no Upgrade enum; the most upgrades a machine installs are the 8s in this component's tick. */
@Mixin(value = TileComponentUpgrade.class, remap = false)
public class ComponentUpgrade {

    @ModifyConstant(method = "tick", constant = @Constant(intValue = 8, ordinal = 0))
    private int maxEnergy(int max) {
        return MekanismTweaks.maxEnergy;
    }

    @ModifyConstant(method = "tick", constant = @Constant(intValue = 8, ordinal = 1))
    private int maxSpeed(int max) {
        return MekanismTweaks.maxSpeed;
    }

}
