// devtest: with Mixins

import codechicken.lib.data.MCDataInput;
import com.brandon3055.brandonscore.blocks.TileInventoryBase;
import com.brandon3055.draconicevolution.blocks.tileentity.TileDissEnchanter;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import mekanism.common.MekanismModules;
import mekanism.common.content.gear.Module;
import mekanism.common.content.gear.ModuleConfigItem;
import mekanism.common.item.ItemMekaTool;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.player.PlayerCapabilities;
import net.minecraft.init.Enchantments;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.NonNullList;

import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.Collections;
import java.util.Map;

/** Machines that take enchantments off get what was put on modular gear, and never the modules' levels. */
public class DisenchanterCheck extends Gear {

    private static ItemMekaTool item;

    @SuppressWarnings("unchecked")
    public static void main(String[] args) throws Exception {
        setUp();
        item = new ItemMekaTool();
        kept(new ItemStack(item));
        MekanismTweaks.allowAdditiveEnchantModularGear = true;

        ItemStack tool = tool(3);
        enchant(tool, Enchantments.FORTUNE, 3);
        check("Fortune III and 3 units: 6", fortune(tool) == 6);
        checkTaken("A book and units, by the enchantments", tool, takeAll(tool));

        tool = tool(3);
        enchant(tool, Enchantments.FORTUNE, 3);
        checkTaken("A book and units, by Draconic Evolution's", tool, takeByTag(tool));

        tool = tool(3);
        check("Units alone: unenchanted, nothing to take (" + takeAll(tool) + ")", !tool.isItemEnchanted() && takeAll(tool).isEmpty() && takeByTag(tool).isEmpty() && fortune(tool) == 3);

        tool = kept(tool(3), 3);
        check("Kept from Mekanism with 3 units at work: Fortune 3, unenchanted", fortune(tool) == 3 && !tool.isItemEnchanted() && takeByTag(tool).isEmpty());
        item.removeModule(tool, MekanismModules.FORTUNE_UNIT);
        check("One of them removed leaves 2", fortune(tool) == 2 && !tool.isItemEnchanted());
        tool = kept(tool(3), 6);
        check("Kept with a book's Fortune III in the 6: the book's is its own", fortune(tool) == 6 && EnchantmentHelper.getEnchantments(tool).get(Enchantments.FORTUNE) == 3);
        ItemStack off = tool(3);
        ((Module<?>) item.getModule(off, MekanismModules.FORTUNE_UNIT)).setDisabledForce(false);
        off = kept(off, 3);
        check("Kept with the units off: Fortune III is its own", fortune(off) == 3 && EnchantmentHelper.getEnchantments(off).get(Enchantments.FORTUNE) == 3);
        for (ModuleConfigItem<?> setting : ((Module<?>) item.getModule(off, MekanismModules.FORTUNE_UNIT)).getConfigItems())
            if (setting.getName().equals(Module.ENABLED_KEY)) ((ModuleConfigItem<Boolean>) setting).set(true);
        check("The units on again add theirs (" + fortune(off) + ")", fortune(off) == 6);
        ItemStack again = kept(tool);
        check("Kept once more, nothing changes", ItemStack.areItemStacksEqual(tool, again));

        item.addModule(tool, MekanismModules.FORTUNE_UNIT);
        MekanismTweaks.allowAdditiveEnchantModularGear = false;
        again = kept(tool);
        check("With the option off: the higher of the book's 3 and the units' 4 (" + fortune(again) + "), the book's kept", fortune(again) == 4 && EnchantmentHelper.getEnchantments(again).get(Enchantments.FORTUNE) == 3);
        item.removeModule(again, MekanismModules.FORTUNE_UNIT);
        item.removeModule(again, MekanismModules.FORTUNE_UNIT);
        check("With 2 units, the book's 3 (" + fortune(again) + ")", fortune(again) == 3);
        ItemStack first = kept(tool(3), 3);
        check("From Mekanism with the option off: 3, unenchanted", fortune(first) == 3 && !first.isItemEnchanted());
        MekanismTweaks.allowAdditiveEnchantModularGear = true;
        check("And on again: 5 with the 2 units", fortune(again) == 5);

        System.exit(fails == 0 ? 0 : 1);
    }

