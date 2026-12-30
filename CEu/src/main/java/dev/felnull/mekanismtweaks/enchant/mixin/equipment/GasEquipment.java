package dev.felnull.mekanismtweaks.enchant.mixin.equipment;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.felnull.mekanismtweaks.RequiresMod;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import mekanism.api.gas.Gas;
import mekanism.api.gas.GasStack;
import mekanism.common.CommonPlayerTickHandler;
import mekanism.common.inventory.slot.gas.GasInventorySlot;
import mekanism.common.item.ItemCanteen;
import mekanism.common.item.ItemJetpack;
import mekanism.common.item.armor.ItemMekaSuitArmor;
import moremekasuitmodules.common.content.gear.mekanism.mekasuit.ModuleOxygenSupplyUnit;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The gas items use themselves, the Flamethrower's and the Scuba Tank's in the player's tick: a saved use gives what it would draw. */
@Mixin(value = {CommonPlayerTickHandler.class, ItemCanteen.class, ItemJetpack.class, ItemMekaSuitArmor.class}, remap = false)
public class GasEquipment {

    @WrapOperation(method = {"tickEnd", "useGas"}, at = @At(value = "INVOKE", target = "Lmekanism/common/inventory/slot/gas/GasInventorySlot;useGas(Lnet/minecraft/item/ItemStack;Lmekanism/api/gas/Gas;I)Lmekanism/api/gas/GasStack;"))
    private GasStack saveGas(ItemStack stack, Gas type, int amount, Operation<GasStack> original) {
        if (!EnchantmentEffect.hasInfinity(stack) && !EnchantmentEffect.negateDamage(stack)) return original.call(stack, type, amount);
        GasStack contained = GasInventorySlot.getContainedGas(stack, type);
        return contained == null || amount <= 0 ? null : new GasStack(type, Math.min(amount, contained.amount));
    }

}

@RequiresMod("moremekasuitmodules")
@Mixin(value = ModuleOxygenSupplyUnit.class, remap = false)
class OxygenSupplyGas {

    @WrapOperation(method = "tickServer", at = @At(value = "INVOKE", target = "Lmekanism/common/inventory/slot/gas/GasInventorySlot;useGas(Lnet/minecraft/item/ItemStack;Lmekanism/api/gas/Gas;I)Lmekanism/api/gas/GasStack;"))
    private GasStack saveGas(ItemStack stack, Gas type, int amount, Operation<GasStack> original) {
        return EnchantmentEffect.negateDamage(stack) ? null : original.call(stack, type, amount);
    }

}
