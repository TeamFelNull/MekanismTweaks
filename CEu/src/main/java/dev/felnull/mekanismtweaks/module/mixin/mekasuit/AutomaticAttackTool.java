package dev.felnull.mekanismtweaks.module.mixin.mekasuit;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.felnull.mekanismtweaks.module.ToolAttack;
import dev.felnull.mekanismtweaks.RequiresMod;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.DamageSource;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.Mixin;

/** Leaves out what only the player's own swing does to the player: its sounds, hunger, and the end of a sprint. */
@RequiresMod("moremekasuitmodules")
@Mixin(EntityPlayer.class)
class AutomaticAttackTool {

    @ModifyExpressionValue(method = "attackTargetEntityWithCurrentItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/Entity;attackEntityFrom(Lnet/minecraft/util/DamageSource;F)Z", ordinal = 0))
    private boolean measureHit(boolean hit) {
        ToolAttack.measureHit(hit);
        return hit;
    }

    /** As item frames, which break in place of taking damage. */
    @ModifyExpressionValue(method = "attackTargetEntityWithCurrentItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/Entity;hitByEntity(Lnet/minecraft/entity/Entity;)Z"))
    private boolean measureBreak(boolean broken) {
        ToolAttack.measureHit(broken);
        return broken;
    }

    @ModifyExpressionValue(method = "attackTargetEntityWithCurrentItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/DamageSource;causePlayerDamage(Lnet/minecraft/entity/player/EntityPlayer;)Lnet/minecraft/util/DamageSource;", ordinal = 0))
    private DamageSource tellOfAutomaticAttack(DamageSource source) {
        return ToolAttack.isAttacking() ? new ToolAttack.Source((EntityPlayer) (Object) this) : source;
    }

    /** A sweep would hit those next to the target that are not to be attacked. */
    @ModifyExpressionValue(method = "attackTargetEntityWithCurrentItem", at = @At(value = "CONSTANT", args = "classValue=net/minecraft/item/ItemSword"))
    private boolean hitTargetOnly(boolean sword) {
        return sword && !ToolAttack.isAttacking();
    }

    @WrapWithCondition(method = "attackTargetEntityWithCurrentItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;playSound(Lnet/minecraft/entity/player/EntityPlayer;DDDLnet/minecraft/util/SoundEvent;Lnet/minecraft/util/SoundCategory;FF)V"))
    private boolean hitSilently(World world, EntityPlayer player, double x, double y, double z, SoundEvent soundIn, SoundCategory category, float volume, float pitch) {
        return !ToolAttack.isAttacking();
    }

    @WrapWithCondition(method = "attackTargetEntityWithCurrentItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/player/EntityPlayer;addExhaustion(F)V"))
    private boolean hitTirelessly(EntityPlayer player, float exhaustion) {
        return !ToolAttack.isAttacking();
    }

    @WrapWithCondition(method = "attackTargetEntityWithCurrentItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/player/EntityPlayer;setSprinting(Z)V"))
    private boolean hitOnTheRun(EntityPlayer player, boolean sprinting) {
        return !ToolAttack.isAttacking();
    }

}

@RequiresMod("moremekasuitmodules")
@Mixin(ItemStack.class)
class AutomaticAttackDurability {

    @WrapMethod(method = "damageItem")
    private void spareTool(int amount, EntityLivingBase entityIn, Operation<Void> original) {
        if (!ToolAttack.spares((ItemStack) (Object) this, entityIn)) original.call(amount, entityIn);
    }

}
