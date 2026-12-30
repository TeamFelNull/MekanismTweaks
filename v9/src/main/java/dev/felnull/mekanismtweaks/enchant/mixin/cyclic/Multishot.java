package dev.felnull.mekanismtweaks.enchant.mixin.cyclic;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.lothrazar.cyclicmagic.enchant.EnchantMultishot;
import dev.felnull.mekanismtweaks.RequiresMod;
import dev.felnull.mekanismtweaks.enchant.CyclicEnchantments;
import mekanism.common.item.ItemElectricBow;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import net.minecraftforge.event.entity.player.ArrowLooseEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = EnchantMultishot.class, remap = false)
public class Multishot {

    /** Electric Bow fires its own arrows beside, below. */
    @ModifyExpressionValue(method = "onPlayerUpdate", at = @At(value = "INVOKE", target = "Lcom/lothrazar/cyclicmagic/enchant/EnchantMultishot;getCurrentLevelTool(Lnet/minecraft/item/ItemStack;)I"))
    private int notElectricBow(int level, @Local ItemStack stackBow) {
        return stackBow.getItem() instanceof ItemElectricBow ? 0 : level;
    }

}

@Mixin(value = ItemElectricBow.class, remap = false)
class MultishotElectricBow {

    @WrapOperation(method = "onPlayerStoppedUsing", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;spawnEntity(Lnet/minecraft/entity/Entity;)Z"), remap = true)
    private boolean fireBeside(World world, Entity entityarrow, Operation<Boolean> original, ItemStack itemstack, World worldIn, EntityLivingBase entityLiving) {
        CyclicEnchantments.fireBeside((EntityPlayer) entityLiving, (EntityArrow) entityarrow, itemstack);
        return original.call(world, entityarrow);
    }

}

/** CoFH Core fires Electric Bow itself, and cancels the event before Cyclic. */
@RequiresMod("cofhcore")
@Mixin(value = cofh.core.proxy.EventHandler.class, remap = false)
class MultishotCoFHBow {

    @WrapOperation(method = "handleArrowLooseEvent", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;spawnEntity(Lnet/minecraft/entity/Entity;)Z", remap = true))
    private boolean fireBeside(World world, Entity arrow, Operation<Boolean> original, ArrowLooseEvent event) {
        if (event.getBow().getItem() instanceof ItemElectricBow) CyclicEnchantments.fireBeside(event.getEntityPlayer(), (EntityArrow) arrow, event.getBow());
        return original.call(world, arrow);
    }

}
