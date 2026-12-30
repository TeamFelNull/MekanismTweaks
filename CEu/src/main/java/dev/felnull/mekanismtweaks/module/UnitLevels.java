package dev.felnull.mekanismtweaks.module;

import dev.felnull.mekanismtweaks.MekanismTweaks;
import mekanism.api.gear.config.ModuleEnumData;
import mekanism.api.gear.ICustomModule;
import mekanism.api.gear.IModule;
import mekanism.api.text.IHasTextComponent;
import mekanism.common.content.gear.Module;
import mekanism.common.content.gear.ModuleConfigItem;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentString;
import net.minecraftforge.common.util.EnumHelper;

import javax.annotation.Nullable;

/** The levels a module's units give, one each, as far as its slider lets them. */
public final class UnitLevels {

    /** The level the module works at, that of all its units without a slider. */
    public static int of(IModule<?> module) {
        return module instanceof Chosen ? ((Chosen) module).nin$level() : module.getInstalledCount();
    }

    /** How many blocks around the one stood on Frost Walker Units freeze. */
    public static int frostingRadius(IModule<?> units) {
        return units instanceof Chosen ? ((Chosen) units).nin$frostingRadius() : units.getInstalledCount() + 1;
    }

    /** The slider of a module Mekanism gives none, or null. */
    @Nullable
    public static ModuleConfigItem<?> slider(Module<?> module) {
        switch (module.getData().getName()) {
            case "fortune_unit": return slider(module, "fortune_level", Level.values(), module.getInstalledCount());
            case "fishing_collecting_unit": return slider(module, "luck_level", Level.values(), module.getInstalledCount());
            case "frost_walker_unit": return slider(module, "frosting_radius", FrostingRadius.values(), module.getInstalledCount() + 2);
            default: return null;
        }
    }

    private static <T extends Enum<T> & Step> ModuleConfigItem<T> slider(Module<?> module, String name, T[] steps, int unlocked) {
        return new ModuleConfigItem<T>(module, name, () -> "mekanismtweaks.module." + name, new ModuleEnumData<>(steps[unlocked - 1], unlocked)) {
            @Override
            public void set(T step, @Nullable Runnable callback) {
                super.set(step, callback);
                if (callback == null) relevel(module); // On the server.
            }
        };
    }

    /** The module writes its enchantment's level as when a unit is added. */
    public static <M extends ICustomModule<M>> void relevel(Module<M> module) {
        module.getCustomInstance().onAdded(module, false);
    }

    public interface Chosen {

        int nin$level();

        int nin$frostingRadius();

    }

    /** An option of a slider with one for each unit. The last is not written, so that it stays the last as units are added. */
    public interface Step extends IHasTextComponent {

    }

    public enum Level implements Step {

        ;

        static {
            for (int level = 1; level <= Math.max(MekanismTweaks.maxFortune, MekanismTweaks.maxLuck); level++)
                EnumHelper.addEnum(Level.class, "LEVEL_" + level, new Class<?>[0]);
        }

        @Override
        public ITextComponent getTextComponent() {
            return new TextComponentString(Integer.toString(ordinal() + 1));
        }

    }

    /** The blocks around the one stood on. The enchantment's first level reaches 2 of them. */
    public enum FrostingRadius implements Step {

        ;

        static {
            for (int radius = 0; radius <= MekanismTweaks.maxFrostWalker + 1; radius++)
                EnumHelper.addEnum(FrostingRadius.class, "RADIUS_" + radius, new Class<?>[0]);
        }

        @Override
        public ITextComponent getTextComponent() {
            return new TextComponentString(Integer.toString(ordinal()));
        }

    }

}
