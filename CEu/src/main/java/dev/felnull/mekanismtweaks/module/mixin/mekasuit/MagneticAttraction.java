package dev.felnull.mekanismtweaks.module.mixin.mekasuit;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.module.Magnet;
import dev.felnull.mekanismtweaks.module.ModuleEffect;
import mekanism.api.energy.IEnergyContainer;
import mekanism.api.gear.config.IModuleConfigItem;
import mekanism.api.gear.IModule;
import mekanism.common.config.MekanismConfig;
import mekanism.common.content.gear.mekasuit.ModuleMagneticAttractionUnit;
import mekanism.common.content.gear.mekasuit.ModuleMagneticAttractionUnit.Range;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraftforge.common.util.EnumHelper;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(value = ModuleMagneticAttractionUnit.class, remap = false)
class MagneticAttraction {

    @Shadow private IModuleConfigItem<Range> range;

    @Inject(method = "tickServer", at = @At("HEAD"), cancellable = true)
    private void stopWhileSneaking(IModule<ModuleMagneticAttractionUnit> module, EntityPlayer player, CallbackInfo ci) {
        if (player.isSneaking()) ci.cancel();
    }

    @ModifyConstant(method = "tickServer", constant = @Constant(floatValue = 4F))
    private float rangeOffset(float original) {
        return 0;
    }

    /** At the player too, else the item keeps the speed it came with, slides off and is pulled back, again and again. */
    @ModifyConstant(method = "tickServer", constant = @Constant(doubleValue = 0.001D))
    private double pullAtPlayer(double nearest) {
        return -1;
    }

    @WrapWithCondition(method = "tickServer", at = @At(value = "INVOKE", target = "Lmekanism/common/content/gear/mekasuit/ModuleMagneticAttractionUnit;pullItem(Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/entity/item/EntityItem;)V"))
    private boolean followPlayer(ModuleMagneticAttractionUnit unit, EntityPlayer player, EntityItem item) {
        Magnet.pull(item, player, range.get().ordinal());
        return false;
    }

    @Inject(method = "tickServer", at = @At("TAIL"))
    private void attractOrbs(IModule<ModuleMagneticAttractionUnit> module, EntityPlayer player, CallbackInfo ci) {
        float value = range.get().getRange();
        if (value <= 0) return;
        double usage = MekanismConfig.current().meka.mekaSuitEnergyUsageItemAttraction.val() * value;
        boolean free = usage == 0 || player.isCreative();
        IEnergyContainer energy = free ? null : module.getEnergyContainer();
        if (!free && (energy == null || energy.getEnergy() < usage)) return;
        for (Entity orb : player.world.getEntitiesWithinAABB(Entity.class, player.getEntityBoundingBox().grow(value), Magnet::isOrb)) {
            if (!free && (energy.getEnergy() < usage || module.useEnergy(player, energy, usage, true) == 0)) break;
            Magnet.pullOrb(orb, player, range.get().ordinal());
        }
    }

}

@Mixin(value = Range.class, remap = false)
class MagneticLevels {

    @Redirect(method = "<init>", at = @At(value = "INVOKE", target = "Ljava/lang/Float;toString(F)Ljava/lang/String;"))
    private static String formatRange(float range) {
        return Integer.toString((int) range);
    }

    @ModifyConstant(method = "<clinit>", constant = {@Constant(floatValue = 1F), @Constant(floatValue = 3F), @Constant(floatValue = 5F), @Constant(floatValue = 10F)})
    private static float rangePerUnit(float range) {
        return ModuleEffect.entityRange(range == 1F ? 1 : range == 3F ? 2 : range == 5F ? 3 : 4);
    }

    @Inject(method = "<clinit>", at = @At("TAIL"))
    private static void addRangeLevels(CallbackInfo ci) {
        for (int stage = 5; stage <= MekanismTweaks.maxMagnet; stage++)
            EnumHelper.addEnum(Range.class, "STAGE_" + stage, new Class<?>[]{float.class}, ModuleEffect.entityRange(stage));
    }

}
