package dev.felnull.mekanismtweaks.module.mixin.mekasuit;

import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.module.ModuleEffect;
import mekanism.api.gear.EnchantmentBasedModule;
import mekanism.api.gear.IModule;
import mekanism.common.CommonPlayerTickHandler;
import mekanism.common.MekanismModules;
import mekanism.common.content.gear.ModuleHelper;
import mekanism.common.content.gear.mekasuit.ModuleHydrostaticRepulsorUnit;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ModuleHydrostaticRepulsorUnit.class, remap = false)
class SwimBoostEnergy {

    @ModifyArg(method = "isSwimBoost", at = @At(value = "INVOKE", target = "Lmekanism/api/gear/IModule;hasEnoughEnergy(D)Z"))
    private double affordSwimBoost(double energy, @Local(argsOnly = true) IModule<ModuleHydrostaticRepulsorUnit> module) {
        return energy * module.getInstalledCount();
    }

    @ModifyArg(method = "tickServer", at = @At(value = "INVOKE", target = "Lmekanism/api/gear/IModule;useEnergy(Lnet/minecraft/entity/EntityLivingBase;D)D"), index = 1)
    private double payForSwimBoost(double energy, @Local(argsOnly = true) IModule<ModuleHydrostaticRepulsorUnit> module) {
        return energy * module.getInstalledCount();
    }

}

@Mixin(value = ModuleHydrostaticRepulsorUnit.class, remap = false)
class SwimBoostFromFirst {

    @ModifyConstant(method = "isSwimBoost", constant = @Constant(intValue = ModuleHydrostaticRepulsorUnit.BOOST_STACKS))
    private int boostFromFirstUnit(int stacks) {
        return 1;
    }

    @ModifyConstant(method = "/^lambda\\$init\\$/", constant = @Constant(intValue = ModuleHydrostaticRepulsorUnit.BOOST_STACKS))
    private static int toggleFromFirstUnit(int stacks) {
        return 1;
    }

}

/** The swim speed takes the place of the module's Depth Strider, which is left to enchanting. */
@Mixin(value = ModuleHydrostaticRepulsorUnit.class, remap = false)
abstract class SwimBoostDepthStrider extends EnchantmentBasedModule<ModuleHydrostaticRepulsorUnit> {

    @Override
    public void onAdded(IModule<ModuleHydrostaticRepulsorUnit> module, boolean first) {}

    @Override
    public void onRemoved(IModule<ModuleHydrostaticRepulsorUnit> module, boolean last) {}

    @Override
    public void onEnabledStateChange(IModule<ModuleHydrostaticRepulsorUnit> module) {}

    /** What the module had given without the swim speed. */
    @Inject(method = "tickServer", at = @At("HEAD"))
    private void dropDepthStrider(IModule<ModuleHydrostaticRepulsorUnit> module, EntityPlayer player, CallbackInfo ci) {
        ModuleEffect.setModuleLevel(module.getContainer(), getEnchantment(), 0);
    }

}

@Mixin(value = CommonPlayerTickHandler.class, remap = false)
class SwimBoost {

    /** On the client too, which moves its own player and would hear of the server's boost only some ticks into the water. */
    @Inject(method = "onTick", at = @At("HEAD"))
    private void boostSwimming(TickEvent.PlayerTickEvent event, CallbackInfo ci) {
        if (event.phase != TickEvent.Phase.END) return;
        EntityPlayer player = event.player;
        IModule<ModuleHydrostaticRepulsorUnit> module = ModuleHelper.get().load(player.getItemStackFromSlot(EntityEquipmentSlot.LEGS), MekanismModules.HYDROSTATIC_REPULSOR_UNIT);
        ModuleEffect.boostSwimming(player, module != null && module.isEnabled() && module.getCustomInstance().isSwimBoost(module, player) ? module.getInstalledCount() : 0);
    }

}
