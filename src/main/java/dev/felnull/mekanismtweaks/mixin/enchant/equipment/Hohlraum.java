package dev.felnull.mekanismtweaks.mixin.enchant.equipment;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.felnull.mekanismtweaks.EnchantmentEffect;
import dev.felnull.mekanismtweaks.RequiresMod;
import mekanism.api.gas.IGasItem;
import mekanism.generators.common.FusionReactor;
import net.minecraft.item.ItemStack;
import net.minecraft.util.NonNullList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@RequiresMod("mekanismgenerators")
@Mixin(value = FusionReactor.class, remap = false)
public class Hohlraum {

    @WrapOperation(method = "vaporiseHohlraum", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/NonNullList;set(ILjava/lang/Object;)Ljava/lang/Object;", remap = true))
    private Object keepHohlraum(NonNullList<ItemStack> instance, int p_set_1_, Object p_set_2_, Operation<Object> original) {
        ItemStack hohlraum = instance.get(p_set_1_);
        if (EnchantmentEffect.hasInfinity(hohlraum)) return hohlraum;
        if (!EnchantmentEffect.negateDamage(hohlraum)) return original.call(instance, p_set_1_, p_set_2_);
        ((IGasItem) hohlraum.getItem()).setGas(hohlraum, null);
        return hohlraum;
    }

}
