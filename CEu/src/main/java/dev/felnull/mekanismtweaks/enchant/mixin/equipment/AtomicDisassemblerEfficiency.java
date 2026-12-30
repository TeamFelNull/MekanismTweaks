package dev.felnull.mekanismtweaks.enchant.mixin.equipment;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import net.minecraft.entity.player.EntityPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EntityPlayer.class)
public class AtomicDisassemblerEfficiency {

    /** Efficiency multiplies the Atomic Disassembler's and the Meka-Tool's own efficiency instead. */
    @ModifyExpressionValue(method = "getDigSpeed(Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/util/math/BlockPos;)F", at = @At(value = "INVOKE", target = "Lnet/minecraft/enchantment/EnchantmentHelper;getEfficiencyModifier(Lnet/minecraft/entity/EntityLivingBase;)I", remap = true), remap = false)
    private int skipAddedEfficiency(int original) {
        return MekanismTweaks.enableEfficiencyAtomicDisassembler && EnchantmentEffect.takesDisassemblerEnchant(((EntityPlayer) (Object) this).getHeldItemMainhand().getItem()) ? 0 : original;
    }

}
