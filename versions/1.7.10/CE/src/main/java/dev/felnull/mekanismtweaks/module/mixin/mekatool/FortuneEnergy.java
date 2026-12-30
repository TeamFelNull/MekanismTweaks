package dev.felnull.mekanismtweaks.module.mixin.mekatool;

import dev.felnull.mekanismtweaks.module.EnchantingUnits;
import dev.felnull.mekanismtweaks.RequiresMod;
import net.minecraft.block.Block;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.entity.player.EntityPlayer;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/** Fortune takes its energy for each block, however it is mined. */
@RequiresMod("mekanismmekasuit")
@Mixin(Block.class)
abstract class FortuneEnergy {

    @Shadow(remap = false) protected ThreadLocal<EntityPlayer> harvesters;

    @ModifyVariable(method = "dropBlockAsItemWithChance", at = @At("HEAD"), argsOnly = true, ordinal = 4)
    private int payForFortune(int fortune) {
        EntityPlayer harvester = harvesters.get();
        return EnchantingUnits.payForFortune(harvester, harvester == null ? null : harvester.getHeldItem(), Enchantment.fortune, fortune);
    }

}
