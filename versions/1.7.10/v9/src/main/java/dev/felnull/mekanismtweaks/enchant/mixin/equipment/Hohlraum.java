package dev.felnull.mekanismtweaks.enchant.mixin.equipment;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import dev.felnull.mekanismtweaks.RequiresMod;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import mekanism.api.EnumColor;
import mekanism.api.gas.GasStack;
import mekanism.common.util.LangUtils;
import mekanism.generators.common.FusionReactor;
import mekanism.generators.common.item.ItemHohlraum;
import mekanism.generators.common.tile.reactor.TileEntityReactorController;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@RequiresMod("mekanismgenerators")
@Mixin(value = FusionReactor.class, remap = false)
class Hohlraum {

    @Shadow public TileEntityReactorController controller;

    /** A Hohlraum ignites the reactor once it holds what one without Holding does, or anything with Infinity, and uses up all it holds. */
    @ModifyReturnValue(method = "hasHohlraum", at = @At(value = "RETURN", ordinal = 0))
    private boolean readyWithEnough(boolean original, @Local ItemStack hohlraum, @Local GasStack gasStack) {
        return gasStack != null && (gasStack.amount >= ItemHohlraum.MAX_GAS || EnchantmentEffect.hasInfinity(hohlraum));
    }

    @Inject(method = "vaporiseHohlraum", at = @At("HEAD"))
    private void rememberHohlraum(CallbackInfo ci, @Share("hohlraum") LocalRef<ItemStack> hohlraum) {
        hohlraum.set(controller.inventory[0]);
    }

    /** Mekanism empties the slot, which uses the Hohlraum up: it is put back with its fuel. */
    @Inject(method = "vaporiseHohlraum", at = @At("TAIL"))
    private void keepHohlraum(CallbackInfo ci, @Share("hohlraum") LocalRef<ItemStack> hohlraum) {
        ItemStack stack = hohlraum.get();
        if (stack != null && (EnchantmentEffect.hasInfinity(stack) || EnchantmentEffect.negateDamage(stack))) controller.inventory[0] = stack;
    }

}

@RequiresMod("mekanismgenerators")
@Mixin(value = ItemHohlraum.class, remap = false)
class HohlraumTooltip {

    @SideOnly(Side.CLIENT)
    @ModifyArg(method = "addInformation", at = @At(value = "INVOKE", target = "Ljava/util/List;add(Ljava/lang/Object;)Z", ordinal = 4, remap = false), remap = true)
    private Object showReadyWithEnough(Object e, @Local(argsOnly = true) ItemStack itemstack, @Local GasStack gasStack) {
        return gasStack.amount >= ItemHohlraum.MAX_GAS || EnchantmentEffect.hasInfinity(itemstack) ? EnumColor.DARK_GREEN + LangUtils.localize("tooltip.readyForReaction") + "!" : e;
    }

}
