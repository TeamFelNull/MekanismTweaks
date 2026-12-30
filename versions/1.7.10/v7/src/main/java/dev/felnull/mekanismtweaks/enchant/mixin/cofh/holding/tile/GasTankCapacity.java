package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding.tile;

import mekanism.api.gas.GasTank;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The capacity of a Gas Tank's tank, which Mekanism 7 has no setter for (GasTankTile). */
@Mixin(value = GasTank.class, remap = false)
public interface GasTankCapacity {

    @Accessor("maxGas")
    void nin$setMaxGas(int maxGas);

}
