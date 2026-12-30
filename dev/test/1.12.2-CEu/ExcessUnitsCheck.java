// devtest: with Mixins

import dev.felnull.mekanismtweaks.MekanismTweaks;
import mekanism.api.gear.ModuleData;
import mekanism.api.gear.config.ModuleEnumData;
import mekanism.common.MekanismModules;
import mekanism.common.content.gear.IModuleContainerItem;
import mekanism.common.content.gear.Module;
import mekanism.common.content.gear.ModuleConfigItem;
import mekanism.common.content.gear.ModuleHelper;
import mekanism.common.item.ItemMekaTool;
import mekanism.common.util.ItemDataUtils;
import moremekasuitmodules.common.MekaSuitMoreModules;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

import java.lang.reflect.Field;

/** Gear with more units than the limits, and with stages chosen that there are no more, as after the limits are lowered, loads and saves for every module. */
public class ExcessUnitsCheck extends Gear {

    private static final int LIMIT = 2, UNITS = 20;

    public static void main(String[] args) throws Exception {
        setUp();
        for (Field field : MekanismTweaks.class.getFields()) // Before the stages are made.
            if (field.getType() == int.class && field.getName().matches("max[A-Z].*")) field.setInt(null, LIMIT);
        check("A registered module", MekanismModules.ENERGY_UNIT != null && MekaSuitMoreModules.AUTOMATIC_ATTACK_UNIT != null);
        Item gear = new ItemMekaTool(); // Loading asks for no more than a container.
        for (ModuleData<?> type : ModuleHelper.get().getAll()) {
            try {
                check(type, gear);
            } catch (Throwable e) {
                check(type.getName() + ": " + e, false);
                e.printStackTrace();
            }
        }
        System.exit(fails == 0 ? 0 : 1);
    }

    private static void check(ModuleData<?> type, Item item) throws Exception {
        ItemStack stack = new ItemStack(item);
        ((IModuleContainerItem) item).addModule(stack, type);
        NBTTagCompound saved = ItemDataUtils.getCompound(stack, "modules").getCompoundTag(type.getName().toString());
        saved.setInteger("amount", UNITS);
        for (ModuleConfigItem<?> setting : load(stack, type).getConfigItems()) if (setting.getData() instanceof ModuleEnumData) saved.setInteger(setting.getName(), UNITS - 1);

        stack = kept(stack);
        Module<?> module = load(stack, type);
        int most = Math.min(UNITS, type.getMaxStackSize()); // The rest do nothing but stay.
        String chosen = chosen(module);
        check(type.getName() + " has " + module.getInstalledCount() + " of " + type.getMaxStackSize() + " units and " + chosen, module.getInstalledCount() == most);
        module.save(null);
        stack = kept(stack);
        check("  saved and loaded, the same", chosen(load(stack, type)).equals(chosen) && load(stack, type).getInstalledCount() == most);
        ((IModuleContainerItem) item).removeModule(stack, type);
        int left = ItemDataUtils.getCompound(stack, "modules").getCompoundTag(type.getName().toString()).getInteger("amount");
        check("  one taken out, " + left + " left, of which " + load(stack, type).getInstalledCount() + " work", left == UNITS - 1 && load(stack, type).getInstalledCount() == Math.min(left, type.getMaxStackSize()));
        for (int i = 1; i < UNITS; i++) ((IModuleContainerItem) item).removeModule(stack, type);
        check("  all taken out, none", load(stack, type) == null);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Module<?> load(ItemStack stack, ModuleData<?> type) {
        return (Module<?>) ModuleHelper.get().load(stack, (ModuleData) type);
    }

    private static String chosen(Module<?> module) {
        StringBuilder chosen = new StringBuilder();
        for (ModuleConfigItem<?> setting : module.getConfigItems())
            if (setting.getData() instanceof ModuleEnumData) chosen.append(setting.getName()).append(' ').append(((Enum<?>) setting.get()).ordinal()).append(" of ").append(((ModuleEnumData<?>) setting.getData()).getEnums().size()).append(' ');
        return chosen.toString();
    }

}
