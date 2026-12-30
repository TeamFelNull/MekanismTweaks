package dev.felnull.mekanismtweaks.module.mixin.mekasuit;

import com.mojang.authlib.GameProfile;
import dev.felnull.mekanismtweaks.RequiresMod;
import dev.felnull.mekanismtweaks.module.ModuleEffect;
import mekanism.mekasuit.common.content.gear.MekaSuitMobilityHelper;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.MovementInput;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Motorized Servo Units that sneak faster than a walk, which is as fast as vanilla goes by the keys. Not in flight, where vanilla undoes the slowness of sneaking. */
@Mixin(EntityLivingBase.class)
abstract class SneakingStride extends Entity {

    SneakingStride(World world) {
        super(world);
    }

    @ModifyArg(method = "moveEntityWithHeading", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/EntityLivingBase;moveFlying(FFF)V"), index = 2)
    private float strideFurther(float strafe, float forward, float friction) {
        return (Object) this instanceof EntityPlayer && isSneaking() && !((EntityPlayer) (Object) this).capabilities.isFlying ? friction * ModuleEffect.stride(strafe, forward) : friction;
    }

}

/** Once the keys are read, as MekaSuit's own multiplies what they were a tick ago, and they then replace. */
@RequiresMod("mekanismmekasuit")
@Mixin(EntityPlayerSP.class)
abstract class SneakingInput extends AbstractClientPlayer {

    @Shadow public MovementInput movementInput;

    SneakingInput(World world, GameProfile profile) {
        super(world, profile);
    }

    @Inject(method = "updateEntityActionState", at = @At("TAIL"))
    private void sneakFaster(CallbackInfo ci) {
        if (!movementInput.sneak) return;
        float multiplier = MekaSuitMobilityHelper.getSneakSpeed(getCurrentArmor(1)) / 0.3F;
        moveForward *= multiplier;
        moveStrafing *= multiplier;
    }

}
