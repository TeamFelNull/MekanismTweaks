// devtest: with Mixins

import mekanism.api.gear.config.ModuleConfigData;
import mekanism.api.gear.config.ModuleEnumData;
import mekanism.client.gui.element.custom.module.GuiModuleScreen;
import mekanism.common.content.gear.IModuleContainerItem;
import mekanism.common.content.gear.Module;
import mekanism.common.content.gear.ModuleConfigItem;
import mekanism.common.content.gear.ModuleHelper;
import mekanism.common.item.armor.ItemMekaSuitHelmet;
import moremekasuitmodules.common.MekaSuitMoreModules;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.function.BiConsumer;

/** The Module Tweaker shows a stage chosen on the slider while the server's items still have the earlier ones. */
public class ChosenSettingsCheck extends Machines {

    private static GuiModuleScreen screen;
    private static int index, sent;

    @SuppressWarnings("unchecked")
    public static void main(String[] args) throws Exception {
        setUp();
        ItemMekaSuitHelmet helmet = new ItemMekaSuitHelmet();
        ItemStack stack = new ItemStack(helmet);
        for (int i = 0; i < 8; i++) ((IModuleContainerItem) helmet).addModule(stack, MekaSuitMoreModules.AUTOMATIC_ATTACK_UNIT);

        screen = (GuiModuleScreen) unsafe.allocateInstance(GuiModuleScreen.class);
        set("saveCallback", (BiConsumer<Integer, ModuleConfigData<?>>) (dataIndex, data) -> sent++);
        set("miniElements", new ArrayList<>());
        set("nin$chosen", new HashMap<>());
        handle("rememberChosen", new CallbackInfo("", false));

        Module<?> module = load(stack);
        while (!module.getConfigItems().get(index).getName().equals("tick")) index++;
        screen.setModule(module);
        int stored = stage();
        BiConsumer<Integer, ModuleConfigData<?>> save = (BiConsumer<Integer, ModuleConfigData<?>>) field("saveCallback").get(screen);
        for (int stage = 3; stage <= 5; stage++) {
            ModuleEnumData<?> data = (ModuleEnumData<?>) module.getConfigItems().get(index).getData();
            choose(data, stage);
            save.accept(index, data);
        }
        check("The stage chosen last, 5, shows over the item's " + stored + " (sent " + sent + ")", stored != 5 && stage() == 5 && sent == 3);
        for (int stage = stored; stage <= 5; stage++) {
            screen.setModule(at(stack, stage));
            check("The item comes back with " + stage + ", and 5 still shows", stage() == 5);
        }
        screen.setModule(at(stack, 2));
        check("5 shows as long as the module is open, even when the server is late with 2", stage() == 5);
        screen.setModule(null);
        screen.setModule(load(stack));
        check("Another selection forgets the choice", stage() == stored);
        System.exit(fails == 0 ? 0 : 1);
    }

    /** As the server sends the item back. */
    private static Module<?> at(ItemStack stack, int stage) {
        Module<?> module = load(stack);
        choose((ModuleEnumData<?>) module.getConfigItems().get(index).getData(), stage);
        return module;
    }

    private static Module<?> load(ItemStack stack) {
        return ModuleHelper.get().load(stack, MekaSuitMoreModules.AUTOMATIC_ATTACK_UNIT);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void choose(ModuleEnumData data, int stage) {
        data.set((Enum) data.getEnums().get(stage));
    }

    private static int stage() {
        ModuleConfigItem<?> item = ((Module<?>) screen.getCurrentModule()).getConfigItems().get(index);
        return ((Enum<?>) item.get()).ordinal();
    }

    private static void handle(String name, Object... arguments) throws Exception {
        for (Method method : GuiModuleScreen.class.getDeclaredMethods()) if (method.getName().endsWith("$" + name)) {
            method.setAccessible(true);
            method.invoke(screen, arguments);
        }
    }

    private static Field field(String name) throws Exception {
        Field field = GuiModuleScreen.class.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    private static void set(String name, Object value) throws Exception {
        unsafe.putObject(screen, unsafe.objectFieldOffset(field(name)), value);
    }

}
