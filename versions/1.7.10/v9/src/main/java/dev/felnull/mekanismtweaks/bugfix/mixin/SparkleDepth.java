package dev.felnull.mekanismtweaks.bugfix.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import mekanism.api.Coord4D;
import mekanism.client.SparkleAnimation;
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

/** Mekanism looks for the blocks to sparkle as many calls deep as they are, and crashes at some thousands. */
@Mixin(value = SparkleAnimation.class, remap = false)
abstract class SparkleDepth {

    @Shadow public Set<Coord4D> iteratedNodes;
    @Unique private final Queue<TileEntity> nin$next = new ArrayDeque<>();

    @Shadow public abstract void loop(TileEntity tileEntity);

    @WrapWithCondition(method = "loop", at = @At(value = "INVOKE", target = "Lmekanism/client/SparkleAnimation;loop(Lnet/minecraft/tileentity/TileEntity;)V"))
    private boolean lookLater(SparkleAnimation animation, TileEntity tileEntity) {
        if (iteratedNodes.add(Coord4D.get(tileEntity))) nin$next.add(tileEntity);
        return false;
    }

    @Inject(method = "run", at = @At(value = "INVOKE", target = "Lmekanism/client/SparkleAnimation;loop(Lnet/minecraft/tileentity/TileEntity;)V", shift = At.Shift.AFTER))
    private void lookFurther(CallbackInfo ci) {
        while (!nin$next.isEmpty()) loop(nin$next.remove());
    }

}
