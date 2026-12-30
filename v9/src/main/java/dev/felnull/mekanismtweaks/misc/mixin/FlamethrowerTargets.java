package dev.felnull.mekanismtweaks.misc.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.felnull.mekanismtweaks.misc.FlameTargets;
import mekanism.common.entity.EntityFlame;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

/** Flames never hit each other. */
@Mixin(value = EntityFlame.class, remap = false)
class FlamethrowerTargets {

    @WrapOperation(method = "calculateVector", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;getEntitiesWithinAABBExcludingEntity(Lnet/minecraft/entity/Entity;Lnet/minecraft/util/math/AxisAlignedBB;)Ljava/util/List;", remap = true))
    private List<Entity> leaveFlames(World instance, Entity entityIn, AxisAlignedBB bb, Operation<List<Entity>> original) {
        return ((FlameTargets.Owner) instance).nin$flameTargets().within(instance, (EntityFlame) entityIn, bb);
    }

}

@Mixin(World.class)
class WorldFlameTargets implements FlameTargets.Owner {

    @Unique private FlameTargets nin$flameTargets;

    @Override
    public FlameTargets nin$flameTargets() {
        if (nin$flameTargets == null) nin$flameTargets = new FlameTargets();
        return nin$flameTargets;
    }

}
