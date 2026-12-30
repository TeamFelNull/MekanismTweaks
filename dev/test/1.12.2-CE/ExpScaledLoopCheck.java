// devtest: with Mixins

import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.ModPresence;
import mekanism.api.gas.GasStack;
import mekanism.common.tile.prefab.TileEntityMachine;
import mekanism.nuclear.common.NuclearChemicals;
import mekanism.nuclear.common.recipe.NuclearRecipeRegistry;
import mekanism.nuclear.common.tile.TileEntityIsotopicCentrifuge;
import mekanism.ultimate.api.Action;
import mekanism.ultimate.common.content.chemical.ChemicalStackCE;
import mekanism.ultimate.common.content.chemical.PigmentTypeCE;
import mekanism.ultimate.common.recipe.UltimatePigmentRecipes;
import mekanism.ultimate.common.tile.TileEntityPigmentMixer;
import mekanism.ultimate.common.tile.TileEntityPigmentExtractor;
import mekanism.ultimate.common.tile.TileEntityPaintingMachine;
import mekanism.ultimate.common.tile.TileEntityPigmentMachine;
import mekanism.common.base.IUpgradeTile;
import mekanism.common.util.MekanismUtils;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.HashSet;

/** Mekanism CE's machines that loop 2^Speed operations a tick, one energy draw each: they take the energy of all of those however few the tanks allow, and past 30 Speed the operations stay at the limit. */
public class ExpScaledLoopCheck {

    static int fails;

    public static void main(String[] args) throws Exception {
        Machines.setUp();
        Field mods = ModPresence.class.getDeclaredField("mods");
        mods.setAccessible(true);
        mods.set(null, new HashSet<>(Arrays.asList("mekanismnuclear", "mekanismultimate")));
        NuclearChemicals.register();
        NuclearRecipeRegistry.registerDefaults();
        UltimatePigmentRecipes.registerDefaults();

        for (int speed : new int[]{0, 8, 21, 31, 32, 64}) {
            TileEntityIsotopicCentrifuge centrifuge = Machines.place(new TileEntityIsotopicCentrifuge(), speed, 64);
            centrifuge.receiveGas(null, new GasStack(NuclearChemicals.UraniumHexafluoride, 5), true);
            double expected = prepare(centrifuge, speed), stored = centrifuge.getEnergy();
            centrifuge.onUpdate();
            check("Isotopic Centrifuge", speed, 5 - centrifuge.inputTank.getStored(), centrifuge.clientEnergyUsed, stored - centrifuge.getEnergy(), expected, stored);

            TileEntityPigmentMixer mixer = Machines.place(new TileEntityPigmentMixer(), speed, 64);
            mixer.leftTank.insert(new ChemicalStackCE(PigmentTypeCE.RED, 5), Action.EXECUTE);
            mixer.rightTank.insert(new ChemicalStackCE(PigmentTypeCE.YELLOW, 5), Action.EXECUTE);
            expected = prepare(mixer, speed);
            stored = mixer.getEnergy();
            mixer.onUpdate();
            check("Pigment Mixer", speed, 5 - mixer.leftTank.getStored(), mixer.clientEnergyUsed, stored - mixer.getEnergy(), expected, stored);

            checkPigmentTicks(new TileEntityPigmentExtractor(), speed);
            checkPigmentTicks(new TileEntityPaintingMachine(), speed);
        }
        System.exit(fails == 0 ? 0 : 1);
    }

    private static void checkPigmentTicks(TileEntityPigmentMachine machine, int speed) throws Exception {
        machine = Machines.place(machine, speed, 0);
        Method ticksRequired = TileEntityPigmentMachine.class.getDeclaredMethod("ticksRequired", int.class);
        ticksRequired.setAccessible(true);
        int actual = (int) ticksRequired.invoke(machine, 100);
        int expected = Math.max(1, MekanismUtils.getTicks((IUpgradeTile) machine, 100));
        boolean ok = actual == expected && (speed < 32 || actual <= 1);
        System.out.println((ok ? "ok   " : "FAIL ") + machine.getClass().getSimpleName() + ", " + speed + " Speed: " + actual + " ticks per operation");
        if (!ok) fails++;
    }

    /** Fills it with energy, and gives what its tick takes. */
    static double prepare(TileEntityMachine machine, int speed) throws Exception {
        Machines.store(machine, machine.getMaxEnergy());
        return Math.min(machine.energyPerTick * Math.min(Math.pow(2, speed), MekanismTweaks.maxOperationsExpScaled), machine.getEnergy());
    }

    static void check(String name, int speed, long made, double shown, double used, double expected, double stored) {
        boolean ok = made == (speed == 0 ? 1 : 5) && Math.abs(shown - expected) <= expected * 1e-9 && Math.abs(used - expected) <= stored * 1e-9;
        System.out.println((ok ? "ok   " : "FAIL ") + name + ", " + speed + " Speed and 5 mB: " + made + " operations, " + shown + " J shown and " + used + " J drawn, for " + expected + " J");
        if (!ok) fails++;
    }

}
