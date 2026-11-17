package dev.felnull.mekanismtweaks.mixin.enchant.equipment;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import mekanism.common.item.ItemAtomicDisassembler;
import net.minecraft.entity.player.EntityPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EntityPlayer.class)
public class AtomicDisassemblerEfficiency {

    /**
     * Efficiency multiplies the Atomic Disassembler's own efficiency instead.
     */
    @ModifyExpressionValue(method = "getDigSpeed(Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/util/math/BlockPos;)F", at = @At(value = "INVOKE", target = "Lnet/minecraft/enchantment/EnchantmentHelper;getEfficiencyModifier(Lnet/minecraft/entity/EntityLivingBase;)I", remap = true), remap = false)
    private int skipAddedEfficiency(int original) {
        return ((EntityPlayer) (Object) this).getHeldItemMainhand().getItem() instanceof ItemAtomicDisassembler ? 0 : original;
    }

}
