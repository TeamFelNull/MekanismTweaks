// devtest: with Mixins

import cofh.core.enchantment.EnchantmentHolding;
import cofh.core.init.CoreEnchantments;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.ModPresence;
import mekanism.api.gas.GasStack;
import mekanism.common.MekanismFluids;
import mekanism.generators.common.FusionReactor;
import mekanism.generators.common.GeneratorsItems;
import mekanism.generators.common.item.ItemHohlraum;
import mekanism.generators.common.tile.reactor.TileEntityReactorController;
import net.minecraft.init.Enchantments;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fml.common.registry.ForgeRegistries;

import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.HashSet;

/** A Hohlraum with Holding ignites the reactor with as much as one without, and uses up all it holds unless Unbreaking spares it. */
public class HohlraumHoldingCheck {

    static int fails;

    public static void main(String[] args) throws Exception {
        Machines.setUp();
        Field mods = ModPresence.class.getDeclaredField("mods");
        mods.setAccessible(true);
        mods.set(null, new HashSet<>(Arrays.asList("cofhcore", "mekanismgenerators")));
        MekanismTweaks.enableHolding = MekanismTweaks.enableUnbreaking = EnchantmentHolding.enable = true;
        CoreEnchantments.holding = new EnchantmentHolding("mekanismtweaks:dev_holding");
        ForgeRegistries.ENCHANTMENTS.register(CoreEnchantments.holding);
        ItemHohlraum item = (ItemHohlraum) GeneratorsItems.Hohlraum;

        ItemStack stack = new ItemStack(item);
        check("Takes Holding", CoreEnchantments.holding.canApply(stack));
        check("Takes Unbreaking", Enchantments.UNBREAKING.canApply(stack));
        stack.addEnchantment(CoreEnchantments.holding, 2);
        check("Holds " + item.getMaxGas(stack) + " mB with Holding II, at " + item.getRate(stack) + " a tick", item.getMaxGas(stack) == 160 && item.getRate(stack) == 16);

        TileEntityReactorController controller = new TileEntityReactorController();
        FusionReactor reactor = new FusionReactor(controller);
        check("Without Holding, 10 mB are enough", ready(reactor, controller, new ItemStack(item), 10));
        check("9 mB are not, with Holding II either", !ready(reactor, controller, new ItemStack(item), 9) && !ready(reactor, controller, stack.copy(), 9));
        check("With Holding II, 10 mB are", ready(reactor, controller, stack.copy(), 10));
        check("So are 160 mB", ready(reactor, controller, stack.copy(), 160));
        reactor.vaporiseHohlraum();
        check("They are all injected (" + controller.fuelTank.getStored() + "), and the Hohlraum used up", controller.fuelTank.getStored() == 160 && controller.inventory.get(0).isEmpty());

        stack.addEnchantment(Enchantments.UNBREAKING, 30000);
        ready(reactor, controller, stack, 160);
        reactor.vaporiseHohlraum();
        ItemStack left = controller.inventory.get(0);
        check("Spared by Unbreaking, it stays with its fuel", !left.isEmpty() && item.getGas(left).amount == 160 && item.getMaxGas(left) == 160);
        System.exit(fails == 0 ? 0 : 1);
    }

    private static boolean ready(FusionReactor reactor, TileEntityReactorController controller, ItemStack stack, int fuel) {
        ((ItemHohlraum) stack.getItem()).setGas(stack, new GasStack(MekanismFluids.FusionFuel, fuel));
        controller.inventory.set(0, stack);
        return reactor.hasHohlraum();
    }

    static void check(String name, boolean ok) {
        System.out.println((ok ? "ok   " : "FAIL ") + name);
        if (!ok) fails++;
    }

}
