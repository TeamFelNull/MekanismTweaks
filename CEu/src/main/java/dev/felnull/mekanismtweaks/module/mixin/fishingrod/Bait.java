package dev.felnull.mekanismtweaks.module.mixin.fishingrod;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.felnull.mekanismtweaks.module.UnitLevels;
import mekanism.api.gear.IModule;
import mekanism.common.CommonPlayerTickHandler;
import mekanism.common.item.ItemMekaFishingRod;
import net.minecraftforge.event.entity.player.ItemFishedEvent;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = ItemMekaFishingRod.class, remap = false)
class Bait {

    @ModifyArg(method = "onItemRightClick", remap = true, at = @At(value = "INVOKE", target = "Ljava/lang/Math;min(II)I", remap = false), index = 1)
    private int uncapModules(int maximum) {
        return Integer.MAX_VALUE;
    }

    @WrapOperation(method = "onItemRightClick", remap = true, at = @At(value = "INVOKE", target = "Lmekanism/api/gear/IModule;getInstalledCount()I", remap = false))
    private int fishAtChosenLevel(IModule<?> module, Operation<Integer> original) {
        return UnitLevels.of(module);
    }

}

/** Mekanism's own multiple, of the event's copy of the catches only, which are multiplied already. */
@Mixin(value = CommonPlayerTickHandler.class, remap = false)
class MultipleCatches {

    @Inject(method = "MekaFishRodMultiple", at = @At("HEAD"), cancellable = true)
    private void keepMultiplied(ItemFishedEvent event, CallbackInfo ci) {
        ci.cancel();
    }

}
