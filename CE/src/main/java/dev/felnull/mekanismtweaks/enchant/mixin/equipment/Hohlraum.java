package dev.felnull.mekanismtweaks.enchant.mixin.equipment;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.RequiresMod;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import mekanism.api.EnumColor;
import mekanism.api.gas.GasStack;
import mekanism.common.util.LangUtils;
import mekanism.generators.common.FusionReactor;
import mekanism.generators.common.item.ItemHohlraum;
import net.minecraft.item.ItemStack;
import net.minecraft.util.NonNullList;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@RequiresMod("mekanismgenerators")
@Mixin(value = FusionReactor.class, remap = false)
class Hohlraum {

    /** A Hohlraum ignites the reactor once it holds what one without Holding does, or anything with Infinity, and uses up all it holds. */
    @ModifyReturnValue(method = "hasHohlraum", at = @At(value = "RETURN", ordinal = 0))
    private boolean readyWithEnough(boolean original, @Local ItemStack hohlraum, @Local GasStack gasStack) {
        return gasStack != null && (gasStack.amount >= ItemHohlraum.MAX_GAS || EnchantmentEffect.hasInfinity(hohlraum));
    }

    @WrapOperation(method = "vaporiseHohlraum", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/NonNullList;set(ILjava/lang/Object;)Ljava/lang/Object;", remap = true))
    private Object keepHohlraum(NonNullList<ItemStack> instance, int p_set_1_, Object p_set_2_, Operation<Object> original) {
        ItemStack hohlraum = instance.get(p_set_1_);
        return EnchantmentEffect.hasInfinity(hohlraum) || EnchantmentEffect.negateDamage(hohlraum) ? hohlraum : original.call(instance, p_set_1_, p_set_2_);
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
