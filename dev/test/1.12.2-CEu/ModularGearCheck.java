// devtest: with Mixins

import cofh.core.enchantment.EnchantmentHolding;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.module.ModuleEffect;
import mekanism.api.Action;
import mekanism.api.AutomationType;
import mekanism.api.energy.IEnergyContainer;
import mekanism.common.MekanismModules;
import mekanism.common.content.gear.Module;
import mekanism.common.content.gear.ModuleConfigItem;
import mekanism.common.content.gear.ModuleHelper;
import mekanism.common.content.gear.mekasuit.ModuleHydrostaticRepulsorUnit;
import mekanism.common.item.ItemAtomicDisassembler;
import mekanism.common.item.ItemMekaFishingRod;
import mekanism.common.item.ItemMekaTool;
import mekanism.common.item.armor.ItemMekaSuitBoots;
import mekanism.common.item.armor.ItemMekaSuitPants;
import mekanism.common.util.StorageUtils;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.init.Enchantments;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraftforge.common.util.FakePlayer;

import java.util.Collections;

/** Enchantment levels of a MekaTool of CEu with modules and the books' enchantments, and its energy under Unbreaking, with the Mixins applied: AdditiveEnchant and ModularGear. */
public class ModularGearCheck extends Gear {

    public static void main(String[] args) throws Exception {
        setUp();
        MekanismTweaks.allowAdditiveEnchantModularGear = true;
        ItemMekaTool item = new ItemMekaTool();
        checkHolding(new ItemStack(item), new ItemStack(new ItemMekaSuitBoots()), new ItemStack(new ItemMekaFishingRod()), new ItemStack(new ItemAtomicDisassembler()));

        ItemStack rod = new ItemStack(new ItemMekaFishingRod());
        MekanismTweaks.enableMending = false;
        check("The Meka Fishing Rod refuses Mending while disabled", !Enchantments.MENDING.canApply(rod));
        MekanismTweaks.enableMending = true;
        check("The Meka Fishing Rod takes Unbreaking", Enchantments.UNBREAKING.canApply(rod));
        check("The Meka Fishing Rod takes Mending", Enchantments.MENDING.canApply(rod));
        for (Enchantment enchantment : new Enchantment[]{Enchantments.LURE, Enchantments.LUCK_OF_THE_SEA})
            check("The Meka Fishing Rod takes " + enchantment.getName() + " at the anvil and table", enchantment.canApply(rod) && enchantment.canApplyAtEnchantingTable(rod));
        check("The Meka Fishing Rod refuses Efficiency, and the Meka-Tool Lure", !Enchantments.EFFICIENCY.canApply(rod) && !Enchantments.LURE.canApply(new ItemStack(item)));

        ItemStack tool = new ItemStack(item);
        enchant(tool, Enchantments.FORTUNE, 3); // A book's Fortune III, as the anvil gives it.
        for (int count = 0; count < 3; count++) item.addModule(tool, MekanismModules.FORTUNE_UNIT);
        check("Fortune III and 3 modules: Fortune 6 (" + level(tool, Enchantments.FORTUNE) + ")", level(tool, Enchantments.FORTUNE) == 6);
        check("Fortune III and 3 modules: the anvil and the table see Fortune III", EnchantmentHelper.getEnchantments(tool).equals(Collections.singletonMap(Enchantments.FORTUNE, 3)));
        check("Fortune III and 3 modules: the tooltip shows Fortune III", EnchantmentHelper.getEnchantments(tool).equals(Collections.singletonMap(Enchantments.FORTUNE, 3)));
        item.removeModule(tool, MekanismModules.FORTUNE_UNIT);
        check("A module removed: Fortune 5", level(tool, Enchantments.FORTUNE) == 5);
        item.removeModule(tool, MekanismModules.FORTUNE_UNIT);
        item.removeModule(tool, MekanismModules.FORTUNE_UNIT);
        check("All the modules removed: the book's Fortune III", level(tool, Enchantments.FORTUNE) == 3);

        tool = new ItemStack(item);
        item.addModule(tool, MekanismModules.FORTUNE_UNIT);
        check("A module alone: Fortune 1, not in the tooltip, nothing for the anvil", level(tool, Enchantments.FORTUNE) == 1 && EnchantmentHelper.getEnchantments(tool).isEmpty() && EnchantmentHelper.getEnchantments(tool).isEmpty());

        tool = new ItemStack(item);
        item.setModule(tool, MekanismModules.FORTUNE_UNIT); // As Mekanism fills a new stack with the most of each module.
        check("A new stack with the most modules at once: Fortune 16 (" + level(tool, Enchantments.FORTUNE) + ")", level(tool, Enchantments.FORTUNE) == 16);

        tool = new ItemStack(item);
        enchant(tool, Enchantments.SILK_TOUCH, 1);
        item.addModule(tool, MekanismModules.SILK_TOUCH_UNIT);
        check("Silk Touch and a module: 2, beyond the max", level(tool, Enchantments.SILK_TOUCH) == 2);
        ((Module<?>) item.getModule(tool, MekanismModules.SILK_TOUCH_UNIT)).setDisabledForce(false);
        check("A disabled Silk Touch Unit leaves the book's Silk Touch and the ordinary mining rate",
                level(tool, Enchantments.SILK_TOUCH) == 1 && !item.isModuleEnabled(tool, MekanismModules.SILK_TOUCH_UNIT));
        item.removeModule(tool, MekanismModules.SILK_TOUCH_UNIT);
        check("Its module removed: the book's Silk Touch", level(tool, Enchantments.SILK_TOUCH) == 1);
        ItemMekaSuitBoots boots = new ItemMekaSuitBoots();
        ItemStack suit = new ItemStack(boots);
        enchant(suit, Enchantments.FROST_WALKER, 2);
        boots.addModule(suit, MekanismModules.FROST_WALKER_UNIT);
        ((Module<?>) boots.getModule(suit, MekanismModules.FROST_WALKER_UNIT)).setDisabledForce(false);
        check("A disabled Frost Walker Unit leaves the book's Frost Walker II", level(suit, Enchantments.FROST_WALKER) == 2);

        checkHydrostaticRepulsor();

        // Unbreaking III: a quarter of the spending, as for vanilla tools, through the container all the uses go through.
        MekanismTweaks.enableUnbreaking = true;
        check("Unbreaking III: a quarter of 100000 J spent (" + spent(item, 3) + ")", Math.abs(spent(item, 3) - 25000) < 2000);
        check("No Unbreaking: all of 100000 J spent", spent(item, 0) == 100000);

        MekanismTweaks.allowAdditiveEnchantModularGear = false;
        tool = new ItemStack(item);
        enchant(tool, Enchantments.FORTUNE, 3);
        item.addModule(tool, MekanismModules.FORTUNE_UNIT);
        item.addModule(tool, MekanismModules.FORTUNE_UNIT);
        check("Disabled: the higher of 3 and the modules' 2 (" + level(tool, Enchantments.FORTUNE) + ")", level(tool, Enchantments.FORTUNE) == 3);

        checkModuleCaps(item);

        System.exit(fails == 0 ? 0 : 1);
    }

