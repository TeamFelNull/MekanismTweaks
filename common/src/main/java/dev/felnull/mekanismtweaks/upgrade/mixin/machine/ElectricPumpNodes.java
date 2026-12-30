package dev.felnull.mekanismtweaks.upgrade.mixin.machine;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.felnull.mekanismtweaks.upgrade.PumpNodes;
import mekanism.api.Coord4D;
import mekanism.common.tile.TileEntityElectricPump;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;
import java.util.Set;

/** The pump picks the places it sucked from in random order without copying them all at each suck (PumpNodes). */
@Mixin(value = TileEntityElectricPump.class, remap = false)
abstract class ElectricPumpNodes {

    @Shadow public Set<Coord4D> recurringNodes;

    @Inject(method = "<init>*", at = @At("TAIL"))
    private void pickNodes(CallbackInfo ci) {
        recurringNodes = new PumpNodes();
    }

    @WrapOperation(method = "suck*", at = @At(value = "INVOKE", target = "Ljava/util/Set;toArray([Ljava/lang/Object;)[Ljava/lang/Object;"))
    private Object[] copyNone(Set<Coord4D> instance, Object[] a, Operation<Object[]> original) {
        return a;
    }

    @ModifyExpressionValue(method = "suck*", at = @At(value = "INVOKE", target = "Ljava/util/Arrays;asList([Ljava/lang/Object;)Ljava/util/List;"))
    private List<Coord4D> pick(List<Coord4D> tempPumpList) {
        return ((PumpNodes) recurringNodes).picked();
    }

    @WrapWithCondition(method = "suck*", at = @At(value = "INVOKE", target = "Ljava/util/Collections;shuffle(Ljava/util/List;)V"))
    private boolean shuffleNone(List<Coord4D> tempPumpList) {
        return false;
    }

}
