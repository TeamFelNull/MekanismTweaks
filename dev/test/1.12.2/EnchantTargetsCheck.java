// devtest: with Mixins

import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import mekanism.common.item.ItemAtomicDisassembler;
import mekanism.common.item.ItemBlockEnergyCube;
import mekanism.common.item.ItemBlockGasTank;
import mekanism.common.item.ItemEnergized;
import mekanism.common.item.ItemGasMask;
import mekanism.common.item.ItemGaugeDropper;
import mekanism.common.item.ItemJetpack;
import mekanism.common.item.ItemRobit;
import mekanism.generators.common.item.ItemBlockGenerator;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.init.Blocks;
import net.minecraft.init.Enchantments;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

import java.lang.reflect.Method;

/** Which of Mekanism's things take enchantments, with the Mixins applied: by their types, not by name; generators none; Mending on storages only by AllowMending*Storage. */
public class EnchantTargetsCheck {

    static int fails;

    public static void main(String[] args) throws Exception {
        Machines.setUp();
        MekanismTweaks.enableUnbreaking = true;
        MekanismTweaks.enableMending = true;
        MekanismTweaks.enableHolding = true;

        Item tablet = new ItemEnergized(1_000_000);
        Item disassembler = new ItemAtomicDisassembler();
        Item robit = new ItemRobit();
        Item jetpack = new ItemJetpack();
        Item gasMask = new ItemGasMask();
        Item dropper = new ItemGaugeDropper();
        Item cube = new ItemBlockEnergyCube(Blocks.STONE);
        Item gasTank = new ItemBlockGasTank(Blocks.STONE);
        Item generator = new ItemBlockGenerator(Blocks.STONE);

        check("Energy Tablet at the enchanting table", table(tablet), true);
        check("Robit at the enchanting table", table(robit), true);
        check("Gas Mask at the enchanting table", table(gasMask), true);
        check("Gauge Dropper at the enchanting table", table(dropper), true);
        check("Generator at the enchanting table", table(generator), false);
        check("Generator takes Unbreaking at the anvil", anvil(generator, Enchantments.UNBREAKING), false);
        check("Generator takes Mending at the anvil", anvil(generator, Enchantments.MENDING), false);

        check("Energy Tablet takes Unbreaking", anvil(tablet, Enchantments.UNBREAKING), true);
        check("Robit takes Unbreaking", anvil(robit, Enchantments.UNBREAKING), true);
        check("Jetpack takes Unbreaking", anvil(jetpack, Enchantments.UNBREAKING), true);
        check("Gas Mask takes Unbreaking", anvil(gasMask, Enchantments.UNBREAKING), false);
        check("Gauge Dropper takes Unbreaking", anvil(dropper, Enchantments.UNBREAKING), false);
        check("Energy Cube takes Unbreaking", anvil(cube, Enchantments.UNBREAKING), false);

        check("Energy Tablet takes Holding", canHold(tablet), true);
        check("Robit takes Holding", canHold(robit), true);
        check("Gas Mask takes Holding", canHold(gasMask), false);

        MekanismTweaks.allowMendingEnergyStorage = false;
        MekanismTweaks.allowMendingFluidStorage = false;
        check("Mending on Atomic Disassembler", anvil(disassembler, Enchantments.MENDING), true);
        check("Mending on Robit", anvil(robit, Enchantments.MENDING), true);
        check("Mending on Jetpack", anvil(jetpack, Enchantments.MENDING), true);
        check("Mending on Energy Tablet, energy storages not allowed", anvil(tablet, Enchantments.MENDING), false);
        check("Mending on Energy Cube, energy storages not allowed", anvil(cube, Enchantments.MENDING), false);
        check("Mending on Gauge Dropper, fluid storages not allowed", anvil(dropper, Enchantments.MENDING), false);
        check("Mending on Gas Tank, fluid storages not allowed", anvil(gasTank, Enchantments.MENDING), false);

        MekanismTweaks.allowMendingEnergyStorage = true;
        MekanismTweaks.allowMendingFluidStorage = true;
        check("Mending on Energy Tablet, energy storages allowed", anvil(tablet, Enchantments.MENDING), true);
        check("Mending on Energy Cube, energy storages allowed", anvil(cube, Enchantments.MENDING), true);
        check("Mending on Gauge Dropper, fluid storages allowed", anvil(dropper, Enchantments.MENDING), true);
        check("Mending on Gas Tank, fluid storages allowed", anvil(gasTank, Enchantments.MENDING), true);
        check("Mending on Generator, storages allowed", anvil(generator, Enchantments.MENDING), false);

        System.exit(fails == 0 ? 0 : 1);
    }

    static boolean table(Item item) {
        ItemStack stack = new ItemStack(item);
        return stack.isItemEnchantable() && item.getItemEnchantability(stack) > 0;
    }

    static boolean anvil(Item item, Enchantment enchantment) {
        return enchantment.canApply(new ItemStack(item));
    }

    static boolean canHold(Item item) throws Exception {
        Method canHold = EnchantmentEffect.class.getDeclaredMethod("canHold", ItemStack.class); // Holding is CoFH Core's, not registered out of the game.
        canHold.setAccessible(true);
        return (boolean) canHold.invoke(null, new ItemStack(item));
    }

    static void check(String name, boolean value, boolean expected) {
        boolean ok = value == expected;
        System.out.println((ok ? "ok   " : "FAIL ") + name + ": " + value);
        if (!ok) fails++;
    }

}
