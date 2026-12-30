// devtest: with Mixins

import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.ModPresence;
import mekanism.api.gas.GasStack;
import mekanism.common.item.ItemAtomicDisassembler;
import mekanism.common.item.ItemJetpack;
import mekanism.common.MekanismFluids;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentThorns;
import net.minecraft.entity.ai.attributes.AttributeMap;
import net.minecraft.entity.ai.attributes.IAttribute;
import net.minecraft.entity.ai.attributes.IAttributeInstance;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityArmorStand;
import net.minecraft.init.Enchantments;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.DamageSource;
import net.minecraft.util.NonNullList;
import net.minecraftforge.common.ISpecialArmor.ArmorProperties;
import shadows.ench.enchantments.EnchantmentNatureBless;
import shadows.ench.enchantments.EnchantmentTempting;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.Random;

/** Durability other mods take is paid in energy or gas, 200 J or 5 mB a point, but not for damage, which Mekanism's armor absorbs by itself. */
public class DurabilityCostCheck {

    static int fails;

    static class Wearer extends EntityArmorStand {

        NonNullList<ItemStack> armor;
        Random random;

        Wearer() { super(null); }

        @Override public Random getRNG() { return random; }
        @Override public Iterable<ItemStack> getArmorInventoryList() { return armor; }
        @Override public int getTotalArmorValue() { return 3; }
        @Override public IAttributeInstance getEntityAttribute(IAttribute attribute) { return new AttributeMap().registerAttribute(attribute); }

    }

    public static void main(String[] args) throws Exception {
        Machines.setUp();
        Field mods = ModPresence.class.getDeclaredField("mods");
        mods.setAccessible(true);
        mods.set(null, Collections.singleton("apotheosis"));
        MekanismTweaks.energyPerXp = 400;
        MekanismTweaks.fluidPerXp = 10;
        MekanismTweaks.enableUnbreaking = true;
        Wearer wearer = wearer();

        ItemAtomicDisassembler item = new ItemAtomicDisassembler();
        ItemStack tool = charged(item, 10_000);
        tool.damageItem(3, wearer);
        check("3 durability is 600 J (" + item.getEnergy(tool) + ")", item.getEnergy(tool) == 9400);
        tool.attemptDamageItem(1, wearer.getRNG(), null);
        check("Taken directly, as by Cyclic's Excavation, 1 is 200 J (" + item.getEnergy(tool) + ")", item.getEnergy(tool) == 9200);
        tool.damageItem(100, wearer);
        check("More than it holds empties it, and it does not break", item.getEnergy(tool) == 0 && tool.getCount() == 1);

        ItemStack unbreaking = charged(item, 1_000_000);
        unbreaking.addEnchantment(Enchantments.UNBREAKING, 1);
        for (int i = 0; i < 4000; i++) unbreaking.damageItem(1, wearer);
        double share = (1_000_000 - item.getEnergy(unbreaking)) / (4000 * 200);
        check("Unbreaking I spares half of it, once (" + share + " paid)", Math.abs(share - 0.5) < 0.05);

        ItemJetpack jetpackItem = new ItemJetpack();
        ItemStack jetpack = new ItemStack(jetpackItem);
        jetpackItem.setGas(jetpack, new GasStack(MekanismFluids.Hydrogen, 100));
        jetpack.damageItem(3, wearer);
        check("3 durability is 15 mB (" + jetpackItem.getGas(jetpack).amount + ")", jetpackItem.getGas(jetpack).amount == 85);

        Method thorns = EnchantmentThorns.class.getDeclaredMethod("damageArmor", ItemStack.class, int.class, EntityLivingBase.class);
        thorns.setAccessible(true);
        wearer.armor.set(2, jetpack);
        thorns.invoke(Enchantments.THORNS, jetpack, 1, wearer);
        check("Thorns uses Jetpack's gas (" + jetpackItem.getGas(jetpack).amount + ")", jetpackItem.getGas(jetpack).amount == 80);

        ItemStack boots = new ItemStack(Items.DIAMOND_BOOTS);
        NonNullList<ItemStack> armor = NonNullList.withSize(4, ItemStack.EMPTY);
        armor.set(0, boots);
        armor.set(2, jetpack);
        ArmorProperties.applyArmor(wearer, armor, DamageSource.CACTUS, 20);
        check("Damage wears vanilla's armor (" + boots.getItemDamage() + "), not Jetpack's gas (" + jetpackItem.getGas(jetpack).amount + ")",
                boots.getItemDamage() > 0 && jetpackItem.getGas(jetpack).amount == 80);

        ItemStack pickaxe = new ItemStack(Items.DIAMOND_PICKAXE);
        pickaxe.damageItem(3, wearer);
        check("Others wear as before", pickaxe.getItemDamage() == 3);

        for (Enchantment enchantment : new Enchantment[]{new EnchantmentTempting(), new EnchantmentNatureBless()}) {
            check(enchantment.getClass().getSimpleName() + " goes on a hoe, on Atomic Disassembler, and not on a pickaxe", enchantment.canApply(new ItemStack(Items.DIAMOND_HOE)) && !enchantment.canApply(pickaxe)
                    && enchantment.canApply(tool) && enchantment.canApplyAtEnchantingTable(tool));
        }
        System.exit(fails == 0 ? 0 : 1);
    }

    private static Wearer wearer() throws Exception {
        Field theUnsafe = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
        theUnsafe.setAccessible(true);
        Wearer wearer = (Wearer) ((sun.misc.Unsafe) theUnsafe.get(null)).allocateInstance(Wearer.class);
        wearer.armor = NonNullList.withSize(4, ItemStack.EMPTY);
        wearer.random = new Random(1);
        return wearer;
    }

    private static ItemStack charged(ItemAtomicDisassembler item, double energy) {
        ItemStack stack = new ItemStack(item);
        item.setEnergy(stack, energy);
        return stack;
    }

    private static void check(String name, boolean ok) {
        System.out.println((ok ? "ok   " : "FAIL ") + name);
        if (!ok) fails++;
    }

}
