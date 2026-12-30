package dev.felnull.mekanismtweaks.module.mixin.mekatool;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.felnull.mekanismtweaks.RequiresMod;
import dev.felnull.mekanismtweaks.module.ModuleEffect;
import mekanism.mekasuit.api.gear.ModuleData;
import mekanism.mekasuit.api.gear.ModuleType;
import mekanism.mekasuit.common.content.gear.MekaSuitModules;
import mekanism.mekasuit.common.content.gear.MekaToolModuleHelper;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@RequiresMod("mekanismmekasuit")
@Mixin(value = MekaToolModuleHelper.class, remap = false)
class ModuleLevels {

    @Shadow
    private static ModuleData enabled(ItemStack stack, ModuleType type) {
        throw new AssertionError();
    }

    @ModifyReturnValue(method = "getEfficiency", at = @At("RETURN"))
    private static float higherEfficiency(float efficiency, ItemStack stack) {
        int index = nin$mode(stack, MekaSuitModules.EXCAVATION_ESCALATION_UNIT);
        return index >= 6 ? 4 << index : efficiency;
    }

    @ModifyReturnValue(method = "getAttackDamage", at = @At("RETURN"))
    private static int higherAttack(int damage, ItemStack stack) {
        int index = nin$mode(stack, MekaSuitModules.ATTACK_AMPLIFICATION_UNIT);
        return index >= 6 ? ModuleEffect.attackDamage(index - 1) : damage;
    }

    @ModifyReturnValue(method = "getBlastingRadius", at = @At("RETURN"))
    private static int blastingRadius(int radius, ItemStack stack) {
        return Math.max(radius, nin$mode(stack, MekaSuitModules.BLASTING_UNIT));
    }

    @ModifyReturnValue(method = "getVeinMiningRange", at = @At("RETURN"))
    private static int veinRange(int range, ItemStack stack) {
        if (range < 0) return range;
        int stage = Math.max(0, nin$mode(stack, MekaSuitModules.VEIN_MINING_UNIT));
        return 2 * stage;
    }

    @ModifyReturnValue(method = "getFarmingDiameter", at = @At("RETURN"))
    private static int farmingDiameter(int diameter, ItemStack stack) {
        int index = nin$mode(stack, MekaSuitModules.FARMING_UNIT);
        return index >= 5 ? ModuleEffect.farmingDiameter(index) : diameter;
    }

    @Unique
    private static int nin$mode(ItemStack stack, ModuleType type) {
        ModuleData module = enabled(stack, type);
        return module == null ? -1 : type.getAvailableModes(module.getInstalledCount()).indexOf(module.getMode());
    }

}
