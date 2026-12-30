// devtest: with Mixins

import mekanism.common.base.IFactory.RecipeType;
import mekanism.common.block.states.BlockStateMachine.MachineType;
import mekanism.common.recipe.RecipeHandler;
import mekanism.common.tier.FactoryTier;
import mekanism.common.tile.TileEntityEnrichmentChamber;
import mekanism.common.tile.TileEntityFactory;
import mekanism.common.util.MekanismUtils;
import mekanism.common.util.UnitDisplayUtils;
import mekanism.common.util.UnitDisplayUtils.ElectricUnit;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;

/** How Mekanism shows energy, with the Mixins applied: RoundEnergyDisplay and DrawnEnergyUsageFactory. */
public class EnergyDisplayCheck {

    static int fails;

    public static void main(String[] args) throws Exception {
        Machines.setUp();

        check("200 n with a floating-point error under it", UnitDisplayUtils.getDisplayShort(200e-9 * (1 - 1e-15), ElectricUnit.JOULES), "200.0 nJ");
        check("2.048 M to 3 decimals", UnitDisplayUtils.getDisplayShort(2048000, ElectricUnit.REDSTONE_FLUX), "2.048 MRF");
        check("2 M with its zero decimal", UnitDisplayUtils.getDisplayShort(2000000, ElectricUnit.REDSTONE_FLUX), "2.0 MRF");
        check("1.23456 k rounded to the nearest", UnitDisplayUtils.getDisplayShort(1234.56, ElectricUnit.REDSTONE_FLUX), "1.235 kRF");

        // An Enrichment Chamber of 800 GRF with 64 SpeedUpgrades and 64 EnergyUpgrades, holding 1 kRF: what it needs is a little short of 800 GRF.
        TileEntityEnrichmentChamber chamber = Machines.place(new TileEntityEnrichmentChamber(), 64, 64);
        Machines.store(chamber, 2500);
        check("Capacity of 64 EnergyUpgrades", MekanismUtils.getEnergyDisplay(chamber.getMaxEnergy()), "800.0 GRF");
        check("Needed with 1 kRF stored", MekanismUtils.getEnergyDisplay(chamber.getMaxEnergy() - chamber.getEnergy()), "800.0 GRF");

        // An Elite Enriching Factory with 64 EnergyUpgrades holding 300 TJ, where its tick's 7 × 5e-7 J does not change the stored double.
        RecipeHandler.addEnrichmentChamberRecipe(new ItemStack(Items.IRON_INGOT), new ItemStack(Items.GOLD_INGOT));
        TileEntityFactory factory = Machines.place(new TileEntityFactory(FactoryTier.ELITE, MachineType.ENRICHMENT_CHAMBER), 0, 64);
        factory.setRecipeType(RecipeType.ENRICHING);
        for (int process = 0; process < 7; process++) factory.inventory.set(factory.getInputSlot(process), new ItemStack(Items.IRON_INGOT, 64));
        Machines.store(factory, 3e14);
        factory.onUpdate();
        boolean drawn = Math.abs(factory.lastUsage - 7 * factory.energyPerTick) < 1e-12 && factory.getEnergy() == 3e14;
        System.out.println((drawn ? "ok   " : "FAIL ") + "Factory's usage, what it draws while the stored energy stays: " + factory.lastUsage + " for 7 × " + factory.energyPerTick + ", " + factory.getEnergy() + " stored");
        if (!drawn) fails++;

        System.exit(fails == 0 ? 0 : 1);
    }

    static void check(String name, String shown, String expected) {
        boolean ok = shown.equals(expected);
        System.out.println((ok ? "ok   " : "FAIL ") + name + ": " + shown + (ok ? "" : ", not " + expected));
        if (!ok) fails++;
    }

}
