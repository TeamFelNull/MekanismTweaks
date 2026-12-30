// devtest: with Mixins

import dev.felnull.mekanismtweaks.MekanismTweaks;
import mekanism.api.gas.GasStack;
import mekanism.common.MekanismFluids;
import mekanism.common.Upgrade;
import mekanism.common.recipe.RecipeHandler;
import mekanism.common.tile.TileEntityChemicalInfuser;
import mekanism.common.tile.prefab.TileEntityMachine;

/**
 * Energy an operation of the machines doing 2^Speed operations a tick takes: the same whichever Upgrades are installed first, and growing with the SpeedUpgrades
 * past MaxOperationsExpScaled (21 by default), which add no operation. A tick takes it for the Speed's operations, however few the tanks allow, and shows it.
 */
public class ExpScaledEnergyCheck {

    static int fails;

    public static void main(String[] args) throws Exception {
        Machines.setUp();
        RecipeHandler.addChemicalInfuserRecipe(new GasStack(MekanismFluids.Hydrogen, 1), new GasStack(MekanismFluids.Oxygen, 1), new GasStack(MekanismFluids.Water, 1));
        for (int speed : new int[]{0, 8, 21, 22, 64}) {
            TileEntityMachine speedFirst = Machines.place(new TileEntityChemicalInfuser(), speed, 64), energyFirst = Machines.place(new TileEntityChemicalInfuser(), 0, 64);
            for (int i = 0; i < speed; i++) energyFirst.upgradeComponent.addUpgrade(Upgrade.SPEED);
            check("Chemical Infuser, " + speed + " Speed and 64 Energy: " + speedFirst.energyPerTick + " J an operation with Speed first, " + energyFirst.energyPerTick + " J with Energy first",
                    speedFirst.energyPerTick == energyFirst.energyPerTick && speedFirst.getMaxEnergy() == energyFirst.getMaxEnergy());

            int free = Math.max(speed, 8);
            double expected = 200 * Math.max(1, Math.pow(2, speed - 21)) * Math.pow(10, -(free + (64 - free) / Math.max(1, speed - 1D)) / 8);
            check("  as the formula (" + expected + " J)", Math.abs(speedFirst.energyPerTick - expected) <= expected * 1e-9);

            TileEntityChemicalInfuser infuser = Machines.place(new TileEntityChemicalInfuser(), speed, 64);
            infuser.leftTank.setGas(new GasStack(MekanismFluids.Hydrogen, 5));
            infuser.rightTank.setGas(new GasStack(MekanismFluids.Oxygen, 5));
            Machines.store(infuser, infuser.getMaxEnergy());
            double stored = infuser.getEnergy(), usage = Math.min(infuser.energyPerTick * Math.min(Math.pow(2, speed), MekanismTweaks.maxOperationsExpScaled), stored);
            infuser.onUpdate();
            int made = 5 - infuser.leftTank.getStored();
            check("  a tick with gas for 5 does " + made + " and takes " + infuser.clientEnergyUsed + " J, for " + usage + " J", made == Math.min(5, (int) Math.pow(2, Math.min(speed, 30)))
                    && Math.abs(infuser.clientEnergyUsed - usage) <= usage * 1e-9 && Math.abs(stored - infuser.getEnergy() - usage) <= stored * 1e-9);
        }
        System.exit(fails == 0 ? 0 : 1);
    }

    static void check(String name, boolean ok) {
        System.out.println((ok ? "ok   " : "FAIL ") + name);
        if (!ok) fails++;
    }

}
