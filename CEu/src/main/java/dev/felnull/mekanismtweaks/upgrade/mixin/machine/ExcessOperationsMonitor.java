package dev.felnull.mekanismtweaks.upgrade.mixin.machine;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.felnull.mekanismtweaks.upgrade.IExcessOperations;
import mekanism.common.base.IUpgradeTile;
import mekanism.common.recipe.cache.CachedRecipe;
import mekanism.common.recipe.cache.IRecipeLookupHandler;
import mekanism.common.recipe.cache.RecipeCacheLookupMonitor;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = RecipeCacheLookupMonitor.class, remap = false)
public abstract class ExcessOperationsMonitor<RECIPE> {

    @Shadow @Final private IRecipeLookupHandler<RECIPE> handler;

    @Unique private final IExcessOperations.Counts nin$counts = new IExcessOperations.Counts();

    @ModifyReturnValue(method = "createNewCachedRecipe", at = @At("RETURN"))
    private CachedRecipe<RECIPE> giveMachineAndCounts(CachedRecipe<RECIPE> recipe) {
        if (recipe == null) return null;

        ((IExcessOperations) recipe).nin$setMachine(handler instanceof IUpgradeTile ? (IUpgradeTile) handler : null);
        ((IExcessOperations) recipe).nin$setCounts(nin$counts);
        return recipe;
    }

}
