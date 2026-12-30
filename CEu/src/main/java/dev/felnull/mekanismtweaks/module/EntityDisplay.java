package dev.felnull.mekanismtweaks.module;

import dev.felnull.mekanismtweaks.MekanismTweaks;
import mekanism.api.gear.IModule;
import mekanism.common.content.gear.ModuleHelper;
import moremekasuitmodules.common.content.gear.mekanism.mekasuit.ModuleEntityDisplayBoxUnit;
import moremekasuitmodules.common.MekaSuitMoreModules;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.EntityEquipmentSlot;

/** A player told of the mobs in the range of the Entity Display Box Unit while it has the energy, where the game tells of those within 80 blocks. */
public interface EntityDisplay {

    int nin$displayRange();

    void nin$displayRange(int range);

    static int range(EntityPlayer player) {
        IModule<ModuleEntityDisplayBoxUnit> module = ModuleHelper.get().load(player.getItemStackFromSlot(EntityEquipmentSlot.HEAD), MekaSuitMoreModules.ENTITY_DISPLAY_BOX_UNIT);
        if (module == null || !module.isEnabled()) return 0;
        int range = module.getCustomInstance().getRange();
        return player.isCreative() || module.hasEnoughEnergy(usage(range)) ? range : 0;
    }

    static double usage(int range) {
        return (double) MekanismTweaks.energyUsageEntityDisplay * range;
    }

}
