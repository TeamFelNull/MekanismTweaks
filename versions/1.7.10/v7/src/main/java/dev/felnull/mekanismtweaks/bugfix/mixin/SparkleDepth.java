package dev.felnull.mekanismtweaks.bugfix.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import mekanism.client.ThreadTankSparkle;
import mekanism.common.tile.TileEntityDynamicTank;
import net.minecraft.tileentity.TileEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayDeque;
import java.util.Queue;
import java.util.Set;

/** Mekanism looks for the blocks to sparkle as many calls deep as they are, and gives up at some thousands. */
@Mixin(value = ThreadTankSparkle.class, remap = false)
abstract class SparkleDepth {

    @Shadow public Set<TileEntity> iteratedNodes;
    @Unique private final Queue<TileEntityDynamicTank> nin$next = new ArrayDeque<>();

    @Shadow public abstract void loop(TileEntityDynamicTank tileEntity);

    @WrapWithCondition(method = "loop", at = @At(value = "INVOKE", target = "Lmekanism/client/ThreadTankSparkle;loop(Lmekanism/common/tile/TileEntityDynamicTank;)V"))
    private boolean lookLater(ThreadTankSparkle animation, TileEntityDynamicTank tileEntity) {
        if (iteratedNodes.add(tileEntity)) nin$next.add(tileEntity);
        return false;
    }

    @Inject(method = "run", at = @At(value = "INVOKE", target = "Lmekanism/client/ThreadTankSparkle;loop(Lmekanism/common/tile/TileEntityDynamicTank;)V", shift = At.Shift.AFTER))
    private void lookFurther(CallbackInfo ci) {
        while (!nin$next.isEmpty()) loop(nin$next.remove());
    }

}
