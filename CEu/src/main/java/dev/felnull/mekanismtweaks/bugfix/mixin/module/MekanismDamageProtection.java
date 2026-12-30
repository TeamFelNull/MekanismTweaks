package dev.felnull.mekanismtweaks.bugfix.mixin.module;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import mekanism.common.MekanismDamageSource;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EntityDamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Vanilla protects players from others by PvP and teams only where the damage is an EntityDamageSource, which Mekanism's with an attacker, as of the Automatic Attack Unit, is not. */
@Mixin(EntityPlayerMP.class)
public class MekanismDamageProtection {

    @Definition(id = "EntityDamageSource", type = EntityDamageSource.class)
    @Expression("? instanceof EntityDamageSource")
    @ModifyExpressionValue(method = "attackEntityFrom", at = @At("MIXINEXTRAS:EXPRESSION"))
    private boolean protectFromMekanism(boolean hasAttacker, @Local(argsOnly = true) DamageSource source) {
        return hasAttacker || source instanceof MekanismDamageSource;
    }

}
