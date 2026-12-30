// devtest: with Mixins

import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.upgrade.IExcessOperations;
import mekanism.api.gas.GasStack;
import mekanism.common.MekanismFluids;
import mekanism.common.Upgrade;
import mekanism.common.base.IUpgradeTile;
import mekanism.common.config.MekanismConfig;
import mekanism.common.recipe.cache.CachedRecipe;
import mekanism.common.recipe.machines.AmbientGasRecipe;
import mekanism.common.recipe.machines.ChemicalInfuserRecipe;
import mekanism.common.recipe.machines.IsotopicRecipe;
import mekanism.common.tile.machine.TileEntityAmbientAccumulatorEnergy;
import mekanism.common.tile.machine.TileEntityChemicalInfuser;
import mekanism.common.tile.machine.TileEntityIsotopicCentrifuge;
import mekanism.common.tile.prefab.TileEntityMachine;
import mekceumoremachine.common.tier.MachineTier;
import mekceumoremachine.common.tile.machine.TileEntityTierAmbientAccumulator;
import mekceumoremachine.common.tile.machine.TileEntityTierChemicalInfuser;

import java.util.function.Supplier;

/**
 * Energy of the machines doing 2^Speed operations a tick: the same whichever Upgrades are installed first, and growing with the SpeedUpgrades past
 * MaxOperationsExpScaled (21 by default), which add no operation. They take it for the Speed's operations, however few the tanks allow.
 */
public class ExpScaledEnergyCheck extends Machines {

    public static void main(String[] args) throws Exception {
        setUp();
        checkOrder("Ambient Accumulator", TileEntityAmbientAccumulatorEnergy::new);
        checkOrder("Elite Ambient Accumulator", ExpScaledEnergyCheck::elite);
        checkOrder("Chemical Infuser", TileEntityChemicalInfuser::new);
        checkGrowth("Ambient Accumulator", TileEntityAmbientAccumulatorEnergy::new, 1);
        checkGrowth("Elite Ambient Accumulator", ExpScaledEnergyCheck::elite, MachineTier.ELITE.processes);

        TileEntityAmbientAccumulatorEnergy basic = install(new TileEntityAmbientAccumulatorEnergy(), Upgrade.SPEED, 30, Upgrade.ENERGY, 64);
        double full = energyPerTick(30, 64);
        measure("An empty tank", basic, 0, full * 2, 64000, full);
        measure("Room for 100 mB", basic, 63900, full * 2, 100, full);
        measure("Half the energy, room for 100 mB", basic, 63900, full / 2, 100, full / 2);
        measure("Energy for 50 operations", basic, 0, basic.energyPerTick * 50.5, 50, basic.energyPerTick * 50);
        measure("A full tank", basic, 64000, full * 2, 0, 0);

        for (int speed : new int[]{0, 8, 21, 30}) {
            TileEntityChemicalInfuser infuser = install(new TileEntityChemicalInfuser(), Upgrade.SPEED, speed, Upgrade.ENERGY, 64);
            infuser.leftTank.setStackUnchecked(new GasStack(MekanismFluids.Hydrogen, 5));
            infuser.rightTank.setStackUnchecked(new GasStack(MekanismFluids.Oxygen, 5));
            checkFew("Chemical Infuser", infuser, speed, 1, infuser.createNewCachedRecipe(infusing(), 0));
            TileEntityTierChemicalInfuser tiered = new TileEntityTierChemicalInfuser();
            tiered.tier = MachineTier.ELITE;
            install(tiered, Upgrade.SPEED, speed, Upgrade.ENERGY, 64);
            tiered.leftTank.setStackUnchecked(new GasStack(MekanismFluids.Hydrogen, 5));
            tiered.rightTank.setStackUnchecked(new GasStack(MekanismFluids.Oxygen, 5));
            checkFew("Elite Chemical Infuser", tiered, speed, MachineTier.ELITE.processes, tiered.createNewCachedRecipe(infusing(), 0));
            TileEntityIsotopicCentrifuge centrifuge = install(new TileEntityIsotopicCentrifuge(), Upgrade.SPEED, speed, Upgrade.ENERGY, 64);
            centrifuge.inputTank.setStackUnchecked(new GasStack(MekanismFluids.Hydrogen, 5));
            checkFew("Isotopic Centrifuge", centrifuge, speed, 1, centrifuge.createNewCachedRecipe(new IsotopicRecipe(new GasStack(MekanismFluids.Hydrogen, 1), new GasStack(MekanismFluids.Oxygen, 1)), 0));
        }

        MekanismTweaks.maxOperationsExpScaled = 120;
        check("A custom limit applies to both", basic.getUpgradedUsage() == 120 && install(elite(), Upgrade.SPEED, 30, Upgrade.ENERGY, 64).getUpgradedUsage() == 120 * MachineTier.ELITE.processes);
        checkGrowth("Ambient Accumulator, limited to 120", TileEntityAmbientAccumulatorEnergy::new, 1);
        MekanismTweaks.maxOperationsExpScaled = Integer.MAX_VALUE;
        check("A large limit with a tier never wraps", install(elite(), Upgrade.SPEED, 64, Upgrade.ENERGY, 64).getUpgradedUsage() == Integer.MAX_VALUE);
        System.exit(fails == 0 ? 0 : 1);
    }

    static TileEntityTierAmbientAccumulator elite() {
        TileEntityTierAmbientAccumulator machine = new TileEntityTierAmbientAccumulator();
        machine.tier = MachineTier.ELITE;
        machine.outputTank.setMaxGas(TileEntityTierAmbientAccumulator.MAX_GAS * machine.tier.processes);
        return machine;
    }

