package dev.felnull.mekanismtweaks.misc;

import mekanism.generators.common.FusionReactor;

import java.util.List;

/** What the fusion reactor's screens and its controller need of it. */
public interface FusionReactorState extends ReactorShape.Reactor {

    void nin$form(FusionBlocks blocks, boolean keepBurning);

    /** Of the injection and what burnt, the larger. Over two ticks, as a Hohlraum that is not used up burns in every other. */
    int nin$getBurnRate();

    /** The server's. */
    void nin$setBurnRate(int rate);

    /** What went through the fuel's tank in the last tick, of which it keeps nothing. */
    int nin$getLastBurned();

    /** And through each of the two it is made of. */
    int nin$getLastInjected();

    /** A block that may be in the walls of several reactors, one of which it is a port or the like of. */
    interface Wall {

        /** All that it is in the walls of. */
        List<FusionReactor> nin$getReactors();

        /** Whether it is of this one. */
        boolean nin$join(FusionReactor reactor);

        /** The next takes it over. */
        void nin$leave(FusionReactor reactor);

    }

    interface Controller extends ReactorController {

        /** Of a tank for the most the rate can be, the part for a rate. */
        double nin$getTankFor(int capacity, int rate);

    }

}
