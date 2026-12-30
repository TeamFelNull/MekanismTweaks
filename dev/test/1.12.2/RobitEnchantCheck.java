// devtest: with Mixins

import cofh.core.enchantment.EnchantmentHolding;
import cofh.core.init.CoreEnchantments;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.ModPresence;
import dev.felnull.mekanismtweaks.enchant.Robit;
import mekanism.common.entity.EntityRobit;
import mekanism.common.item.ItemRobit;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.init.Blocks;
import net.minecraft.init.Enchantments;
import net.minecraft.init.Items;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.util.DamageSource;
import net.minecraft.world.World;
import net.minecraft.world.WorldProviderSurface;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import net.minecraftforge.registries.ForgeRegistry;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** Robit's enchantments with the Mixins applied: from its item onto the placed Robit and back, armor's read by vanilla, Holding, Unbreaking and Efficiency's furnace. */
public class RobitEnchantCheck {

    static int fails;

    @SuppressWarnings("unchecked")
    public static void main(String[] args) throws Exception {
        Machines.setUp();
        Field mods = ModPresence.class.getDeclaredField("mods"); // CoFH Core's Holding, which MixinPlugin reads once.
        mods.setAccessible(true);
        mods.set(null, Collections.singleton("cofhcore"));
        CoreEnchantments.holding = new EnchantmentHolding("mekanismtweaks:dev_holding");
        ((ForgeRegistry<Enchantment>) ForgeRegistries.ENCHANTMENTS).unfreeze(); // Stacks keep enchantments by their registry ids.
        ForgeRegistries.ENCHANTMENTS.register(CoreEnchantments.holding);
        MekanismTweaks.enableHolding = true;
        MekanismTweaks.enableUnbreaking = true;

        ItemRobit item = new ItemRobit();
        check("Robit takes Protection", Enchantments.PROTECTION.canApply(new ItemStack(item)));
        check("Robit takes Frost Walker", Enchantments.FROST_WALKER.canApply(new ItemStack(item)));
        check("Robit takes Efficiency", Enchantments.EFFICIENCY.canApply(new ItemStack(item)));
        check("Robit does not take Sharpness", !Enchantments.SHARPNESS.canApply(new ItemStack(item)));

        ItemStack stack = new ItemStack(item);
        Map<Enchantment, Integer> placed = new LinkedHashMap<>();
        placed.put(Enchantments.PROTECTION, 4);
        placed.put(Enchantments.FROST_WALKER, 2);
        placed.put(Enchantments.EFFICIENCY, 3);
        placed.put(Enchantments.UNBREAKING, 30000); // As a short, which ItemStack.addEnchantment cuts to a byte.
        placed.put(CoreEnchantments.holding, 2);
        EnchantmentHelper.setEnchantments(placed, stack);

        World world = (World) Machines.unsafe.allocateInstance(Machines.TestWorld.class);
        Field provider = World.class.getDeclaredField("provider");
        provider.setAccessible(true);
        provider.set(world, new WorldProviderSurface());
        EntityRobit robit = new EntityRobit(world);
        Robit.equip(robit, stack);
        check("Protection IV on the chest, read as armor", EnchantmentHelper.getEnchantmentModifierDamage(robit.getArmorInventoryList(), DamageSource.GENERIC) == 4);
        check("Frost Walker II on the feet", EnchantmentHelper.getMaxEnchantmentLevel(Enchantments.FROST_WALKER, robit) == 2
                && EnchantmentHelper.getEnchantmentLevel(Enchantments.FROST_WALKER, robit.getItemStackFromSlot(EntityEquipmentSlot.FEET)) == 2);
        check("the rest in the main hand", EnchantmentHelper.getEnchantments(robit.getHeldItemMainhand()).size() == 3);
        double speed = robit.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).getAttributeValue();
        check("Efficiency III walks 1.6 times as fast (" + speed + ")", Math.abs(speed - 0.3 * 1.6) < 1e-9);

        robit.setEnergy(1e9);
        check("Holding II: 16 times the energy (" + robit.getEnergy() + ")", robit.getEnergy() == 1_600_000);
        robit.setEnergy(1_000_000);
        Method hurt = EntityRobit.class.getDeclaredMethod("damageEntity", DamageSource.class, float.class);
        hurt.setAccessible(true);
        for (int hit = 0; hit < 100; hit++) hurt.invoke(robit, DamageSource.GENERIC, 1f);
        check("Unbreaking spares the energy hits take (" + robit.getEnergy() + ")", robit.getEnergy() >= 999_000);
        EntityRobit plain = new EntityRobit(world);
        plain.setEnergy(100_000);
        for (int hit = 0; hit < 10; hit++) hurt.invoke(plain, DamageSource.GENERIC, 1f);
        check("without Unbreaking, 1000 J a hit (" + plain.getEnergy() + ")", plain.getEnergy() == 90_000);
        robit.inventory.set(28, new ItemStack(Blocks.IRON_ORE, 16));
        robit.inventory.set(29, new ItemStack(Items.COAL, 2));
        Robit.Furnace furnace = (Robit.Furnace) robit;
        check("Efficiency III: 11 furnace ticks a tick", Robit.furnaceTicks(robit) == 11);
        Robit.runFurnace(furnace, 2000);
        check("2000 furnace ticks smelt 10 (" + robit.inventory.get(30).getCount() + ")", robit.inventory.get(30).getCount() == 10);
        check("on 2 coal, as a furnace (" + robit.inventory.get(29).getCount() + " left, " + furnace.nin$getBurnTime() + " burning)",
                robit.inventory.get(29).isEmpty() && furnace.nin$getBurnTime() == 1200);
        Robit.runFurnace(furnace, 100000);
        check("all 16 smelted while the coal lasts (" + robit.inventory.get(30).getCount() + ")", robit.inventory.get(30).getCount() == 16);

        ItemStack dropped = new ItemStack(item);
        Robit.unequip(robit, dropped);
        check("the item gets the enchantments back", EnchantmentHelper.getEnchantments(dropped).equals(placed));

        System.exit(fails == 0 ? 0 : 1);
    }

    static void check(String name, boolean ok) {
        System.out.println((ok ? "ok   " : "FAIL ") + name);
        if (!ok) fails++;
    }

}