    private static ItemStack tool(int units) {
        ItemStack tool = new ItemStack(item);
        for (int i = 0; i < units; i++) item.addModule(tool, MekanismModules.FORTUNE_UNIT);
        return tool;
    }

    /** The tool as the world has it from without MekanismTweaks, all the levels on itself. */
    private static ItemStack kept(ItemStack tool, int level) {
        ItemStack written = new ItemStack(Items.STICK);
        written.addEnchantment(Enchantments.FORTUNE, level);
        NBTTagCompound tag = tool.getTagCompound().copy();
        tag.removeTag("MekanismTweaksModuleEnchantments");
        tag.setTag("ench", written.getEnchantmentTagList());
        NBTTagCompound nbt = tool.serializeNBT();
        nbt.setTag("tag", tag);
        return new ItemStack(nbt);
    }

    private static int fortune(ItemStack stack) {
        return EnchantmentHelper.getEnchantmentLevel(Enchantments.FORTUNE, stack);
    }

    private static void checkTaken(String name, ItemStack tool, Map<Enchantment, Integer> taken) {
        check(name + ": the book is Fortune III (" + taken + ")", taken.equals(Collections.singletonMap(Enchantments.FORTUNE, 3)));
        check(name + ": the units' 3 stays, with nothing more to take", fortune(tool) == 3 && !tool.isItemEnchanted());
        ((Module<?>) item.getModule(tool, MekanismModules.FORTUNE_UNIT)).setDisabledForce(false);
        check(name + ": none with the units disabled", fortune(tool) == 0);
        item.removeModule(tool, MekanismModules.FORTUNE_UNIT);
        item.addModule(tool, MekanismModules.FORTUNE_UNIT);
        check(name + ": units put back give nothing to take", !tool.isItemEnchanted() && EnchantmentHelper.getEnchantments(tool).isEmpty());
    }

    /** As Cyclic's Unchant Pylon takes them. */
    private static Map<Enchantment, Integer> takeAll(ItemStack stack) {
        Map<Enchantment, Integer> enchantments = EnchantmentHelper.getEnchantments(stack);
        ItemStack book = new ItemStack(Items.ENCHANTED_BOOK);
        EnchantmentHelper.setEnchantments(enchantments, book);
        EnchantmentHelper.setEnchantments(Collections.emptyMap(), stack);
        return EnchantmentHelper.getEnchantments(book);
    }

    /** Through Draconic Evolution's Disenchanter, which reads and removes the tag itself. */
    @SuppressWarnings("unchecked")
    private static Map<Enchantment, Integer> takeByTag(ItemStack stack) throws Exception {
        TileDissEnchanter tile = (TileDissEnchanter) unsafe.allocateInstance(TileDissEnchanter.class);
        NonNullList<ItemStack> slots = NonNullList.withSize(3, ItemStack.EMPTY);
        slots.set(0, stack);
        slots.set(1, new ItemStack(Items.BOOK, 2));
        Field stacks = TileInventoryBase.class.getDeclaredField("inventoryStacks"), limit = TileInventoryBase.class.getDeclaredField("stackLimit");
        stacks.setAccessible(true);
        stacks.set(tile, slots);
        limit.setAccessible(true);
        limit.setInt(tile, 64);
        EntityPlayerMP player = (EntityPlayerMP) unsafe.allocateInstance(EntityPlayerMP.class);
        player.capabilities = new PlayerCapabilities();
        player.capabilities.isCreativeMode = true;
        MCDataInput fortune = (MCDataInput) Proxy.newProxyInstance(DisenchanterCheck.class.getClassLoader(), new Class[]{MCDataInput.class}, (proxy, method, arguments) -> Enchantment.getEnchantmentID(Enchantments.FORTUNE));
        tile.receivePacketFromClient(fortune, player, 0);
        return EnchantmentHelper.getEnchantments(slots.get(2));
    }

}
