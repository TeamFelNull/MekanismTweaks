package dev.felnull.mekanismtweaks.module.mixin.mekasuit;

import net.minecraft.entity.EntityLivingBase;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(EntityLivingBase.class)
public interface AttackCooldown {

    @Accessor("ticksSinceLastSwing")
    int nin$ticksSinceLastSwing();

    @Accessor("ticksSinceLastSwing")
    void nin$ticksSinceLastSwing(int ticks);

}
