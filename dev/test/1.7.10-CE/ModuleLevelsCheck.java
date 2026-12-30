// devtest: with Mixins

import cpw.mods.fml.common.Loader;
import cpw.mods.fml.relauncher.FMLInjectionData;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.ModPresence;
import dev.felnull.mekanismtweaks.module.EnchantingUnits;
import mekanism.mekasuit.api.gear.ModuleTarget;
import mekanism.mekasuit.common.content.gear.MekaSuitModules;
import mekanism.mekasuit.common.content.gear.ModuleContainer;
import mekanism.mekasuit.common.integration.EtFuturumFrostWalkerCompat;
import mekanism.mekasuit.common.item.ItemMekaSuitArmor;
import mekanism.mekasuit.common.item.ItemMekaTool;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.launchwrapper.Launch;
import net.minecraft.nbt.NBTTagCompound;
import sun.misc.Unsafe;

import java.lang.reflect.Field;
import java.nio.file.Files;
import java.util.Collections;

/** The levels of the units and the gear's own, for gear from without MekanismTweaks and with AllowAdditiveEnchantModularGear off. */
public class ModuleLevelsCheck {

    private static int fails;

    public static void main(String[] args) throws Exception {
        Launch.minecraftHome = Files.createTempDirectory("mekanismtweaks-devtest").toFile();
        set(FMLInjectionData.class, "minecraftHome", Launch.minecraftHome);
        set(ModPresence.class, "mods", Collections.singleton("mekanismmekasuit"));
        Field theUnsafe = Unsafe.class.getDeclaredField("theUnsafe");
        theUnsafe.setAccessible(true);
        set(Loader.class, "instance", ((Unsafe) theUnsafe.get(null)).allocateInstance(Loader.class));
        Enchantment frostWalker = Enchantment.featherFalling; // In place of Et Futurum Requiem's.
        set(EtFuturumFrostWalkerCompat.class, "frostWalker", frostWalker);
        MekanismTweaks.maxFortune = MekanismTweaks.maxFrostWalker = 16;

        MekanismTweaks.allowAdditiveEnchantModularGear = true;
        ItemStack fullBoots = new ItemStack(new ItemMekaSuitArmor("MekaSuitBoots", "MekaSuitBoots", 3));
        ModuleContainer fullWalker = ModuleContainer.fromStack(fullBoots, ModuleTarget.BOOTS);
        fullWalker.install(MekaSuitModules.FROST_WALKER_UNIT, 16);
        fullWalker.save(fullBoots);
        EtFuturumFrostWalkerCompat.synchronize(fullBoots, fullWalker.get(MekaSuitModules.FROST_WALKER_UNIT));
        check("Frost Walker accepts and applies 16 units", EnchantingUnits.frostWalker(fullBoots) == 16 && level(fullBoots, frostWalker) == 16);
        ItemStack tool = new ItemStack(new ItemMekaTool()), boots = new ItemStack(new ItemMekaSuitArmor("MekaSuitBoots", "MekaSuitBoots", 3));
        ModuleContainer fortune = ModuleContainer.fromStack(tool, ModuleTarget.MEKA_TOOL), walker = ModuleContainer.fromStack(boots, ModuleTarget.BOOTS);
        fortune.install(MekaSuitModules.FORTUNE_UNIT, 3);
        fortune.save(tool);
        walker.install(MekaSuitModules.FROST_WALKER_UNIT, 3);
        walker.save(boots);
        NBTTagCompound grant = new NBTTagCompound(), written = (NBTTagCompound) boots.getTagCompound().copy(); // As Mekanism CE has a book's 2 under its units' 3.
        grant.setShort("id", (short) frostWalker.effectId);
        grant.setShort("lvl", (short) 3);
        grant.setShort("original", (short) 2);
        written.setTag("MekaSuitFrostWalker", grant);
        ItemStack enchanted = new ItemStack(new Item());
        enchanted.addEnchantment(frostWalker, 3);
        enchanted.getEnchantmentTagList().getCompoundTagAt(0).setBoolean("MekaSuitFrostWalker", true);
        written.setTag("ench", enchanted.getEnchantmentTagList());
        boots.setTagCompound(written);
        check("Kept boots: the book's 2 their own, 5 at work", own(boots, frostWalker) == 2 && level(boots, frostWalker) == 5);
        ItemStack kept = kept(tool, 3);
        check("Kept tool with the units on: Fortune 3, unenchanted", level(kept, Enchantment.fortune) == 3 && !kept.isItemEnchanted());
        kept = kept(tool, 5);
        check("Kept tool with 2 more levels: 2 its own", level(kept, Enchantment.fortune) == 5 && own(kept, Enchantment.fortune) == 2);

        MekanismTweaks.allowAdditiveEnchantModularGear = false;
        EtFuturumFrostWalkerCompat.synchronize(boots, walker.get(MekaSuitModules.FROST_WALKER_UNIT));
        check("The option off: the higher, the units' 3", level(boots, frostWalker) == 3 && own(boots, frostWalker) == 2);
        EtFuturumFrostWalkerCompat.synchronize(boots, null);
        check("Without the units, the book's 2", level(boots, frostWalker) == 2);

        MekanismTweaks.allowAdditiveEnchantModularGear = true;
        fortune.setEnabled(MekaSuitModules.FORTUNE_UNIT, false);
        fortune.save(tool);
        kept = kept(tool, 3);
        check("Kept tool with the units off: Fortune 3 its own", level(kept, Enchantment.fortune) == 3 && own(kept, Enchantment.fortune) == 3);
        System.exit(fails == 0 ? 0 : 1);
    }

    private static ItemStack kept(ItemStack stack, int fortune) {
        ItemStack written = new ItemStack(new Item());
        written.addEnchantment(Enchantment.fortune, fortune);
        NBTTagCompound tag = (NBTTagCompound) stack.getTagCompound().copy();
        tag.removeTag("MekanismTweaksModuleEnchantments");
        tag.setTag("ench", written.getEnchantmentTagList());
        ItemStack kept = new ItemStack(stack.getItem());
        kept.setTagCompound(tag);
        return kept;
    }

    private static int level(ItemStack stack, Enchantment enchantment) {
        return EnchantmentHelper.getEnchantmentLevel(enchantment.effectId, stack);
    }

    private static int own(ItemStack stack, Enchantment enchantment) {
        Object level = EnchantmentHelper.getEnchantments(stack).get(enchantment.effectId);
        return level == null ? 0 : (Integer) level;
    }

    private static void set(Class<?> owner, String name, Object value) throws Exception {
        Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        field.set(null, value);
    }

    private static void check(String what, boolean ok) {
        System.out.println((ok ? "ok   " : "FAIL ") + what);
        if (!ok) fails++;
    }

}
