// devtest: with Mixins

import dev.felnull.mekanismtweaks.MekanismTweaks;
import mekanism.api.energy.EnergizedItemManager;
import mekanism.common.item.ItemEnergized;
import net.minecraft.init.Enchantments;
import net.minecraft.item.ItemStack;

/** Unbreaking on ItemEnergized, with the Mixins applied: it spares what the item loses by itself, never what it gives to another storage (UnbreakingEnergy). */
public class UnbreakingEnergyCheck {

    static int fails;

    public static void main(String[] args) throws Exception {
        Machines.setUp();
        MekanismTweaks.enableUnbreaking = true;
        ItemEnergized item = new ItemEnergized(1_000_000);

        ItemStack plain = charged(item, false);
        for (int use = 0; use < 100; use++) item.setEnergy(plain, item.getEnergy(plain) - 10);
        check("100 uses of 10 J without Unbreaking", item.getEnergy(plain), 1000);

        ItemStack enchanted = charged(item, true);
        for (int use = 0; use < 100; use++) item.setEnergy(enchanted, item.getEnergy(enchanted) - 10);
        check("100 uses of 10 J with Unbreaking 30000, sparing all but 1 in 30001", Math.round(item.getEnergy(enchanted) / 1000) * 1000, 2000);

        ItemStack discharged = charged(item, true);
        double given = EnergizedItemManager.discharge(discharged, 500);
        check("Discharging 500 J with Unbreaking, what it gives", given, 500);
        check("Discharging 500 J with Unbreaking, what it keeps", item.getEnergy(discharged), 1500);

        ItemStack refilled = charged(item, true);
        item.setEnergy(refilled, 3000);
        check("Charging with Unbreaking", item.getEnergy(refilled), 3000);

        System.exit(fails == 0 ? 0 : 1);
    }

    static ItemStack charged(ItemEnergized item, boolean unbreaking) {
        ItemStack stack = new ItemStack(item);
        if (unbreaking) stack.addEnchantment(Enchantments.UNBREAKING, 30000);
        item.setEnergy(stack, 2000);
        return stack;
    }

    static void check(String name, double value, double expected) {
        boolean ok = Math.abs(value - expected) < 1e-9;
        System.out.println((ok ? "ok   " : "FAIL ") + name + ": " + value + (ok ? "" : ", not " + expected));
        if (!ok) fails++;
    }

}
