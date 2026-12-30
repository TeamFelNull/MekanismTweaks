// devtest: with Mixins

import dev.felnull.mekanismtweaks.MekanismTweaks;
import mekanism.common.Upgrade;
import mekanism.common.item.ItemUpgrade;
import net.minecraft.item.ItemStack;

public class UpgradeStackCheck extends Machines {

    public static void main(String[] args) throws Exception {
        setUp();
        MekanismTweaks.enableExtendedUpgrade = true;
        ItemUpgrade item = new ItemUpgrade(Upgrade.SPEED);
        ItemStack stack = new ItemStack(item);
        int maxInstalled = Upgrade.SPEED.getMaxInstalled();

        check("Speed Upgrades stack to 64 by default", stack.getMaxStackSize() == 64);
        item.setMaxStackSize(65536); // StackUp changes the item's stack size after registration.
        check("The per-stack limit follows the raised item limit", stack.getMaxStackSize() == 65536);
        check("Stacking and the installed upgrade limit are independent", Upgrade.SPEED.getMaxInstalled() == maxInstalled);

        System.exit(fails == 0 ? 0 : 1);
    }

}
