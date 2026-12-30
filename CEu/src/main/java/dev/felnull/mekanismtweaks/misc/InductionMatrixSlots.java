package dev.felnull.mekanismtweaks.misc;

import dev.felnull.mekanismtweaks.MekanismTweaks;

import java.util.function.DoubleSupplier;

/**
 * The Induction Matrix's charging and discharging slots, where Mekanism moves an item's own rate once a tick: repeated within what the matrix moves a tick.
 * A pass runs only while the total, the next as much as the last, stays within the budget, which Mekanism 9's matrix also cuts its removal and addition at,
 * where a pass past it would give the item more than the matrix loses.
 */
public final class InductionMatrixSlots {

    private static final int MOST_PASSES = 256; // As Holding IV's Energy Cube; an item moving a fixed amount a pass would take many more.

    private InductionMatrixSlots() {
    }

    public static void transfer(DoubleSupplier energy, double budget, Runnable pass) {
        double before = energy.getAsDouble();
        pass.run();
        double moved = Math.abs(energy.getAsDouble() - before);
        double total = moved;
        for (int passes = 1; MekanismTweaks.unlimitInductionMatrix && passes < MOST_PASSES && moved > 0 && total + moved <= budget; passes++) {
            before = energy.getAsDouble();
            pass.run();
            moved = Math.abs(energy.getAsDouble() - before);
            total += moved;
        }
    }

}
