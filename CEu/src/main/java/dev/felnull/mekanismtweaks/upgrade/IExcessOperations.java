package dev.felnull.mekanismtweaks.upgrade;

import dev.felnull.mekanismtweaks.MekanismTweaks;
import mekanism.common.base.IUpgradeTile;
import mekanism.common.recipe.cache.CachedRecipe.OperationTracker;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** A recipe (Mekanism CEu's CachedRecipe) that does extra batches in a tick for its excess progress, using the resources of one batch. */
public interface IExcessOperations {

    /** The machine, which operates at the limit with Extras Legacy's Creative upgrade. */
    void nin$setMachine(IUpgradeTile machine);

    IUpgradeTile nin$machine();

    /** Gives the counts of the machine's recipe slot (a Factory's process), which outlive the recipe: CEu makes it again when the inputs run short. */
    void nin$setCounts(Counts counts);

    /** How many batches this run's operations are, or 0 without excess progress. */
    int nin$batches();

    /** Whether this run uses resources, the first of the tick to do so. */
    boolean nin$charged();

    /** The operations that use resources, of those done this run: one batch's worth for excess progress, and none after a run of the tick used them. */
    int nin$usedOperations(int operations);

    default void nin$limitSecondary(OperationTracker tracker, long available, long perOperation) {
        if (nin$charged() && perOperation > 0)
            tracker.updateOperations((int) Math.min(Integer.MAX_VALUE, available / perOperation * nin$batches()));
    }

    /** The excess progress of a recipe slot and its batches this tick. */
    final class Counts {

        public int progress; // Kept under 20, shown by the machine.
        public int tick = -1; // The tick (Laps.tick) the batches below are counted in.
        public int excess; // This tick's.
        public int batch; // This tick's operations without excess progress.
        public int total; // This tick's batches.
        public int done; // Batches done this tick.
        public boolean used; // Whether a run used resources this tick.

    }

    /** A machine doing 2^Speed operations a tick, whose recipes take the energy of all of a batch's operations, however few the tanks and slots allow. */
    interface ExpScaled {}

    /** A machine (Mekanism CEu's TileEntityBasicBlock) that laps its transfers and recipe work. */
    interface Machine {

        /** Runs the module and ejector transfers and submits the recipe work, as its tick does. */
        void nin$lap();

    }

    /** A machine without recipes, whose operations of a tick go on in laps when its slots or tanks stop them. */
    interface Operator extends IProgressData {

        /** Does the tick's operation, or one of the excess progress in Temp.isInjecting, setting Temp.hasOperated. */
        void nin$operate();

        /** Whether the tick's operation has no room for its output. */
        boolean nin$outputFull();

        /** Ejects in a lap, for a machine without the ejector component. Returns whether anything moved. */
        default boolean nin$eject() {
            return false;
        }

        /** Outputs what the tick's operations made, for a machine that makes all of it first. */
        default void nin$output() {
        }

        /** Whether the tick's operations are left for the laps. */
        default boolean nin$unfinished() {
            return nin$progress() >= 20;
        }

    }

    /** After a server tick's work, the machines with batches left this tick lap together, as the tick runs them, in up to MaxOperationsRecipe runs of a recipe. */
    final class Laps {

        public static volatile boolean running; // Set on the server thread, read by the workers it submits to.
        public static volatile int tick; // The tick recipes count their batches in, ending after its laps.
        private static final Set<Machine> machines = ConcurrentHashMap.newKeySet();
        private static final Set<Machine> carried = ConcurrentHashMap.newKeySet(); // To lap next tick.
        private static final Set<Operator> operated = ConcurrentHashMap.newKeySet(); // Those that did the tick's operation, their progress over 20 being this tick's.
        private static Object pulled; // The machine that pulled items last, on the server thread.
        private static int laps;

        public static void add(Object machine) {
            if (machine instanceof Machine) machines.add((Machine) machine);
        }

        /** Laps the machine next tick too, as its tick moves items only every ItemEjectionDelay ticks and may find its input empty or output full. */
        public static void carry(Object machine) {
            if (machine instanceof Machine) carried.add((Machine) machine);
        }

        /** Tells that the machine pulled items, a stack at a time, of which an operation may take several. */
        public static void pull(Object machine) {
            pulled = machine;
        }

        private static boolean hasPulled(Operator machine) {
            if (pulled != machine) return false;
            pulled = null;
            return true;
        }

        /** At the end of the work of a machine's tick: does the operations of its excess progress, leaving those stopped to the laps. */
        public static void operate(Operator machine) {
            if (running || Temp.isInjecting.get()) return;

            if (machine.nin$ticksRequired() >= 0) Temp.injectProgress(machine, machine::nin$operate);
            else if (operateExcess(machine) ? machine.nin$unfinished() : hasPulled(machine) || machine.nin$outputFull()) add(machine);
        }

        /** In a lap, after the machine's transfers: does the operations left this tick, or the tick's own if its slots or tanks stopped it. */
        public static void lap(Operator machine) {
            if (machine.nin$ticksRequired() >= 0 || operated.contains(machine) && !machine.nin$unfinished()) return;

            boolean pulled = hasPulled(machine), ejected = machine.nin$eject(), operates;
            if (operated.contains(machine)) {
                operates = Temp.operateProgress(machine, machine::nin$operate);
            } else {
                machine.nin$operate();
                operates = operateExcess(machine);
            }

            boolean left = operated.contains(machine) ? machine.nin$unfinished() : pulled || machine.nin$outputFull();
            if (left && (operates || pulled || ejected)) add(machine);
            if (operates) carry(machine);
        }

        /** Returns whether the machine did the tick's operation, and then those of its excess progress. */
        private static boolean operateExcess(Operator machine) {
            boolean operates = Temp.hasOperated.get();
            if (operates) operated.add(machine);
            else machine.nin$setProgress(machine.nin$progress() % 20); // Without what the last tick left.
            Temp.injectProgress(machine, machine::nin$operate);
            machine.nin$output();
            return operates;
        }

        /** Runs the next lap once the workers have finished, or ends the tick's laps; true if a lap ran. */
        public static boolean next() {
            if (++laps < MekanismTweaks.maxOperationsRecipe && !machines.isEmpty()) {
                running = true;
                List<Machine> lap = new ArrayList<>(machines);
                machines.clear();
                lap.forEach(Machine::nin$lap);
                return true;
            }

            running = false;
            machines.clear();
            machines.addAll(carried);
            carried.clear();
            operated.clear();
            laps = 0;
            tick++;
            return false;
        }

    }

    /** A QIO crafting processor, whose lanes take their operations when dispatched. */
    interface Processor {

        /** The operations a lane takes now: its batch, times one plus one per 20 of the excess progress kept under 20 and a tick's. */
        long nin$operationsPerDispatch();

    }

}