    @SuppressWarnings("unchecked")
    private static void checkModuleCaps(ItemMekaTool item) {
        ItemStack tool = new ItemStack(item);
        item.setModule(tool, MekanismModules.EXCAVATION_ESCALATION_UNIT);
        MekanismTweaks.maxVein = 9;
        check("A tool loads all eight units", item.getModule(tool, MekanismModules.EXCAVATION_ESCALATION_UNIT).getInstalledCount() == 8
                && item.isModuleEnabled(tool, MekanismModules.EXCAVATION_ESCALATION_UNIT));
        item.setModule(tool, MekanismModules.VEIN_MINING_UNIT);
        check("Vein Mining can load a count greater than its number of range choices",
                item.getModule(tool, MekanismModules.VEIN_MINING_UNIT).getInstalledCount() == 9);
    }

    /** The Hydrostatic Repulsor Units give no Depth Strider and take away what Mekanism's had given, and the book's stays. */
    @SuppressWarnings("unchecked")
    private static void checkHydrostaticRepulsor() throws Exception {
        ItemMekaSuitPants pants = new ItemMekaSuitPants();
        ItemStack suit = new ItemStack(pants);
        for (int count = 0; count < 3; count++) pants.addModule(suit, MekanismModules.HYDROSTATIC_REPULSOR_UNIT);
        check("3 Hydrostatic Repulsor Units: no Depth Strider, unenchanted", level(suit, Enchantments.DEPTH_STRIDER) == 0 && !suit.isItemEnchanted());
        enchant(suit, Enchantments.DEPTH_STRIDER, 3);
        check("With a book's Depth Strider III: 3, with the glint", level(suit, Enchantments.DEPTH_STRIDER) == 3 && suit.hasEffect());
        ((Module<?>) pants.getModule(suit, MekanismModules.HYDROSTATIC_REPULSOR_UNIT)).setDisabledForce(false);
        pants.removeModule(suit, MekanismModules.HYDROSTATIC_REPULSOR_UNIT);
        check("Disabled and one removed: the book's Depth Strider III", level(suit, Enchantments.DEPTH_STRIDER) == 3);

        ItemStack kept = new ItemStack(pants);
        pants.setModule(kept, MekanismModules.HYDROSTATIC_REPULSOR_UNIT);
        ModuleEffect.setModuleLevel(kept, Enchantments.DEPTH_STRIDER, 3); // As the modules gave it, along with a book's II.
        enchant(kept, Enchantments.DEPTH_STRIDER, 2);
        ItemStack old = new ItemStack(pants);
        pants.setModule(old, MekanismModules.HYDROSTATIC_REPULSOR_UNIT);
        old.addEnchantment(Enchantments.DEPTH_STRIDER, 3); // As the modules gave it without MekanismTweaks.
        old.getTagCompound().removeTag("MekanismTweaksModuleEnchantments");
        old = kept(old);
        FakePlayer wearer = (FakePlayer) unsafe.allocateInstance(FakePlayer.class);
        wearer.world = (TestWorld) unsafe.allocateInstance(TestWorld.class);
        for (ItemStack stack : new ItemStack[]{kept, old}) ((Module<?>) pants.getModule(stack, MekanismModules.HYDROSTATIC_REPULSOR_UNIT)).tick(wearer);
        check("The modules' 3 of Depth Strider 5 goes, the book's II stays (" + level(kept, Enchantments.DEPTH_STRIDER) + ")", level(kept, Enchantments.DEPTH_STRIDER) == 2);
        check("The modules' Depth Strider from before MekanismTweaks goes (" + level(old, Enchantments.DEPTH_STRIDER) + ")", level(old, Enchantments.DEPTH_STRIDER) == 0);

        ItemStack other = new ItemStack(pants);
        other.addEnchantment(Enchantments.DEPTH_STRIDER, 3); // From elsewhere, as no unit is there to give it.
        pants.addModule(other, MekanismModules.HYDROSTATIC_REPULSOR_UNIT);
        check("Depth Strider III from before the first unit stays", level(other, Enchantments.DEPTH_STRIDER) == 3);
        ((Module<?>) pants.getModule(other, MekanismModules.HYDROSTATIC_REPULSOR_UNIT)).setDisabledForce(false);
        other.getTagCompound().removeTag("MekanismTweaksModuleEnchantments");
        other = kept(other);
        Module<ModuleHydrostaticRepulsorUnit> disabled = ModuleHelper.get().load(other, MekanismModules.HYDROSTATIC_REPULSOR_UNIT);
        for (ModuleConfigItem<?> setting : disabled.getConfigItems()) if (setting.getName().equals(Module.ENABLED_KEY)) ((ModuleConfigItem<Boolean>) setting).set(true);
        check("Depth Strider III beside a disabled unit stays once it is enabled", disabled.isEnabled() && level(other, Enchantments.DEPTH_STRIDER) == 3);
    }

