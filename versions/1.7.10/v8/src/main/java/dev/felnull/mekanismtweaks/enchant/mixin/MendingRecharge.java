package dev.felnull.mekanismtweaks.enchant.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.RequiresMod;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import net.minecraft.entity.item.EntityXPOrb;
import net.minecraft.entity.player.EntityPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@RequiresMod("etfuturum")
@Mixin(EntityXPOrb.class)
public class MendingRecharge {

    /** Mekanism's equipment is never damaged, which Et Futurum Requiem's Mending looks for first, so recharge it from what the player would get. */
    @ModifyArg(method = "onCollideWithPlayer", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/player/EntityPlayer;addExperience(I)V"))
    private int rechargeEquipment(int xp, @Local(argsOnly = true) EntityPlayer player) {
        return EnchantmentEffect.rechargeEquipment(player, xp);
    }

}
