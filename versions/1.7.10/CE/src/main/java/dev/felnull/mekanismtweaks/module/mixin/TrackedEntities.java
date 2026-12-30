package dev.felnull.mekanismtweaks.module.mixin;

import net.minecraft.entity.EntityTracker;
import net.minecraft.util.IntHashMap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(EntityTracker.class)
public interface TrackedEntities {

    @Accessor("trackedEntityIDs")
    IntHashMap nin$entries();

}
