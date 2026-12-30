package dev.felnull.mekanismtweaks.enchant.mixin.cyclic;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.lothrazar.cyclicmagic.enchant.EnchantQuickdraw;
import dev.felnull.mekanismtweaks.enchant.CyclicEnchantments;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import mekanism.api.gas.Gas;
import mekanism.api.gas.GasStack;
import mekanism.common.CommonPlayerTickHandler;
import mekanism.common.entity.EntityFlame;
import mekanism.common.item.ItemElectricBow;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemBow;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = EnchantQuickdraw.class, remap = false)
public class Quickdraw {

    /** Draws Electric Bow, which is no ItemBow, as fast as bows. */
    @Definition(id = "ItemBow", type = ItemBow.class)
    @Expression("? instanceof ItemBow")
    @WrapOperation(method = "onPlayerUpdate", at = @At("MIXINEXTRAS:EXPRESSION"))
    private boolean drawElectricBow(Object item, Operation<Boolean> original) {
        return original.call(item) || item instanceof ItemElectricBow;
    }

}

/** Flamethrower fires three times a tick with Quickdraw, as bows draw three ticks a tick, and also from both sides with Multishot. Outside CoFH Core's Multishot and Unbreaking, which act on each. */
@Mixin(value = CommonPlayerTickHandler.class, priority = 1100, remap = false)
class FlamethrowerShots {

    @WrapOperation(method = "tickEnd", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;spawnEntity(Lnet/minecraft/entity/Entity;)Z", remap = true))
    private boolean fireMore(World world, Entity flame, Operation<Boolean> original, EntityPlayer player) {
        ItemStack weapon = player.inventory.getCurrentItem();
        int pulls = CyclicEnchantments.hasQuickdraw(weapon) ? 3 : 1, sides = CyclicEnchantments.hasMultishot(weapon) ? 1 : 0;
        if (pulls == 1 && sides == 0) return original.call(world, flame);

        long volley = EnchantmentEffect.newVolley(world, player);
        for (int pull = 0; pull < pulls; pull++)
            for (int side = -sides; side <= sides; side++) {
                Vec3d beside = CyclicEnchantments.beside(player, side);
                EntityFlame shot = new EntityFlame(player);
                shot.setPosition(flame.posX + beside.x, flame.posY, flame.posZ + beside.z);
                EnchantmentEffect.setVolley(shot, volley); // Which hits in the same tick, as invulnerability is only ignored after the first hit.
                original.call(world, shot);
            }
        return true;
    }

    @WrapOperation(method = "tickEnd", at = @At(value = "INVOKE", target = "Lmekanism/common/inventory/slot/gas/GasInventorySlot;useGas(Lnet/minecraft/item/ItemStack;Lmekanism/api/gas/Gas;I)Lmekanism/api/gas/GasStack;"))
    private GasStack useThrice(ItemStack stack, Gas type, int amount, Operation<GasStack> original) {
        if (CyclicEnchantments.hasQuickdraw(stack)) for (int more = 0; more < 2; more++) original.call(stack, type, amount);
        return original.call(stack, type, amount);
    }

}
