package dev.felnull.mekanismtweaks.module.mixin.mekatool;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.module.ModuleEffect;
import dev.felnull.mekanismtweaks.RequiresMod;
import moremekasuitmodules.common.content.gear.mekanism.mekatool.MekaToolCombatHandler;
import net.minecraft.block.Block;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Enchantments;
import net.minecraftforge.event.entity.living.LootingLevelEvent;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

import java.util.function.BooleanSupplier;

/** Fortune takes its energy for each block, however it is mined. */
@Mixin(Block.class)
abstract class EnchantingEnergy {

    @Shadow(remap = false) protected ThreadLocal<EntityPlayer> harvesters;

    @ModifyVariable(method = "dropBlockAsItemWithChance", at = @At("HEAD"), argsOnly = true)
    private int payForFortune(int fortune) {
        return ModuleEffect.payForFortune(harvesters.get(), fortune);
    }

}

@RequiresMod("moremekasuitmodules")
@Mixin(value = MekaToolCombatHandler.class, remap = false)
abstract class EnchantingEnergyCombat {

    @WrapOperation(method = "onLootingLevel", at = @At(value = "INVOKE", target = "Lmoremekasuitmodules/common/content/gear/mekanism/mekatool/MekaToolCombatHandler;consumeToolEnergy(Lnet/minecraft/entity/player/EntityPlayer;D)Z"))
    private boolean payForLooting(EntityPlayer player, double usage, Operation<Boolean> original, @Local(argsOnly = true) LootingLevelEvent event, @Local int bonus) {
        if (!MekanismTweaks.enchantingModuleXPEnergyCalc) return original.call(player, usage);
        return ((ModuleEffect.Victim) event.getEntityLiving()).nin$payForLooting(() -> ModuleEffect.useEnchanting(player, player.getHeldItemMainhand(), Enchantments.LOOTING, bonus, 1));
    }

    @WrapOperation(method = "onLivingKnockback", at = @At(value = "INVOKE", target = "Lmoremekasuitmodules/common/content/gear/mekanism/mekatool/MekaToolCombatHandler;consumeToolEnergy(Lnet/minecraft/entity/player/EntityPlayer;D)Z"))
    private boolean payForKnockback(EntityPlayer player, double usage, Operation<Boolean> original, @Local float strength) {
        return MekanismTweaks.enchantingModuleXPEnergyCalc ? ModuleEffect.useEnchanting(player, player.getHeldItemMainhand(), Enchantments.KNOCKBACK, Math.round(strength * 2), 1) : original.call(player, usage);
    }

}

@RequiresMod("moremekasuitmodules")
@Mixin(EntityLivingBase.class)
class EnchantingEnergyVictim implements ModuleEffect.Victim {

    @Unique private Boolean nin$looting;

    @Override
    public boolean nin$payForLooting(BooleanSupplier pay) {
        if (((EntityLivingBase) (Object) this).isEntityAlive()) return pay.getAsBoolean();
        if (nin$looting == null) nin$looting = pay.getAsBoolean();
        return nin$looting;
    }

}
