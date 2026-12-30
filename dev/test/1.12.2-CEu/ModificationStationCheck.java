// devtest: with Mixins

import dev.felnull.mekanismtweaks.MekanismTweaks;
import mekanism.api.gear.IModule;
import mekanism.common.MekanismModules;
import mekanism.common.content.gear.ModuleHelper;
import mekanism.common.inventory.slot.InputInventorySlot;
import mekanism.common.item.ItemMekaTool;
import mekanism.common.item.ItemModule;
import mekanism.common.tile.TileEntityModificationStation;
import net.minecraft.item.ItemStack;

import java.lang.reflect.Field;

/** The Modification Station installs all of the stack that fits at once, for the time and energy of one. */
public class ModificationStationCheck extends Gear {

    public static void main(String[] args) throws Exception {
        setUp();
        MekanismTweaks.maxAttack = 20;
        ItemMekaTool item = new ItemMekaTool();
        new ItemModule(MekanismModules.ATTACK_AMPLIFICATION_UNIT);
        ModuleHelper.get().setSupported(item, MekanismModules.ATTACK_AMPLIFICATION_UNIT);
        for (int[] c : new int[][]{{0, 64, 20, 44}, {5, 64, 20, 49}, {5, 7, 12, 0}, {20, 3, 20, 3}}) {
            TileEntityModificationStation station = place(new TileEntityModificationStation(), 0);
            ItemStack tool = new ItemStack(item);
            for (int i = 0; i < c[0]; i++) item.addModule(tool, MekanismModules.ATTACK_AMPLIFICATION_UNIT);
            ItemStack units = MekanismModules.ATTACK_AMPLIFICATION_UNIT.getStack();
            units.setCount(c[1]);
            units(station).setStack(units);
            tool(station).setStack(tool);
            int installed = c[0], ticks = 0;
            while (ticks++ < 10 * station.ticksRequired && installed == c[0]) {
                tick(station);
                installed = installed(tool(station).getStack());
            }
            check(c[1] + " units on a tool of " + c[0] + " make " + installed + " in " + ticks + " ticks and leave " + units(station).getStack().getCount(), installed == c[2] && units(station).getStack().getCount() == c[3]);
        }
        System.exit(fails == 0 ? 0 : 1);
    }

    private static InputInventorySlot units(TileEntityModificationStation station) throws Exception {
        return slot(station, "moduleSlot");
    }

    private static InputInventorySlot tool(TileEntityModificationStation station) throws Exception {
        return slot(station, "containerSlot");
    }

    private static InputInventorySlot slot(TileEntityModificationStation station, String name) throws Exception {
        Field field = TileEntityModificationStation.class.getDeclaredField(name);
        field.setAccessible(true);
        return (InputInventorySlot) field.get(station);
    }

    private static int installed(ItemStack tool) {
        IModule<?> module = ModuleHelper.get().load(tool, MekanismModules.ATTACK_AMPLIFICATION_UNIT);
        return module == null ? 0 : module.getInstalledCount();
    }

}
