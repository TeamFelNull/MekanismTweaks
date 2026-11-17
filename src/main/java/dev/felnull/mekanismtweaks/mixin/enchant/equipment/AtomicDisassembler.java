package dev.felnull.mekanismtweaks.mixin.enchant.equipment;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.EnchantmentEffect;
import mekanism.api.Coord4D;
import mekanism.api.EnumColor;
import mekanism.api.energy.IEnergizedItem;
import mekanism.common.item.ItemAtomicDisassembler;
import mekanism.common.item.ItemAtomicDisassembler.Mode;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import java.util.Collections;
import java.util.Set;

@Mixin(value = ItemAtomicDisassembler.class, remap = false)
public abstract class AtomicDisassembler {

    @Shadow
    protected abstract int getDestroyEnergy(ItemStack itemStack, float hardness);

    @ModifyArg(method = "hitEntity", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/EntityLivingBase;attackEntityFrom(Lnet/minecraft/util/DamageSource;F)Z"), index = 1, remap = true)
    private float enchantedDamage(float damage, @Local(argsOnly = true) ItemStack stack, @Local(argsOnly = true, ordinal = 0) EntityLivingBase target) {
        return EnchantmentEffect.meleeDamage(stack, target, damage);
    }

    @ModifyExpressionValue(method = "getDestroySpeed", at = @At(value = "INVOKE", target = "Lmekanism/common/item/ItemAtomicDisassembler$Mode;getEfficiency()I", remap = false), remap = true)
    private int enchantedSpeed(int efficiency, @Local(argsOnly = true) ItemStack itemstack) {
        return EnchantmentEffect.disassemblerEfficiency(itemstack, efficiency);
    }

    @ModifyExpressionValue(method = "getDestroyEnergy", at = @At(value = "INVOKE", target = "Lmekanism/common/item/ItemAtomicDisassembler$Mode;getEfficiency()I"))
    private int enchantedEnergy(int efficiency, @Local(argsOnly = true) ItemStack itemStack) {
        return EnchantmentEffect.disassemblerEfficiency(itemStack, efficiency);
    }

    @ModifyArg(method = "onItemRightClick", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/text/TextComponentString;<init>(Ljava/lang/String;)V"), remap = true)
    private String showEnchantedEfficiency(String msg, @Local(argsOnly = true) EntityPlayer entityplayer, @Local(argsOnly = true) EnumHand hand, @Local Mode mode) {
        ItemStack stack = entityplayer.getHeldItem(hand);
        int efficiency = mode.getEfficiency();
        String formula = EnchantmentEffect.disassemblerEfficiencyFormula(stack, efficiency);
        String original = EnumColor.AQUA + " (" + efficiency + ")";
        if (formula == null || !msg.endsWith(original)) return msg;
        return msg.substring(0, msg.length() - original.length()) + EnumColor.AQUA + " (" + formula + EnumColor.AQUA + ")";
    }

    @ModifyArg(method = "addInformation", at = @At(value = "INVOKE", target = "Ljava/util/List;add(Ljava/lang/Object;)Z", ordinal = 1, remap = false), remap = true, require = 0) // addInformation is client only.
    private Object showEnchantedEfficiencyInTooltip(Object e, @Local(argsOnly = true) ItemStack itemstack, @Local Mode mode) {
        int efficiency = mode.getEfficiency();
        String formula = EnchantmentEffect.disassemblerEfficiencyFormula(itemstack, efficiency);
        String line = (String) e;
        String original = EnumColor.INDIGO.toString() + efficiency;
        if (formula == null || !line.endsWith(original)) return e;
        return line.substring(0, line.length() - original.length()) + formula;
    }

    @WrapWithCondition(method = {"hitEntity", "onBlockDestroyed"}, at = @At(value = "INVOKE", target = "Lmekanism/common/item/ItemAtomicDisassembler;setEnergy(Lnet/minecraft/item/ItemStack;D)V", remap = false), remap = true)
    private boolean saveEnergy(ItemAtomicDisassembler instance, ItemStack itemStack, double amount) {
        return !EnchantmentEffect.negateDamage(itemStack);
    }

    @WrapWithCondition(method = "useItemAs", at = @At(value = "INVOKE", target = "Lmekanism/common/item/ItemAtomicDisassembler;setEnergy(Lnet/minecraft/item/ItemStack;D)V"))
    private boolean saveEnergyUnmapped(ItemAtomicDisassembler instance, ItemStack itemStack, double amount) {
        return !EnchantmentEffect.negateDamage(itemStack);
    }

    /**
     * Mekanism drops the rest of a vein without a harvester.
     */
    @ModifyExpressionValue(method = "onBlockStartBreak", at = @At(value = "INVOKE", target = "Lmekanism/common/item/ItemAtomicDisassembler$Finder;calc()Ljava/util/Set;"))
    private Set<Coord4D> harvestVein(Set<Coord4D> found, @Local(argsOnly = true) ItemStack itemstack, @Local(argsOnly = true) EntityPlayer player, @Local Coord4D orig) {
        IEnergizedItem energized = (IEnergizedItem) this;
        for (Coord4D coord : found) {
            if (coord.equals(orig)) continue;
            BlockPos pos = coord.getPos();
            IBlockState state = player.world.getBlockState(pos);
            int destroyEnergy = getDestroyEnergy(itemstack, state.getBlockHardness(player.world, pos));
            if (energized.getEnergy(itemstack) < destroyEnergy || !EnchantmentEffect.harvestVeinBlock((EntityPlayerMP) player, pos, itemstack)) continue;
            if (!EnchantmentEffect.negateDamage(itemstack)) energized.setEnergy(itemstack, energized.getEnergy(itemstack) - destroyEnergy);
        }
        return Collections.singleton(orig);
    }

}
