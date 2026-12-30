package dev.felnull.mekanismtweaks.enchant.mixin.equipment;

import com.jerry.mekextras.common.content.reactor.SynchronizedExtraReactorData;
import com.jerry.mekextras.common.item.ItemNaquadahHohlraum;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import dev.felnull.mekanismtweaks.RequiresMod;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import mekanism.api.gas.GasStack;
import mekanism.api.inventory.IInventorySlot;
import mekanism.common.inventory.slot.gas.GasInventorySlot;
import mekanism.generators.common.FusionReactor;
import mekanism.generators.common.item.ItemHohlraum;
import mekanism.generators.common.slot.ReactorInventorySlot;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@RequiresMod("mekanismgenerators")
@Mixin(value = FusionReactor.class, remap = false)
class Hohlraum {

    /** A Hohlraum ignites the reactor once it holds what one without Holding does, or anything with Infinity, and uses up all it holds. */
    @ModifyReturnValue(method = "hasHohlraum", at = @At(value = "RETURN", ordinal = 0))
    private boolean readyWithEnough(boolean original, @Local ItemStack hohlraum, @Local GasStack gasStack) {
        return gasStack != null && (gasStack.amount >= ItemHohlraum.getMaxGasCapacity() || EnchantmentEffect.hasInfinity(hohlraum));
    }

    @WrapWithCondition(method = "vaporiseHohlraum", at = @At(value = "INVOKE", target = "Lmekanism/api/inventory/IInventorySlot;setEmpty()V"))
    private boolean keepHohlraum(IInventorySlot instance, @Local ItemStack hohlraum) {
        return !EnchantmentEffect.hasInfinity(hohlraum) && !EnchantmentEffect.negateDamage(hohlraum);
    }

}

@RequiresMod("mekanismgenerators")
@Mixin(value = ItemHohlraum.class, remap = false)
abstract class HohlraumReady {

    @Shadow public abstract GasStack getContainedGas(ItemStack stack);

    @ModifyReturnValue(method = "isReadyForReaction", at = @At("RETURN"))
    private boolean readyWithEnough(boolean original, ItemStack stack) {
        GasStack gas = getContainedGas(stack);
        return gas != null && (gas.amount >= ItemHohlraum.getMaxGasCapacity() || EnchantmentEffect.hasInfinity(stack));
    }

}

@RequiresMod("mekanism_extras")
@Mixin(value = SynchronizedExtraReactorData.class, remap = false)
abstract class NaquadahHohlraum {

    @WrapWithCondition(method = "igniteHohlraum", at = @At(value = "INVOKE", target = "Lmekanism/generators/common/slot/ReactorInventorySlot;setEmpty()V"))
    private boolean keepHohlraum(ReactorInventorySlot instance, @Local ItemStack stack) {
        return !EnchantmentEffect.hasInfinity(stack) && !EnchantmentEffect.negateDamage(stack);
    }

    @Shadow public boolean burning;

    @Shadow protected abstract void injectFuel();

    @Shadow protected abstract boolean burnFromFuel();

    // As Fusion Reactor, it burns in the tick it is ignited, and out of fuel goes out for a tick before what is left of the Hohlraum ignites it again.

    @Inject(method = "tick", at = @At(value = "INVOKE", target = "Lcom/jerry/mekextras/common/content/reactor/SynchronizedExtraReactorData;igniteHohlraum()V", shift = At.Shift.AFTER))
    private void burnAtOnce(World world, CallbackInfo ci) {
        if (!burning) return;
        injectFuel();
        burnFromFuel();
    }

    @ModifyExpressionValue(method = "tick", at = @At(value = "INVOKE", target = "Lcom/jerry/mekextras/common/content/reactor/SynchronizedExtraReactorData;burnFromFuel()Z"))
    private boolean goOut(boolean burnt, @Share("isOut") LocalBooleanRef isOut) {
        isOut.set(!burnt);
        return burnt;
    }

    @ModifyExpressionValue(method = "tick", at = @At(value = "INVOKE", target = "Lcom/jerry/mekextras/common/content/reactor/SynchronizedExtraReactorData;hasReadyHohlraum()Z"))
    private boolean igniteNextTick(boolean ready, @Share("isOut") LocalBooleanRef isOut) {
        return ready && !isOut.get();
    }

}

@RequiresMod("mekanism_extras")
@Mixin(value = ItemNaquadahHohlraum.class, remap = false)
abstract class NaquadahHohlraumReady {

    @Shadow public abstract GasStack getContainedGas(ItemStack stack);

    /** As a Hohlraum (readyWithEnough), for the reactor and the tooltip. */
    @ModifyReturnValue(method = "isReadyForReaction", at = @At("RETURN"))
    private boolean readyWithEnough(boolean original, ItemStack stack) {
        GasStack gas = getContainedGas(stack);
        return gas != null && (gas.amount >= ItemNaquadahHohlraum.CAPACITY || EnchantmentEffect.hasInfinity(stack));
    }

    @SideOnly(Side.CLIENT)
    @ModifyExpressionValue(method = "addInformation", at = @At(value = "CONSTANT", args = "intValue=100"), remap = true)
    private int showHolding(int original, @Local(argsOnly = true) ItemStack stack) {
        return GasInventorySlot.getTankCapacity(stack, 0);
    }

}
