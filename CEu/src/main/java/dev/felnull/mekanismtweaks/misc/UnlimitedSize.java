package dev.felnull.mekanismtweaks.misc;

/** Finds the structure of one kind of multiblock, however large while its setting allows it. */
public interface UnlimitedSize {

    default boolean nin$isUnlimited() {
        return false;
    }

}
