package dev.felnull.mekanismtweaks.misc.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.misc.AtomicDisassemblerEnergy;
import dev.felnull.mekanismtweaks.misc.GabaAna.Harvest;
import dev.felnull.mekanismtweaks.misc.MekaToolEnergy;
import dev.felnull.mekanismtweaks.misc.MiningPower;
import mekanism.api.Action;
import mekanism.api.AutomationType;
import mekanism.api.energy.IEnergyContainer;
import mekanism.common.MekanismModules;
import mekanism.common.content.gear.mekatool.ModuleAttackAmplificationUnit;
import mekanism.common.item.ItemMekaTool;
import mekanism.common.util.StorageUtils;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.common.ForgeHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ItemMekaTool.class, remap = false)
class MekaToolAdaptive {

    @Inject(method = "onBlockStartBreak", at = @At("HEAD"), cancellable = true)
    private void requireMiningEnergy(ItemStack itemstack, BlockPos pos, EntityPlayer player, CallbackInfoReturnable<Boolean> cir) {
        if (player.isCreative() || Harvest.breaking(player, pos.getX(), pos.getY(), pos.getZ())) return;
        World world = player.world;
        IBlockState state = world.getBlockState(pos);
        ItemMekaTool tool = (ItemMekaTool) (Object) this;
        boolean silk = tool.isModuleEnabled(itemstack, MekanismModules.SILK_TOUCH_UNIT);
        double cost = MekaToolEnergy.breakEnergy(tool.getDestroyEnergy(itemstack, state.getBlockHardness(world, pos), silk), state, player, world, pos);
        IEnergyContainer energy = StorageUtils.getEnergyContainer(itemstack, 0);
        if (cost > 0 && (energy == null || energy.extract(cost, Action.SIMULATE, AutomationType.MANUAL) < cost)) cir.setReturnValue(true);
    }

    @WrapOperation(method = "onBlockDestroyed", remap = true, at = @At(value = "INVOKE", target = "Lmekanism/common/util/StorageUtils;getEnergyContainer(Lnet/minecraft/item/ItemStack;I)Lmekanism/api/energy/IEnergyContainer;", remap = false))
    private IEnergyContainer skipVeinCharge(ItemStack stack, int container, Operation<IEnergyContainer> original,
                                            @Local(argsOnly = true) IBlockState state, @Local(argsOnly = true) BlockPos pos,
                                            @Local(argsOnly = true) EntityLivingBase entity) {
        // The vein charges separately. Tripwires still need the disarm check.
        if (state.getBlock() != Blocks.TRIPWIRE && entity instanceof EntityPlayer
                && Harvest.breaking((EntityPlayer) entity, pos.getX(), pos.getY(), pos.getZ())) return null;
        return original.call(stack, container);
    }

    @WrapOperation(method = "onBlockDestroyed", remap = true, at = @At(value = "INVOKE", target = "Lmekanism/common/item/ItemMekaTool;getDestroyEnergy(Lnet/minecraft/item/ItemStack;FZ)D", remap = false))
    private double useEnergyForBreakTime(ItemMekaTool tool, ItemStack stack, float hardness, boolean silk, Operation<Double> original,
                                         @Local(argsOnly = true) IBlockState state, @Local(argsOnly = true) World world,
                                         @Local(argsOnly = true) BlockPos pos, @Local(argsOnly = true) EntityLivingBase entity) {
        if (entity instanceof EntityPlayer && Harvest.breaking((EntityPlayer) entity, pos.getX(), pos.getY(), pos.getZ())) return 0;
        double cost = original.call(tool, stack, hardness, silk);
        return entity instanceof EntityPlayer ? MekaToolEnergy.breakEnergy(cost, state, (EntityPlayer) entity, world, pos) : cost;
    }

    @ModifyExpressionValue(method = "onBlockStartBreak", at = @At(value = "INVOKE", target = "Lmekanism/common/item/ItemMekaTool;getDestroyEnergy(DF)D"))
    private double reserveOriginEnergy(double cost, @Local(argsOnly = true) EntityPlayer player, @Local(argsOnly = true) BlockPos pos,
                                       @Local IBlockState state) {
        return MekaToolEnergy.breakEnergy(cost, state, player, player.world, pos);
    }

}

@Mixin(value = ModuleAttackAmplificationUnit.class, remap = false)
class MekaToolAttackEnergy {

    @WrapOperation(method = "hitEntity", at = @At(value = "INVOKE", target = "Lmekanism/api/energy/IEnergyContainer;extract(DLmekanism/api/Action;Lmekanism/api/AutomationType;)D"))
    private double chargeAttack(IEnergyContainer energy, double amount, Action action, AutomationType automationType, Operation<Double> original,
                                @Local(argsOnly = true) ItemStack stack, @Local(argsOnly = true, ordinal = 0) EntityLivingBase target) {
        return original.call(energy, AtomicDisassemblerEnergy.neededHitEnergy(MekaToolEnergy.hit(stack, target.getCreatureAttribute(), energy.getEnergy()).energy), action, automationType);
    }

}

@Mixin(value = ForgeHooks.class, remap = false)
class MekaToolMiningProgress {

    @ModifyReturnValue(method = "blockStrength", at = @At("RETURN"))
    private static float requirePowerForProgress(float strength, IBlockState state, EntityPlayer player, World world, BlockPos pos,
                                                 @Local float hardness) {
        ItemStack stack = player.getHeldItemMainhand();
        if (strength <= 0 || player.isCreative() || !(stack.getItem() instanceof ItemMekaTool)
                || Harvest.breaking(player, pos.getX(), pos.getY(), pos.getZ())) return strength;
        ItemMekaTool tool = (ItemMekaTool) stack.getItem();
        boolean silk = tool.isModuleEnabled(stack, MekanismModules.SILK_TOUCH_UNIT);
        double cost = tool.getDestroyEnergy(stack, hardness, silk);
        double stored = StorageUtils.getStoredEnergy(stack);
        if (stored >= cost) return strength;
        double rate = tool.getDestroyEnergy(silk);
        if (hardness == 0) rate /= 2;
        double charged = MiningPower.breakCost(cost, rate, stored, MekanismTweaks.atomicDisassemblerAdaptive ? strength : 1);
        return charged <= stored ? strength : 0;
    }

}
