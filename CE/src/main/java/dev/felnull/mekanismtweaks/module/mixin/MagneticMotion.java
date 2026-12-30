package dev.felnull.mekanismtweaks.module.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import dev.felnull.mekanismtweaks.module.Magnet;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(NetHandlerPlayClient.class)
class MagneticMotion {

    @WrapWithCondition(method = {"handleEntityMovement", "handleEntityTeleport"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/Entity;setPositionAndRotationDirect(DDDFFIZ)V"))
    private boolean keepPosition(Entity entity, double x, double y, double z, float yaw, float pitch, int posRotationIncrements, boolean teleport) {
        return !Magnet.passed(entity, x, y, z);
    }

    @WrapWithCondition(method = "handleEntityVelocity", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/Entity;setVelocity(DDD)V"))
    private boolean keepVelocity(Entity entity, double x, double y, double z) {
        return !Magnet.moves(entity);
    }

}
