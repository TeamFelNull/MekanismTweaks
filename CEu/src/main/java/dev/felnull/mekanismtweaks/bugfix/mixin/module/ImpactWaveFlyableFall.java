package dev.felnull.mekanismtweaks.bugfix.mixin.module;

import dev.felnull.mekanismtweaks.RequiresMod;
import moremekasuitmodules.common.content.gear.mekanism.mekasuit.ImpactWaveHandler;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.entity.player.PlayerFlyableFallEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/** Forge has another event for the falls of players who can fly, as in creative mode or with the Gravitational Modulating Unit. */
@RequiresMod("moremekasuitmodules")
@Mixin(value = ImpactWaveHandler.class, remap = false)
public abstract class ImpactWaveFlyableFall {

    @Shadow public abstract void onLivingFall(LivingFallEvent event);

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void nin$onFlyableFall(PlayerFlyableFallEvent event) {
        onLivingFall(new LivingFallEvent(event.getEntityPlayer(), event.getDistance(), event.getMultiplier()));
    }

}
