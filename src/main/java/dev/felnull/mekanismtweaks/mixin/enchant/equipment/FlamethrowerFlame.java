package dev.felnull.mekanismtweaks.mixin.enchant.equipment;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.felnull.mekanismtweaks.EnchantmentEffect;
import dev.felnull.mekanismtweaks.IFlameProjectile;
import io.netty.buffer.ByteBuf;
import mekanism.common.entity.EntityFlame;
import mekanism.common.item.ItemFlamethrower;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Enchantments;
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
public class FlamethrowerFlame implements IFlameProjectile {

    @Unique private int mekanismTweaks$power;
    @Unique private int mekanismTweaks$punch;
    @Unique private int mekanismTweaks$flame;

    @Override
    public int getFlameLevel() {
        return mekanismTweaks$flame;
    }

    @Inject(method = "<init>(Lnet/minecraft/entity/player/EntityPlayer;)V", at = @At("TAIL"))
    private void captureEnchantments(EntityPlayer player, CallbackInfo ci) {
        ItemStack stack = player.getHeldItemMainhand();
        if (stack.getItem() instanceof ItemFlamethrower) {
            mekanismTweaks$power = EnchantmentHelper.getEnchantmentLevel(Enchantments.POWER, stack);
            mekanismTweaks$punch = EnchantmentHelper.getEnchantmentLevel(Enchantments.PUNCH, stack);
            mekanismTweaks$flame = EnchantmentHelper.getEnchantmentLevel(Enchantments.FLAME, stack);
        }
    }

    @WrapOperation(method = "burn", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/Entity;attackEntityFrom(Lnet/minecraft/util/DamageSource;F)Z", remap = true))
    private boolean enchantedHit(Entity target, DamageSource source, float amount, Operation<Boolean> original) {
        EntityFlame flame = (EntityFlame) (Object) this;
        EnchantmentEffect.ignoreFlameInvulnerability(flame, target);
        boolean hit = original.call(target, source, EnchantmentEffect.powerDamage(mekanismTweaks$power, amount));
        if (hit) {
            EnchantmentEffect.punch(mekanismTweaks$punch, flame, target);
            EnchantmentEffect.recordVolleyHit(flame, target);
        }
        return hit;
    }

    @ModifyArg(method = "burn", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/Entity;setFire(I)V", remap = true))
    private int flameSeconds(int seconds) {
        return EnchantmentEffect.flameDuration(seconds, mekanismTweaks$flame);
    }

    @ModifyExpressionValue(method = "onUpdate", at = @At(value = "CONSTANT", args = "intValue=80"), remap = true)
    private int flameLifespan(int lifespan) {
        return EnchantmentEffect.flameDuration(lifespan, mekanismTweaks$flame); // Farther at the same speed.
    }

    @Inject(method = "writeSpawnData", at = @At("TAIL"))
    private void sendFlame(ByteBuf dataStream, CallbackInfo ci) {
        dataStream.writeInt(mekanismTweaks$flame);
    }

    @Inject(method = "readSpawnData", at = @At("TAIL"))
    private void receiveFlame(ByteBuf dataStream, CallbackInfo ci) {
        mekanismTweaks$flame = dataStream.readInt();
    }

    @Inject(method = "writeEntityToNBT", at = @At("TAIL"), remap = true)
    private void saveEnchantments(NBTTagCompound nbtTags, CallbackInfo ci) {
        nbtTags.setInteger("MekanismTweaksPower", mekanismTweaks$power);
        nbtTags.setInteger("MekanismTweaksPunch", mekanismTweaks$punch);
        nbtTags.setInteger("MekanismTweaksFlame", mekanismTweaks$flame);
    }

    @Inject(method = "readEntityFromNBT", at = @At("TAIL"), remap = true)
    private void loadEnchantments(NBTTagCompound nbtTags, CallbackInfo ci) {
        mekanismTweaks$power = nbtTags.getInteger("MekanismTweaksPower");
        mekanismTweaks$punch = nbtTags.getInteger("MekanismTweaksPunch");
        mekanismTweaks$flame = nbtTags.getInteger("MekanismTweaksFlame");
    }

}
