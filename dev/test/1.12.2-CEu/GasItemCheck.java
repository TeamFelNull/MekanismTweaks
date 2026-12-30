import cofh.core.init.CoreEnchantments;
import com.jerry.mekextras.common.item.ItemNaquadahHohlraum;
import com.jerry.mekextras.common.registries.ExtraFluids;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import mekanism.api.gas.Gas;
import mekanism.api.gas.GasRegistry;
import mekanism.api.gas.GasStack;
import mekanism.api.gas.IGasItem;
import mekanism.api.gear.ModuleData;
import mekanism.common.MekanismFluids;
import mekanism.common.MekanismModules;
import mekanism.common.config.GeneratorsConfig;
import mekanism.common.config.MekanismConfig;
import mekanism.common.content.gear.IModuleContainerItem;
import mekanism.common.inventory.slot.gas.GasInventorySlot;
import mekanism.common.item.ItemCanteen;
import mekanism.common.item.ItemFlamethrower;
import mekanism.common.item.ItemGaugeDropper;
import mekanism.common.item.ItemJetpack;
import mekanism.common.item.ItemScubaTank;
import mekanism.common.item.armor.ItemMekaSuitArmor;
import mekanism.common.item.armor.ItemMekaSuitBodyArmor;
import mekanism.common.item.armor.ItemMekaSuitHelmet;
import mekanism.generators.common.item.ItemHohlraum;
import net.minecraft.init.Enchantments;
import net.minecraft.item.Item;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemStack;

import java.util.function.Consumer;
import java.util.function.Predicate;

/** Mending and Unbreaking by whether others may draw from an item of gas, and Holding on any such item's tank. */
// devtest: with Mixins
public class GasItemCheck extends Gear {

    public static void main(String[] args) throws Exception {
        setUp();
        enableHolding();
        MekanismTweaks.enableMending = true;

        checkItem(new ItemCanteen(), MekanismFluids.NutritionalPaste, false);
        checkItem(new ItemScubaTank(), MekanismFluids.Oxygen, false);
        checkItem(new ItemJetpack(), MekanismFluids.Hydrogen, false);
        checkItem(new ItemFlamethrower(), MekanismFluids.Hydrogen, false);
        checkItem(new ItemGaugeDropper(), MekanismFluids.Hydrogen, true);
        MekanismConfig.current().generators = new GeneratorsConfig(); // As with Mekanism Generators.
        checkHohlraum(new ItemHohlraum(), MekanismFluids.FusionFuel);
        checkHohlraum(new ItemNaquadahHohlraum(), GasRegistry.register(ExtraFluids.NAQUADAH_URANIUM_FUEL));
        ItemHohlraum hohlraum = new ItemHohlraum();
        checkHohlraumHolding(hohlraum, MekanismFluids.FusionFuel, hohlraum::isReadyForReaction);
        ItemNaquadahHohlraum naquadahHohlraum = new ItemNaquadahHohlraum();
        checkHohlraumHolding(naquadahHohlraum, ExtraFluids.NAQUADAH_URANIUM_FUEL, naquadahHohlraum::isReadyForReaction);
        checkSuit(new ItemMekaSuitHelmet(), MekanismModules.NUTRITIONAL_INJECTION_UNIT, MekanismFluids.NutritionalPaste);
        checkSuit(new ItemMekaSuitBodyArmor(), MekanismModules.JETPACK_UNIT, MekanismFluids.Hydrogen);
        checkUse(new ItemStack(new ItemCanteen()), MekanismFluids.NutritionalPaste, stack -> ((ItemCanteen) stack.getItem()).useGas(stack, 1));
        checkUse(new ItemStack(new ItemJetpack()), MekanismFluids.Hydrogen, stack -> ((ItemJetpack) stack.getItem()).useJetpackFuel(stack));
        checkUse(with(new ItemMekaSuitHelmet(), MekanismModules.NUTRITIONAL_INJECTION_UNIT, 1), MekanismFluids.NutritionalPaste, stack -> ((ItemMekaSuitArmor) stack.getItem()).useGas(stack, MekanismFluids.NutritionalPaste, 1));
        checkUse(with(new ItemMekaSuitBodyArmor(), MekanismModules.JETPACK_UNIT, 1), MekanismFluids.Hydrogen, stack -> ((ItemMekaSuitArmor) stack.getItem()).useGas(stack, MekanismFluids.Hydrogen, 1));
        System.exit(fails == 0 ? 0 : 1);
    }

