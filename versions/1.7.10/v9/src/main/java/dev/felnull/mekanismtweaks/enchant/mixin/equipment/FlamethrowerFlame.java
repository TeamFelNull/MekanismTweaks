package dev.felnull.mekanismtweaks.enchant.mixin.equipment;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import dev.felnull.mekanismtweaks.enchant.IFlameProjectile;
import io.netty.buffer.ByteBuf;
import mekanism.client.render.entity.RenderFlame;
import mekanism.common.entity.EntityFlame;
import mekanism.common.item.ItemFlamethrower;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = EntityFlame.class, remap = false)
class FlamethrowerFlame implements IFlameProjectile {

    @Unique private int nin$power;
    @Unique private int nin$punch;
    @Unique private int nin$flame;

    @Override
    public int nin$getFlameLevel() {
        return nin$flame;
    }

    @Inject(method = "<init>(Lnet/minecraft/entity/player/EntityPlayer;)V", at = @At("TAIL"))
    private void captureEnchantments(EntityPlayer player, CallbackInfo ci) {
        ItemStack stack = player.getCurrentEquippedItem();
        if (stack != null && stack.getItem() instanceof ItemFlamethrower) {
            nin$power = EnchantmentHelper.getEnchantmentLevel(Enchantment.power.effectId, stack);
            nin$punch = EnchantmentHelper.getEnchantmentLevel(Enchantment.punch.effectId, stack);
            nin$flame = EnchantmentHelper.getEnchantmentLevel(Enchantment.flame.effectId, stack);
        }
    }

    @WrapOperation(method = "burn", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/Entity;attackEntityFrom(Lnet/minecraft/util/DamageSource;F)Z", remap = true))
    private boolean enchantedHit(Entity target, DamageSource source, float amount, Operation<Boolean> original) {
        EntityFlame flame = (EntityFlame) (Object) this;
        EnchantmentEffect.ignoreVolleyInvulnerability(flame, target);
        boolean hit = original.call(target, source, EnchantmentEffect.powerDamage(nin$power, amount));
        if (hit) {
            EnchantmentEffect.punch(nin$punch, flame, target);
            EnchantmentEffect.recordVolleyHit(flame, target);
        }
        return hit;
    }

    @ModifyArg(method = "burn", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/Entity;setFire(I)V", remap = true))
    private int flameSeconds(int seconds) {
        return EnchantmentEffect.flameDuration(seconds, nin$flame);
    }

    @ModifyExpressionValue(method = "onUpdate", at = @At(value = "CONSTANT", args = "intValue=80"), remap = true)
    private int flameLifespan(int lifespan) {
        return EnchantmentEffect.flameDuration(lifespan, nin$flame); // Farther at the same speed.
    }

    @Inject(method = "writeSpawnData", at = @At("TAIL"))
    private void sendFlame(ByteBuf dataStream, CallbackInfo ci) {
        dataStream.writeInt(nin$flame);
    }

    @Inject(method = "readSpawnData", at = @At("TAIL"))
    private void receiveFlame(ByteBuf dataStream, CallbackInfo ci) {
        nin$flame = dataStream.readInt();
    }

    @Inject(method = "writeEntityToNBT", at = @At("TAIL"), remap = true)
    private void saveEnchantments(NBTTagCompound nbtTags, CallbackInfo ci) {
        nbtTags.setInteger("MekanismTweaksPower", nin$power);
        nbtTags.setInteger("MekanismTweaksPunch", nin$punch);
        nbtTags.setInteger("MekanismTweaksFlame", nin$flame);
    }

    @Inject(method = "readEntityFromNBT", at = @At("TAIL"), remap = true)
    private void loadEnchantments(NBTTagCompound nbtTags, CallbackInfo ci) {
        nin$power = nbtTags.getInteger("MekanismTweaksPower");
        nin$punch = nbtTags.getInteger("MekanismTweaksPunch");
        nin$flame = nbtTags.getInteger("MekanismTweaksFlame");
    }

}

@Mixin(value = RenderFlame.class, remap = false)
class FlamethrowerFlameRender {

    /** The flame fades over its lifespan. */
    @ModifyExpressionValue(method = "doRender(Lmekanism/common/entity/EntityFlame;DDDFF)V", at = @At(value = "CONSTANT", args = "floatValue=80.0F"))
    private float flameLifespan(float lifespan, @Local(argsOnly = true) EntityFlame entity) {
        return EnchantmentEffect.flameDuration((int) lifespan, ((IFlameProjectile) entity).nin$getFlameLevel());
    }

}
