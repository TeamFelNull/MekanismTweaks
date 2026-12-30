package dev.felnull.mekanismtweaks.misc.mixin;

import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.misc.UnlimitedSize;
import mekanism.common.tank.TankUpdateProtocol;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = TankUpdateProtocol.class, remap = false)
public class UnlimitedBox implements UnlimitedSize {

    @Override
    public boolean nin$isUnlimited() {
        return MekanismTweaks.unlimitDynamicTank;
    }

}
