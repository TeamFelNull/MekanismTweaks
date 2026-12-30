// devtest: with Mixins

import cofh.core.enchantment.EnchantmentHolding;
import cofh.core.init.CoreEnchantments;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.ModPresence;
import mekanism.ultimate.common.UltimateFluids;
import mekanism.ultimate.common.item.ItemCanteen;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.PlayerCapabilities;
import net.minecraft.init.Enchantments;
import net.minecraft.item.ItemStack;
import net.minecraft.util.FoodStats;
import net.minecraft.world.World;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import sun.misc.Unsafe;

import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.HashSet;

/** The Canteen, whose paste is a liquid, spares it with Unbreaking and holds more with Holding. */
public class CanteenCheck {

    static int fails;

    public static void main(String[] args) throws Exception {
        Machines.setUp();
        Field mods = ModPresence.class.getDeclaredField("mods");
        mods.setAccessible(true);
        mods.set(null, new HashSet<>(Arrays.asList("cofhcore", "mekanismultimate")));
        MekanismTweaks.enableHolding = MekanismTweaks.enableUnbreaking = EnchantmentHolding.enable = true;
        CoreEnchantments.holding = new EnchantmentHolding("mekanismtweaks:dev_holding");
        ForgeRegistries.ENCHANTMENTS.register(CoreEnchantments.holding);
        FluidRegistry.registerFluid(UltimateFluids.NutritionalPaste);
        ItemCanteen item = new ItemCanteen();
        ItemStack plain = new ItemStack(item), enchanted = new ItemStack(item);
        check("Takes Unbreaking", Enchantments.UNBREAKING.canApply(plain) && item.isEnchantable(plain));
        check("Takes Holding", CoreEnchantments.holding.canApply(plain));

        int base = item.getCapacity(plain);
        enchanted.addEnchantment(Enchantments.UNBREAKING, 30000);
        enchanted.addEnchantment(CoreEnchantments.holding, 1);
        check("Holds " + item.getCapacity(enchanted) + " with Holding I and " + base + " without", item.getCapacity(enchanted) == 4 * base);
        FluidStack paste = new FluidStack(UltimateFluids.NutritionalPaste, 4 * base);
        int rate = item.fill(plain.copy(), paste, true);
        check("Takes " + item.fill(enchanted.copy(), paste, true) + " at once with Holding I and " + rate + " without", item.fill(enchanted.copy(), paste, false) == Math.min(4 * rate, 4 * base));

        check("Drinking uses paste without Unbreaking", drink(item, plain, base) > 0);
        check("Drinking uses none with it", drink(item, enchanted, base) == 0);
        System.exit(fails == 0 ? 0 : 1);
    }

    private static int drink(ItemCanteen item, ItemStack stack, int amount) throws Exception {
        item.setFluid(stack, amount);
        Field field = Unsafe.class.getDeclaredField("theUnsafe");
        field.setAccessible(true);
        Unsafe unsafe = (Unsafe) field.get(null);
        Drinker player = (Drinker) unsafe.allocateInstance(Drinker.class);
        player.capabilities = new PlayerCapabilities();
        Field foods = EntityPlayer.class.getDeclaredField("foodStats");
        foods.setAccessible(true);
        FoodStats food = new FoodStats();
        food.setFoodLevel(10);
        foods.set(player, food);
        item.onItemUseFinish(stack, (World) unsafe.allocateInstance(Machines.TestWorld.class), player);
        check("It fed to " + food.getFoodLevel(), food.getFoodLevel() == 20);
        FluidStack left = item.getFluid(stack);
        return amount - (left == null ? 0 : left.amount);
    }

    static class Drinker extends EntityPlayer {

        private Drinker() { super(null, null); }

        @Override public boolean isSpectator() { return false; }

        @Override public boolean isCreative() { return false; }

    }

    static void check(String name, boolean ok) {
        System.out.println((ok ? "ok   " : "FAIL ") + name);
        if (!ok) fails++;
    }

}
