package dev.felnull.mekanismtweaks.misc.mixin;

import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.misc.GabaAna.Harvest;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraftforge.common.ForgeHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = ForgeHooks.class, remap = false)
public class AtomicDisassemblerBreakPrediction {

    /** The rest of a vein only needs the usual chunk updates after breaking. */
    @Expression("?.?(?, ?, ?) == null")
    @ModifyExpressionValue(method = "onBlockBreakEvent", at = @At(value = "MIXINEXTRAS:EXPRESSION", ordinal = 0))
    private static boolean predictBreak(boolean noTileEntity, @Local(argsOnly = true) EntityPlayerMP player,
                                        @Local(argsOnly = true, ordinal = 0) int x, @Local(argsOnly = true, ordinal = 1) int y, @Local(argsOnly = true, ordinal = 2) int z) {
        return noTileEntity && !Harvest.breaking(player, x, y, z);
    }

}
