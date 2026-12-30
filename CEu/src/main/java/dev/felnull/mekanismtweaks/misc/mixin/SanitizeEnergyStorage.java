package dev.felnull.mekanismtweaks.misc.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.jerry.mekextras.common.tier.ECTier;
import com.jerry.mekextras.common.tier.ICTier;
import com.jerry.mekextras.common.tier.IPTier;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.RequiresMod;
import dev.felnull.mekanismtweaks.misc.EnergyStorage;
import mekanism.common.config.options.DoubleOption;
import mekanism.common.content.gear.shared.ModuleEnergyUnit;
import mekanism.common.item.ItemEnergized;
import mekanism.common.item.ItemFreeRunners;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Locale;

@Mixin(value = {ItemEnergized.class, ItemFreeRunners.class}, remap = false)
abstract class SanitizeEnergyStorageItem {

    @ModifyReturnValue(method = "getEnergyCapacity", at = @At("RETURN"))
    private double sanitizeCapacity(double original) {
        return EnergyStorage.sanitize(original);
    }

}

@Mixin(value = ModuleEnergyUnit.class, remap = false)
abstract class SanitizeEnergyStorageModule {

    /** A configured base can still overflow after the Energy Unit multiplier. */
    @ModifyReturnValue(method = {"getEnergyCapacity*", "getChargeRate*"}, at = @At("RETURN"))
    private double capScaledEnergy(double value) {
        return MekanismTweaks.sanitizeEnergyStorage ? Math.min(Double.MAX_VALUE, value) : value;
    }

}

@RequiresMod("mekanism_extras")
@Mixin(value = {ECTier.class, ICTier.class}, remap = false)
abstract class SanitizeEnergyStorageExtraCapacity {

    @ModifyReturnValue(method = "getMaxEnergy", at = @At("RETURN"))
    private long sanitizeCapacity(long original) {
        return EnergyStorage.sanitize(original);
    }

}

@RequiresMod("mekanism_extras")
@Mixin(value = {ECTier.class, IPTier.class}, remap = false)
abstract class SanitizeEnergyStorageExtraOutput {

    @ModifyReturnValue(method = "getOutput", at = @At("RETURN"))
    private long sanitizeOutput(long original) {
        return EnergyStorage.sanitize(original);
    }

}

/** Adjust storage and charging options when read, before any capacity-derived rate or module multiplier. */
@Mixin(value = DoubleOption.class, remap = false)
abstract class SanitizeEnergyStorageOption {

    @Unique private boolean nin$energyStorage;

    @Inject(method = {"<init>(Lmekanism/common/config/BaseConfig;Ljava/lang/String;DLjava/lang/String;)V",
            "<init>(Lmekanism/common/config/BaseConfig;Ljava/lang/String;Ljava/lang/String;DLjava/lang/String;)V"}, at = @At("RETURN"))
    private void classifyOption(CallbackInfo ci) {
        DoubleOption option = (DoubleOption) (Object) this;
        String key = option.key().toLowerCase(Locale.ROOT);
        nin$energyStorage = key.endsWith("chargerate") || key.endsWith("baseenergycapacity")
                || key.equals("hybridstorageenergy") || key.endsWith("wirelesschargingmaxenergy")
                || "tier".equals(option.category()) && (key.endsWith("energycubemaxenergy") || key.endsWith("energycubeoutput")
                || key.endsWith("inductioncellmaxenergy") || key.endsWith("inductionprovideroutput"));
    }

    @ModifyReturnValue(method = "val", at = @At("RETURN"))
    private double sanitizeConfiguredStorage(double original) {
        return nin$energyStorage ? EnergyStorage.sanitize(original) : original;
    }

}

@Pseudo
@RequiresMod("mekanismecoenergistics")
@Mixin(targets = "aeternal.ecoenergistics.common.item.ItemEcoEnergized", remap = false)
abstract class LegacyEnergyItem {

    @ModifyReturnValue(method = "getMaxEnergy", at = @At("RETURN"))
    private double sanitizeLegacyCapacity(double original) {
        return EnergyStorage.sanitize(original);
    }

    @WrapWithCondition(method = "setEnergy", at = @At(value = "INVOKE", target = "Lnet/minecraft/item/ItemStack;setTagCompound(Lnet/minecraft/nbt/NBTTagCompound;)V", remap = true))
    private boolean keepOtherItemData(ItemStack stack, NBTTagCompound replacement) {
        return stack.getTagCompound().getKeySet().size() == 1;
    }

}
