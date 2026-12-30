package dev.felnull.mekanismtweaks.misc.mixin;

import com.jerry.mekextras.common.content.matrix.ExtraMatrixUpdateProtocol;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.RequiresMod;
import dev.felnull.mekanismtweaks.misc.UnlimitedSize;
import mekanism.common.content.boiler.BoilerUpdateProtocol;
import mekanism.common.content.matrix.MatrixUpdateProtocol;
import mekanism.common.content.tank.TankUpdateProtocol;
import mekanism.generators.common.content.fission.FissionReactorUpdateProtocol;
import mekanism.generators.common.content.turbine.TurbineUpdateProtocol;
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

@RequiresMod("mekanism_extras")
@Mixin(value = ExtraMatrixUpdateProtocol.class, remap = false)
class UnlimitedReinforcedInductionMatrix implements UnlimitedSize {

    @Override
    public boolean nin$isUnlimited() {
        return MekanismTweaks.unlimitInductionMatrix;
    }

}

@Mixin(value = BoilerUpdateProtocol.class, remap = false)
class UnlimitedThermoelectricBoiler implements UnlimitedSize {

    @Override
    public boolean nin$isUnlimited() {
        return MekanismTweaks.unlimitThermoelectricBoiler;
    }

}

@RequiresMod("mekanismgenerators")
@Mixin(value = TurbineUpdateProtocol.class, remap = false)
class UnlimitedIndustrialTurbine implements UnlimitedSize {

    @Override
    public boolean nin$isUnlimited() {
        return MekanismTweaks.unlimitIndustrialTurbine;
    }

}

@RequiresMod("mekanismgenerators")
@Mixin(value = FissionReactorUpdateProtocol.class, remap = false)
class UnlimitedFissionReactor implements UnlimitedSize {

    @Override
    public boolean nin$isUnlimited() {
        return MekanismTweaks.unlimitFissionReactor;
    }

}
