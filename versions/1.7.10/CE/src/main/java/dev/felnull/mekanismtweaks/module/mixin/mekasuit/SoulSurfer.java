package dev.felnull.mekanismtweaks.module.mixin.mekasuit;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import cpw.mods.fml.common.gameevent.TickEvent.Phase;
import cpw.mods.fml.common.gameevent.TickEvent.PlayerTickEvent;
import dev.felnull.mekanismtweaks.RequiresMod;
import dev.felnull.mekanismtweaks.module.ModuleEffect;
import mekanism.mekasuit.common.content.gear.MekaSuitMobilityHandler;
import mekanism.mekasuit.common.content.gear.MekaSuitMobilityHelper;
import net.minecraft.block.BlockSoulSand;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Soul Surfer Units are as Soul Speed, where Mekanism CE only gives back some of what soul sand takes. */
@RequiresMod("mekanismmekasuit")
@Mixin(value = MekaSuitMobilityHandler.class, remap = false)
class SoulSurfer {

    /** Whatever is worn, as those taken off no longer work. */
    @Inject(method = "onPlayerTick", at = @At("HEAD"))
    private void surf(PlayerTickEvent event, CallbackInfo ci) {
        if (event.phase != Phase.END || event.player.worldObj.isRemote) return;
        ItemStack boots = event.player.getCurrentArmor(0);
        ModuleEffect.surf(event.player, boots, MekaSuitMobilityHelper.getSoulSurferLevel(boots));
    }

    @WrapWithCondition(method = "onPlayerTick", at = @At(value = "INVOKE", target = "Lmekanism/mekasuit/common/content/gear/MekaSuitMobilityHelper;applySoulSurfer(Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/item/ItemStack;)V"))
    private boolean leaveMotion(EntityPlayer player, ItemStack boots) {
        return false;
    }

}

/** Soul sand does not slow those surfing on it. */
@RequiresMod("mekanismmekasuit")
@Mixin(BlockSoulSand.class)
class SoulSurferSand {

    @WrapMethod(method = "onEntityCollidedWithBlock")
    private void slowOthers(World worldIn, int x, int y, int z, Entity entityIn, Operation<Void> original) {
        if (!(entityIn instanceof EntityPlayer) || !ModuleEffect.isSurfing((EntityPlayer) entityIn)) original.call(worldIn, x, y, z, entityIn);
    }

}
