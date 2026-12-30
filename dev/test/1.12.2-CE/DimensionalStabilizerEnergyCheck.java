// devtest: with Mixins

import dev.felnull.mekanismtweaks.upgrade.UpgradeEffect;
import mekanism.common.Upgrade;
import mekanism.common.config.MekanismConfig;
import mekanism.common.config.UltimateConfig;
import mekanism.ultimate.common.tile.TileEntityDimensionalStabilizer;

public class DimensionalStabilizerEnergyCheck {

    public static void main(String[] args) throws Exception {
        Machines.setUp();
        if (MekanismConfig.current().ultimate == null) MekanismConfig.current().ultimate = new UltimateConfig();
        TileEntityDimensionalStabilizer stabilizer = Machines.place(new TileEntityDimensionalStabilizer(), 0, 0);
        double usage = stabilizer.getEnergyUsage();
        double capacity = stabilizer.getMaxEnergy();
        for (int i = 0; i < 8; i++) stabilizer.upgradeComponent.addUpgrade(Upgrade.ENERGY);
        boolean unchangedUsage = stabilizer.getEnergyUsage() == usage;
        boolean largerBuffer = stabilizer.getMaxEnergy() > capacity;
        boolean markerApplied = (Object) stabilizer instanceof UpgradeEffect.EnergyUpgradeDoesNotReduceUsage;
        boolean ok = unchangedUsage && largerBuffer && markerApplied;
        System.out.println((ok ? "ok   " : "FAIL ") + "Dimensional Stabilizer Energy Upgrades increase storage without reducing per-chunk usage: " + usage + " -> " + stabilizer.getEnergyUsage() + " J, " + capacity + " -> " + stabilizer.getMaxEnergy() + " J");
        System.exit(ok ? 0 : 1);
    }

}
