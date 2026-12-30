package dev.felnull.mekanismtweaks.module;

import dev.felnull.mekanismtweaks.MekanismTweaks;
import mekanism.api.gear.IModule;
import net.minecraft.entity.player.EntityPlayer;

/** The ticks of cooldown the Cooling Unit Boosts skip in a tick, one for each unit, for what is cooling and then for what is used until the next. */
public final class Cooling {

    private final IModule<?> module;
    private final EntityPlayer player;
    private final int time;
    private int left;

    public Cooling(IModule<?> module, EntityPlayer player) {
        this.module = module;
        this.player = player;
        time = player.ticksExisted;
        left = module.getInstalledCount();
    }

    /** Whether a tick more is skipped, for its energy. */
    public boolean payForTick() {
        if (left == 0 || player.ticksExisted != time || !player.isCreative() && !module.canUseEnergy(player, MekanismTweaks.energyUsageCooling)) return false;
        left--;
        module.useEnergy(player, MekanismTweaks.energyUsageCooling);
        return true;
    }

    /** What keeps a player's cooldowns. */
    public interface Tracker {

        Cooling nin$cooling();

        void nin$cooling(Cooling cooling);

    }

}
