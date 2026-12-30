// devtest: with Mixins

import dev.felnull.mekanismtweaks.MekanismTweaks;
import mekanism.common.CommonWorldTickHandler;
import mekanism.common.Upgrade;
import mekanism.common.base.IFactory.RecipeType;
import mekanism.common.recipe.RecipeHandler;
import mekanism.common.tile.factory.TileEntityBasicFactory;
import mekanism.common.tile.factory.TileEntityFactory;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/** The energy a Factory of CEu shows it uses, with the Mixins applied: what its processes draw, which the difference of a large store loses in rounding. */
public class EnergyDisplayCheck extends Machines {

    public static void main(String[] args) throws Exception {
        setUp();
        RecipeHandler.addEnrichmentChamberRecipe(new ItemStack(Items.COAL), new ItemStack(Items.DIAMOND));
        CommonWorldTickHandler.flushTagAndRecipeCaches = false; // As the world's tick does, after recipes change.

        TileEntityBasicFactory factory = place(new TileEntityBasicFactory(), 0);
        factory.setRecipeType(RecipeType.ENRICHING);
        factory.maxEnergy = 1e18; // Again, after the recipe type sets the capacity.
        Field processInfo = TileEntityFactory.class.getDeclaredField("processInfoSlots");
        processInfo.setAccessible(true);
        for (Object process : (Object[]) processInfo.get(factory)) {
            Method inputSlot = process.getClass().getDeclaredMethod("inputSlot");
            inputSlot.setAccessible(true);
            ((mekanism.api.inventory.IInventorySlot) inputSlot.invoke(process)).setStack(new ItemStack(Items.COAL, 64));
        }

        factory.electricityStored.set(1e6);
        tick(factory);
        double small = factory.getLastUsage();
        factory.electricityStored.set(3e17);
        tick(factory);
        check("Factory of 1 MJ: uses " + small + " a tick", small > 0);
        check("Factory of 300 PJ: shows the same, " + factory.getLastUsage(), factory.getLastUsage() == small);

        MekanismTweaks.maxMuffling = 4;
        factory.getComponent().setUpgrades(Upgrade.MUFFLING, 1);
        check("One muffler out of four shows 25.0%", Upgrade.MUFFLING.getMultScaledInfo(factory).get(0).endsWith("25.0%"));
        factory.getComponent().setUpgrades(Upgrade.MUFFLING, 4);
        check("Four mufflers out of four show 100.0%", Upgrade.MUFFLING.getMultScaledInfo(factory).get(0).endsWith("100.0%"));
        check("Exponential machines also show the actual muffling", Upgrade.MUFFLING.getExpScaledInfo(factory).get(0).endsWith("100.0%"));
        check("One-upgrade filters do not show a percentage", Upgrade.FILTER.getMultScaledInfo(factory).isEmpty());

        System.exit(fails == 0 ? 0 : 1);
    }

}
