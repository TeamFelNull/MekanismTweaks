package dev.felnull.mekanismtweaks.bugfix;

/** A recipe (Mekanism CEu's CachedRecipe), or the machine's slot for one (RecipeCacheLookupMonitor), that counts the energy it draws, for the usage shown. */
public interface IDrawnEnergy {

    /** The energy drawn since the last call. */
    double nin$takeDrawn();

}
