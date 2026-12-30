package dev.felnull.mekanismtweaks.misc.mixin;

import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.misc.UnlimitedSize;
import mekanism.common.content.matrix.MatrixUpdateProtocol;
import mekanism.common.content.tank.TankUpdateProtocol;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = TankUpdateProtocol.class, remap = false)
class UnlimitedDynamicTank implements UnlimitedSize {

    @Override
    public boolean nin$isUnlimited() {
        return MekanismTweaks.unlimitDynamicTank;
    }

}

@Mixin(value = MatrixUpdateProtocol.class, remap = false)
class UnlimitedInductionMatrix implements UnlimitedSize {

    @Override
    public boolean nin$isUnlimited() {
        return MekanismTweaks.unlimitInductionMatrix;
    }

}
