package dev.felnull.mekanismtweaks.module.mixin.mekasuit;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import mekanism.client.ClientTickHandler;
import mekanism.common.item.armor.ItemMekaSuitPants;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraftforge.client.event.InputUpdateEvent;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = ClientTickHandler.class, remap = false)
class MotorizedServo {

    @WrapOperation(method = "SneakingSpeedBonus", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/math/MathHelper;clamp(FFF)F", remap = true))
    private float extendSneakingSpeed(float value, float min, float max, Operation<Float> original, InputUpdateEvent event) {
        if (value > max && event.getEntityPlayer().getItemStackFromSlot(EntityEquipmentSlot.LEGS).getItem() instanceof ItemMekaSuitPants) return value;
        return original.call(value, min, max);
    }

}
