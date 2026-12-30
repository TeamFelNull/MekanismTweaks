package dev.felnull.mekanismtweaks.enchant.mixin.equipment;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import dev.felnull.mekanismtweaks.RequiresMod;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import mekanism.ultimate.common.item.ItemCanteen;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@RequiresMod("mekanismultimate")
@Mixin(value = ItemCanteen.class, remap = false)
public class Canteen {

    @WrapWithCondition(method = "onItemUseFinish", at = @At(value = "INVOKE", target = "Lmekanism/ultimate/common/item/ItemCanteen;setFluid(Lnet/minecraft/item/ItemStack;I)V", remap = false), remap = true)
    private boolean savePaste(ItemCanteen instance, ItemStack container, int amount) {
        return !EnchantmentEffect.negateDamage(container);
    }

}
