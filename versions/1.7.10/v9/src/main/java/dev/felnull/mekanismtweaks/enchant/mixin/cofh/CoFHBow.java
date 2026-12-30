package dev.felnull.mekanismtweaks.enchant.mixin.cofh;

import cofh.core.item.tool.ItemBowAdv;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import net.minecraft.entity.Entity;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = ItemBowAdv.class, remap = false)
public class CoFHBow {

    /** Each arrow of CoFH Core 3.1.4's bows keeps the bow's Flame level, as cofh/FlameLevelRecord does on 1.12.2. */
    @WrapOperation(method = "onPlayerStoppedUsing", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;spawnEntityInWorld(Lnet/minecraft/entity/Entity;)Z"), remap = true)
    private boolean enchantArrow(World instance, Entity entityIn, Operation<Boolean> original, @Local(argsOnly = true) ItemStack stack) {
        if (entityIn.isBurning()) EnchantmentEffect.addFlame((EntityArrow) entityIn, stack);
        return original.call(instance, entityIn);
    }

}
