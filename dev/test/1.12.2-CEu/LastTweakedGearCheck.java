// devtest: with Mixins

import dev.felnull.mekanismtweaks.MekanismTweaks;
import mekanism.api.gear.ModuleData;
import mekanism.client.gui.GuiModuleTweaker;
import mekanism.client.gui.element.custom.module.GuiModuleScreen;
import mekanism.client.gui.element.scroll.GuiModuleScrollList;
import mekanism.client.gui.element.scroll.GuiScrollableElement;
import mekanism.common.MekanismModules;
import mekanism.common.content.gear.IModuleContainerItem;
import mekanism.common.content.gear.Module;
import mekanism.common.item.ItemMekaTool;
import mekanism.common.item.armor.ItemMekaSuitBoots;
import mekanism.common.item.armor.ItemMekaSuitHelmet;
import moremekasuitmodules.common.MekaSuitMoreModules;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.InventoryBasic;
import net.minecraft.inventory.Slot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** The Module Tweaker's memory of each gear, as gear is switched and as it opens anew. */
public class LastTweakedGearCheck extends Machines {

    private static final InventoryBasic inventory = new InventoryBasic("", false, 4);
    private static GuiModuleTweaker gui;
    private static GuiModuleScrollList list;
    private static GuiModuleScreen screen;

    public static void main(String[] args) throws Exception {
        setUp();
        MekanismTweaks.moduleTweakerTweaks = true;
        inventory.setInventorySlotContents(0, with(new ItemMekaSuitHelmet(), MekaSuitMoreModules.AUTOMATIC_ATTACK_UNIT));
        inventory.setInventorySlotContents(1, with(new ItemMekaTool(), MekanismModules.SILK_TOUCH_UNIT, MekanismModules.EXCAVATION_ESCALATION_UNIT));
        inventory.setInventorySlotContents(2, with(new ItemMekaSuitBoots(), MekanismModules.HYDRAULIC_PROPULSION_UNIT));

        open();
        check("It opens at the first gear, with nothing chosen", shows(0, null, 0, 0));
        leave(MekaSuitMoreModules.AUTOMATIC_ATTACK_UNIT, 0.25, 0.5);
        select(1);
        check("Gear not seen yet has nothing chosen", shows(1, null, 0, 0));
        leave(MekanismModules.EXCAVATION_ESCALATION_UNIT, 0.75, 1);
        select(0);
        check("Back at the first, it is as it was left", shows(0, MekaSuitMoreModules.AUTOMATIC_ATTACK_UNIT, 0.25, 0.5));
        select(2);
        frame();
        select(1);
        check("So is the second, after another without a choice", shows(1, MekanismModules.EXCAVATION_ESCALATION_UNIT, 0.75, 1));
        frame();

        open();
        check("It opens anew at the last gear, as it was left", shows(1, MekanismModules.EXCAVATION_ESCALATION_UNIT, 0.75, 1));
        frame();
        select(0);
        check("The others are as they were left too", shows(0, MekaSuitMoreModules.AUTOMATIC_ATTACK_UNIT, 0.25, 0.5));
        frame();

        inventory.setInventorySlotContents(3, inventory.removeStackFromSlot(0));
        open();
        check("Moved to another slot, the gear is found there", shows(3, MekaSuitMoreModules.AUTOMATIC_ATTACK_UNIT, 0.25, 0.5));
        frame();
        inventory.setInventorySlotContents(3, new ItemStack(inventory.getStackInSlot(3).getItem()));
        open();
        check("Without the module, nothing is chosen", selected() == 3 && list.getSelection() == null);
        System.exit(fails == 0 ? 0 : 1);
    }

    private static ItemStack with(Item gear, ModuleData<?>... modules) {
        ItemStack stack = new ItemStack(gear);
        for (ModuleData<?> module : modules) ((IModuleContainerItem) gear).addModule(stack, module);
        return stack;
    }

    /** As addGuiElements does, without what draws. */
    private static void open() throws Exception {
        gui = (GuiModuleTweaker) unsafe.allocateInstance(GuiModuleTweaker.class);
        list = (GuiModuleScrollList) unsafe.allocateInstance(GuiModuleScrollList.class);
        screen = (GuiModuleScreen) unsafe.allocateInstance(GuiModuleScreen.class);
        Container container = new Container() {
            { for (int i = 0; i < inventory.getSizeInventory(); i++) addSlotToContainer(new Slot(inventory, i, 0, 0)); }
            @Override public boolean canInteractWith(EntityPlayer player) { return true; }
        };
        Constructor<GuiModuleTweaker.ArmorPreview> preview = GuiModuleTweaker.ArmorPreview.class.getDeclaredConstructor();
        preview.setAccessible(true);
        set(GuiContainer.class, "inventorySlots", gui, container);
        set(GuiModuleTweaker.class, "armorPreview", gui, preview.newInstance());
        set(GuiModuleTweaker.class, "scrollList", gui, list);
        set(GuiModuleTweaker.class, "moduleScreen", gui, screen);
        set(GuiModuleScrollList.class, "currentList", list, new ArrayList<>());
        set(GuiModuleScrollList.class, "itemSupplier", list, (Supplier<ItemStack>) () -> ItemStack.EMPTY);
        set(GuiModuleScrollList.class, "callback", list, (Consumer<Module<?>>) screen::setModule);
        set(GuiModuleScreen.class, "miniElements", screen, new ArrayList<>());
        set(GuiModuleScreen.class, "nin$chosen", screen, new HashMap<>());
        set(GuiModuleTweaker.class, "selected", gui, -1);
        for (int slot = 0; slot < inventory.getSizeInventory() && selected() == -1; slot++) select(slot);
        handle("openAtLast", new CallbackInfo("", false));
    }

    private static void leave(ModuleData<?> module, double listScroll, double screenScroll) throws Exception {
        Method choose = GuiModuleScrollList.class.getDeclaredMethod("setSelected", ModuleData.class);
        choose.setAccessible(true);
        choose.invoke(list, module);
        scroll().set(list, listScroll);
        scroll().set(screen, screenScroll);
        frame();
    }

    private static void frame() throws Exception {
        handle("rememberShown", 0, 0, new CallbackInfo("", false));
    }

    private static void select(int slot) throws Exception {
        Method select = GuiModuleTweaker.class.getDeclaredMethod("select", int.class);
        select.setAccessible(true);
        select.invoke(gui, slot);
    }

    private static void handle(String name, Object... arguments) throws Exception {
        Method handler = Arrays.stream(GuiModuleTweaker.class.getDeclaredMethods()).filter(method -> method.getName().endsWith("$" + name)).findFirst().get();
        handler.setAccessible(true);
        handler.invoke(gui, arguments);
    }

    private static boolean shows(int slot, ModuleData<?> module, double listScroll, double screenScroll) throws Exception {
        Module<?> open = (Module<?>) screen.getCurrentModule();
        return selected() == slot && list.getSelection() == module && (open == null ? null : open.getData()) == module
                && scroll().getDouble(list) == listScroll && scroll().getDouble(screen) == screenScroll;
    }

    private static int selected() throws Exception {
        Field selected = GuiModuleTweaker.class.getDeclaredField("selected");
        selected.setAccessible(true);
        return selected.getInt(gui);
    }

    private static Field scroll() throws Exception {
        Field scroll = GuiScrollableElement.class.getDeclaredField("scroll");
        scroll.setAccessible(true);
        return scroll;
    }

}
