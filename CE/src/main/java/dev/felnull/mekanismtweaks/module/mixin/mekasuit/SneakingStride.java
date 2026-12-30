package dev.felnull.mekanismtweaks.module.mixin.mekasuit;

import dev.felnull.mekanismtweaks.module.ModuleEffect;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Motorized Servo Units that sneak faster than a walk, which is as fast as vanilla goes by the keys. Not in flight, where vanilla undoes the slowness of sneaking. */
@Mixin(EntityLivingBase.class)
abstract class SneakingStride extends Entity {

    SneakingStride(World world) {
        super(world);
    }

    @ModifyArg(method = "travel", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/EntityLivingBase;moveRelative(FFFF)V"), index = 3)
    private float strideFurther(float strafe, float up, float forward, float friction) {
        return (Object) this instanceof EntityPlayer && isSneaking() && !((EntityPlayer) (Object) this).capabilities.isFlying ? friction * ModuleEffect.stride(strafe, forward) : friction;
    }

}
