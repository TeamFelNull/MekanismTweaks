package dev.felnull.mekanismtweaks.misc.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.misc.AtomicDisassemblerEnergy;
import dev.felnull.mekanismtweaks.misc.MiningTool;
import dev.felnull.mekanismtweaks.misc.GabaAna.Harvest;
import mekanism.common.item.ItemAtomicDisassembler;
import mekanism.common.util.StorageUtils;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.DamageSource;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(value = ItemAtomicDisassembler.class, remap = false)
class AtomicDisassemblerAdaptive {

    @WrapOperation(method = "onBlockDestroyed", remap = true, at = @At(value = "INVOKE", target = "Lmekanism/common/item/ItemAtomicDisassembler;getDestroyEnergy(Lnet/minecraft/item/ItemStack;F)D", remap = false))
    private double useEnergyForBreakTime(ItemAtomicDisassembler tool, ItemStack stack, float hardness, Operation<Double> original,
                                         @Local(argsOnly = true) IBlockState state, @Local(argsOnly = true) World world,
                                         @Local(argsOnly = true) BlockPos pos, @Local(argsOnly = true) EntityLivingBase entity) {
        if (entity instanceof EntityPlayer && Harvest.breaking((EntityPlayer) entity, pos.getX(), pos.getY(), pos.getZ())) return 0;
        double cost = original.call(tool, stack, hardness);
        return entity instanceof EntityPlayer ? AtomicDisassemblerEnergy.breakEnergy(cost, state, (EntityPlayer) entity, world, pos) : cost;
    }

    @ModifyArg(method = "hitEntity", remap = true, at = @At(value = "INVOKE", target = "Lmekanism/api/energy/IEnergyContainer;extract(DLmekanism/api/Action;Lmekanism/api/AutomationType;)D", remap = false), index = 0)
    private double useEnergyForNeededHit(double cost, @Local(argsOnly = true) ItemStack stack,
                                         @Local(argsOnly = true, ordinal = 0) EntityLivingBase target) {
        return AtomicDisassemblerEnergy.neededHitEnergy(AtomicDisassemblerEnergy.hit(stack, target.getCreatureAttribute(), StorageUtils.getStoredEnergy(stack)).energy);
    }

}

/** A tool whose own hit is the player's attack has the part of it the target needed measured there. */
@Mixin(EntityPlayer.class)
abstract class AtomicDisassemblerAdaptiveAttack {

    @WrapMethod(method = "attackTargetEntityWithCurrentItem")
    private void trackNeededHit(Entity targetEntity, Operation<Void> original) {
        Item item = ((EntityPlayer) (Object) this).getHeldItemMainhand().getItem();
        AtomicDisassemblerEnergy.trackNeededHit(item instanceof MiningTool && ((MiningTool) item).nin$hitsByAttack(), () -> {
            original.call(targetEntity);
            return null;
        });
    }

    @WrapOperation(method = "attackTargetEntityWithCurrentItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/Entity;attackEntityFrom(Lnet/minecraft/util/DamageSource;F)Z", ordinal = 0))
    private boolean measureNeededHit(Entity instance, DamageSource source, float amount, Operation<Boolean> original) {
        return AtomicDisassemblerEnergy.measureNeededHit(instance, () -> original.call(instance, source, amount));
    }

}

@Mixin(EntityLivingBase.class)
abstract class AtomicDisassemblerAdaptiveHealth {

    /** Records what a hit of the Atomic Disassembler takes off health, after armor, potions, absorption and other mods, though more than is left. */
    @ModifyArg(method = "damageEntity", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/EntityLivingBase;setHealth(F)V"))
    private float recordHealthDamage(float health) {
        if (AtomicDisassemblerEnergy.healthDamage.get() != null) AtomicDisassemblerEnergy.healthDamage.set(((EntityLivingBase) (Object) this).getHealth() - health);
        return health;
    }

}