    /** Installs the Upgrades one kind after the other, as a player does. */
    static <T extends TileEntityMachine> T install(T machine, Upgrade first, int firsts, Upgrade second, int seconds) throws Exception {
        place(machine, 0);
        machine.upgradeComponent.addUpgrades(first, firsts);
        machine.upgradeComponent.addUpgrades(second, seconds);
        return machine;
    }

    static void checkOrder(String name, Supplier<TileEntityMachine> machine) throws Exception {
        for (int speed : new int[]{8, 21, 64}) {
            TileEntityMachine speedFirst = install(machine.get(), Upgrade.SPEED, speed, Upgrade.ENERGY, 64), energyFirst = install(machine.get(), Upgrade.ENERGY, 64, Upgrade.SPEED, speed);
            check(name + ", " + speed + " Speed and 64 Energy: " + speedFirst.energyPerTick + " J an operation with Speed first, " + energyFirst.energyPerTick + " J with Energy first",
                    speedFirst.energyPerTick == energyFirst.energyPerTick && speedFirst.getMaxEnergy() == energyFirst.getMaxEnergy());
            energyFirst.upgradeComponent.removeUpgrade(Upgrade.SPEED, true);
            check(name + ": removing Speed gives back the energy of Energy alone", energyFirst.energyPerTick == install(machine.get(), Upgrade.ENERGY, 64, Upgrade.SPEED, 0).energyPerTick);
        }
    }

    /** What a tick of the collector uses, by its Speed. */
    static void checkGrowth(String name, Supplier<TileEntityMachine> machine, int processes) throws Exception {
        double last = 0;
        for (int speed : new int[]{0, 8, 20, 21, 22, 30, 52, 64}) {
            TileEntityMachine tile = install(machine.get(), Upgrade.SPEED, speed, Upgrade.ENERGY, 64);
            double tick = energyPerTick(speed, 64) * processes, stored = Math.min(tick * 2, tile.getMaxEnergy()); // Not a full buffer, whose rounding loses a small use.
            tile.electricityStored.set(stored);
            process(tile);
            double used = stored - tile.getEnergy(), expected = Math.min(tick, stored);
            check(String.format("%s, %d Speed and 64 Energy: %.4g RF/t, of a buffer of %.4g RF", name, speed, used * MekanismConfig.current().general.TO_RF.val(),
                    tile.getMaxEnergy() * MekanismConfig.current().general.TO_RF.val()), Math.abs(used - expected) <= tile.energyPerTick && used >= last);
            last = used;
        }
    }

    /** 200 J for each of the 2^Speed operations, as if none were left out, with the EnergyUpgrades' saving. */
    static double energyPerTick(int speed, int energy) {
        int free = Math.max(speed, 8);
        double effective = energy <= free ? energy : free + (energy - free) / Math.max(1, speed - 1D);
        return 200 * Math.pow(2, speed) * Math.pow(10, -effective / 8);
    }

    static ChemicalInfuserRecipe infusing() {
        return new ChemicalInfuserRecipe(new GasStack(MekanismFluids.Hydrogen, 1), new GasStack(MekanismFluids.Oxygen, 1), new GasStack(MekanismFluids.Water, 1));
    }

    /** With gas for 5 operations, the energy of all the Speed's. */
    static void checkFew(String name, TileEntityMachine machine, int speed, int processes, CachedRecipe<?> recipe) {
        double tick = machine.energyPerTick * Math.min(Math.pow(2, speed), MekanismTweaks.maxOperationsExpScaled) * processes, stored = Math.min(tick * 2, machine.getMaxEnergy());
        machine.electricityStored.set(stored);
        process(machine, recipe);
        double used = stored - machine.getEnergy(), expected = Math.min(tick, stored);
        check(name + ", " + speed + " Speed: " + machine.energyPerTick + " J an operation", Math.abs(machine.energyPerTick * Math.min(Math.pow(2, speed), MekanismTweaks.maxOperationsExpScaled) / energyPerTick(speed, 64) - 1) < 1e-9);
        check(name + ", " + speed + " Speed and gas for 5: " + used + " J for " + expected + " J", used > 0 && Math.abs(used - expected) <= machine.energyPerTick);
    }

    static void process(TileEntityMachine machine) {
        AmbientGasRecipe recipe = new AmbientGasRecipe(0, new GasStack(MekanismFluids.LiquidOsmium, 1), 1);
        process(machine, machine instanceof TileEntityTierAmbientAccumulator ? ((TileEntityTierAmbientAccumulator) machine).createNewCachedRecipe(recipe, 0)
                : ((TileEntityAmbientAccumulatorEnergy) machine).createNewCachedRecipe(recipe, 0));
    }

    /** Runs the recipe as the machine's RecipeCacheLookupMonitor gives it to the machine. */
    static void process(TileEntityMachine machine, CachedRecipe<?> recipe) {
        ((IExcessOperations) recipe).nin$setMachine((IUpgradeTile) machine);
        recipe.process();
    }

    static void measure(String name, TileEntityAmbientAccumulatorEnergy machine, int tank, double energy, int expectedOutput, double expectedEnergy) {
        machine.outputTank.setStackUnchecked(tank == 0 ? null : new GasStack(MekanismFluids.LiquidOsmium, tank));
        machine.electricityStored.set(energy);
        process(machine);
        int produced = machine.outputTank.getStored() - tank;
        double used = energy - machine.getEnergy();
        check(name + ": " + produced + " mB for " + used + " J of " + energy + " J", produced == expectedOutput && Math.abs(used - expectedEnergy) <= machine.energyPerTick);
    }

}
