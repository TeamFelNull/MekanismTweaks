package dev.felnull.mekanismtweaks.upgrade;

import mekanism.common.IInvConfiguration;

/** A machine's ejector, which excess operations have eject at once instead of every 10 ticks. */
public interface OutputEjector {

    /** Returns whether anything left. */
    boolean nin$eject();

    static boolean eject(Object machine) {
        Object ejector = machine instanceof IInvConfiguration ? ((IInvConfiguration) machine).getEjector() : null;
        return ejector instanceof OutputEjector && ((OutputEjector) ejector).nin$eject();
    }

}
