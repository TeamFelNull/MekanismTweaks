package dev.felnull.mekanismtweaks.module.mixin;

import net.minecraft.entity.EntityTrackerEntry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(EntityTrackerEntry.class)
public interface TrackedPosition {

    /** Past 400 the tracker sends the position, until then how far it went. */
    @Accessor("ticksSinceLastForcedTeleport")
    void nin$ticksSinceTeleport(int ticks);

}