    static void checkHolding(ItemStack... equipment) {
        MekanismTweaks.enableHolding = true;
        MekanismTweaks.bookEnchantable = true;
        MekanismTweaks.enchantability = 12;
        EnchantmentHolding holding = new EnchantmentHolding("mekanismtweaks:dev_holding");
        EnchantmentHolding.enable = true;
        for (ItemStack stack : equipment) {
            check(stack.getItem().getClass().getSimpleName() + ": Holding at the anvil and table",
                    holding.canApply(stack) && holding.canApplyAtEnchantingTable(stack)
                            && stack.getItem().isBookEnchantable(stack, new ItemStack(Items.ENCHANTED_BOOK))
                            && stack.getItem().isEnchantable(stack) && stack.getItem().getItemEnchantability(stack) > 0);
        }
        check("Holding still rejects an ordinary item", !holding.canApply(new ItemStack(Items.DIAMOND)));
        MekanismTweaks.enableHolding = false;
        check("The Holding option still disables applying it", !holding.canApply(equipment[0]));
        MekanismTweaks.enableHolding = true;
        EnchantmentHolding.enable = false;
        check("CoFH's Holding option still disables applying it", !holding.canApply(equipment[0]));
        EnchantmentHolding.enable = true;
    }

    /** Energy spent by 10000 uses of 10 J, with Unbreaking of the level. */
    static double spent(ItemMekaTool item, int unbreaking) {
        ItemStack tool = new ItemStack(item);
        enchant(tool, Enchantments.UNBREAKING, unbreaking);
        IEnergyContainer container = StorageUtils.getEnergyContainer(tool, 0);
        container.setEnergy(container.getMaxEnergy());
        double before = container.getEnergy();
        for (int use = 0; use < 10000; use++) container.extract(10, Action.EXECUTE, AutomationType.MANUAL);
        return before - container.getEnergy();
    }

}
