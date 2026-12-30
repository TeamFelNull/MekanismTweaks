package dev.felnull.mekanismtweaks.module.mixin.mekasuit;

import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.RequiresMod;
import dev.felnull.mekanismtweaks.module.Magnet;
import dev.felnull.mekanismtweaks.module.ModuleEffect;
import dev.felnull.mekanismtweaks.misc.MekaGearLevels;
import mekanism.mekasuit.api.gear.ModuleData;
import mekanism.mekasuit.api.gear.ModuleTarget;
import mekanism.mekasuit.common.config.MekaSuitConfig;
import mekanism.mekasuit.common.content.gear.MekaSuitMobilityHelper;
import mekanism.mekasuit.common.content.gear.MekaSuitModules;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@RequiresMod("mekanismmekasuit")
@Mixin(value = MekaSuitMobilityHelper.class, remap = false)
class MagneticAttraction {

    @ModifyVariable(method = "attractItems(Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/item/ItemStack;F)V", at = @At("HEAD"), argsOnly = true)
    private static float rangePerUnit(float range, EntityPlayer player, ItemStack boots) {
        return ModuleEffect.entityRange(nin$units(boots));
    }

    @Inject(method = "attractItems(Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/item/ItemStack;F)V", at = @At("HEAD"), cancellable = true)
    private static void stopWhileSneaking(EntityPlayer player, ItemStack boots, float range, CallbackInfo ci) {
        if (player.isSneaking()) ci.cancel();
    }

    @Inject(method = "attractItems(Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/item/ItemStack;F)V", at = @At(value = "FIELD", target = "Lnet/minecraft/entity/item/EntityItem;velocityChanged:Z", opcode = Opcodes.PUTFIELD, shift = At.Shift.AFTER, remap = true))
    private static void followPlayer(EntityPlayer player, ItemStack boots, float range, CallbackInfo ci, @Local EntityItem item) {
        Magnet.pull(item, player, nin$units(boots));
    }

    @ModifyConstant(method = "attractItems(Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/item/ItemStack;F)V", constant = @Constant(doubleValue = 4D))
    private static double rangeOffset(double original) {
        return 0;
    }

    /** At the player too, else the item keeps the speed it came with, slides off and is pulled back, again and again. */
    @ModifyConstant(method = "attractItems(Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/item/ItemStack;F)V", constant = @Constant(doubleValue = 0.001D))
    private static double pullAtPlayer(double nearest) {
        return -1;
    }

    @Inject(method = "attractItems(Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/item/ItemStack;F)V", at = @At("TAIL"))
    private static void attractOrbs(EntityPlayer player, ItemStack boots, float range, CallbackInfo ci) {
        if (range <= 0) return;
        long usage = (long) Math.ceil(MekaSuitConfig.suitItemAttractionUsage * (double) range);
        if (!MekaSuitMobilityHelper.canUseEnergy(boots, player, usage)) return;
        double reach = range;
        for (Object candidate : player.worldObj.getEntitiesWithinAABB(Entity.class, player.boundingBox.expand(reach, reach, reach))) {
            Entity orb = (Entity) candidate;
            if (!Magnet.isOrb(orb)) continue;
            if (!MekaSuitMobilityHelper.useEnergy(boots, player, usage)) break;
            Magnet.pullOrb(orb, player, nin$units(boots));
        }
    }

    /** The units the selected range takes. */
    @Unique
    private static int nin$units(ItemStack boots) {
        ModuleData unit = MekaSuitMobilityHelper.getEnabled(boots, ModuleTarget.BOOTS, MekaSuitModules.MAGNETIC_ATTRACTION_UNIT);
        return unit == null ? 0 : MekaGearLevels.magneticStage(unit.getEnumConfig("range"));
    }

}
