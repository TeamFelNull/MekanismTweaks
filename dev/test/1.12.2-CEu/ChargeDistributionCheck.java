import cofh.core.init.CoreEnchantments;
import mekanism.api.energy.IEnergyContainer;
import mekanism.api.gear.IModule;
import mekanism.common.MekanismModules;
import mekanism.common.config.MekanismConfig;
import mekanism.common.content.gear.IModuleContainerItem;
import mekanism.common.content.gear.mekasuit.ModuleChargeDistributionUnit;
import mekanism.common.item.ItemMekaTool;
import mekanism.common.item.armor.ItemMekaSuitBodyArmor;
import mekanism.common.util.StorageUtils;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.item.ItemStack;

import java.lang.reflect.Method;

/** How fast the Charge Distribution Unit charges what is in hand, by the Energy Units and Holding of the MekaSuit. */
// devtest: with Mixins
public class ChargeDistributionCheck extends Gear {

    public static void main(String[] args) throws Exception {
        setUp();
        enableHolding();
        double base = MekanismConfig.current().meka.mekaSuitInventoryChargeRate.val();
        check("Without Energy Units it is Mekanism's", charge(0, 0) == base);
        check("With 8 it is 256 times as fast", charge(8, 0) == 256 * base);
        check("With Holding I it is 4 times as fast as that", charge(8, 1) == 4 * 256 * base);
        check("With Holding IV the tool takes no more than its own rate", charge(8, 4) == 256 * MekanismConfig.current().meka.mekaToolBaseChargeRate.val());
        System.exit(fails == 0 ? 0 : 1);
    }

    private static double charge(int units, int holding) throws Exception {
        ItemMekaSuitBodyArmor item = new ItemMekaSuitBodyArmor();
        ItemStack body = with(item, MekanismModules.CHARGE_DISTRIBUTION_UNIT, 1), tool = with(new ItemMekaTool(), MekanismModules.ENERGY_UNIT, 8);
        for (int i = 0; i < units; i++) item.addModule(body, MekanismModules.ENERGY_UNIT);
        if (holding > 0) body.addEnchantment(CoreEnchantments.holding, holding);
        IEnergyContainer source = StorageUtils.getEnergyContainer(body, 0), target = StorageUtils.getEnergyContainer(tool, 0);
        source.setEnergy(source.getMaxEnergy());
        target.setEnergy(0);
        Wearer player = (Wearer) unsafe.allocateInstance(Wearer.class);
        player.held = tool;
        player.inventory = new InventoryPlayer(player);
        IModule<ModuleChargeDistributionUnit> module = ((IModuleContainerItem) item).getModule(body, MekanismModules.CHARGE_DISTRIBUTION_UNIT);
        Method charge = ModuleChargeDistributionUnit.class.getDeclaredMethod("chargeInventory", IModule.class, EntityPlayer.class);
        charge.setAccessible(true);
        charge.invoke(module.getCustomInstance(), module, player);
        double charged = target.getEnergy(), spent = source.getMaxEnergy() - source.getEnergy();
        System.out.println("     " + units + " Energy Units and Holding " + holding + ": " + charged + " J charged for " + spent);
        return Math.abs(charged - spent) < 1 ? charged : -1;
    }

}
