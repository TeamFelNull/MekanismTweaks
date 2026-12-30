package dev.felnull.mekanismtweaks.misc.mixin.multiblock;

import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.RequiresMod;
import mekanism.nuclear.common.content.fission.FissionReactorValidator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@RequiresMod("mekanismnuclear")
@Mixin(value = FissionReactorValidator.class, remap = false)
class UnlimitedFissionReactor {

    @ModifyConstant(method = {"validDimension", "discoverBounds"}, constant = {@Constant(intValue = FissionReactorValidator.MAX_SIZE), @Constant(intValue = 5832)})
    private static int unlimit(int most) {
        return MekanismTweaks.unlimitFissionReactor ? Integer.MAX_VALUE : most;
    }

}
