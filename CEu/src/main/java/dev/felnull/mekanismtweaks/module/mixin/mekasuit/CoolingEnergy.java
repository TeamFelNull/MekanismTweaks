package dev.felnull.mekanismtweaks.module.mixin.mekasuit;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.RequiresMod;
import dev.felnull.mekanismtweaks.module.Cooling;
import mekanism.api.gear.IModule;
import moremekasuitmodules.common.content.gear.mekanism.mekasuit.ModularHighSpeedCoolingUnit;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.CooldownTracker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/** Each tick of cooldown skipped takes energy, until all are cool. */
@RequiresMod("moremekasuitmodules")
@Mixin(value = ModularHighSpeedCoolingUnit.class, remap = false)
class CoolingEnergy {

    @Inject(method = "tickServer", at = @At("HEAD"))
    private void startTick(IModule<ModularHighSpeedCoolingUnit> module, EntityPlayer player, CallbackInfo ci) {
        ((Cooling.Tracker) player.getCooldownTracker()).nin$cooling(new Cooling(module, player));
    }

    @WrapWithCondition(method = "tickServer", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/CooldownTracker;tick()V", remap = true))
    private boolean payForTick(CooldownTracker cooldowns, @Local(ordinal = 1) List<ItemStack> cooling) {
        return cooling.stream().anyMatch(stack -> cooldowns.hasCooldown(stack.getItem())) && ((Cooling.Tracker) cooldowns).nin$cooling().payForTick();
    }

}

/** What the units leave of a tick goes to what is used next, so that it can be used again in the same tick. */
@RequiresMod("moremekasuitmodules")
@Mixin(CooldownTracker.class)
abstract class CoolingUses implements Cooling.Tracker {

    @Unique private Cooling nin$cooling;

    @Shadow public abstract boolean hasCooldown(Item itemIn);
    @Shadow public abstract void tick();

    @Override
    public Cooling nin$cooling() {
        return nin$cooling;
    }

    @Override
    public void nin$cooling(Cooling cooling) {
        nin$cooling = cooling;
    }

    @Inject(method = "setCooldown", at = @At("TAIL"))
    private void coolAtOnce(Item itemIn, int ticksIn, CallbackInfo ci) {
        while (nin$cooling != null && hasCooldown(itemIn) && nin$cooling.payForTick()) tick();
    }

}