    private static void checkItem(Item item, Gas gas, boolean storage) {
        IGasItem gasItem = (IGasItem) item;
        String name = item.getClass().getSimpleName();
        for (double part : new double[]{0, 0.5, 1}) {
            ItemStack stack = new ItemStack(item);
            if (part > 0) gasItem.setGas(stack, new GasStack(gas, (int) (gasItem.getMaxGas(stack) * part)));
            MekanismTweaks.allowMendingFluidStorage = false;
            boolean mends = EnchantmentEffect.canRecharge(stack);
            check(name + " filled to " + part + (storage ? " takes no" : " takes") + " Unbreaking", EnchantmentEffect.canApplyPrimaryOrTreasure(false, stack, Enchantments.UNBREAKING) != storage);
            MekanismTweaks.allowMendingFluidStorage = true;
            check(name + " filled to " + part + (mends ? " mends" : " does not mend") + " without fluid storages allowed", mends != storage && EnchantmentEffect.canRecharge(stack));
        }
        ItemStack stack = new ItemStack(item);
        int base = gasItem.getMaxGas(stack), rate = gasItem.getRate(stack);
        stack.addEnchantment(CoreEnchantments.holding, 1);
        gasItem.setGas(stack, new GasStack(gas, Integer.MAX_VALUE));
        check(name + " holds " + gasItem.getGas(stack).amount + " with Holding I and " + base + " without, at " + gasItem.getRate(stack) + " and " + rate + " a tick",
                gasItem.getMaxGas(stack) == 4 * base && gasItem.getGas(stack).amount == 4 * base && gasItem.getRate(stack) == 4 * rate);
    }

    /** Mending fills an empty Hohlraum with its own fuel, which a filled one keeps. */
    private static void checkHohlraum(IGasItem item, Gas fuel) {
        ItemStack stack = new ItemStack((Item) item);
        for (int i = 0; i < 2; i++) {
            int before = item.getGas(stack) == null ? 0 : item.getGas(stack).amount;
            double took = EnchantmentEffect.recharge(stack, 1);
            GasStack gas = item.getGas(stack);
            check(item.getClass().getSimpleName() + " of " + before + " mB takes " + took + " XP to hold " + (gas == null ? 0 : gas.amount + " mB of " + gas.getGas().getName()),
                    gas != null && gas.amount == Math.min(before + MekanismTweaks.fluidPerXp, item.getMaxGas(stack)) && gas.getGas() == fuel);
        }
    }

    /** Of 1000 uses with so much Unbreaking, all are spared, or the 40% that vanilla spares of armor's. */
    private static void checkUse(ItemStack stack, Gas gas, Consumer<ItemStack> use) {
        for (int level : new int[]{0, 32000}) {
            if (level > 0) enchant(stack, Enchantments.UNBREAKING, level);
            while (GasInventorySlot.insertGas(stack, new GasStack(gas, 1000000), true) > 0) ;
            int uses = 1000, before = GasInventorySlot.getContainedGas(stack, gas).amount;
            for (int i = 0; i < uses; i++) use.accept(stack);
            GasStack left = GasInventorySlot.getContainedGas(stack, gas);
            int used = before - (left == null ? 0 : left.amount), expected = level == 0 ? Math.min(before, uses) : stack.getItem() instanceof ItemArmor ? uses * 6 / 10 : 0;
            check(stack.getItem().getClass().getSimpleName() + " of " + before + " mB uses " + used + " in " + uses + " uses with Unbreaking " + level, Math.abs(used - expected) <= (level == 0 || expected == 0 ? 0 : 60));
        }
    }

    /** A Hohlraum with Holding is ready with as much as one without. */
    private static void checkHohlraumHolding(IGasItem item, Gas fuel, Predicate<ItemStack> ready) {
        ItemStack stack = new ItemStack((Item) item);
        int base = item.getMaxGas(stack);
        stack.addEnchantment(CoreEnchantments.holding, 2);
        check(item.getClass().getSimpleName() + " takes Holding", EnchantmentEffect.canHold(stack));
        GasInventorySlot.insertGas(stack, new GasStack(fuel, base), true);
        while (item.getGas(stack).amount < base) GasInventorySlot.insertGas(stack, new GasStack(fuel, base - item.getGas(stack).amount), true);
        boolean early = ready.test(stack);
        while (GasInventorySlot.insertGas(stack, new GasStack(fuel, 1000000), true) > 0) ;
        check(item.getClass().getSimpleName() + " holds " + item.getGas(stack).amount + " with Holding II and " + base + " without, and is " + (early ? "" : "not ") + "ready with that",
                item.getGas(stack).amount == 16 * base && early && ready.test(stack));
    }

    private static void checkSuit(Item item, ModuleData<?> unit, Gas gas) {
        ItemStack stack = new ItemStack(item);
        ((IModuleContainerItem) item).addModule(stack, unit);
        int base = GasInventorySlot.getTankCapacity(stack, 0);
        stack.addEnchantment(CoreEnchantments.holding, 2);
        int held = GasInventorySlot.getTankCapacity(stack, 0);
        check(item.getClass().getSimpleName() + " holds " + held + " with Holding II and " + base + " without", base > 0 && held == 16 * base);
    }

}
